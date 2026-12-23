package com.elevadormidia.player.ui.player

import com.elevadormidia.player.data.api.InfoResponse
import com.elevadormidia.player.data.api.News
import com.elevadormidia.player.data.api.Quote
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class TickerTest {

    private fun info(newsCount: Int, contact: String? = "contato@exemplo.com.br") = InfoResponse(
        serverTime = LocalDateTime.parse("2026-12-22T22:41:11"),
        refreshSeconds = 600,
        contact = contact,
        quotes = listOf(Quote("Dólar", 5.6)),
        news = List(newsCount) { News("Notícia ${it + 1}", "Agência Brasil") }
    )

    private val fixed = listOf(TickerItem("Dólar R$ 5,60"), TickerItem("Contato: contato@exemplo.com.br"))

    @Test
    fun `cotacoes e contato voltam a cada quatro noticias`() {
        val news = List(5) { TickerItem("Notícia ${it + 1}", "Agência Brasil") }
        assertEquals(fixed + news.take(4) + fixed + news.drop(4), tickerItems(info(newsCount = 5), withContact = true))
    }

    @Test
    fun `mostra so o que o servidor mandou`() {
        assertEquals(fixed, tickerItems(info(newsCount = 0), withContact = true))
        assertEquals(fixed.take(1), tickerItems(info(newsCount = 0, contact = null), withContact = true))
    }

    @Test
    fun `contato fixo na barra nao se repete no letreiro`() =
        assertEquals(fixed.take(1), tickerItems(info(newsCount = 0), withContact = false))
}
