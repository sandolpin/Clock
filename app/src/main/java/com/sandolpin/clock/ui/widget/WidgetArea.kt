package com.sandolpin.clock.ui.widget

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.sandolpin.clock.data.quake.QuakeUiState
import com.sandolpin.clock.data.settings.AppSettings
import com.sandolpin.clock.data.settings.WidgetPage
import com.sandolpin.clock.ui.clock.rememberNow
import com.sandolpin.clock.ui.main.PagerUiState
import java.time.ZonedDateTime

/**
 * ウィジェット領域(天気・ニュース・地震のページが入る場所)。
 * 切り替えの動きは WidgetPager、どのページを見せるかの判断は MainViewModel が担当する。
 */
@Composable
fun WidgetArea(
    settings: AppSettings,
    weather: WeatherUiState,
    news: NewsUiState,
    quake: QuakeUiState,
    isOffline: Boolean,
    pager: PagerUiState,
    onUserInteraction: () -> Unit,
    onUserSettled: (WidgetPage) -> Unit,
    onNewsUserSettled: (remaining: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val now by rememberNow(30_000L)

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        WidgetPager(
            pages = pager.pages,
            initialPage = pager.currentPage,
            request = pager.request,
            animation = settings.switchAnimation,
            onUserInteraction = onUserInteraction,
            onUserSettled = onUserSettled,
        ) { page, isCurrent ->
            // オフラインのとき、天気とニュースの表示は消して文字だけ出す(地震情報は最後の情報を出し続ける)
            if (isOffline && page != WidgetPage.QUAKE) {
                WeatherMessage("オフラインです")
                return@WidgetPager
            }
            when (page) {
                WidgetPage.CURRENT_WEATHER,
                WidgetPage.HOURLY,
                WidgetPage.DAILY,
                -> WeatherPageContent(page, weather, now)
                WidgetPage.NEWS -> NewsPage(
                    // 設定の表示件数(3〜5件)に絞る
                    items = news.items.take(settings.newsCount),
                    status = news.status,
                    isActive = isCurrent,
                    autoSwitch = settings.autoSwitch,
                    seconds = settings.autoSwitchSeconds,
                    animation = settings.switchAnimation,
                    onUserInteraction = onUserInteraction,
                    onUserSettled = onNewsUserSettled,
                )
                WidgetPage.QUAKE -> QuakePage(state = quake, isOffline = isOffline)
            }
        }
    }
}

@Composable
private fun WeatherPageContent(
    page: WidgetPage,
    weather: WeatherUiState,
    now: ZonedDateTime,
) {
    val data = weather.data
    when {
        data != null -> when (page) {
            WidgetPage.CURRENT_WEATHER -> CurrentWeatherPage(data, now)
            WidgetPage.HOURLY -> HourlyForecastPage(data, now)
            else -> DailyForecastPage(data, now)
        }
        weather.status == WeatherStatus.NO_LOCATION ->
            WeatherMessage("地域を設定してください\n(設定 → ウィジェット → 地域を検索)")
        weather.status == WeatherStatus.ERROR -> WeatherMessage("天気を取得できませんでした")
        else -> WeatherMessage("天気を読み込み中…")
    }
}
