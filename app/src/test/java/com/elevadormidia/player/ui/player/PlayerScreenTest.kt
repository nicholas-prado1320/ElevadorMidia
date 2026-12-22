package com.elevadormidia.player.ui.player

import android.app.Application
import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import com.elevadormidia.player.model.MediaItem
import com.elevadormidia.player.model.MediaType
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val temp = TemporaryFolder()

    private val finished = mutableListOf<Pair<Long, Boolean>>()
    private var slide by mutableStateOf<Slide>(Slide.Loading)

    private fun image(id: Long, valid: Boolean = true): MediaItem {
        val file = File(temp.root, "$id")
        if (valid) {
            val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } else {
            file.writeText("não é imagem")
        }
        return MediaItem(id, "Mídia $id", MediaType.IMAGE, durationSeconds = 5, file.path)
    }

    /** Mostra as mídias em círculo, como o PlayerViewModel faz. */
    private fun play(vararg items: MediaItem) {
        compose.mainClock.autoAdvance = false
        var sequence = 0L
        fun next() = Slide.Media(sequence, items[(sequence++ % items.size).toInt()])
        slide = next()
        compose.setContent {
            PlayerScreen(
                slide = slide,
                syncError = null,
                onFinished = { current, completed ->
                    finished += current.item.id to completed
                    slide = next()
                },
                onOpenSettings = {}
            )
        }
    }

    @Test
    fun `cada imagem fica o tempo dela e passa para a proxima`() {
        play(image(1), image(2))

        compose.mainClock.advanceTimeBy(4_900)
        assertEquals(emptyList<Pair<Long, Boolean>>(), finished)

        compose.mainClock.advanceTimeBy(10_300)
        assertEquals(listOf(1L to true, 2L to true, 1L to true), finished)
    }

    @Test
    fun `imagem unica continua rodando e contando`() {
        play(image(1))
        compose.mainClock.advanceTimeBy(15_300)
        assertEquals(List(3) { 1L to true }, finished)
    }

    @Test
    fun `imagem com defeito e pulada sem contar`() {
        play(image(1, valid = false))
        // A leitura do arquivo roda fora do relógio do teste e avisa pela thread principal.
        repeat(20) {
            Thread.sleep(20)
            shadowOf(Looper.getMainLooper()).idle()
            compose.mainClock.advanceTimeBy(50)
        }
        compose.mainClock.advanceTimeBy(3_100)
        assertEquals(listOf(1L to false), finished)
    }
}
