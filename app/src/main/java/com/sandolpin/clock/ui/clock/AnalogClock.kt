package com.sandolpin.clock.ui.clock

import androidx.compose.foundation.Canvas
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sandolpin.clock.data.settings.AppSettings
import com.sandolpin.clock.data.settings.SecondHandAnimation
import kotlinx.coroutines.delay
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sin

/** 針をどれくらいの頻度で動かすか。頻度が高いほど電池を使う。 */
private enum class TickMode {
    FRAME, // 毎フレーム(連続・オリジナル)
    SECOND, // 1秒ごと(ステップ)
    TEN_SECONDS, // 10秒ごと(秒針なし。分針・時針は10秒ごとに動く)
}

private class HandAngles(val hour: Float, val minute: Float, val second: Float)

/**
 * アナログ時計。Canvas に文字盤・目盛り・針を描く。
 * 正方形の領域に描く前提で、短い辺の半分を半径にして中央に描く。
 */
@Composable
fun AnalogClock(
    settings: AppSettings,
    modifier: Modifier = Modifier,
) {
    val showSecondHand = settings.showSecondHand
    val animation = settings.secondHandAnimation

    val tickMode = when {
        !showSecondHand -> TickMode.TEN_SECONDS
        animation == SecondHandAnimation.STEP -> TickMode.SECOND
        else -> TickMode.FRAME
    }

    // 「いまの時刻(ミリ秒)」。描画の中でだけ読むので、変わると再描画だけが走る(再構成はしない)
    val nowMillis = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(tickMode, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            when (tickMode) {
                TickMode.FRAME -> while (true) {
                    // 画面の描画タイミング(60〜120Hz)に合わせて更新する
                    withFrameMillis { nowMillis.longValue = System.currentTimeMillis() }
                }
                TickMode.SECOND -> while (true) {
                    val t = System.currentTimeMillis()
                    nowMillis.longValue = t
                    delay(1_000L - t % 1_000L)
                }
                TickMode.TEN_SECONDS -> while (true) {
                    val t = System.currentTimeMillis()
                    nowMillis.longValue = t
                    delay(10_000L - t % 10_000L)
                }
            }
        }
    }

    // 秒針の色。時計画面は常に黒なので、ダーク用のシステムカラー(明るい色)を使う
    val context = LocalContext.current
    val deviceColor = remember(context) { dynamicDarkColorScheme(context).primary }
    val secondColor = if (settings.useDeviceColorForSecondHand) deviceColor else Color.White

    Canvas(modifier = modifier) {
        // 盤面の大きさの設定(1.0 で領域いっぱい)
        val r = size.minDimension / 2f * settings.analogScale.coerceIn(0.5f, 1.0f)
        val c = center
        val angles = handAngles(nowMillis.longValue, showSecondHand, animation)

        // 外枠
        val ringWidth = r * 0.016f
        drawCircle(
            color = Color.White,
            radius = r - ringWidth / 2f,
            center = c,
            style = Stroke(width = ringWidth),
        )

        // 分の目盛り(設定でオン/オフ)。1時間ごとの目盛りより細く短い
        if (settings.showMinuteTicks) {
            for (i in 0 until 60) {
                if (i % 5 == 0) continue
                drawTick(c, angleDeg = i * 6f, innerRadius = r * 0.88f, outerRadius = r * 0.94f, width = r * 0.008f)
            }
        }

        // 目盛り(1時間ごとに12本)
        for (i in 0 until 12) {
            drawTick(c, angleDeg = i * 30f, innerRadius = r * 0.80f, outerRadius = r * 0.94f, width = r * 0.018f)
        }

        // 針(時 → 分 → 秒の順に重ねる)
        drawHand(c, angles.hour, length = r * 0.50f, width = r * 0.034f, color = Color.White)
        drawHand(c, angles.minute, length = r * 0.72f, width = r * 0.034f, color = Color.White)
        if (showSecondHand) {
            drawHand(c, angles.second, length = r * 0.80f, width = r * 0.012f, color = secondColor)
        }
        drawCircle(color = Color.White, radius = r * 0.035f, center = c)
    }
}

