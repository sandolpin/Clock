package com.sandolpin.clock.data.font

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

sealed interface FontImportResult {
    data class Success(val fileName: String, val displayName: String, val info: FontInfo) : FontImportResult
    data class Failure(val message: String) : FontImportResult
}

/**
 * 時計のフォントファイルの置き場(アプリ内の fonts フォルダ)を管理する。
 *
 * ユーザーが選んだファイルは、元の場所を参照し続けるのではなく、アプリの中にコピーして使う。
 * (元のファイルが消えたり、ストレージの許可が切れたりしても、時計の表示が変わらないようにするため)
 * コピー先のファイル名は取り込むたびに新しくして、古いフォントがキャッシュに残る問題を避ける。
 */
@Singleton
class FontRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dir: File get() = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun fileOf(fileName: String?): File? =
        fileName?.let { File(dir, it) }?.takeIf { it.isFile }

    suspend fun inspect(fileName: String?): FontInfo? = withContext(Dispatchers.IO) {
        fileOf(fileName)?.let { FontInspector.inspect(it) }
    }

    /** 選ばれたファイルを検査してアプリ内にコピーする。フォントとして使えなければ Failure。 */
    suspend fun import(uri: Uri): FontImportResult = withContext(Dispatchers.IO) {
        val temp = File(dir, "import.tmp")
        try {
            val sourceName = queryDisplayName(uri)
            copyWithLimit(uri, temp)
                ?: return@withContext FontImportResult.Failure("ファイルが大きすぎます(${MAX_BYTES / 1024 / 1024}MBまで)。")

            val info = FontInspector.inspect(temp)
                ?: return@withContext FontImportResult.Failure(
                    "フォントとして読み込めませんでした。TTF または OTF のファイルを選んでください。\n(WOFF と、複数の書体をまとめた TTC には対応していません)",
                )
            // 最後に、Android 自身が読めるかを確かめる(壊れたファイルを弾く)
            if (!canLoad(temp)) {
                return@withContext FontImportResult.Failure("このフォントは壊れているか、Android で使えない形式です。")
            }

            val fileName = "clock_font_${System.currentTimeMillis()}.${if (info.isOpenType) "otf" else "ttf"}"
            if (!temp.renameTo(File(dir, fileName))) {
                return@withContext FontImportResult.Failure("フォントを保存できませんでした。空き容量を確認してください。")
            }
            val displayName = info.name ?: sourceName?.substringBeforeLast('.') ?: "カスタムフォント"
            FontImportResult.Success(fileName, displayName, info)
        } catch (e: Exception) {
            FontImportResult.Failure("フォントを読み込めませんでした。(${e.javaClass.simpleName})")
        } finally {
            temp.delete()
        }
    }

    /** keep 以外のフォントファイルを消す(設定を新しいフォントに切り替えたあとに呼ぶ)。 */
    suspend fun deleteAllExcept(keep: String?) = withContext(Dispatchers.IO) {
        dir.listFiles()?.filter { it.name != keep }?.forEach { it.delete() }
    }

    private fun canLoad(file: File): Boolean = try {
        Typeface.Builder(file).build() != null
    } catch (e: Exception) {
        false
    }

    /** 上限を超えたら null。超えなければコピーして、コピーしたファイルを返す。 */
    private fun copyWithLimit(uri: Uri, to: File): File? {
        context.contentResolver.openInputStream(uri)?.use { input ->
            to.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_BYTES) return null
                    output.write(buffer, 0, read)
                }
            }
            return to
        }
        throw java.io.IOException("cannot open")
    }

    private fun queryDisplayName(uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val DIR_NAME = "fonts"

        /** 日本語フォントは大きいので、余裕をもって 50MB まで */
        const val MAX_BYTES = 50L * 1024 * 1024
    }
}
