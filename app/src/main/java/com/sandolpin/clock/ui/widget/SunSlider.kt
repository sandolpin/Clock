package com.sandolpin.clock.ui.widget

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sandolpin.clock.domain.GeoLocation
import com.sandolpin.clock.domain.SunCalculator
import com.sandolpin.clock.ui.clock.rememberNow
import com.sandolpin.clock.ui.theme.ClockTextSecondary
import com.sandolpin.clock.ui.theme.SunColor
import java.time.format.DateTimeFormatter

private val MoonColor = Color(0xFF6C7BC4)
private val TrackColor = Color(0xFF3A3A3A)
private val TimeFormatter = DateTimeFormatter.ofPattern("H:mm")

/**
 * 日の出/日の入りスライダー。点線の上を、太陽(昼)または月(夜)が動く。
 *  昼: 左端=日の出、右端=日の入り
 *  夜: 左端=日の入り、右端=次の日の出
 * 場所が決まっていない、または白夜・極夜で求められないときは、何も表示しない。
 */
@Composable
fun SunSlider(
    location: GeoLocation?,
    modifier: Modifier = Modifier,
) {
    if (location == null) return

    val now by rememberNow(30_000L)
    val state = remember(location, now) { SunCalculator.sliderState(now, location) } ?: return

    val iconSize = 36.dp
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // 点線(アイコンの中心の高さに引く)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val y = iconSize.toPx() / 2f
            drawLine(
                color = TrackColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 14.dp.toPx())),
            )
        }

        // 太陽/月。左端から右端まで、progress に応じて動く
        Surface(
            modifier = Modifier
                .size(iconSize)
                .offset(x = (maxWidth - iconSize) * state.progress),
            shape = CircleShape,
            color = if (state.isNight) MoonColor else SunColor,
            border = BorderStroke(2.dp, Color.White),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (state.isNight) Icons.Filled.Bedtime else Icons.Filled.WbSunny,
                    contentDescription = if (state.isNight) "夜" else "昼",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // 両端の時刻
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(state.start.format(TimeFormatter), color = ClockTextSecondary, fontSize = 15.sp)
            Text(state.end.format(TimeFormatter), color = ClockTextSecondary, fontSize = 15.sp)
        }
    }
}
