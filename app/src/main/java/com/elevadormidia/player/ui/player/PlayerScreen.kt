package com.elevadormidia.player.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elevadormidia.player.data.api.InfoResponse
import com.elevadormidia.player.model.MediaType
import java.time.LocalDateTime

private const val TRANSITION_MS = 600

/** Largura de projeto da barra: o menor lado da tela sempre equivale a tantos dp. */
private const val BAR_DESIGN_WIDTH_DP = 411f

/** Exibe a playlist e, embaixo dela, a barra. Um toque longo na tela abre as configurações. */
@Composable
fun PlayerScreen(
    slide: Slide,
    syncError: String?,
    info: InfoResponse?,
    now: LocalDateTime,
    onFinished: (slide: Slide.Media, completed: Boolean) -> Unit,
    onOpenSettings: () -> Unit
) {
    val currentOnOpenSettings by rememberUpdatedState(onOpenSettings)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures(onLongPress = { currentOnOpenSettings() }) }
    ) {
        val horizontal = maxWidth > maxHeight
        // Monitores informam densidades muito diferentes; assim a barra tem a mesma proporção em todos.
        val barDensity = Density(
            density = minOf(constraints.maxWidth, constraints.maxHeight) / BAR_DESIGN_WIDTH_DP,
            fontScale = 1f
        )

        Column {
            // A barra diminui a área da propaganda em vez de cobri-la.
            Box(Modifier.weight(1f).clipToBounds()) { SlideContent(slide, syncError, onFinished) }
            CompositionLocalProvider(LocalDensity provides barDensity) {
                InfoBar(info, now, singleLine = horizontal)
            }
        }
    }
}

@Composable
private fun SlideContent(
    slide: Slide,
    syncError: String?,
    onFinished: (slide: Slide.Media, completed: Boolean) -> Unit
) {
    AnimatedContent(
        targetState = slide,
        transitionSpec = {
            slideInHorizontally(tween(TRANSITION_MS)) { it } togetherWith
                slideOutHorizontally(tween(TRANSITION_MS)) { -it }
        },
        // Repetir a mesma mídia não anima: ela continua na tela.
        contentKey = { if (it is Slide.Media) it.item.filePath else it },
        label = "slide",
        modifier = Modifier.fillMaxSize()
    ) { current ->
        when (current) {
            is Slide.Media -> when (current.item.type) {
                MediaType.IMAGE -> ImageSlide(current) { onFinished(current, it) }
                MediaType.VIDEO -> VideoSlide(current) { onFinished(current, it) }
            }

            is Slide.Default ->
                if (current.filePath != null) StillImage(current.filePath)
                else Message("Nenhuma propaganda programada")

            Slide.Loading -> Message(syncError ?: "Carregando playlist…")
        }
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 24.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(32.dp)
        )
    }
}
