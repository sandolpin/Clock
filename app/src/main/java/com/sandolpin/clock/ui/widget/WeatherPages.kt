package com.sandolpin.clock.ui.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sandolpin.clock.data.weather.WeatherData
import com.sandolpin.clock.domain.WeatherIcon
import com.sandolpin.clock.domain.WeatherIconMapper
import com.sandolpin.clock.ui.theme.ClockTextSecondary
import com.sandolpin.clock.ui.theme.HighTempColor
import com.sandolpin.clock.ui.theme.LowTempColor
import com.sandolpin.clock.ui.theme.RainColor
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val DividerColor = Color(0xFF3A3A3A)
private val HourFormatter = DateTimeFormatter.ofPattern("H:00")
private val DayFormatter = DateTimeFormatter.ofPattern("M/d")

internal fun formatTemp(value: Double?): String = value?.let { "${it.roundToInt()}°" } ?: "--°"

internal fun formatPrecip(mm: Double?): String {
    val rounded = ((mm ?: 0.0) * 10).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) "${rounded.toInt()}mm" else "${rounded}mm"
}

@Composable
private fun TextUnit.asDp(): Dp = with(LocalDensity.current) { this@asDp.toDp() }

/** アイコンと文字を横に並べた部品。 */
@Composable
private fun IconText(
    icon: WeatherIcon,
    text: String,
    fontSize: TextUnit,
    textColor: Color = ClockTextSecondary,
) = IconText(icon.vector, icon.tint, text, fontSize, textColor)

@Composable
private fun IconText(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    text: String,
    fontSize: TextUnit,
    textColor: Color = ClockTextSecondary,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(fontSize.asDp() * 1.15f))
        Spacer(Modifier.width(fontSize.asDp() * 0.15f))
        Text(text, color = textColor, fontSize = fontSize, maxLines = 1, softWrap = false)
    }
}

/** 1ページ目: 今の天気・気温、今日の最高/最低気温、降水量。 */
@Composable
fun CurrentWeatherPage(data: WeatherData, now: ZonedDateTime, modifier: Modifier = Modifier) {
    val today = now.withZoneSameInstant(data.location.zone).toLocalDate()
    val todayDaily = data.daily.firstOrNull { it.date == today } ?: data.daily.firstOrNull()
    val icon = WeatherIconMapper.map(data.current.weatherCode, data.current.isDay)

    BoxWithConstraints(modifier = modifier) {
        // 高さと幅のうち、厳しいほうに合わせて文字の大きさを決める
        val fontSize = minOf(maxHeight.value * 0.30f, maxWidth.value / 15f).sp
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(fontSize.asDp() * 0.8f),
        ) {
            IconText(icon, formatTemp(data.current.temperature), fontSize)
            IconText(Icons.Filled.Thermostat, HighTempColor, formatTemp(todayDaily?.temperatureMax), fontSize, HighTempColor)
            IconText(Icons.Filled.Thermostat, LowTempColor, formatTemp(todayDaily?.temperatureMin), fontSize, LowTempColor)
            IconText(Icons.Filled.WaterDrop, RainColor, formatPrecip(data.current.precipitation), fontSize)
        }
    }
}

/** 予報の1列分。hiLo は日ごとの予報のときだけ使う。 */
private class ForecastColumn(
    val label: String,
    val icon: WeatherIcon,
    val temperature: String,
    val high: String? = null,
    val low: String? = null,
    val precipitation: String,
)

/** 2ページ目: 現在 + 次の正時から5時間分。 */
@Composable
fun HourlyForecastPage(data: WeatherData, now: ZonedDateTime, modifier: Modifier = Modifier) {
    val columns = data.hourly
        .filter { it.time.isAfter(now) } // 次の正時から
        .take(5)
        .map {
            ForecastColumn(
                label = it.time.format(HourFormatter),
                icon = WeatherIconMapper.map(it.weatherCode, it.isDay),
                temperature = formatTemp(it.temperature),
                precipitation = formatPrecip(it.precipitation),
            )
        }
    ForecastLayout(data, columns, rowCount = 3.3f, modifier = modifier)
}

/** 3ページ目: 現在 + 明日から5日分。 */
@Composable
fun DailyForecastPage(data: WeatherData, now: ZonedDateTime, modifier: Modifier = Modifier) {
    val today = now.withZoneSameInstant(data.location.zone).toLocalDate()
    val columns = data.daily
        .filter { it.date.isAfter(today) }
        .take(5)
        .map {
            ForecastColumn(
                label = it.date.format(DayFormatter),
                icon = WeatherIconMapper.map(it.weatherCode, isDay = true),
                temperature = formatTemp(it.noonTemperature),
                high = formatTemp(it.temperatureMax),
                low = formatTemp(it.temperatureMin),
                precipitation = formatPrecip(it.precipitationSum),
            )
        }
    ForecastLayout(data, columns, rowCount = 4.2f, modifier = modifier)
}

/**
 * 2・3ページ目で共通のレイアウト。左に「Now」、右に最大5列を縦線で区切って並べる。
 * rowCount は、列の中に縦に並ぶ行の数(文字の大きさを決めるのに使う)。
 */
@Composable
private fun ForecastLayout(
    data: WeatherData,
    columns: List<ForecastColumn>,
    rowCount: Float,
    modifier: Modifier = Modifier,
) {
    val nowIcon = WeatherIconMapper.map(data.current.weatherCode, data.current.isDay)

    BoxWithConstraints(modifier = modifier) {
        val columnWidth = maxWidth.value / 6.2f
        val fontSize = minOf(maxHeight.value / rowCount / 1.25f, columnWidth / 4.4f).sp

        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            // 左: Now
            Column(
                modifier = Modifier.weight(1.15f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Now", color = ClockTextSecondary, fontSize = fontSize)
                IconText(nowIcon, formatTemp(data.current.temperature), fontSize * 1.5f)
            }
            VerticalDivider(
                modifier = Modifier.fillMaxHeight(0.85f),
                thickness = 2.dp,
                color = DividerColor,
            )
            // 右: 予報の列(足りない分は空きにして、列の幅をそろえる)
            repeat(5) { index ->
                val column = columns.getOrNull(index)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (column != null) ForecastColumnContent(column, fontSize)
                }
                if (index < 4) {
                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(0.7f),
                        thickness = 1.dp,
                        color = DividerColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun ForecastColumnContent(column: ForecastColumn, fontSize: TextUnit) {
    Text(column.label, color = ClockTextSecondary, fontSize = fontSize * 0.9f, maxLines = 1)
    IconText(column.icon, column.temperature, fontSize)
    if (column.high != null && column.low != null) {
        // 最高気温(赤) / 最低気温(青)
        Row {
            Text(column.high, color = HighTempColor, fontSize = fontSize * 0.9f, maxLines = 1)
            Text("/", color = ClockTextSecondary, fontSize = fontSize * 0.9f)
            Text(column.low, color = LowTempColor, fontSize = fontSize * 0.9f, maxLines = 1)
        }
    }
    IconText(Icons.Filled.WaterDrop, RainColor, column.precipitation, fontSize * 0.9f)
}

/** 天気が表示できないときの案内。 */
@Composable
fun WeatherMessage(text: String, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = ClockTextSecondary, textAlign = TextAlign.Center, fontSize = 18.sp)
    }
}
