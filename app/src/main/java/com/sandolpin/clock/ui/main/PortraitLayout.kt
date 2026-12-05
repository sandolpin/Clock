package com.sandolpin.clock.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 縦向きのレイアウト(上から順に並べる案)。
 *
 *   日の出/日の入りスライダー(設定でオフ可)
 *   アナログ時計(設定でオフ可。オフのときは、デジタル時計とウィジェットが広くなる)
 *   デジタル時計 + 日付
 *   ─────────────
 *   ウィジェット領域
 */
@Composable
fun PortraitLayout(
    showSunSlider: Boolean,
    showAnalog: Boolean,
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
        if (showAnalog) {
            Box(
                modifier = Modifier.weight(1.3f).fillMaxWidth().padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                // 領域に収まる最大の正方形
                Box(modifier = Modifier.aspectRatio(1f)) { analogClock() }
            }
        }
        Box(modifier = Modifier.weight(if (showAnalog) 0.7f else 1.2f).fillMaxWidth()) { digitalClock() }
        ClockDivider()
        Box(modifier = Modifier.weight(if (showAnalog) 0.8f else 1f).fillMaxWidth()) { widgetArea() }
    }
}
