package com.elevadormidia.player.ui.player

import android.app.Application
import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.elevadormidia.player.data.api.InfoResponse
import com.elevadormidia.player.data.api.News
import com.elevadormidia.player.data.api.Weather
import com.elevadormidia.player.data.api.WeatherCondition
import com.elevadormidia.player.model.MediaItem
import com.elevadormidia.player.model.MediaType
import java.io.File
import java.time.LocalDateTime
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
    private var now by mutableStateOf(LocalDateTime.parse("2026-12-22T22:41:00"))
    private val info = InfoResponse(
        serverTime = LocalDateTime.parse("2026-12-22T22:41:11"),
        refreshSeconds = 600,
        contact = "contato@exemplo.com.br",
        weather = Weather("Uberaba", 25.0, WeatherCondition.CLOUDY),
        news = listOf(News("Título da notícia", "Agência Brasil"))
    )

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
                info = info,
                now = now,
                onFinished = { current, completed ->
                    finished += current.item.id to completed
                    slide = next()
                }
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

    @Test
    fun `barra mostra hora, clima e noticia com os creditos`() {
        play(image(1))
        compose.onNodeWithText("22:41").assertIsDisplayed()
        compose.onNodeWithText("25° Uberaba").assertIsDisplayed()
        compose.onNodeWithText("Clima: MET Norway").assertIsDisplayed()
        compose.onNodeWithText("Título da notícia  Agência Brasil").assertIsDisplayed()
    }

    @Test
    fun `depois de 3 horas sem atualizar a barra fica so com a hora`() {
        play(image(1))
        now = LocalDateTime.parse("2026-12-23T01:42:00")
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(100)

        compose.onNodeWithText("01:42").assertIsDisplayed()
        compose.onNodeWithText("25° Uberaba").assertDoesNotExist()
        compose.onNodeWithText("Título da notícia  Agência Brasil").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-mdpi")
    fun `na tela horizontal o contato fica fixo`() {
        play(image(1))
        compose.onNodeWithText("Contato: contato@exemplo.com.br").assertIsDisplayed()
    }
}
