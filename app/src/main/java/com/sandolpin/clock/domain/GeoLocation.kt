package com.sandolpin.clock.domain

import java.time.ZoneId
import kotlin.math.roundToLong

/**
 * 天気と日の出/日の入りを求める場所。
 * 座標は小数第2位(約1km)に丸める。現在地は取得のたびに数メートルずれるため、
 * 丸めないと「場所が変わった」と誤判定して、表示中のデータが消えてしまう。
 */
data class GeoLocation(
    val latitude: Double,
    val longitude: Double,
    val zone: ZoneId,
) {
    companion object {
        fun of(latitude: Double, longitude: Double, zone: ZoneId): GeoLocation =
            GeoLocation(round2(latitude), round2(longitude), zone)

        private fun round2(value: Double): Double = (value * 100).roundToLong() / 100.0
    }
}
