package com.sandolpin.clock.ui.settings

import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import com.sandolpin.clock.data.settings.AnalogPosition
import com.sandolpin.clock.data.settings.AppSettings
import com.sandolpin.clock.data.settings.NoAnalogLayout
import com.sandolpin.clock.data.settings.SecondHandAnimation
import com.sandolpin.clock.data.settings.SettingsUpdate
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun AnalogSettingsScreen(
    settings: AppSettings,
    onUpdate: SettingsUpdate,
    onBack: () -> Unit,
) {
    val analogOn = settings.showAnalogClock

    SettingsScaffold(title = "アナログ時計", onBack = onBack) {
        // ---- 表示 ----
        SettingsSwitchItem(
            title = "アナログ時計を表示",
            supporting = "オフにすると、デジタル時計とウィジェットが広くなります",
            checked = analogOn,
            onCheckedChange = { value -> onUpdate { it.copy(showAnalogClock = value) } },
        )
        SettingsVisualChoice(
            title = "表示位置",
            options = AnalogPosition.entries,
            selected = settings.analogPosition,
            label = { it.label },
            enabled = analogOn,
            onSelected = { value -> onUpdate { it.copy(analogPosition = value) } },
        ) { position -> AnalogPositionIllustration(left = position == AnalogPosition.LEFT) }
        SettingsNote("位置の設定は、横向きのときだけ有効です(縦向きでは、いちばん上に表示します)。")
        SettingsVisualChoice(
            title = "非表示時のパターン",
            options = NoAnalogLayout.entries,
            selected = settings.noAnalogLayout,
            label = { it.label },
            enabled = !analogOn,
            onSelected = { value -> onUpdate { it.copy(noAnalogLayout = value) } },
        ) { layout -> NoAnalogLayoutIllustration(stacked = layout == NoAnalogLayout.STACKED) }
        SettingsNote("パターンの選択は、アナログ時計を非表示にした横向きのときに使われます。")

        // ---- 盤面 ----
        HorizontalDivider()
        SettingsSectionHeader("盤面")
        SettingsSliderItem(
            title = "盤面の大きさ",
            value = settings.analogScale,
            valueRange = 0.5f..1.0f,
            steps = 9,
            valueLabel = { "${(it * 100).roundToInt()}%" },
            enabled = analogOn,
            onCommit = { value -> onUpdate { it.copy(analogScale = (value * 100).roundToInt() / 100f) } },
        )
        SettingsSwitchItem(
            title = "分の目盛りを表示",
            checked = settings.showMinuteTicks,
            enabled = analogOn,
            onCheckedChange = { value -> onUpdate { it.copy(showMinuteTicks = value) } },
        )

        // ---- 針 ----
        HorizontalDivider()
        SettingsSectionHeader("針")
        SettingsSwitchItem(
            title = "秒針を表示",
            checked = settings.showSecondHand,
            enabled = analogOn,
            onCheckedChange = { value -> onUpdate { it.copy(showSecondHand = value) } },
        )
        SettingsChoiceItem(
            title = "秒針アニメーション",
            options = SecondHandAnimation.entries,
            selected = settings.secondHandAnimation,
            label = { it.label },
            describe = { it.description },
            enabled = analogOn && settings.showSecondHand,
            onSelected = { value -> onUpdate { it.copy(secondHandAnimation = value) } },
            // 選んでいるアニメーションの見本(3秒進んで0に戻るのを繰り返す)
            trailing = { SecondHandPreview(settings.secondHandAnimation) },
            // 選択肢の一覧でも、それぞれの動きを見比べられる
            optionPreview = { option -> SecondHandPreview(option, size = 56.dp) },
        )
        SettingsNote("連続とオリジナルは、画面を細かく描き直すため電池の消費が増えます。")
        SettingsSwitchItem(
            title = "デバイスのカラーを秒針に使う",
            supporting = "壁紙から作られるシステムの色を使います",
            checked = settings.useDeviceColorForSecondHand,
            enabled = analogOn && settings.showSecondHand,
            onCheckedChange = { value -> onUpdate { it.copy(useDeviceColorForSecondHand = value) } },
        )
        SettingsNote("分針と時針は、10秒に1回(0秒・10秒・20秒…)動きます。")
    }
}
