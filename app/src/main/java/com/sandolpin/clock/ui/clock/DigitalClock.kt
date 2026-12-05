package com.sandolpin.clock.ui.clock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.sandolpin.clock.data.settings.AppSettings
import com.sandolpin.clock.data.settings.DateFormatType
import com.sandolpin.clock.ui.theme.ClockTextPrimary
import com.sandolpin.clock.ui.theme.ClockTextSecondary
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * デジタル時計(時刻 + 日付)。
 * 置かれた領域に合わせて文字の大きさを自動で決める。設定の「文字の大きさ」はその基準に対する倍率。
 *
 * font は、設定で読み込んだフォント(null なら標準フォント)。
 */
@Composable
fun DigitalClock(
    settings: AppSettings,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    font: ClockFontFamilies? = null,
) {
    // 秒を表示しないときは、1分ごとの更新で十分
    val now by rememberNow(if (settings.showSeconds) 1_000L else 60_000L)

    val timeFormatter = remember(settings.showSeconds) {
        DateTimeFormatter.ofPattern(if (settings.showSeconds) "HH:mm:ss" else "HH:mm")
    }
    val dateFormatter = remember(settings.dateFormat) {
        when (settings.dateFormat) {
            DateFormatType.KANJI_WEEKDAY -> DateTimeFormatter.ofPattern("yyyy/M/d (E)", Locale.JAPANESE)
            DateFormatType.ENGLISH_WEEKDAY -> DateTimeFormatter.ofPattern("yyyy/M/d (E)", Locale.ENGLISH)
            DateFormatType.MONTH_DAY -> DateTimeFormatter.ofPattern("M/d", Locale.JAPANESE)
        }
    }

    BoxWithConstraints(modifier = modifier) {
        val measurer = rememberTextMeasurer()

        // 文字の幅が毎秒ゆれないように、数字の幅をそろえる(tnum)
        val baseStyle = TextStyle(
            fontFamily = font?.time,
            fontWeight = FontWeight(settings.textWeight),
            fontFeatureSettings = "tnum",
            // 太さの違いはフォント自身で出す。Compose が文字を勝手に太らせないようにする
            fontSynthesis = FontSynthesis.None,
        )

        // 一番幅が広くなりやすい "88:88:88" を 100sp で測って、領域にぴったり入る倍率を求める
        val template = if (settings.showSeconds) "88:88:88" else "88:88"
        val reference = remember(template, baseStyle) {
            measurer.measure(template, baseStyle.copy(fontSize = 100.sp))
        }
        val maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight.toFloat() else Float.MAX_VALUE
        val fit = minOf(
            constraints.maxWidth / reference.size.width.toFloat(),
            // 高さの約7割までを時刻に使い、残りを日付にあてる
            maxHeight * 0.68f / reference.size.height.toFloat(),
        )

        // 設定100%は、ぴったり入る大きさの8割(125%でぴったり)
        val timeSize = 100.sp * (fit * 0.8f * settings.textScale)
        val dateSize = timeSize * 0.27f

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = horizontalAlignment,
        ) {
            Text(
                text = now.format(timeFormatter),
                style = baseStyle.copy(fontSize = timeSize, color = ClockTextPrimary),
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = now.format(dateFormatter),
                style = baseStyle.copy(
                    fontFamily = font?.date,
                    fontSize = dateSize,
                    fontWeight = FontWeight.Medium,
                    color = ClockTextSecondary,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
