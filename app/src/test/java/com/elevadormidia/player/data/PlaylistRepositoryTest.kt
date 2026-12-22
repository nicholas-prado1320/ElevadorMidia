package com.elevadormidia.player.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.elevadormidia.player.data.api.ApiException
import com.elevadormidia.player.data.api.PlayerApi
import com.elevadormidia.player.data.media.MediaCache
import com.elevadormidia.player.data.plays.PlayStore
import com.elevadormidia.player.data.settings.Credentials
import com.elevadormidia.player.data.settings.SettingsStore
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PlaylistRepositoryTest {

    @get:Rule
    val server = MockWebServer()

    @get:Rule
    val temp = TemporaryFolder()

    private val requests = mutableListOf<String>()
    private val media = mutableMapOf("/padrao.jpg" to "padrão")
    private val playBodies = mutableListOf<String>()
    private var playlistJson = ""
    private var playsStatus = 200

    private var deviceTimeMs = 0L
    private lateinit var plays: PlayStore
    private lateinit var clock: ServerClock
    private val mediaDir get() = File(temp.root, "media")
    private val credentials get() = Credentials(server.url("/").toString(), "u", "s")

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path!!
                requests += path
                return when {
                    path == "/api/auth/login" ->
                        MockResponse().setBody("""{"accessToken":"t","expiresIn":3600}""")
                    path == "/api/player/playlist" -> MockResponse().setBody(playlistJson)
                    path == "/api/player/plays" -> {
                        playBodies += request.body.readUtf8()
                        if (playsStatus == 200) MockResponse().setBody("""{"accepted":1,"ignored":0}""")
                        else MockResponse().setResponseCode(playsStatus)
                            .setBody("""{"error":"DEVICE_NOT_LINKED","message":"Não ligado"}""")
                    }
                    path in media -> MockResponse().setBody(media.getValue(path))
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        val context = ApplicationProvider.getApplicationContext<Context>()
        plays = PlayStore(context)
        clock = ServerClock(SettingsStore(context)) { deviceTimeMs }
    }

    @After
    fun tearDown() = plays.close()

    private fun repository(): PlaylistRepository {
        val api = PlayerApi(OkHttpClient(), "uuid")
        return PlaylistRepository(
            api, MediaCache(mediaDir, api::download), plays, clock, File(temp.root, "playlist.json")
        )
    }

    private fun publish(version: Int, vararg ids: Int, serverTime: String = "2026-12-22T15:20:00") {
        val items = ids.mapIndexed { index, id ->
            media.putIfAbsent("/midia/$id.jpg", "conteúdo $id")
            """{"id":$id,"name":"Mídia $id","order":${index + 1},"mediaType":"IMAGE",
                "sourceType":"URL","url":"${server.url("/midia/$id.jpg")}","base64":null,
                "mimeType":"image/jpeg","durationSeconds":10,"checksum":"${sha256("conteúdo $id")}",
                "updatedAt":"2026-12-01T10:30:00","endsAt":null}"""
        }
        playlistJson = """{"playlistVersion":$version,"serverTime":"$serverTime",
            "device":{"id":1,"name":"Monitor 1","companyId":1,"companyName":"Aurora","areaId":1,
            "areaName":"Hall","screenType":"VERTICAL","refreshSeconds":45,
            "defaultImageUrl":"${server.url("/padrao.jpg")}"},"items":[${items.joinToString()}]}"""
    }

    private fun sha256(text: String) = MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    private suspend fun assertFails(block: suspend () -> Unit): IOException {
        try {
            block()
        } catch (e: IOException) {
            return e
        }
        throw AssertionError("Deveria ter falhado")
    }

    private fun PlaylistRepository.ids() = playlist.value?.items?.map { it.id }

    @Test
    fun `baixa uma vez cada arquivo e mantem as repetidas`() = runTest {
        publish(1, 1, 2, 1)
        val repository = repository()

        assertEquals(45, repository.sync(credentials))

        assertEquals(listOf(1L, 2L, 1L), repository.ids())
        assertEquals("conteúdo 2", File(repository.playlist.value!!.items[1].filePath).readText())
        assertEquals("padrão", File(repository.playlist.value!!.defaultImage!!.filePath).readText())
        assertEquals(3, requests.count { it.startsWith("/midia/") || it == "/padrao.jpg" })
    }

    @Test
    fun `mesma versao nao baixa nada`() = runTest {
        publish(1, 1)
        val repository = repository()
        repository.sync(credentials)
        requests.clear()

        repository.sync(credentials)

        assertEquals(listOf("/api/player/playlist"), requests)
    }

    @Test
    fun `continua com a anterior enquanto a nova nao estiver completa`() = runTest {
        publish(1, 1)
        val repository = repository()
        repository.sync(credentials)

        publish(2, 1, 2)
        media["/midia/2.jpg"] = "corrompido"
        assertFails { repository.sync(credentials) }
        assertEquals(listOf(1L), repository.ids())

        media["/midia/2.jpg"] = "conteúdo 2"
        repository.sync(credentials)
        assertEquals(listOf(1L, 2L), repository.ids())
    }

    @Test
    fun `reabre sem internet com a ultima playlist`() = runTest {
        publish(1, 1, 2)
        repository().sync(credentials)

        val reopened = repository()
        reopened.restore()

        assertEquals(listOf(1L, 2L), reopened.ids())
        assertTrue(reopened.playlist.value!!.items.all { File(it.filePath).exists() })
    }

    @Test
    fun `apaga a midia antiga so na troca seguinte`() = runTest {
        val repository = repository()
        publish(1, 1)
        repository.sync(credentials)
        val old = File(repository.playlist.value!!.items.single().filePath)

        publish(2, 2)
        repository.sync(credentials)
        assertTrue(old.exists())

        publish(3, 3)
        repository.sync(credentials)
        assertFalse(old.exists())
    }

    @Test
    fun `sem playlist salva nao falha`() = runTest {
        val repository = repository()
        repository.restore()
        assertNull(repository.playlist.value)
    }

    @Test
    fun `soma por hora do servidor e envia so as horas encerradas`() = runTest {
        // O relógio do aparelho está em 1970; vale a hora do servidor.
        publish(1, 1, 2, serverTime = "2026-12-22T15:59:40")
        val repository = repository()
        repository.sync(credentials)
        val (first, second) = repository.playlist.value!!.items
        repository.recordPlay(first)
        repository.recordPlay(first)
        repository.recordPlay(second)

        repository.reportPlays(credentials)
        assertTrue(playBodies.isEmpty())

        deviceTimeMs += 30_000
        repository.recordPlay(first)
        repository.reportPlays(credentials)
        assertEquals(
            listOf(
                """{"hours":[{"hour":"2026-12-22T15:00:00","items":[""" +
                    """{"id":1,"plays":2,"seconds":20},{"id":2,"plays":1,"seconds":10}]}]}"""
            ),
            playBodies
        )

        // Já confirmada pelo servidor, não é enviada de novo.
        repository.reportPlays(credentials)
        assertEquals(1, playBodies.size)
    }

    @Test
    fun `guarda as exibicoes ate o envio dar certo, em lotes de 200 horas`() = runTest {
        publish(1, 1)
        val repository = repository()
        repository.sync(credentials)
        repeat(201) {
            repository.recordPlay(repository.playlist.value!!.items.single())
            deviceTimeMs += 3_600_000
        }

        playsStatus = 403
        assertTrue((assertFails { repository.reportPlays(credentials) } as ApiException).isDeviceNotLinked)
        playBodies.clear()

        playsStatus = 200
        repository.reportPlays(credentials)
        assertEquals(listOf(200, 1), playBodies.map { it.split("\"hour\"").size - 1 })
    }
}