/** 時刻から、時針・分針・秒針の角度(12時の向きが0度、時計回り)を求める。 */
private fun handAngles(millis: Long, showSecond: Boolean, animation: SecondHandAnimation): HandAngles {
    // 端末のタイムゾーンでの「その日の何ミリ秒目か」
    val localMillis = millis + TimeZone.getDefault().getOffset(millis)
    val dayMs = Math.floorMod(localMillis, 86_400_000L)

    val hour = (dayMs / 3_600_000L % 12L).toInt()
    val minute = (dayMs / 60_000L % 60L).toInt()
    val msOfMinute = dayMs % 60_000L

    // 秒針の位置(0.0〜60.0)。アニメーションの種類で動き方が変わる
    val seconds: Double = if (!showSecond) 0.0 else secondHandSeconds(msOfMinute, animation)

    // 分針・時針は10秒に1回だけ動かす(0秒・10秒・20秒…の瞬間に、10秒ぶん進む)
    val handSeconds = (msOfMinute / 10_000L * 10L).toDouble()
    val minuteExact = minute + handSeconds / 60.0
    return HandAngles(
        hour = (hour * 30.0 + minuteExact * 0.5).toFloat(),
        minute = (minuteExact * 6.0).toFloat(),
        second = (seconds * 6.0).toFloat(),
    )
}

/**
 * 秒針の位置(0.0〜60.0)。msOfMinute は、その分の頭からの経過ミリ秒。
 * 時計の描画と、設定画面のアニメーション見本の両方で使う。
 */
internal fun secondHandSeconds(msOfMinute: Long, animation: SecondHandAnimation): Double = when (animation) {
    // 連続: ミリ秒まで反映して、なめらかに動かす
    SecondHandAnimation.CONTINUOUS -> msOfMinute / 1000.0
    // ステップ: 秒の整数だけ反映して、1秒ごとにカチッと進める
    SecondHandAnimation.STEP -> (msOfMinute / 1000L).toDouble()
    // オリジナル1・2: 各秒の前半0.5秒は待機し、後半0.5秒で次の目盛りへ進む(0秒→0.5秒待つ→動く→1秒でぴったり)。
    // 1は最後にゆっくり止まる動き、2は一定の速さ
    SecondHandAnimation.ORIGINAL, SecondHandAnimation.ORIGINAL_LINEAR -> {
        val whole = msOfMinute / 1000L
        val fraction = (msOfMinute % 1000L) / 1000.0
        val progress = ((fraction - 0.5) / 0.5).coerceIn(0.0, 1.0)
        whole + if (animation == SecondHandAnimation.ORIGINAL) easeOut(progress) else progress
    }
}

/** 動き出しが速く、最後にゆっくり止まる動き(0.0〜1.0 → 0.0〜1.0)。 */
private fun easeOut(t: Double): Double {
    val inv = 1.0 - t
    return 1.0 - inv * inv * inv
}

private fun DrawScope.drawHand(center: Offset, angleDeg: Float, length: Float, width: Float, color: Color) {
    val rad = Math.toRadians(angleDeg.toDouble())
    val end = Offset(
        x = center.x + (sin(rad) * length).toFloat(),
        y = center.y - (cos(rad) * length).toFloat(),
    )
    drawLine(color = color, start = center, end = end, strokeWidth = width, cap = StrokeCap.Round)
}

private fun DrawScope.drawTick(center: Offset, angleDeg: Float, innerRadius: Float, outerRadius: Float, width: Float) {
    val rad = Math.toRadians(angleDeg.toDouble())
    val s = sin(rad).toFloat()
    val co = cos(rad).toFloat()
    drawLine(
        color = Color.White,
        start = Offset(center.x + s * innerRadius, center.y - co * innerRadius),
        end = Offset(center.x + s * outerRadius, center.y - co * outerRadius),
        strokeWidth = width,
    )
}
