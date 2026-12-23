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
import androidx.compose.ui.draw.drawBehind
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

private val Gold = Color(0xFFF7C948)
private val DarkGold = Color(0xFF6B5720)
private val SourceColor = Color(0xFF55606B)

/**
 * Do preto ao amarelo da marca, com a virada no espaço entre o clima e a hora: até ali o texto é
 * branco e dali em diante é preto, para os dois continuarem legíveis.
 */
private fun Modifier.brandGradient() = drawBehind {
    drawRect(
        Brush.horizontalGradient(
            0f to Color.Black,
            0.65f to DarkGold,
            1f to Gold,
            startX = size.width - 200.dp.toPx(),
            endX = size.width - 47.dp.toPx()
        )
    )
}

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
        if (ticker.isNotEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().height(40.dp).background(Color.White),
                contentAlignment = Alignment.CenterStart
            ) { TickerText(ticker) }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (horizontal) 40.dp else 48.dp)
                .brandGradient()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.logo_midiacondo),
                contentDescription = "MidiaCondo",
                modifier = Modifier.height(20.dp)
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
                color = Color.Black,
                fontSize = 26.sp,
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
        fontSize = 17.sp,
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
                modifier = Modifier.size(24.dp)
            )
        }
        Column {
            Text(
                text = "${weather.temperature.roundToInt()}° ${weather.city}",
                color = Color.White,
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // Crédito exigido pela licença da fonte.
            Text(
                text = "Clima: MET Norway",
                color = Color.White,
                fontSize = 9.sp,
                lineHeight = 11.sp,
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
                        withStyle(SpanStyle(color = SourceColor, fontSize = 15.sp)) { append("  ${item.source}") }
                    }
                },
                color = Color.Black,
                fontSize = 20.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
