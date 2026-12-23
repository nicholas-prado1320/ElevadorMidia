package com.elevadormidia.player.data.api

import com.elevadormidia.player.model.LocalDateTimeSerializer
import com.elevadormidia.player.model.MediaType
import com.elevadormidia.player.model.ScreenType
import java.time.LocalDateTime
import kotlinx.serialization.Serializable

@Serializable
data class HealthResponse(val status: String)

@Serializable
data class LoginRequest(val username: String, val password: String)

@Serializable
data class LoginResponse(val accessToken: String)

@Serializable
data class ErrorResponse(val error: String, val message: String)

@Serializable
data class DeviceOption(
    val id: Long,
    val name: String,
    val areaName: String,
    val screenType: ScreenType
)

@Serializable
data class LinkDeviceRequest(val deviceId: Long)

@Serializable
data class PlaylistResponse(
    val playlistVersion: Long,
    @Serializable(LocalDateTimeSerializer::class)
    val serverTime: LocalDateTime,
    val device: PlaylistDevice,
    val items: List<PlaylistItem>
)

@Serializable
data class PlaylistDevice(
    val id: Long,
    val screenType: ScreenType,
    val refreshSeconds: Int,
    val defaultImageUrl: String
)

@Serializable
data class PlaylistItem(
    val id: Long,
    val name: String,
    val mediaType: MediaType,
    val url: String,
    val durationSeconds: Int,
    val checksum: String,
    @Serializable(LocalDateTimeSerializer::class)
    val endsAt: LocalDateTime? = null
)

@Serializable
data class PlaysRequest(val hours: List<HourPlays>)

@Serializable
data class HourPlays(val hour: String, val items: List<MediaPlays>)

@Serializable
data class MediaPlays(val id: Long, val plays: Int, val seconds: Int)

@Serializable
data class InfoResponse(
    @Serializable(LocalDateTimeSerializer::class)
    val serverTime: LocalDateTime,
    val refreshSeconds: Int,
    val contact: String? = null,
    val weather: Weather? = null,
    val quotes: List<Quote> = emptyList(),
    val news: List<News> = emptyList()
) {
    /** Sem internet, as últimas informações valem por até 3 horas. */
    fun isValidAt(now: LocalDateTime): Boolean = now.isBefore(serverTime.plusHours(3))
}

@Serializable
data class Weather(
    val city: String,
    val temperature: Double,
    /** Nulo se o servidor mandar uma condição que o app não conhece. */
    val condition: WeatherCondition? = null
)

enum class WeatherCondition {
    CLEAR,
    CLOUDY,
    RAIN,
    STORM
}

/** Cotação de venda, em reais. */
@Serializable
data class Quote(val name: String, val value: Double)

@Serializable
data class News(val title: String, val source: String)
