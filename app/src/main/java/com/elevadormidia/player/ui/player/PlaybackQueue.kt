package com.elevadormidia.player.ui.player

import com.elevadormidia.player.model.MediaItem
import com.elevadormidia.player.model.Playlist
import java.time.LocalDateTime

/** Percorre a playlist em círculo. Quando ela é trocada, recomeça do primeiro item. */
class PlaybackQueue {

    private var playlist: Playlist? = null
    private var position = 0

    /** O próximo item ainda dentro do prazo, ou nulo se não houver nenhum. */
    fun next(playlist: Playlist, now: LocalDateTime): MediaItem? {
        if (playlist != this.playlist) {
            this.playlist = playlist
            position = 0
        }
        repeat(playlist.items.size) {
            val item = playlist.items[position]
            position = (position + 1) % playlist.items.size
            if (!item.hasEnded(now)) return item
        }
        return null
    }
}
