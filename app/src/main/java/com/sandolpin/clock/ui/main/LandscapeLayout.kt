package com.sandolpin.clock.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sandolpin.clock.data.settings.AnalogPosition
import com.sandolpin.clock.data.settings.NoAnalogLayout

/**
 * 横向きのレイアウト。
 *
 *   ┌──────────────────────────────────┐
 *   │ 日の出/日の入りスライダー(設定でオフ可)│
 *   ├────────┬─────────────────────────┤
 *   │アナログ │ デジタル時計 + 日付          │
 *   │ 時計    ├─────────────────────────┤
 *   │        │ ウィジェット領域            │
 *   └────────┴─────────────────────────┘
 *
 *  - アナログ時計の位置は、設定で左/右を選べる(右にすると、左右が入れ替わる)
 *  - アナログ時計を非表示にしたときは、設定のパターンで並べる
 *      パターン1: 上にデジタル時計、下にウィジェット(横いっぱい)
 *      パターン2: 左にデジタル時計、右にウィジェット(縦の区切り線つき)
 *
 * 各パーツは「スロット」(中身を受け取る引数)にして、レイアウトと中身を分けている。
 */
@Composable
fun LandscapeLayout(
    showSunSlider: Boolean,
    showAnalog: Boolean,
    analogPosition: AnalogPosition,
    noAnalogLayout: NoAnalogLayout,
    sunSlider: @Composable () -> Unit,
    analogClock: @Composable () -> Unit,
    digitalClock: @Composable () -> Unit,
    widgetArea: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        if (showSunSlider) {
            Box(modifier = Modifier.fillMaxWidth().height(56.dp)) { sunSlider() }
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            when {
                showAnalog -> WithAnalog(analogPosition, analogClock, digitalClock, widgetArea)
                noAnalogLayout == NoAnalogLayout.STACKED -> Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1.3f).fillMaxWidth()) { digitalClock() }
                    ClockDivider()
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) { widgetArea() }
                }
                else -> Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) { digitalClock() }
                    Spacer(Modifier.width(16.dp))
                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(0.8f),
                        color = Color(0xFF3A3A3A),
                        thickness = 2.dp,
                    )
                    Spacer(Modifier.width(16.dp))
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) { widgetArea() }
                }
            }
        }
    }
}

@Composable
private fun WithAnalog(
    position: AnalogPosition,
    analogClock: @Composable () -> Unit,
    digitalClock: @Composable () -> Unit,
    widgetArea: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 高さいっぱいの正方形(スライダーを消すと、その分アナログ時計が大きくなる)
        val analog: @Composable () -> Unit = {
            Box(modifier = Modifier.fillMaxHeight().aspectRatio(1f).padding(8.dp)) { analogClock() }
        }
        if (position == AnalogPosition.LEFT) {
            analog()
            Spacer(Modifier.width(24.dp))
        }
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Box(modifier = Modifier.weight(1.3f).fillMaxWidth()) { digitalClock() }
            ClockDivider()
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) { widgetArea() }
        }
        if (position == AnalogPosition.RIGHT) {
            Spacer(Modifier.width(24.dp))
            analog()
        }
    }
}
