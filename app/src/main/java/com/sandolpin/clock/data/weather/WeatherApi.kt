package com.sandolpin.clock.data.weather

import com.sandolpin.clock.data.network.getString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton

/** Open-Meteo の天気予報API(APIキー不要)。 */
@Singleton
class WeatherApi @Inject constructor(
    private val client: OkHttpClient,
    private val json: Json,
) {
    suspend fun fetch(latitude: Double, longitude: Double): WeatherResponse {
        val url = "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", latitude.toString())
            .addQueryParameter("longitude", longitude.toString())
            .addQueryParameter("current", "temperature_2m,weather_code,precipitation,is_day")
            .addQueryParameter("hourly", "temperature_2m,weather_code,precipitation,is_day")
            .addQueryParameter(
                "daily",
                "weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum",
            )
            // 場所の現地時間で受け取る
            .addQueryParameter("timezone", "auto")
            // 今日 + 6日分(日ごとの予報は明日から5日分、正午の気温は1時間ごとの値から取る)
            .addQueryParameter("forecast_days", "7")
            .build()
        return json.decodeFromString(client.getString(url))
    }
}
