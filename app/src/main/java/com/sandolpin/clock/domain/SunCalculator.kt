package com.sandolpin.clock.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

/** ある日の日の出と日の入り。 */
data class SunTimes(val sunrise: ZonedDateTime, val sunset: ZonedDateTime)

/**
 * スライダーの表示内容。
 * 昼は「日の出→日の入り」、夜は「日の入り→次の日の出」を、progress(0.0〜1.0)で表す。
 */
data class SunSliderState(
    val start: ZonedDateTime,
    val end: ZonedDateTime,
    val progress: Float,
    val isNight: Boolean,
)

/**
 * 日の出・日の入りを端末内で計算する(通信は不要)。
 * 計算式は Wikipedia の "Sunrise equation"(太陽の位置を求める天文計算)に基づく。
 * 東京・ニューヨーク・夏至の日などで、公表値と数分以内で一致することを確認済み。
 */
object SunCalculator {

    private const val J2000_EPOCH_DAY = 10_957L // 2000-01-01 のエポック日
    private const val JULIAN_UNIX_EPOCH = 2_440_587.5 // 1970-01-01 のユリウス日
    private const val SOLAR_ALTITUDE_DEG = -0.833 // 大気による屈折と太陽の大きさを考慮した、日の出入りの高度

    /** 白夜・極夜で日の出/日の入りがない日は null。 */
    fun sunTimes(date: LocalDate, location: GeoLocation): SunTimes? {
        val lat = Math.toRadians(location.latitude)
        val n = (date.toEpochDay() - J2000_EPOCH_DAY).toDouble()

        // 太陽が南中する(最も高くなる)おおよその時刻
        val jStar = n - location.longitude / 360.0
        // 太陽の平均近点角
        val m = Math.toRadians((357.5291 + 0.98560028 * jStar).mod(360.0))
        // 中心差(軌道が楕円であることの補正)
        val c = 1.9148 * sin(m) + 0.0200 * sin(2 * m) + 0.0003 * sin(3 * m)
        // 黄道上の太陽の経度
        val lambda = Math.toRadians((Math.toDegrees(m) + c + 180.0 + 102.9372).mod(360.0))
        // 南中の時刻(ユリウス日)
        val transit = 2_451_545.0 + jStar + 0.0053 * sin(m) - 0.0069 * sin(2 * lambda)
        // 太陽の赤緯
        val sinDecl = sin(lambda) * sin(Math.toRadians(23.4397))
        val decl = asin(sinDecl)

        // 日の出入りの時角
        val cosOmega = (sin(Math.toRadians(SOLAR_ALTITUDE_DEG)) - sin(lat) * sinDecl) / (cos(lat) * cos(decl))
        if (cosOmega < -1.0 || cosOmega > 1.0) return null
        val omegaDays = Math.toDegrees(acos(cosOmega)) / 360.0

        return SunTimes(
            sunrise = julianToZoned(transit - omegaDays, location),
            sunset = julianToZoned(transit + omegaDays, location),
        )
    }

    /**
     * 現在時刻から、スライダーの状態を求める。
     * 昼 : 今日の日の出 → 今日の日の入り(太陽)
     * 夜 : 直前の日の入り → 次の日の出(月)
     * 白夜・極夜などで求められない場合は null(スライダーを出さない)。
     */
    fun sliderState(now: ZonedDateTime, location: GeoLocation): SunSliderState? {
        val zonedNow = now.withZoneSameInstant(location.zone)
        val today = zonedNow.toLocalDate()
        val todayTimes = sunTimes(today, location) ?: return null

        val start: ZonedDateTime
        val end: ZonedDateTime
        val isNight: Boolean
        when {
            zonedNow.isBefore(todayTimes.sunrise) -> {
                start = (sunTimes(today.minusDays(1), location) ?: return null).sunset
                end = todayTimes.sunrise
                isNight = true
            }
            zonedNow.isAfter(todayTimes.sunset) -> {
                start = todayTimes.sunset
                end = (sunTimes(today.plusDays(1), location) ?: return null).sunrise
                isNight = true
            }
            else -> {
                start = todayTimes.sunrise
                end = todayTimes.sunset
                isNight = false
            }
        }

        val total = Duration.between(start, end).toMillis().toFloat()
        val elapsed = Duration.between(start, zonedNow).toMillis().toFloat()
        val progress = if (total <= 0f) 0f else (elapsed / total).coerceIn(0f, 1f)
        return SunSliderState(start = start, end = end, progress = progress, isNight = isNight)
    }

    private fun julianToZoned(julian: Double, location: GeoLocation): ZonedDateTime {
        val epochMillis = ((julian - JULIAN_UNIX_EPOCH) * 86_400_000.0).roundToLong()
        return Instant.ofEpochMilli(epochMillis).atZone(location.zone)
    }
}
