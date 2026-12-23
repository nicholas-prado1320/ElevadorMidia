package com.elevadormidia.player.ui.player

import androidx.compose.foundation.Image
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elevadormidia.player.R
import com.elevadormidia.player.data.api.InfoResponse
import com.elevadormidia.player.data.api.Weather
import com.elevadormidia.player.data.api.WeatherCondition
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val Navy = Color(0xFF0B1522)
private val Gold = Color(0xFFF7C948)
private val Muted = Color(0xFFB4C0CC)
private val BarGradient = Brush.horizontalGradient(listOf(Navy, Color(0xFF1D3F63)))

/** Separa a barra da propaganda, seja ela clara ou escura. */
private val LineGradient = Brush.horizontalGradient(listOf(Gold, Color(0xFFF59E0B)))

private val ClockFormat = DateTimeFormatter.ofPattern("HH:mm")

/**
 * O letreiro e, embaixo dele, marca, clima e hora. Na tela [horizontal] sobra espaço para o contato
 * ficar fixo; na vertical ele passa no letreiro.
 */
@Composable
fun InfoBar(info: InfoResponse?, now: LocalDateTime, horizontal: Boolean) {
    val current = info?.takeIf { it.isValidAt(now) }
    val ticker = remember(current, horizontal) {
        current?.let { tickerItems(it, withContact = !horizontal) }.orEmpty()
    }

    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(LineGradient))
        if (ticker.isNotEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().height(33.dp).background(Navy),
                contentAlignment = Alignment.CenterStart
            ) { TickerText(ticker) }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(BarGradient)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.logo_midiacondo),
                contentDescription = "MidiaCondo",
                modifier = Modifier.height(14.dp)
            )
            if (horizontal) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    current?.contact?.let { ContactInfo(it) }
                }
                current?.weather?.let { WeatherInfo(it, now) }
            } else {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    current?.weather?.let { WeatherInfo(it, now) }
                }
            }
            Text(
                text = now.format(ClockFormat),
                color = Gold,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ContactInfo(contact: String) {
    Text(
        text = "Contato: $contact",
        color = Color.White,
        fontSize = 15.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun WeatherInfo(weather: Weather, now: LocalDateTime) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        weather.condition?.let {
            Image(
                painter = painterResource(it.icon(now)),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
        Column {
            Text(
                text = "${weather.temperature.roundToInt()}° ${weather.city}",
                color = Color.White,
                fontSize = 13.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // Crédito exigido pela licença da fonte.
            Text(
                text = "Clima: MET Norway",
                color = Muted,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                maxLines = 1
            )
        }
    }
}

private fun WeatherCondition.icon(now: LocalDateTime): Int = when (this) {
    WeatherCondition.CLEAR ->
        if (now.hour in 6..17) R.drawable.ic_weather_clear_day else R.drawable.ic_weather_clear_night
    WeatherCondition.CLOUDY -> R.drawable.ic_weather_cloudy
    WeatherCondition.RAIN -> R.drawable.ic_weather_rain
    WeatherCondition.STORM -> R.drawable.ic_weather_storm
}

@Composable
private fun TickerText(items: List<TickerItem>) {
    Row(
        modifier = Modifier
            .basicMarquee(
                iterations = Int.MAX_VALUE,
                repeatDelayMillis = 0,
                spacing = MarqueeSpacing(32.dp),
                velocity = 80.dp
            )
            // Com camada própria, o texto só se move, em vez de ser redesenhado a cada quadro.
            .graphicsLayer(),
        horizontalArrangement = Arrangement.spacedBy(32.dp)
    ) {
        items.forEach { item ->
            Text(
                text = buildAnnotatedString {
                    append(item.text)
                    if (item.source != null) {
                        withStyle(SpanStyle(color = Gold, fontSize = 15.sp)) { append("  ${item.source}") }
                    }
                },
                color = Color.White,
                fontSize = 20.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
