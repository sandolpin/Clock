package com.sandolpin.clock.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandolpin.clock.data.font.FontInfo
import com.sandolpin.clock.data.settings.AppSettings
import com.sandolpin.clock.data.settings.DateFormatType
import com.sandolpin.clock.data.settings.SettingsUpdate
import kotlin.math.roundToInt

@Composable
fun DigitalSettingsScreen(
    settings: AppSettings,
    onUpdate: SettingsUpdate,
    onBack: () -> Unit,
    fontViewModel: FontViewModel = hiltViewModel(),
) {
    val message by fontViewModel.message.collectAsStateWithLifecycle()
    val importing by fontViewModel.importing.collectAsStateWithLifecycle()

    // 選んだフォントの中身(バリアブルか、太さの範囲)。標準フォントのときは null
    val fontInfo by produceState<FontInfo?>(initialValue = null, settings.fontFileName) {
        value = fontViewModel.inspect(settings.fontFileName)
    }
    val info = fontInfo
    val customFont = settings.fontFileName != null

    // ファイル選択(端末の標準のファイル選択画面を使うので、ストレージの許可は要らない)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) fontViewModel.importFont(uri)
    }

    SettingsScaffold(title = "デジタル時計", onBack = onBack) {
        SettingsNavItem(
            title = "時計フォント",
            supporting = when {
                importing -> "読み込み中…"
                customFont -> settings.fontDisplayName ?: "カスタムフォント"
                else -> "標準フォント(タップしてTTF/OTFを読み込む)"
            },
            enabled = !importing,
            // フォントの種類は端末によって "font/ttf" や "application/octet-stream" などばらつくので、全部を選べるようにして中身で判定する
            onClick = { picker.launch(arrayOf("*/*")) },
        )
        if (customFont) {
            SettingsNavItem(
                title = "標準フォントに戻す",
                supporting = if (info?.isVariable == true) "バリアブルフォントを使用中" else null,
                onClick = fontViewModel::resetFont,
            )
        }

        // 太さ: 標準フォント(100〜900の段階)/バリアブルフォント(軸の範囲で連続)/通常のカスタムフォント(固定)
        val weightEditable = !customFont || info?.hasWeightAxis == true
        val range = if (info?.hasWeightAxis == true) {
            info.weightMin.coerceAtLeast(1).toFloat()..info.weightMax.toFloat()
        } else {
            100f..900f
        }
        SettingsSliderItem(
            title = "文字の太さ",
            value = settings.textWeight.toFloat().coerceIn(range),
            valueRange = range,
            steps = if (customFont) 0 else 7,
            valueLabel = { it.roundToInt().toString() },
            enabled = weightEditable,
            onCommit = { value -> onUpdate { it.copy(textWeight = value.roundToInt()) } },
        )
        SettingsNote(
            when {
                !customFont -> "細かい太さの調整は、バリアブルフォントで有効です。"
                info == null -> "フォントを確認しています…"
                info.hasWeightAxis -> "このフォントはバリアブルフォントです。太さを細かく調整できます。"
                else -> "このフォントは太さが固定です。太さを変えるには、バリアブルフォントを読み込んでください。"
            },
        )
        SettingsSliderItem(
            title = "文字の大きさ",
            value = settings.textScale,
            valueRange = 0.5f..1.25f,
            steps = 14,
            valueLabel = { "${(it * 100).roundToInt()}%" },
            onCommit = { value -> onUpdate { it.copy(textScale = (value * 100).roundToInt() / 100f) } },
        )
        SettingsSwitchItem(
            title = "秒を表示",
            checked = settings.showSeconds,
            onCheckedChange = { value -> onUpdate { it.copy(showSeconds = value) } },
        )
        SettingsChoiceItem(
            title = "日付の表示形式",
            options = DateFormatType.entries,
            selected = settings.dateFormat,
            label = { it.label },
            onSelected = { value -> onUpdate { it.copy(dateFormat = value) } },
        )
    }

    message?.let { text ->
        SettingsDialog(title = "フォントを読み込めませんでした", onDismiss = fontViewModel::dismissMessage) {
            Text(text)
        }
    }
}
