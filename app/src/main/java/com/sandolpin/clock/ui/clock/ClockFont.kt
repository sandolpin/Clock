package com.sandolpin.clock.ui.clock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.sandolpin.clock.data.font.FontInfo
import com.sandolpin.clock.data.font.FontInspector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 時計で使う、読み込んだフォント。時刻用(設定の太さ)と日付用(やや細め)の2つ。 */
class ClockFontFamilies(val time: FontFamily, val date: FontFamily)

private class LoadedFont(val file: File, val info: FontInfo)

/** 日付の太さ(Medium) */
private const val DATE_WEIGHT = 500

/**
 * 設定のフォントファイルを読み込んで、Compose で使える形にする。
 * 標準フォントのとき、またはファイルが見つからないときは null(標準フォントを使う)。
 *
 * ファイルの検査は別スレッドで行うので、起動した直後の一瞬だけ標準フォントで表示されることがある。
 *
 * 【太さの扱い】
 *  - バリアブルフォント: 太さの軸(wght)の値として設定の太さを渡す。連続的に変わる
 *  - 通常のフォント(1種類の太さだけ): 太さは変えられない。「この太さのフォントです」と宣言して、
 *    Compose が勝手に文字を太らせる処理(疑似ボールド)を起こさないようにする
 */
@Composable
fun rememberClockFont(fileName: String?, weight: Int): ClockFontFamilies? {
    val context = LocalContext.current
    val loaded by produceState<LoadedFont?>(initialValue = null, fileName) {
        value = if (fileName == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                val file = File(context.filesDir, "fonts/$fileName")
                if (file.isFile) FontInspector.inspect(file)?.let { LoadedFont(file, it) } else null
            }
        }
    }
    val font = loaded ?: return null
    return remember(font, weight) {
        ClockFontFamilies(
            time = buildFamily(font, weight),
            date = buildFamily(font, DATE_WEIGHT),
        )
    }
}

private fun buildFamily(font: LoadedFont, requestedWeight: Int): FontFamily {
    val info = font.info
    return if (info.hasWeightAxis) {
        val w = requestedWeight.coerceIn(info.weightMin, info.weightMax)
        FontFamily(
            Font(
                file = font.file,
                weight = FontWeight(w),
                variationSettings = FontVariation.Settings(FontVariation.weight(w)),
            ),
        )
    } else {
        // 太さは固定。要求された太さと同じだと宣言する(疑似ボールドを避けるため)
        FontFamily(Font(file = font.file, weight = FontWeight(requestedWeight)))
    }
}
