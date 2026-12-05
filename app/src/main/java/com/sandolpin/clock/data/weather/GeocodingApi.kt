package com.sandolpin.clock.data.weather

import com.sandolpin.clock.data.network.getString
import com.sandolpin.clock.data.settings.Region
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class GeocodingResponse(val results: List<GeocodingResult> = emptyList())

@Serializable
private data class GeocodingResult(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    val admin1: String? = null,
    val timezone: String? = null,
)

/**
 * Open-Meteo の地名検索API。地名から緯度・経度・タイムゾーンを調べる。
 * 検索語は2文字以上が必要(2文字は完全一致、3文字以上であいまい検索になる)。
 */
@Singleton
class GeocodingApi @Inject constructor(
    private val client: OkHttpClient,
    private val json: Json,
) {
    suspend fun search(query: String): List<Region> {
        val url = "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
            .addQueryParameter("name", query)
            .addQueryParameter("count", "10")
            .addQueryParameter("language", "ja")
            .addQueryParameter("format", "json")
            .build()
        return json.decodeFromString<GeocodingResponse>(client.getString(url)).results.map {
            Region(
                name = it.name,
                admin = it.admin1,
                country = it.country,
                latitude = it.latitude,
                longitude = it.longitude,
                timezone = it.timezone,
            )
        }
    }
}
