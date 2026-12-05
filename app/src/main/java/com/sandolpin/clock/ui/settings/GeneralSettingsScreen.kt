package com.sandolpin.clock.ui.settings

import androidx.compose.runtime.Composable
import com.sandolpin.clock.data.settings.AppSettings
import com.sandolpin.clock.data.settings.DarkMode
import com.sandolpin.clock.data.settings.KeepScreenOnMode
import com.sandolpin.clock.data.settings.SettingsUpdate

@Composable
fun GeneralSettingsScreen(
    settings: AppSettings,
    onUpdate: SettingsUpdate,
    onBack: () -> Unit,
) {
    SettingsScaffold(title = "全般", onBack = onBack) {
        SettingsChoiceItem(
            title = "ダークモード",
            options = DarkMode.entries,
            selected = settings.darkMode,
            label = { it.label },
            onSelected = { value -> onUpdate { it.copy(darkMode = value) } },
        )
        SettingsNote("設定画面とダイアログに適用されます。時計の画面は常に黒です。")

        SettingsChoiceItem(
            title = "画面の常時点灯",
            options = KeepScreenOnMode.entries,
            selected = settings.keepScreenOn,
            label = { it.label },
            describe = { it.description },
            onSelected = { value -> onUpdate { it.copy(keepScreenOn = value) } },
        )
        SettingsNote("地震情報は、画面が点灯している間だけ受信できます。")
    }
}
