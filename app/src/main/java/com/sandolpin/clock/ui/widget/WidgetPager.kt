package com.sandolpin.clock.ui.widget

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.sandolpin.clock.data.settings.SwitchAnimation
import com.sandolpin.clock.data.settings.WidgetPage
import com.sandolpin.clock.ui.main.PageRequest

private val DotSelected = Color(0xFFA0A0A0)
private val DotNormal = Color(0xFF4A4A4A)

/**
 * ループ(輪)にするための仕組み。
 * ページが n 枚のとき、実際には n × 1000 枚の「見えない長いページ列」を用意して、
 * 真ん中あたりから始める。n 枚の絵を何度も繰り返して並べるので、どちら向きにスワイプしても終わりがない
 * (最後のページの次が最初のページ、最初のページの前が最後のページ)。
 * 見えている位置(virtual)を n で割った余りが、本当のページ番号になる。
 */
private const val LOOP_REPEAT = 1000

private fun loopCount(n: Int): Int = if (n > 1) n * LOOP_REPEAT else n
private fun loopStart(n: Int, index: Int): Int = if (n > 1) (LOOP_REPEAT / 2) * n + index else 0

/**
 * 横にスワイプで切り替わるページ(ループする) + ページインジケーター(下のドット)。
 *
 * ページの動きは2種類ある:
 *  - 指でスワイプ      : 指に追従する通常のスライド。触れた時点で onUserInteraction を通知する
 *  - ViewModel の依頼  : 自動切り替え・地震の割り込み・復帰。設定のアニメーション(フェード/スライド)で動く
 *    (スライドは、近いほうの向きに動く。最後→最初なら、次のページへ送る向き)
 *
 * 「いまどのページか」の正解は ViewModel が持つ。ここは依頼を受けて動かすだけ。
 */
@Composable
fun WidgetPager(
    pages: List<WidgetPage>,
    initialPage: WidgetPage,
    request: PageRequest,
    animation: SwitchAnimation,
    onUserInteraction: () -> Unit,
    onUserSettled: (WidgetPage) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (page: WidgetPage, isCurrent: Boolean) -> Unit,
) {
    val currentPages by rememberUpdatedState(pages)
    val currentAnimation by rememberUpdatedState(animation)
    val currentOnInteraction by rememberUpdatedState(onUserInteraction)
    val currentOnSettled by rememberUpdatedState(onUserSettled)

    val pagerState = rememberPagerState(
        initialPage = loopStart(pages.size, pages.indexOf(initialPage).coerceAtLeast(0)),
    ) { loopCount(currentPages.size) }
    val fadeAlpha = remember { Animatable(1f) }

    // 見えている位置(長い列の中の番号)を、本当のページ番号にする
    fun realIndex(virtual: Int): Int = if (currentPages.isEmpty()) 0 else virtual % currentPages.size

    // 1. ViewModel からの依頼を受けて、ページを動かす
    LaunchedEffect(request.id) {
        val n = currentPages.size
        val target = currentPages.indexOf(request.page)
        if (target < 0) return@LaunchedEffect
        // すでにそのページにぴったり止まっているなら、何もしない
        if (target == realIndex(pagerState.currentPage) && pagerState.currentPageOffsetFraction == 0f) {
            return@LaunchedEffect
        }
        // 前向きに何枚先か。半分より遠いときは、後ろ向きのほうが近い
        var delta = (target - realIndex(pagerState.currentPage) + n) % n
        if (delta > n / 2) delta -= n
        val destination = pagerState.currentPage + delta
        when (currentAnimation) {
            SwitchAnimation.SLIDE ->
                pagerState.animateScrollToPage(
                    page = destination,
                    animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                )
            SwitchAnimation.FADE -> {
                // 消えて → 一瞬で入れ替えて → 現れる
                fadeAlpha.animateTo(0f, tween(250))
                pagerState.scrollToPage(destination)
                fadeAlpha.animateTo(1f, tween(250))
            }
        }
    }

    // 2. 表示するページの一覧が変わったとき(設定で表示項目を変えたとき)、位置のずれを直す
    LaunchedEffect(pages) {
        val index = pages.indexOf(request.page)
        if (index >= 0) pagerState.scrollToPage(loopStart(pages.size, index))
    }

    // 3. 指で触れたことを通知する(自動切り替えのタイマーのやり直し、割り込みからの復帰の取り消し)
    var userTouched by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState) {
        pagerState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                userTouched = true
                currentOnInteraction()
            }
        }
    }

    // 4. 指で動かしたページが落ち着いたら、いまのページとして ViewModel に伝える
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { virtual ->
            if (userTouched) {
                userTouched = false
                currentPages.getOrNull(realIndex(virtual))?.let { currentOnSettled(it) }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            key = { virtual -> virtual },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer { alpha = fadeAlpha.value },
        ) { virtual ->
            Box(modifier = Modifier.fillMaxSize()) {
                // isCurrent: このページが「いまのページ」か(ニュースが、表示された時点から記事を進め始めるのに使う)
                currentPages.getOrNull(realIndex(virtual))?.let { content(it, pagerState.currentPage == virtual) }
            }
        }
        PageIndicator(
            count = pages.size,
            selected = if (pages.isEmpty()) 0 else pagerState.currentPage % pages.size,
            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
        )
    }
}

/** ページインジケーター。選ばれているページは横長の丸い棒、ほかは小さな丸。 */
@Composable
fun PageIndicator(count: Int, selected: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.height(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        repeat(count) { index ->
            val isSelected = index == selected
            val width by animateDpAsState(
                targetValue = if (isSelected) 28.dp else 10.dp,
                label = "indicatorWidth",
            )
            Box(
                modifier = Modifier
                    .width(width)
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) DotSelected else DotNormal),
            )
        }
    }
}
