package com.sandolpin.clock.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.runtime.Composable

/** 設定のトップ画面。4つのサブ画面への入口を並べる。 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenGeneral: () -> Unit,
    onOpenAnalog: () -> Unit,
    onOpenDigital: () -> Unit,
    onOpenWidget: () -> Unit,
) {
    SettingsScaffold(title = "設定", onBack = onBack) {
        SettingsNavItem(
            title = "全般",
            supporting = "ダークモード、画面の常時点灯",
            icon = Icons.Outlined.Settings,
            onClick = onOpenGeneral,
        )
        SettingsNavItem(
            title = "アナログ時計",
            supporting = "秒針、動きのパターン、色",
            icon = Icons.Outlined.Schedule,
            onClick = onOpenAnalog,
        )
        SettingsNavItem(
            title = "デジタル時計",
            supporting = "フォント、太さ・大きさ、秒、日付の形式",
            icon = Icons.Outlined.TextFields,
            onClick = onOpenDigital,
        )
        SettingsNavItem(
            title = "ウィジェット",
            supporting = "表示項目、自動切り替え、天気、ニュース、地震情報",
            icon = Icons.Outlined.Widgets,
            onClick = onOpenWidget,
        )
    }
}
