package com.sandolpin.clock.data.font

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer

/**
 * フォントファイルの中身から読み取った情報。
 *
 * @param isVariable バリアブルフォント(太さなどを連続的に変えられるフォント)か
 * @param weightMin バリアブルフォントの太さ(wght軸)の最小値。バリアブルでなければ 400
 * @param weightMax 同じく最大値。バリアブルでなければ 400
 * @param name フォントの名前(ファイルの中に書かれている名前)。読めなければ null
 * @param isOpenType OTF(CFF形式)か。false なら TTF
 */
data class FontInfo(
    val isVariable: Boolean,
    val weightMin: Int,
    val weightMax: Int,
    val name: String?,
    val isOpenType: Boolean,
) {
    /** 太さを動かせるフォントか(バリアブルで、wght軸の幅があるもの) */
    val hasWeightAxis: Boolean get() = isVariable && weightMax > weightMin
}

/**
 * フォントファイル(sfnt形式: TTF / OTF)の表(テーブル)を読んで、情報を取り出す。
 *
 * フォントファイルは「表のカタログ + 各表」という作りになっている。
 *  - fvar表: バリアブルフォントだけが持つ。「軸」(wght=太さ など)の名前と最小・標準・最大値が書かれている
 *  - name表: フォントの名前が書かれている
 * 必要な表の場所だけを読むので、数十MBのフォントでも速い。
 *
 * 読めない(フォントではない・WOFF・TTC など)ときは null を返す。
 */
object FontInspector {

    private const val TAG_FVAR = 0x66766172 // "fvar"
    private const val TAG_NAME = 0x6E616D65 // "name"
    private const val TAG_WGHT = 0x77676874 // "wght"

    fun inspect(file: File): FontInfo? = try {
        RandomAccessFile(file, "r").use { raf -> read(raf) }
    } catch (e: Exception) {
        null
    }

    private fun read(raf: RandomAccessFile): FontInfo? {
        if (raf.length() < 12) return null
        val header = ByteArray(12).also { raf.readFully(it) }
        val magic = ByteBuffer.wrap(header).int
        // 0x00010000 と "true" は TTF、"OTTO" は OTF。"ttcf"(コレクション)や "wOFF" は対象外
        val isOpenType = magic == 0x4F54544F
        if (magic != 0x00010000 && magic != 0x74727565 && !isOpenType) return null

        val numTables = ByteBuffer.wrap(header, 4, 2).short.toInt() and 0xFFFF
        if (numTables == 0 || numTables > 256) return null

        // 表のカタログ(1件16バイト: タグ4 + チェックサム4 + 位置4 + 長さ4)
        val directory = ByteArray(numTables * 16).also { raf.readFully(it) }
        val dir = ByteBuffer.wrap(directory)
        var fvarOffset = -1L
        var nameOffset = -1L
        var nameLength = 0
        for (i in 0 until numTables) {
            val tag = dir.getInt(i * 16)
            val offset = dir.getInt(i * 16 + 8).toLong() and 0xFFFFFFFFL
            val length = dir.getInt(i * 16 + 12)
            when (tag) {
                TAG_FVAR -> fvarOffset = offset
                TAG_NAME -> { nameOffset = offset; nameLength = length }
            }
        }

        var weightMin = 400
        var weightMax = 400
        val isVariable = fvarOffset >= 0
        if (isVariable) {
            weightMin = 0
            weightMax = 0
            readWeightAxis(raf, fvarOffset)?.let { (min, max) ->
                weightMin = min
                weightMax = max
            } ?: run {
                // 太さの軸が無いバリアブルフォント(幅だけ変えられるものなど)。太さは固定として扱う
                weightMin = 400
                weightMax = 400
            }
        }

        val name = if (nameOffset >= 0 && nameLength in 1..1_000_000) readName(raf, nameOffset, nameLength) else null
        return FontInfo(isVariable, weightMin, weightMax, name, isOpenType)
    }

    /** fvar表から、wght(太さ)の軸の最小値と最大値を読む。無ければ null。 */
    private fun readWeightAxis(raf: RandomAccessFile, fvarOffset: Long): Pair<Int, Int>? {
        raf.seek(fvarOffset)
        val head = ByteArray(16).also { raf.readFully(it) }
        val b = ByteBuffer.wrap(head)
        val axesArrayOffset = b.getShort(4).toInt() and 0xFFFF
        val axisCount = b.getShort(8).toInt() and 0xFFFF
        val axisSize = b.getShort(10).toInt() and 0xFFFF
        if (axisCount == 0 || axisCount > 64 || axisSize < 20) return null

        // 軸の記録(タグ4 + 最小4 + 標準4 + 最大4 + フラグ2 + 名前ID2)。数値は 16.16 の固定小数点
        raf.seek(fvarOffset + axesArrayOffset)
        val axes = ByteArray(axisCount * axisSize).also { raf.readFully(it) }
        val a = ByteBuffer.wrap(axes)
        for (i in 0 until axisCount) {
            val base = i * axisSize
            if (a.getInt(base) == TAG_WGHT) {
                val min = (a.getInt(base + 4) / 65536f).toInt()
                val max = (a.getInt(base + 12) / 65536f).toInt()
                return min to max
            }
        }
        return null
    }

    /** name表から、フォントの名前を読む。「フルネーム(ID 4)」を優先し、無ければ「ファミリー名(ID 1)」。 */
    private fun readName(raf: RandomAccessFile, offset: Long, length: Int): String? {
        raf.seek(offset)
        val table = ByteArray(length).also { raf.readFully(it) }
        val t = ByteBuffer.wrap(table)
        val count = t.getShort(2).toInt() and 0xFFFF
        val stringOffset = t.getShort(4).toInt() and 0xFFFF

        fun find(nameId: Int): String? {
            for (i in 0 until count) {
                val r = 6 + i * 12
                if (r + 12 > table.size) break
                val platform = t.getShort(r).toInt() and 0xFFFF
                val id = t.getShort(r + 6).toInt() and 0xFFFF
                val len = t.getShort(r + 8).toInt() and 0xFFFF
                val off = t.getShort(r + 10).toInt() and 0xFFFF
                if (id != nameId) continue
                val start = stringOffset + off
                if (start + len > table.size) continue
                // platform 3 (Windows) と 0 (Unicode) は UTF-16、1 (Mac) は ASCII として読む
                val text = when (platform) {
                    3, 0 -> String(table, start, len, Charsets.UTF_16BE)
                    1 -> String(table, start, len, Charsets.ISO_8859_1)
                    else -> continue
                }
                if (text.isNotBlank()) return text.trim()
            }
            return null
        }
        return find(4) ?: find(1)
    }
}
