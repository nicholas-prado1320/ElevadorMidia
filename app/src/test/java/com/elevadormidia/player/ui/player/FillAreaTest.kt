package com.elevadormidia.player.ui.player

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.times
import org.junit.Assert.assertEquals
import org.junit.Test

class FillAreaTest {

    private val vertical = Size(1080f, 1690f)
    private val horizontal = Size(1920f, 870f)

    private fun shown(media: Size, area: Size) = media * FillArea.computeScaleFactor(media, area)

    @Test
    fun `midia na mesma posicao da tela preenche a area toda`() {
        assertEquals(vertical, shown(Size(1080f, 1920f), vertical))
        assertEquals(horizontal, shown(Size(1920f, 1080f), horizontal))
    }

    @Test
    fun `midia deitada em tela em pe aparece inteira e sem deformar`() =
        assertEquals(Size(1080f, 607.5f), shown(Size(1920f, 1080f), vertical))
}
