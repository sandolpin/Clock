package com.sandolpin.clock.data.quake

import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.abs

/** 都道府県ごとの最大震度。scale は P2P地震情報の値(10〜70)。 */
data class PrefIntensity(val pref: String, val scale: Int)

/** 画面に出す1件の地震。 */
data class QuakeInfo(
    val id: String,
    /** 発生時刻(日本時間)。読み取れなかったら null */
    val occurredAt: LocalDateTime?,
    /** 震源地。まだ分かっていない(震度速報の段階など)ときは null → 画面では「調査中」 */
    val epicenter: String?,
    /** 深さ(km)。null = 不明、0 = ごく浅い */
    val depthKm: Int?,
    val magnitude: Double?,
    /** 最大震度(10〜70)。-1 = 不明 */
    val maxScale: Int,
    /** 震度の大きい順。同じ震度の中は、受け取った順 */
    val prefectures: List<PrefIntensity>,
) {
    /** 同じ地震についての情報か(発生時刻が3分以内なら同じとみなす)。 */
    fun isSameQuakeAs(other: QuakeInfo): Boolean {
        val a = occurredAt ?: return false
        val b = other.occurredAt ?: return false
        return abs(Duration.between(a, b).toMinutes()) <= 3
    }

    /**
     * 同じ地震の新しい情報(this が古い、newer が新しい)を重ねる。
     * 新しい情報に無い項目(例: 震源に関する情報には震度が無い)は、古い情報のものを残す。
     */
    fun mergedWith(newer: QuakeInfo): QuakeInfo = newer.copy(
        epicenter = newer.epicenter ?: epicenter,
        depthKm = newer.depthKm ?: depthKm,
        magnitude = newer.magnitude ?: magnitude,
        maxScale = if (newer.maxScale >= 0) newer.maxScale else maxScale,
        prefectures = newer.prefectures.ifEmpty { prefectures },
    )
}

/** 震度の表記。scale は P2P地震情報の値。 */
object SeismicIntensity {
    /** 数字の部分("5") */
    fun digit(scale: Int): String = when (scale) {
        10 -> "1"
        20 -> "2"
        30 -> "3"
        40 -> "4"
        45, 46, 50 -> "5"
        55, 60 -> "6"
        70 -> "7"
        else -> "-"
    }

    /** 数字の後ろに小さく付ける部分("弱" "強")。 */
    fun suffix(scale: Int): String = when (scale) {
        45 -> "弱"
        46 -> "弱以上"
        50, 60 -> "強"
        55 -> "弱"
        else -> ""
    }
}

private val QuakeTimeRegex = Regex("""(\d{4})/(\d{1,2})/(\d{1,2}) (\d{1,2}):(\d{2})""")

/** "2026/12/03 13:20:45" のような時刻の、分までを読み取る。読めなければ null。 */
internal fun parseQuakeTime(text: String): LocalDateTime? {
    val m = QuakeTimeRegex.find(text) ?: return null
    return try {
        val (y, mo, d, h, mi) = m.destructured
        LocalDateTime.of(y.toInt(), mo.toInt(), d.toInt(), h.toInt(), mi.toInt())
    } catch (e: Exception) {
        null
    }
}

/**
 * 通信で受け取った形から、画面用の形へ。
 * 画面に出さない情報(遠地地震・その他、地震情報以外)は null にする。
 */
internal fun QuakeDto.toInfoOrNull(): QuakeInfo? {
    if (code != 551 || id.isEmpty()) return null
    if (issue.type == "Foreign" || issue.type == "Other") return null

    val hypocenter = earthquake.hypocenter
    val prefectures = points
        .filter { it.pref.isNotBlank() && it.scale > 0 }
        .groupBy { it.pref }
        .map { (pref, list) -> PrefIntensity(pref, list.maxOf { it.scale }) }
        .sortedByDescending { it.scale } // 安定ソート: 同じ震度の中は受け取った順のまま

    return QuakeInfo(
        id = id,
        occurredAt = parseQuakeTime(earthquake.time),
        epicenter = hypocenter?.name?.takeIf { it.isNotBlank() },
        depthKm = hypocenter?.depth?.takeIf { it >= 0 },
        magnitude = hypocenter?.magnitude?.takeIf { it >= 0.0 },
        maxScale = earthquake.maxScale.takeIf { it > 0 } ?: prefectures.firstOrNull()?.scale ?: -1,
        prefectures = prefectures,
    )
}
