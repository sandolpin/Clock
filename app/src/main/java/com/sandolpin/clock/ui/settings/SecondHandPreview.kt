package com.sandolpin.clock.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sandolpin.clock.data.settings.SecondHandAnimation
import com.sandolpin.clock.ui.clock.secondHandSeconds
import kotlin.math.cos
import kotlin.math.sin

/** 見本が「3秒進む」ようすを見せたあと、最後の位置で止まっている時間 */
private const val HOLD_MILLIS = 700L
private const val RUN_MILLIS = 3_000L

/**
 * 秒針アニメーションの見本。実際の時計と同じ計算で、秒針が0秒から3秒まで進み、
 * 少し止まってから0秒に戻る、を繰り返す。選んでいるアニメーションが変わると、最初からやり直す。
 */
@Composable
fun SecondHandPreview(
    animation: SecondHandAnimation,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
) {
    // 見本の中の経過時間(ミリ秒)。描画の中でだけ読むので、変わると再描画だけが走る
    val elapsed = remember { mutableLongStateOf(0L) }
    LaunchedEffect(animation) {
        val start = withFrameMillis { it }
        while (true) {
            withFrameMillis { now -> elapsed.longValue = (now - start) % (RUN_MILLIS + HOLD_MILLIS) }
        }
    }

    val needleColor = MaterialTheme.colorScheme.onSurface
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.size(size),
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val ms = elapsed.longValue.coerceAtMost(RUN_MILLIS)
            val angle = Math.toRadians(secondHandSeconds(ms, animation) * 6.0)
            val c = center
            val front = size.minDimension * 0.36f
            val tail = size.minDimension * 0.14f
            // 針は、中心から前に長く、後ろに短く伸ばす(12時の向きが0度、時計回り)
            fun point(length: Float) = Offset(
                x = c.x + (sin(angle) * length).toFloat(),
                y = c.y - (cos(angle) * length).toFloat(),
            )
            drawLine(
                color = needleColor,
                start = point(-tail),
                end = point(front),
                strokeWidth = size.minDimension * 0.07f,
                cap = StrokeCap.Round,
            )
        }
    }
}
