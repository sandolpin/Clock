package com.sandolpin.clock.ui.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sandolpin.clock.data.quake.PrefIntensity
import com.sandolpin.clock.data.quake.QuakeInfo
import com.sandolpin.clock.data.quake.QuakeStatus
import com.sandolpin.clock.data.quake.QuakeUiState
import com.sandolpin.clock.data.quake.SeismicIntensity
import com.sandolpin.clock.ui.theme.ClockTextPrimary
import com.sandolpin.clock.ui.theme.ClockTextSecondary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DividerColor = Color(0xFF3A3A3A)
private val BadgeBorder = Color(0xFF3A3A3A)
private val DateFormat = DateTimeFormatter.ofPattern("M/d HH:mm")
private val ClockFormat = DateTimeFormatter.ofPattern("H:mm")

/** 震度の色(数字の札の背景)。 */
private fun intensityColor(scale: Int): Color = when (scale) {
    10 -> Color(0xFF9E9E9E)
    20 -> Color(0xFF3D8BFF)
    30 -> Color(0xFF3DAA1F)
    40 -> Color(0xFFFFD600)
    45, 46 -> Color(0xFFFF9800)
    50 -> Color(0xFFF4511E)
    55 -> Color(0xFFE53935)
    60 -> Color(0xFFB71C1C)
    70 -> Color(0xFF8E24AA)
    else -> Color(0xFF5A5A5A)
}

/** 明るい背景(黄・橙・灰)には黒い文字、濃い背景には白い文字。 */
private fun intensityTextColor(scale: Int): Color = when (scale) {
    10, 40, 45, 46 -> Color.Black
    else -> Color.White
}

/**
 * 地震情報のページ。最新の1件を出す。
 *
 *  左: 「最大震度」と大きな震度の札 / 中: 発生時刻・震源地・深さとM / 右: 震度ごとの都道府県
 *  縦長の領域では、上に左と中、下に右の一覧を並べる。
 *
 * オフラインのときは、最後に受け取った情報のまま、時刻の横に「最終更新」を出す。
 */
@Composable
fun QuakePage(
    state: QuakeUiState,
    isOffline: Boolean,
    modifier: Modifier = Modifier,
) {
    val quake = state.quake
    if (quake == null) {
        WeatherMessage(
            text = when {
                isOffline -> "オフラインです"
                state.status == QuakeStatus.LOADING -> "地震情報を読み込み中…"
                state.status == QuakeStatus.ERROR -> "地震情報を取得できませんでした"
                else -> "地震情報はありません"
            },
            modifier = modifier,
        )
        return
    }

    val timeLine = buildTimeLine(quake, if (isOffline) state.lastUpdatedMillis else null)
    val depthLine = buildDepthLine(quake)
    val groups = quake.prefectures
        .groupBy { it.scale }
        .toList()
        .sortedByDescending { it.first }

    BoxWithConstraints(modifier = modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp)) {
        val wide = maxWidth >= maxHeight * 1.8f
        if (wide) {
            WideLayout(quake, timeLine, depthLine, groups, maxHeight)
        } else {
            StackedLayout(quake, timeLine, depthLine, groups, maxHeight)
        }
    }
}

/** 横長: [札] [時刻・震源地・深さ] | [震度ごとの一覧] */
@Composable
private fun WideLayout(
    quake: QuakeInfo,
    timeLine: String,
    depthLine: String,
    groups: List<Pair<Int, List<PrefIntensity>>>,
    height: Dp,
) {
    val badgeSize = (height * 0.5f).coerceIn(52.dp, 110.dp)
    val titleSize = (height.value * 0.2f).coerceIn(20f, 40f)
    val smallSize = (titleSize * 0.5f).coerceAtLeast(12f)
    val rowBadge = (badgeSize * 0.4f).coerceAtLeast(30.dp)

    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        MaxScaleBadge(quake.maxScale, badgeSize, smallSize)
        Spacer(Modifier.width(14.dp))
        QuakeSummary(
            quake = quake,
            timeLine = timeLine,
            depthLine = depthLine,
            titleSize = titleSize,
            smallSize = smallSize,
            modifier = Modifier.weight(1f),
        )
        if (groups.isNotEmpty()) {
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight(0.75f)
                    .background(DividerColor),
            )
            Spacer(Modifier.width(14.dp))
            AreaList(
                groups = groups,
                rowBadge = rowBadge,
                fontSize = smallSize * 1.25f,
                availableHeight = height,
                modifier = Modifier.weight(0.85f),
            )
        }
    }
}

