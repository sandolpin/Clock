package com.sandolpin.clock.ui.widget

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sandolpin.clock.data.news.NewsItem
import com.sandolpin.clock.data.settings.SwitchAnimation
import com.sandolpin.clock.ui.theme.ClockTextDim
import com.sandolpin.clock.ui.theme.ClockTextSecondary
import kotlinx.coroutines.delay

private val DotSelected = Color(0xFFA0A0A0)
private val DotNormal = Color(0xFF4A4A4A)

/** 縦にスワイプしたとみなす最小の距離 */
private val SwipeThreshold = 40.dp

/**
 * ニュースのページ。縦のスワイプまたは自動で記事を切り替え、右にQRコード、右端に縦のドットを出す。
 *
 * 記事の切り替えは AnimatedContent で行い、設定の「切り替えアニメーション」(フェード/スライド)を使う。
 * 縦スワイプは「一定以上動かしたら次/前の記事へ」という判定で、指への追従はしない
 * (アニメーションを設定どおりに、確実に動かすため)。
 *
 * @param isActive このページがいま表示されているか。表示された時点から、記事を順に切り替え始める。
 * @param autoSwitch 設定の「自動切り替え」。オンのとき、秒数ごとに次の記事へ進む。
 *   最後の記事まで進んだら止まる(次のページへ進むのは MainViewModel の役目)。
 * @param onUserInteraction 指が触れたとき。ページ全体の自動切り替えのタイマーをやり直してもらう。
 * @param onUserSettled 指で記事を動かし終えたとき。「あと何件見せるか」を伝える。
 */
@Composable
fun NewsPage(
    items: List<NewsItem>,
    status: NewsStatus,
    isActive: Boolean,
    autoSwitch: Boolean,
    seconds: Int,
    animation: SwitchAnimation,
    onUserInteraction: () -> Unit,
    onUserSettled: (remaining: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        WeatherMessage(
            text = when (status) {
                NewsStatus.LOADING -> "ニュースを読み込み中…"
                NewsStatus.ERROR -> "ニュースを取得できませんでした"
                NewsStatus.OK -> "ニュースが見つかりませんでした"
            },
            modifier = modifier,
        )
        return
    }

    var index by remember { mutableIntStateOf(0) }
    val shown = index.coerceIn(0, items.lastIndex)
    // 値が変わると、記事を自動で進めるタイマーが最初からやり直しになる
    var restartKey by remember { mutableIntStateOf(0) }

    // 表示されていない間は、先頭の記事に戻しておく(次に表示したとき、1件目から始めるため)
    LaunchedEffect(isActive) {
        if (!isActive) index = 0
    }

    // 記事の自動切り替え。最後の記事までで止まる
    LaunchedEffect(isActive, autoSwitch, seconds, restartKey, items.size) {
        if (!isActive || !autoSwitch) return@LaunchedEffect
        while (index < items.lastIndex) {
            delay(seconds * 1_000L)
            index += 1
        }
    }

    val swipeThresholdPx = with(androidx.compose.ui.platform.LocalDensity.current) { SwipeThreshold.toPx() }

    Row(
        modifier = modifier
            .fillMaxSize()
            // 縦のスワイプで、前後の記事へ。横のスワイプは外側のページャーが受け取る
            .pointerInput(items.size) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        total = 0f
                        restartKey += 1
                        onUserInteraction()
                    },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        total += amount
                    },
                    onDragEnd = {
                        val last = items.lastIndex
                        when {
                            total <= -swipeThresholdPx && index < last -> index += 1 // 上へ → 次の記事
                            total >= swipeThresholdPx && index > 0 -> index -= 1 // 下へ → 前の記事
                        }
                        restartKey += 1
                        onUserSettled(items.size - index)
                    },
                    onDragCancel = {
                        restartKey += 1
                    },
                )
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = shown,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            transitionSpec = {
                val forward = targetState > initialState
                when (animation) {
                    SwitchAnimation.SLIDE ->
                        (slideInVertically(tween(600, easing = FastOutSlowInEasing)) { height ->
                            if (forward) height else -height
                        } + fadeIn(tween(400))) togetherWith
                            (slideOutVertically(tween(600, easing = FastOutSlowInEasing)) { height ->
                                if (forward) -height else height
                            } + fadeOut(tween(400)))
                    SwitchAnimation.FADE ->
                        fadeIn(tween(500)) togetherWith fadeOut(tween(500))
                }
            },
            label = "newsItem",
        ) { itemIndex ->
            items.getOrNull(itemIndex)?.let { NewsItemContent(it, modifier = Modifier.fillMaxSize()) }
        }
        Spacer(Modifier.width(12.dp))
        VerticalDots(count = items.size, selected = shown)
    }
}

/**
 * 1件分の表示。
 *  横長の領域(横向き): 左に見出しと概要、右にQRコード
 *  縦長の領域(縦向き): 上に見出し、その下に概要(左)とQRコード(右)
 * 長い文章は「…」で省略する。
 */
@Composable
private fun NewsItemContent(item: NewsItem, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        val stacked = maxHeight > maxWidth * 0.4f
        // 見出しは控えめな大きさにして、2行まで読めるようにする。概要は見出しより小さく
        val titleSize = (maxHeight.value * if (stacked) 0.11f else 0.14f).coerceIn(14f, 24f).sp
        val bodySize = titleSize * 0.75f

        if (stacked) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                NewsTitle(item.title, titleSize, maxLines = 2)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    NewsSummary(item.summary, bodySize, maxLines = 3, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    QrCode(content = item.link, modifier = Modifier.fillMaxHeight().aspectRatio(1f))
                }
            }
        } else {
            val qrSize: Dp = (maxHeight * 0.92f).coerceAtMost(maxWidth * 0.4f)
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    NewsTitle(item.title, titleSize, maxLines = 2)
                    Spacer(Modifier.height(8.dp))
                    NewsSummary(item.summary, bodySize, maxLines = 2)
                }
                Spacer(Modifier.width(16.dp))
                QrCode(content = item.link, modifier = Modifier.size(qrSize))
            }
        }
    }
}

/** 見出し。行間は文字の大きさの約1.4倍にして、行がつまらないようにする。 */
@Composable
private fun NewsTitle(text: String, fontSize: TextUnit, maxLines: Int) {
    Text(
        text = text,
        color = ClockTextSecondary,
        fontSize = fontSize,
        lineHeight = fontSize * 1.4f,
        fontWeight = FontWeight.Bold,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun NewsSummary(
    text: String,
    fontSize: TextUnit,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    if (text.isEmpty()) return
    Text(
        text = text,
        color = ClockTextDim,
        fontSize = fontSize,
        lineHeight = fontSize * 1.45f,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** 縦に並ぶドット。選ばれている記事は縦長の丸い棒、ほかは小さな丸。 */
@Composable
private fun VerticalDots(count: Int, selected: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(end = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(count) { dotIndex ->
            val isSelected = dotIndex == selected
            val height by animateDpAsState(
                targetValue = if (isSelected) 28.dp else 10.dp,
                label = "dotHeight",
            )
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(height)
                    .clip(CircleShape)
                    .background(if (isSelected) DotSelected else DotNormal),
            )
        }
    }
}
