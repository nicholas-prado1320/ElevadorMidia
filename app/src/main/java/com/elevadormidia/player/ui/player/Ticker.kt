package com.elevadormidia.player.ui.player

import com.elevadormidia.player.data.api.InfoResponse
import java.util.Locale

/** [source] é a fonte da notícia, que a licença obriga a mostrar junto do título. */
data class TickerItem(val text: String, val source: String? = null)

private const val NEWS_PER_BLOCK = 4

/**
 * O que passa na barra. Uma viagem de elevador é curta, então as cotações e o contato voltam a
 * cada bloco de notícias, em vez de uma vez por volta.
 */
fun tickerItems(info: InfoResponse, withContact: Boolean): List<TickerItem> {
    val contact = info.contact?.takeIf { withContact }
    val fixed = info.quotes.map { TickerItem("${it.name} R$ ${it.value.toBrazilianFormat()}") } +
        listOfNotNull(contact?.let { TickerItem("Contato: $it") })
    if (info.news.isEmpty()) return fixed
    return info.news.chunked(NEWS_PER_BLOCK).flatMap { block ->
        fixed + block.map { TickerItem(it.title, it.source) }
    }
}

private fun Double.toBrazilianFormat() = String.format(Locale.forLanguageTag("pt-BR"), "%.2f", this)
