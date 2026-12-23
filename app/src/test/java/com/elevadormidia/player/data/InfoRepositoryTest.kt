package com.elevadormidia.player.data

import com.elevadormidia.player.data.api.PlayerApi
import com.elevadormidia.player.data.settings.Credentials
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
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
class InfoRepositoryTest {

    @get:Rule
    val server = MockWebServer()

    @get:Rule
    val temp = TemporaryFolder()

    private val credentials get() = Credentials(server.url("/").toString(), "u", "s")

    private fun repository() =
        InfoRepository(PlayerApi(OkHttpClient(), "uuid"), File(temp.root, "info.json"))

    private fun enqueueInfo(refreshSeconds: Int, contact: String) = server.enqueue(
        MockResponse().setBody(
            """{"serverTime":"2026-12-22T22:41:11","refreshSeconds":$refreshSeconds,
                "contact":"$contact","weather":null,"quotes":[],"news":[]}"""
        )
    )

    @Before
    fun setUp() = server.enqueue(MockResponse().setBody("""{"accessToken":"t","expiresIn":3600}"""))

    @Test
    fun `so consulta de novo depois do intervalo do servidor`() = runTest {
        val repository = repository()
        enqueueInfo(refreshSeconds = 0, contact = "a")
        enqueueInfo(refreshSeconds = 600, contact = "b")

        repeat(4) { repository.refreshIfDue(credentials) }

        assertEquals("b", repository.info.value?.contact)
        assertEquals(3, server.requestCount) // login e duas consultas
    }

    @Test
    fun `reabre com as ultimas informacoes e esquece ao trocar de dispositivo`() = runTest {
        enqueueInfo(refreshSeconds = 600, contact = "a")
        repository().refreshIfDue(credentials)

        val reopened = repository()
        reopened.restore()
        assertEquals("a", reopened.info.value?.contact)

        reopened.clear()
        assertNull(reopened.info.value)
        assertNull(repository().apply { restore() }.info.value)
    }

    @Test
    fun `informacoes valem por tres horas`() = runTest {
        enqueueInfo(refreshSeconds = 600, contact = "a")
        val repository = repository()
        repository.refreshIfDue(credentials)

        val info = repository.info.value!!
        assertTrue(info.isValidAt(LocalDateTime.parse("2026-12-23T01:41:10")))
        assertFalse(info.isValidAt(LocalDateTime.parse("2026-12-23T01:41:11")))
    }
}
