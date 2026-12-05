package com.sandolpin.clock.ui.settings

import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import com.sandolpin.clock.data.news.NhkCategory
import com.sandolpin.clock.data.settings.AppSettings
import com.sandolpin.clock.data.settings.AutoSwitchOptions
import com.sandolpin.clock.data.settings.LocationMode
import com.sandolpin.clock.data.settings.NewsCountOptions
import com.sandolpin.clock.data.settings.QuakeScale
import com.sandolpin.clock.data.settings.SettingsUpdate
import com.sandolpin.clock.data.settings.SwitchAnimation
import com.sandolpin.clock.data.settings.WidgetPage

@Composable
fun WidgetSettingsScreen(
    settings: AppSettings,
    onUpdate: SettingsUpdate,
    onBack: () -> Unit,
    onOpenRegionSearch: () -> Unit,
) {
    val quakePageVisible = WidgetPage.QUAKE in settings.visiblePages
    val nhkCategory = NhkCategory.fromUrl(settings.newsRssUrl)

    SettingsScaffold(title = "ウィジェット", onBack = onBack) {
        // ---- 表示項目 ----
        SettingsSectionHeader("表示項目")
        WidgetPage.entries.forEach { page ->
            val checked = page in settings.visiblePages
            SettingsCheckboxItem(
                title = page.label,
                checked = checked,
                // 最後の1つは外せない(表示するページがなくなるのを防ぐ)
                enabled = !(checked && settings.visiblePages.size == 1),
                onCheckedChange = { isChecked ->
                    onUpdate { s ->
                        val pages = if (isChecked) s.visiblePages + page else s.visiblePages - page
                        if (pages.isEmpty()) s else s.copy(visiblePages = pages)
                    }
                },
            )
        }

        // ---- 自動切り替え ----
        HorizontalDivider()
        SettingsSectionHeader("切り替え")
        SettingsSwitchItem(
            title = "自動切り替え",
            supporting = "表示がオンのページを順に切り替えます",
            checked = settings.autoSwitch,
            onCheckedChange = { value -> onUpdate { it.copy(autoSwitch = value) } },
        )
        SettingsChoiceItem(
            title = "自動切り替えの秒数",
            options = AutoSwitchOptions.seconds,
            selected = settings.autoSwitchSeconds,
            label = { AutoSwitchOptions.label(it) },
            enabled = settings.autoSwitch,
            onSelected = { value -> onUpdate { it.copy(autoSwitchSeconds = value) } },
        )
        SettingsChoiceItem(
            title = "切り替えアニメーション",
            options = SwitchAnimation.entries,
            selected = settings.switchAnimation,
            label = { it.label },
            onSelected = { value -> onUpdate { it.copy(switchAnimation = value) } },
        )

        // ---- 天気 ----
        HorizontalDivider()
        SettingsSectionHeader("天気")
        SettingsSwitchItem(
            title = "日の出/日の入りスライダーを表示",
            supporting = "ホーム画面の上部に表示します",
            checked = settings.showSunSlider,
            onCheckedChange = { value -> onUpdate { it.copy(showSunSlider = value) } },
        )
        SettingsChoiceItem(
            title = "天気の地域",
            options = LocationMode.entries,
            selected = settings.locationMode,
            label = { it.label },
            onSelected = { value -> onUpdate { it.copy(locationMode = value) } },
        )
        SettingsNavItem(
            title = "地域を検索",
            supporting = settings.region?.displayName() ?: "未設定",
            onClick = onOpenRegionSearch,
        )
        SettingsNote("現在地が使えないときは、ここで選んだ地域の天気を表示します。")

        // ---- ニュース ----
        HorizontalDivider()
        SettingsSectionHeader("ニュース")
        SettingsTextFieldItem(
            title = "RSS URL",
            value = settings.newsRssUrl,
            validate = { url ->
                if (url.startsWith("https://") || url.startsWith("http://")) null
                else "http:// または https:// から始まるURLを入力してください"
            },
            onConfirm = { url -> onUpdate { it.copy(newsRssUrl = url) } },
        )
        SettingsChoiceItem(
            title = "カテゴリ",
            options = NhkCategory.entries,
            selected = nhkCategory ?: NhkCategory.MAIN,
            label = { it.label },
            enabled = nhkCategory != null,
            summary = if (nhkCategory == null) "カスタムURLのため選べません" else null,
            onSelected = { category -> onUpdate { it.copy(newsRssUrl = category.url) } },
        )
        SettingsNote("カテゴリはNHKのRSSでのみ選べます。")
        SettingsChoiceItem(
            title = "ニュースの表示件数",
            options = NewsCountOptions.counts,
            selected = settings.newsCount,
            label = { "${it}件" },
            onSelected = { value -> onUpdate { it.copy(newsCount = value) } },
        )

        // ---- 地震 ----
        HorizontalDivider()
        SettingsSectionHeader("地震情報")
        SettingsSwitchItem(
            title = "震度速報の取得時に割り込む",
            supporting = if (quakePageVisible) null else "「地震情報」の表示がオフのため無効です",
            checked = settings.quakeInterruptEnabled,
            enabled = quakePageVisible,
            onCheckedChange = { value -> onUpdate { it.copy(quakeInterruptEnabled = value) } },
        )
        SettingsChoiceItem(
            title = "割り込む震度",
            options = QuakeScale.entries,
            selected = QuakeScale.fromCode(settings.quakeInterruptMinScale),
            label = { it.label + "以上" },
            enabled = quakePageVisible && settings.quakeInterruptEnabled,
            onSelected = { scale -> onUpdate { it.copy(quakeInterruptMinScale = scale.code) } },
        )
        SettingsNote("割り込み後は5分で元のページに戻ります。")
    }
}
