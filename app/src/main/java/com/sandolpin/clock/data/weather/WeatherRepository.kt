package com.sandolpin.clock.data.weather

import com.sandolpin.clock.data.settings.LocationMode
import com.sandolpin.clock.data.settings.Region
import com.sandolpin.clock.domain.GeoLocation
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 天気データの取得と、場所の決定。
 * 定期的な更新(30分ごと)と、表示用の状態の管理は WeatherViewModel が行う。
 */
@Singleton
class WeatherRepository @Inject constructor(
    private val api: WeatherApi,
    private val locationRepository: LocationRepository,
) {
    /**
     * 天気を調べる場所を決める。
     * 「現在地を使う」で現在地が取れればそれを使い、取れなければ指定した地域にする。
     * どちらもなければ null。
     */
    suspend fun resolveLocation(mode: LocationMode, region: Region?): GeoLocation? {
        if (mode == LocationMode.CURRENT_LOCATION) {
            locationRepository.currentLocation()?.let { point ->
                return GeoLocation.of(point.latitude, point.longitude, ZoneId.systemDefault())
            }
        }
        return region?.let {
            GeoLocation.of(it.latitude, it.longitude, parseZone(it.timezone, ZoneId.systemDefault()))
        }
    }

    /** 失敗したら例外を投げる(通信エラー、解析エラーなど)。 */
    suspend fun fetch(location: GeoLocation): WeatherData {
        val response = api.fetch(location.latitude, location.longitude)
        return response.toWeatherData(location)
    }

    private fun parseZone(id: String?, fallback: ZoneId): ZoneId =
        id?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: fallback

    private fun WeatherResponse.toWeatherData(location: GeoLocation): WeatherData {
        val zone: ZoneId = parseZone(timezone, ZoneOffset.ofTotalSeconds(utcOffsetSeconds))
        val cur = current ?: error("current がありません")
        val hourlyDto = hourly ?: error("hourly がありません")
        val dailyDto = daily ?: error("daily がありません")

        val hourlyList = hourlyDto.time.mapIndexed { i, time ->
            HourlyWeather(
                time = LocalDateTime.parse(time).atZone(zone),
                temperature = hourlyDto.temperature.getOrNull(i),
                weatherCode = hourlyDto.weatherCode.getOrNull(i) ?: 0,
                isDay = (hourlyDto.isDay.getOrNull(i) ?: 1) == 1,
                precipitation = hourlyDto.precipitation.getOrNull(i) ?: 0.0,
            )
        }

        // 日ごとの代表気温 = その日の正午の気温
        val noonTemperatures: Map<LocalDate, Double?> = hourlyList
            .filter { it.time.hour == 12 }
            .associate { it.time.toLocalDate() to it.temperature }

        val dailyList = dailyDto.time.mapIndexed { i, date ->
            val localDate = LocalDate.parse(date)
            DailyWeather(
                date = localDate,
                noonTemperature = noonTemperatures[localDate],
                weatherCode = dailyDto.weatherCode.getOrNull(i) ?: 0,
                temperatureMax = dailyDto.temperatureMax.getOrNull(i),
                temperatureMin = dailyDto.temperatureMin.getOrNull(i),
                precipitationSum = dailyDto.precipitationSum.getOrNull(i) ?: 0.0,
            )
        }

        return WeatherData(
            location = location,
            fetchedAtMillis = System.currentTimeMillis(),
            current = CurrentWeather(
                temperature = cur.temperature,
                weatherCode = cur.weatherCode ?: 0,
                isDay = (cur.isDay ?: 1) == 1,
                precipitation = cur.precipitation ?: 0.0,
            ),
            hourly = hourlyList,
            daily = dailyList,
        )
    }
}
