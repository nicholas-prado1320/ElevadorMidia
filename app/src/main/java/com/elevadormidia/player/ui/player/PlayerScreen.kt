package com.elevadormidia.player.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elevadormidia.player.model.MediaType

private const val TRANSITION_MS = 600

/** Exibe a playlist. Um toque longo na tela abre as configurações. */
@Composable
fun PlayerScreen(
    slide: Slide,
    syncError: String?,
    onFinished: (slide: Slide.Media, completed: Boolean) -> Unit,
    onOpenSettings: () -> Unit
) {
    val currentOnOpenSettings by rememberUpdatedState(onOpenSettings)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures(onLongPress = { currentOnOpenSettings() }) }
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
