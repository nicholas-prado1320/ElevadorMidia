package com.elevadormidia.player.ui.player

import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import java.io.File
import kotlinx.coroutines.delay

/** Espera antes de pular uma mídia com defeito, para não girar a playlist sem parar. */
private const val ERROR_SKIP_DELAY_MS = 3_000L

/**
 * A barra deixa a área da propaganda um pouco mais larga que 9:16 ou 16:9. A mídia estica para não
 * sobrar borda nem cortar nada. Só a mídia deitada em área em pé, ou o contrário, aparece com
 * bordas: esticada, ficaria irreconhecível.
 */
private fun stretches(mediaRatio: Float, areaRatio: Float) = (mediaRatio > 1f) == (areaRatio > 1f)

internal object FillArea : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor {
        val stretch = stretches(srcSize.width / srcSize.height, dstSize.width / dstSize.height)
        val scale = if (stretch) ContentScale.FillBounds else ContentScale.Fit
        return scale.computeScaleFactor(srcSize, dstSize)
    }
}

@Composable
fun StillImage(filePath: String, onError: () -> Unit = {}) {
    AsyncImage(
        model = File(filePath),
        contentDescription = null,
        contentScale = FillArea,
        onError = { onError() },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
fun ImageSlide(slide: Slide.Media, onFinished: (completed: Boolean) -> Unit) {
    val currentOnFinished by rememberUpdatedState(onFinished)
    var failed by remember(slide.item.filePath) { mutableStateOf(false) }

    LaunchedEffect(slide, failed) {
        delay(if (failed) ERROR_SKIP_DELAY_MS else slide.item.durationSeconds * 1_000L)
        currentOnFinished(!failed)
    }

    StillImage(slide.item.filePath, onError = { failed = true })
}

@Composable
fun VideoSlide(slide: Slide.Media, onFinished: (completed: Boolean) -> Unit) {
    val context = LocalContext.current
    val currentOnFinished by rememberUpdatedState(onFinished)
    var aspectRatio by remember { mutableFloatStateOf(16f / 9f) }
    var failed by remember(slide) { mutableStateOf(false) }

    val player = remember(slide.item.filePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(slide.item.filePath))))
            playWhenReady = true
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    aspectRatio =
                        videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) currentOnFinished(true)
            }

            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }
        }
        player.addListener(listener)
        onDispose { player.release() }
    }

    LaunchedEffect(slide) {
        // Também reinicia o mesmo vídeo quando ele é o único da playlist.
        player.seekTo(0)
        player.prepare()
    }

    LaunchedEffect(failed) {
        if (failed) {
            delay(ERROR_SKIP_DELAY_MS)
            currentOnFinished(false)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val stretch = stretches(aspectRatio, maxWidth / maxHeight)
        // TextureView acompanha a animação de troca; SurfaceView não.
        AndroidView(
            factory = { TextureView(it).also(player::setVideoTextureView) },
            modifier = if (stretch) Modifier.fillMaxSize() else Modifier.aspectRatio(aspectRatio)
        )
    }
}
