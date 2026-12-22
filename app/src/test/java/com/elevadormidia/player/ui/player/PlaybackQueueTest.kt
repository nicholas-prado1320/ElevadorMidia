package com.elevadormidia.player.ui.player

import com.elevadormidia.player.model.MediaItem
import com.elevadormidia.player.model.MediaType
import com.elevadormidia.player.model.Playlist
import com.elevadormidia.player.model.ScreenType
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackQueueTest {

    private val now = LocalDateTime.parse("2026-12-22T15:00:00")
    private val queue = PlaybackQueue()

    private fun item(id: Long, endsAt: String? = null) = MediaItem(
        id, "Mídia $id", MediaType.IMAGE, 10, "/midia/$id", endsAt?.let(LocalDateTime::parse)
    )

    private fun playlist(version: Long, vararg items: MediaItem) =
        Playlist(version, 1, ScreenType.VERTICAL, null, items.toList())

    private fun ids(playlist: Playlist, count: Int) = List(count) { queue.next(playlist, now)?.id }

    @Test
    fun `mantem as repetidas na ordem e recomeca no fim`() {
        val playlist = playlist(1, item(1), item(2), item(1), item(3))
        assertEquals(listOf(1L, 2L, 1L, 3L, 1L, 2L), ids(playlist, 6))
    }

    @Test
    fun `pula o que ja terminou`() {
        val playlist = playlist(
            1,
            item(1, endsAt = "2026-12-22T14:59:59"),
            item(2, endsAt = "2026-12-22T15:00:01"),
            item(3)
        )
        assertEquals(listOf(2L, 3L, 2L), ids(playlist, 3))
    }

    @Test
    fun `sem nada para exibir devolve nulo`() {
        assertNull(queue.next(playlist(1), now))
        assertNull(queue.next(playlist(2, item(1, endsAt = "2026-12-01T00:00:00")), now))
    }

    @Test
    fun `playlist nova comeca do primeiro item`() {
        ids(playlist(1, item(1), item(2), item(3)), 2)
        assertEquals(listOf(7L, 8L), ids(playlist(2, item(7), item(8)), 2))
    }
}
