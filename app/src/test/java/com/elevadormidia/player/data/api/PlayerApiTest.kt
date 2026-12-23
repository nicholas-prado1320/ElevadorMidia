package com.elevadormidia.player.data.api

import com.elevadormidia.player.data.settings.Credentials
import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PlayerApiTest {

    @get:Rule
    val server = MockWebServer()

    @get:Rule
    val temp = TemporaryFolder()

    private val api = PlayerApi(OkHttpClient(), "uuid-do-aparelho")
    private val credentials
        get() = Credentials(server.url("/").toString(), "telas.aurora", "segredo")

    private fun enqueue(body: String, status: Int = 200) =
        server.enqueue(MockResponse().setResponseCode(status).setBody(body))

    private suspend fun failureOf(block: suspend () -> Unit): IOException {
        try {
            block()
        } catch (e: IOException) {
            return e
        }
        throw AssertionError("Deveria ter falhado")
    }

    @Test
    fun `envia token e uuid e aproveita o login nas chamadas seguintes`() = runTest {
        enqueue("""{"accessToken":"t1","expiresIn":3600}""")
        enqueue("[]")
        enqueue("[]")

        api.devices(credentials)
        api.devices(credentials)

        val login = server.takeRequest()
        assertEquals("/api/auth/login", login.path)
        assertEquals("""{"username":"telas.aurora","password":"segredo"}""", login.body.readUtf8())
        repeat(2) {
            val devices = server.takeRequest()
            assertEquals("/api/player/devices", devices.path)
            assertEquals("Bearer t1", devices.getHeader("Authorization"))
            assertEquals("uuid-do-aparelho", devices.getHeader("X-Device-Id"))
        }
    }

    @Test
    fun `com token vencido entra de novo e repete a chamada`() = runTest {
        enqueue("""{"accessToken":"t1","expiresIn":3600}""")
        enqueue("""{"error":"UNAUTHORIZED","message":"Token vencido"}""", 401)
        enqueue("""{"accessToken":"t2","expiresIn":3600}""")
        enqueue("[]")

        api.devices(credentials)

        assertEquals(4, server.requestCount)
        repeat(3) { server.takeRequest() }
        assertEquals("Bearer t2", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `login recusado mostra a mensagem do servidor e nao insiste`() = runTest {
        enqueue("""{"error":"INVALID_CREDENTIALS","message":"Usuário ou senha inválidos"}""", 401)

        val error = failureOf { api.playlist(credentials) } as ApiException

        assertEquals("Usuário ou senha inválidos", error.message)
        assertTrue(error.isLoginRefused)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `resposta fora do formato e endereco invalido viram erro legivel`() = runTest {
        enqueue("<html>502</html>", 502)
        assertEquals(
            "Resposta inesperada do servidor",
            failureOf { api.checkHealth(credentials.baseUrl) }.message
        )
        assertEquals(
            "Endereço do servidor inválido",
            failureOf { api.checkHealth("não é url") }.message
        )
    }

    @Test
    fun `download continua de onde parou`() = runTest {
        val target = File(temp.root, "midia.part").apply { writeText("abc") }
        enqueue("def", 206)

        api.download(server.url("/midia/1.jpg").toString(), target)

        assertEquals("bytes=3-", server.takeRequest().getHeader("Range"))
        assertEquals("abcdef", target.readText())
    }

    @Test
    fun `download recomeca se o servidor mandar o arquivo inteiro`() = runTest {
        val target = File(temp.root, "midia.part").apply { writeText("abc") }
        enqueue("abcdef", 200)

        api.download(server.url("/midia/1.jpg").toString(), target)

        assertEquals("abcdef", target.readText())
    }

    @Test
    fun `informacoes aceitam dados ausentes e condicao desconhecida`() = runTest {
        enqueue("""{"accessToken":"t1","expiresIn":3600}""")
        enqueue(
            """{"serverTime":"2026-12-22T22:41:11","refreshSeconds":600,"contact":null,
                "weather":{"city":"Uberaba","temperature":25,"condition":"SNOW"},
                "quotes":[],"news":[]}"""
        )

        val info = api.info(credentials)

        assertEquals(Weather("Uberaba", 25.0, condition = null), info.weather)
        assertNull(info.contact)
    }
}
