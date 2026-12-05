package com.sandolpin.clock.data.weather

import com.sandolpin.clock.domain.GeoLocation
import java.time.LocalDate
import java.time.ZonedDateTime

/** 画面で使う天気データ。APIのレスポンスを、使いやすい形に直したもの。 */
data class WeatherData(
    val location: GeoLocation,
    val fetchedAtMillis: Long,
    val current: CurrentWeather,
    val hourly: List<HourlyWeather>,
    val daily: List<DailyWeather>,
)

data class CurrentWeather(
    val temperature: Double?,
    val weatherCode: Int,
    val isDay: Boolean,
    /** 直前1時間の降水量(mm) */
    val precipitation: Double,
)

data class HourlyWeather(
    val time: ZonedDateTime,
    val temperature: Double?,
    val weatherCode: Int,
    val isDay: Boolean,
    val precipitation: Double,
)

data class DailyWeather(
    val date: LocalDate,
    /** 正午(12:00)の気温。日ごとの代表気温として使う */
    val noonTemperature: Double?,
    val weatherCode: Int,
    val temperatureMax: Double?,
    val temperatureMin: Double?,
    /** その日の降水量の合計(mm) */
    val precipitationSum: Double,
)
