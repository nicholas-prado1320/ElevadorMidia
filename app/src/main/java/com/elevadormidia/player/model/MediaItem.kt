package com.elevadormidia.player.model

import java.time.LocalDateTime
import kotlinx.serialization.Serializable

/** Mídia pronta para exibição: o arquivo já está salvo no aparelho. */
@Serializable
data class MediaItem(
    val id: Long,
    val title: String,
    val type: MediaType,
    val durationSeconds: Int,
    val filePath: String,
    /** Quando deve parar de aparecer, no horário de Brasília, ou nulo se não tiver fim. */
    @Serializable(LocalDateTimeSerializer::class)
    val endsAt: LocalDateTime? = null
) {
    fun hasEnded(now: LocalDateTime): Boolean = endsAt != null && now.isAfter(endsAt)
}
