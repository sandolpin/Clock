package com.sandolpin.clock.ui.widget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandolpin.clock.data.news.NewsItem
import com.sandolpin.clock.data.news.NewsRepository
import com.sandolpin.clock.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

enum class NewsStatus { LOADING, OK, ERROR }

data class NewsUiState(
    /** 取得できた全記事。表示する件数(3〜5件)への絞り込みは画面側で行う */
    val items: List<NewsItem> = emptyList(),
    val status: NewsStatus = NewsStatus.LOADING,
)

internal sealed interface NewsUpdate {
    data object UrlChanged : NewsUpdate
    data class Loaded(val items: List<NewsItem>) : NewsUpdate
    data object Failed : NewsUpdate
}

internal fun NewsUiState.reduce(update: NewsUpdate): NewsUiState = when (update) {
    // RSSのURLが変わったら、前のURLの記事は捨てる
    NewsUpdate.UrlChanged -> NewsUiState(status = NewsStatus.LOADING)
    is NewsUpdate.Loaded -> NewsUiState(items = update.items, status = NewsStatus.OK)
    // 失敗しても、前回取得できた記事があれば残す
    NewsUpdate.Failed -> copy(status = NewsStatus.ERROR)
}

/**
 * ニュースを1時間ごとに取得して、画面に流す。失敗したときは5分後に再試行する。
 * 画面が見えている間だけ動く(WeatherViewModel と同じ仕組み)。
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NewsViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    private val newsRepository: NewsRepository,
) : ViewModel() {

    val state: StateFlow<NewsUiState> = settingsRepository.settings
        .map { it.newsRssUrl }
        .distinctUntilChanged()
        .flatMapLatest { url -> updates(url) }
        .runningFold(NewsUiState()) { previous, update -> previous.reduce(update) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = NewsUiState(),
        )

    private fun updates(url: String): Flow<NewsUpdate> = flow {
        emit(NewsUpdate.UrlChanged)
        while (true) {
            var succeeded = false
            try {
                emit(NewsUpdate.Loaded(newsRepository.get(url, REFRESH_INTERVAL.inWholeMilliseconds)))
                succeeded = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emit(NewsUpdate.Failed)
            }
            delay(if (succeeded) REFRESH_INTERVAL else RETRY_INTERVAL)
        }
    }

    private companion object {
        val REFRESH_INTERVAL = 1.hours
        val RETRY_INTERVAL = 5.minutes
    }
}