/** 縦長: 上に [札] [時刻・震源地・深さ]、下に震度ごとの一覧 */
@Composable
private fun StackedLayout(
    quake: QuakeInfo,
    timeLine: String,
    depthLine: String,
    groups: List<Pair<Int, List<PrefIntensity>>>,
    height: Dp,
) {
    val badgeSize = (height * 0.3f).coerceIn(44.dp, 80.dp)
    val titleSize = (height.value * 0.12f).coerceIn(18f, 30f)
    val smallSize = (titleSize * 0.55f).coerceAtLeast(12f)
    val rowBadge = 30.dp
    // 札と「最大震度」の文字の高さのぶんを引いた残りが、一覧に使える高さ
    val listHeight = (height - badgeSize - 28.dp).coerceAtLeast(0.dp)

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MaxScaleBadge(quake.maxScale, badgeSize, smallSize)
            Spacer(Modifier.width(12.dp))
            QuakeSummary(
                quake = quake,
                timeLine = timeLine,
                depthLine = depthLine,
                titleSize = titleSize,
                smallSize = smallSize,
                modifier = Modifier.weight(1f),
            )
        }
        if (groups.isNotEmpty() && listHeight >= rowBadge) {
            Spacer(Modifier.padding(top = 6.dp))
            AreaList(
                groups = groups,
                rowBadge = rowBadge,
                fontSize = smallSize * 1.2f,
                availableHeight = listHeight,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 「最大震度」の文字と、大きな震度の札。 */
@Composable
private fun MaxScaleBadge(scale: Int, size: Dp, labelSize: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("最大震度", color = ClockTextSecondary, fontSize = labelSize.sp)
        Spacer(Modifier.padding(top = 2.dp))
        IntensityBadge(scale = scale, size = size)
    }
}

/** 発生時刻、震源地、深さとマグニチュード。 */
@Composable
private fun QuakeSummary(
    quake: QuakeInfo,
    timeLine: String,
    depthLine: String,
    titleSize: Float,
    smallSize: Float,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.Center) {
        if (timeLine.isNotEmpty()) {
            Text(timeLine, color = ClockTextSecondary, fontSize = smallSize.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            text = quake.epicenter ?: "調査中",
            color = ClockTextSecondary,
            fontSize = titleSize.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = (titleSize * 1.2f).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(depthLine, color = ClockTextSecondary, fontSize = (smallSize * 1.15f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * 震度ごとの都道府県の一覧。震度の大きい順に、入るだけの行数を出す。
 * 都道府県が多いときは、3つまで名前を出して「ほか○県」にまとめる。
 */
@Composable
private fun AreaList(
    groups: List<Pair<Int, List<PrefIntensity>>>,
    rowBadge: Dp,
    fontSize: Float,
    availableHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val pitch = rowBadge + 10.dp
    val maxRows = (availableHeight / pitch).toInt().coerceIn(1, groups.size)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        groups.take(maxRows).forEach { (scale, prefs) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                IntensityBadge(scale = scale, size = rowBadge)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = prefectureText(prefs),
                    color = ClockTextSecondary,
                    fontSize = fontSize.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 震度の札。数字を大きく、「弱」「強」を小さく書く。 */
@Composable
private fun IntensityBadge(scale: Int, size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size * 0.22f)
    val textColor = intensityTextColor(scale)
    val digitSize = size.value * 0.7f
    val suffixSize = digitSize * 0.45f
    Box(
        modifier = modifier
            .heightIn(min = size)
            .widthIn(min = size)
            .background(intensityColor(scale), shape)
            .border(2.dp, BadgeBorder, shape)
            .padding(horizontal = size * 0.06f),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontSize = digitSize.sp, fontWeight = FontWeight.Bold)) {
                    append(SeismicIntensity.digit(scale))
                }
                val suffix = SeismicIntensity.suffix(scale)
                if (suffix.isNotEmpty()) {
                    withStyle(SpanStyle(fontSize = suffixSize.sp, fontWeight = FontWeight.Bold)) { append(suffix) }
                }
            },
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

private fun prefectureText(prefs: List<PrefIntensity>): String {
    val names = prefs.map { it.pref }
    return if (names.size <= 3) {
        names.joinToString("、")
    } else {
        names.take(3).joinToString("、") + " ほか${names.size - 3}県"
    }
}

/** 「12/3 13:20ごろ」。オフラインのときは「最終更新 13:25」も添える。 */
private fun buildTimeLine(quake: QuakeInfo, lastUpdatedMillis: Long?): String {
    val occurred = quake.occurredAt?.let { "${it.format(DateFormat)}ごろ" }.orEmpty()
    val updated = lastUpdatedMillis?.let {
        "最終更新 " + Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(ClockFormat)
    }
    return listOfNotNull(occurred.ifEmpty { null }, updated).joinToString("   ")
}

/** 「深さ10km、M4.4」。分かっていない部分は「調査中」。 */
private fun buildDepthLine(quake: QuakeInfo): String {
    val depth = quake.depthKm
    val magnitude = quake.magnitude
    if (depth == null && magnitude == null) return "震源の詳細は調査中"
    val depthText = when (depth) {
        null -> "深さ調査中"
        0 -> "ごく浅い"
        else -> "深さ${depth}km"
    }
    val magnitudeText = magnitude?.let { "M" + String.format(java.util.Locale.US, "%.1f", it) } ?: "M調査中"
    return "$depthText、$magnitudeText"
}
