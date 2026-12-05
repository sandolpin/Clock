package com.sandolpin.clock.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandolpin.clock.data.network.NetworkMonitor
import com.sandolpin.clock.data.news.NewsRepository
import com.sandolpin.clock.data.quake.QuakeRepository
import com.sandolpin.clock.data.settings.AppSettings
import com.sandolpin.clock.data.settings.SettingsRepository
import com.sandolpin.clock.data.settings.WidgetPage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes

/**
 * 「このページへ移動して」という依頼。
 * 同じページへの依頼が続いても区別できるように、毎回 id を増やす。
 */
data class PageRequest(val page: WidgetPage, val id: Long)

data class PagerUiState(
    /** 表示がオンのページ(表示順) */
    val pages: List<WidgetPage>,
    val currentPage: WidgetPage,
    val request: PageRequest,
)

/**
 * ウィジェット領域の「いまどのページか」を管理する。
 *
 * 状態は次の3つ:
 *  - 通常        : 自動切り替えが動く(設定がオンのとき)
 *  - 割り込み中  : 地震の震度速報で地震ページに切り替えた状態。5分間、自動切り替えを止める
 *  - 手動操作    : 指でスワイプしたら、タイマーをやり直す。割り込み中なら、5分後の復帰を取り消す
 *
 * タイマーは「状態が変わるたびに、前のタイマーを捨てて作り直す」(collectLatest)方式にしている。
 * こうすると、「手動スワイプでリセット」「設定変更で間隔が変わる」「割り込みで止まる」が、
 * 1か所の書き方でまとめて処理できる。
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MainViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    private val newsRepository: NewsRepository,
    private val quakeRepository: QuakeRepository,
    networkMonitor: NetworkMonitor,
) : ViewModel() {

    private val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val visiblePages: StateFlow<List<WidgetPage>> = settings
        .map { s -> WidgetPage.entries.filter { it in s.visiblePages } }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, WidgetPage.entries.toList())

    private val _currentPage = MutableStateFlow(WidgetPage.CURRENT_WEATHER)
    private val _request = MutableStateFlow(PageRequest(WidgetPage.CURRENT_WEATHER, 0))

    /** 指で操作されるたびに増える数。自動切り替えのタイマーをやり直すきっかけにする。 */
    private val interactionVersion = MutableStateFlow(0)

    /**
     * ニュースページで、指で記事を動かしたあとに「あと何件見せるか」。
     * null のときは、設定の件数ぶん(読み込めた件数が少なければそちら)を全部見せる。
     */
    @Volatile
    private var newsRemaining: Int? = null

    private val interrupting = MutableStateFlow(false)
    private var pageBeforeInterrupt: WidgetPage? = null
    private var restoreJob: Job? = null

    val uiState: StateFlow<PagerUiState> = combine(visiblePages, _currentPage, _request) { pages, current, request ->
        PagerUiState(pages, current, request)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PagerUiState(
            pages = visiblePages.value,
            currentPage = _currentPage.value,
            request = _request.value,
        ),
    )

    // ---------------- オフライン ----------------

    /**
     * オフラインか。切断から5秒続いたときだけ true にする(一瞬の切断で、ダイアログが出ないようにするため)。
     * 5秒の間にオンラインへ戻ったら、待ちを取り消して false のままにする(transformLatest の働き)。
     */
    val isOffline: StateFlow<Boolean> = networkMonitor.isOnline
        .transformLatest { online ->
            if (online) {
                emit(false)
            } else {
                delay(OFFLINE_CONFIRM_MILLIS)
                emit(true)
            }
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _offlineDialogVisible = MutableStateFlow(false)

    /**
     * オフラインのダイアログを出すか。
     *  - オフラインになった(5秒続いた)とき: 出す
     *  - ×で閉じたとき: 次に「オンライン → オフライン」になるまで出さない
     *  - 注意アイコンをタップしたとき: 出す
     *  - オンラインに戻ったとき: 自動で閉じる
     */
    val offlineDialogVisible: StateFlow<Boolean> = _offlineDialogVisible

    fun onOfflineDialogDismiss() {
        _offlineDialogVisible.value = false
    }

    fun onOfflineIconClick() {
        _offlineDialogVisible.value = true
    }

    init {
        // isOffline は値が変わったときだけ流れるので、「オフラインになるたびに1回」だけダイアログが開く
        viewModelScope.launch {
            isOffline.collect { offline -> _offlineDialogVisible.value = offline }
        }

        // 表示中のページが「表示しない」に変えられたら、先頭のページへ移る
        viewModelScope.launch {
            visiblePages.collect { pages ->
                if (_currentPage.value !in pages) moveTo(pages.first())
            }
        }
        viewModelScope.launch { runAutoSwitch() }

        // 地震情報の受信は、地震ページが「表示する」になっている間だけ行う(オフにしたら通信も止める)
        viewModelScope.launch {
            visiblePages
                .map { WidgetPage.QUAKE in it }
                .distinctUntilChanged()
                .collectLatest { enabled -> if (enabled) quakeRepository.run() }
        }
        // 震度速報が届いたら、設定の下限震度以上のとき、地震ページへ割り込む
        viewModelScope.launch {
            quakeRepository.alerts.collect { alert ->
                if (alert.maxScale >= settings.value.quakeInterruptMinScale) onQuakeInterrupt()
            }
        }
    }

    // ---------------- 自動切り替え ----------------

    private data class AutoState(
        val enabled: Boolean,
        val seconds: Int,
        val pages: List<WidgetPage>,
        val current: WidgetPage,
        /** 設定のニュース表示件数(上限) */
        val newsCountLimit: Int,
        val interrupting: Boolean,
    )

    private suspend fun runAutoSwitch() {
        combine(
            settings.map { Triple(it.autoSwitch, it.autoSwitchSeconds, it.newsCount) }.distinctUntilChanged(),
            visiblePages,
            _currentPage,
            interrupting,
            interactionVersion, // 値そのものは使わない。変わったらタイマーをやり直すためだけに加える
        ) { (enabled, seconds, newsCount), pages, current, isInterrupting, _ ->
            AutoState(enabled, seconds, pages, current, newsCount, isInterrupting)
        }.collectLatest { s ->
            if (!s.enabled || s.interrupting || s.pages.size < 2) return@collectLatest

            // ニュースは、全件を順に見せてから次のページへ進む(1件あたり設定の秒数)。
            // 件数は、指で動かした直後ならその残り、そうでなければ設定の件数と読み込めた件数の少ないほう
            val items = if (s.current == WidgetPage.NEWS) {
                newsRemaining
                    ?: minOf(s.newsCountLimit, newsRepository.loadedCount.value).coerceAtLeast(1)
            } else {
                1
            }
            delay(s.seconds * 1_000L * items)

            val index = s.pages.indexOf(s.current)
            moveTo(s.pages[(index + 1) % s.pages.size])
        }
    }

    private fun moveTo(page: WidgetPage) {
        newsRemaining = null
        _currentPage.value = page
        _request.value = PageRequest(page, _request.value.id + 1)
    }

    // ---------------- 画面からの通知 ----------------

    /** 指がページに触れたとき。タイマーをやり直し、割り込み中なら5分後の復帰を取り消す。 */
    fun onUserInteraction() {
        if (interrupting.value) {
            restoreJob?.cancel()
            interrupting.value = false
        }
        interactionVersion.value += 1
    }

    /** 指で動かしたページが落ち着いたとき。移動の依頼は出さず、現在のページだけ更新する。 */
    fun onUserSettled(page: WidgetPage) {
        if (page !in visiblePages.value) return
        if (page != _currentPage.value) newsRemaining = null
        _currentPage.value = page
    }

    /**
     * ニュースの記事を指で動かしたとき。あと何件(いまの記事を含む)見せるかを受け取り、
     * ページ全体の自動切り替えのタイマーを、その残り時間でやり直す。
     */
    fun onNewsItemSettled(remaining: Int) {
        newsRemaining = remaining
        interactionVersion.value += 1
    }

    // ---------------- 地震による割り込み ----------------

    /**
     * 震度速報を受け取ったとき。地震ページへ切り替えて、5分後に元のページへ戻る。
     * 5分の間に別の地震が来ても、タイマーはやり直さない。
     * 設定で割り込みがオフ、または地震ページが表示オフのときは何もしない。
     */
    fun onQuakeInterrupt() {
        val s = settings.value
        if (!s.quakeInterruptEnabled || WidgetPage.QUAKE !in visiblePages.value) return
        if (interrupting.value) return

        pageBeforeInterrupt = _currentPage.value
        interrupting.value = true
        moveTo(WidgetPage.QUAKE)

        restoreJob = viewModelScope.launch {
            delay(5.minutes)
            val pages = visiblePages.value
            val back = pageBeforeInterrupt?.takeIf { it in pages } ?: pages.first()
            interrupting.value = false
            moveTo(back)
        }
    }

    private companion object {
        /** 切断から、オフラインとみなすまでの時間 */
        const val OFFLINE_CONFIRM_MILLIS = 5_000L
    }
}
