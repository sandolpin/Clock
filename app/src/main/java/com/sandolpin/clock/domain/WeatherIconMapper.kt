package com.sandolpin.clock.domain

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.FilterDrama
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class WeatherIcon(val vector: ImageVector, val tint: Color)

/**
 * Open-Meteo の天気コード(WMOコード、約30種類)を、数種類のアイコンにまとめる。
 * material-icons-extended には「雲+太陽」のような細かい絵がないため、近いもので代用している。
 */
object WeatherIconMapper {

    private val sunTint = Color(0xFFF5A33B)
    private val moonTint = Color(0xFFD7DBF0)
    private val cloudTint = Color(0xFFB4B4B4)
    private val fogTint = Color(0xFF9E9E9E)
    private val rainTint = Color(0xFF6FA8F0)
    private val snowTint = Color(0xFFCFE8FF)
    private val thunderTint = Color(0xFFFFD54F)

    fun map(code: Int, isDay: Boolean): WeatherIcon = when (code) {
        0, 1 ->
            if (isDay) WeatherIcon(Icons.Filled.WbSunny, sunTint)
            else WeatherIcon(Icons.Filled.Bedtime, moonTint)
        2 ->
            if (isDay) WeatherIcon(Icons.Filled.FilterDrama, sunTint)
            else WeatherIcon(Icons.Filled.NightsStay, moonTint)
        3 -> WeatherIcon(Icons.Filled.Cloud, cloudTint)
        45, 48 -> WeatherIcon(Icons.Filled.BlurOn, fogTint)
        in 51..57 -> WeatherIcon(Icons.Filled.WaterDrop, rainTint) // 霧雨
        in 61..67, in 80..82 -> WeatherIcon(Icons.Filled.Umbrella, rainTint) // 雨・にわか雨
        in 71..77, 85, 86 -> WeatherIcon(Icons.Filled.AcUnit, snowTint) // 雪
        95, 96, 99 -> WeatherIcon(Icons.Filled.Thunderstorm, thunderTint) // 雷雨
        else -> WeatherIcon(Icons.Filled.Cloud, cloudTint)
    }
}
