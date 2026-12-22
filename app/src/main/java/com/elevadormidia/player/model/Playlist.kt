package com.elevadormidia.player.model

import kotlinx.serialization.Serializable

enum class ScreenType {
    VERTICAL,
    HORIZONTAL
}

/** Uma volta completa, na ordem de exibição. A mesma mídia pode aparecer mais de uma vez. */
@Serializable
data class Playlist(
    val version: Long,
    val deviceId: Long,
    val screenType: ScreenType,
    /** Nulo enquanto a imagem padrão não tiver sido baixada. */
    val defaultImage: DefaultImage?,
    val items: List<MediaItem>
)

@Serializable
data class DefaultImage(val url: String, val filePath: String)
