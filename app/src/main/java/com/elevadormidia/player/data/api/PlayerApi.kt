package com.elevadormidia.player.data.api

import com.elevadormidia.player.data.settings.Credentials
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody

/** API do MidiaCondo para o aparelho. Toda falha chega como [IOException] com texto exibível. */
class PlayerApi(
    private val http: OkHttpClient,
    private val deviceUuid: String
) {
    private class Session(val credentials: Credentials, val token: String)

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }
    private val loginMutex = Mutex()

    @Volatile
    private var session: Session? = null

    suspend fun checkHealth(baseUrl: String) {
        val health = decode<HealthResponse>(send(request(baseUrl, "api/health")))
        if (health.status != "UP") throw IOException("O servidor não está disponível")
    }

    suspend fun devices(credentials: Credentials): List<DeviceOption> =
        decode(sendAuthorized(credentials, request(credentials.baseUrl, "api/player/devices")))

    suspend fun linkDevice(credentials: Credentials, deviceId: Long) {
        val body = jsonBody(LinkDeviceRequest(deviceId))
        sendAuthorized(credentials, request(credentials.baseUrl, "api/player/device", body))
    }

    suspend fun playlist(credentials: Credentials): PlaylistResponse =
        decode(sendAuthorized(credentials, request(credentials.baseUrl, "api/player/playlist")))

    suspend fun info(credentials: Credentials): InfoResponse =
        decode(sendAuthorized(credentials, request(credentials.baseUrl, "api/player/info")))

    suspend fun sendPlays(credentials: Credentials, hours: List<HourPlays>) {
        val body = jsonBody(PlaysRequest(hours))
        sendAuthorized(credentials, request(credentials.baseUrl, "api/player/plays", body))
    }

    /** Baixa para [target], continuando de onde parou se ele já tiver uma parte do arquivo. */
    suspend fun download(url: String, target: File) = withContext(Dispatchers.IO) {
        val httpUrl = url.toHttpUrlOrNull() ?: throw IOException("Endereço de mídia inválido")
        val alreadySaved = target.length()
        val request = Request.Builder().url(httpUrl)
            .apply { if (alreadySaved > 0) header("Range", "bytes=$alreadySaved-") }
            .build()
        try {
            http.newCall(request).execute().use { response ->
                if (response.code == HTTP_RANGE_NOT_SATISFIABLE) target.delete()
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                FileOutputStream(target, response.code == HTTP_PARTIAL).use { output ->
                    val input = response.body!!.byteStream()
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                    // Garante o arquivo inteiro no disco mesmo se faltar energia logo depois.
                    output.fd.sync()
                }
            }
        } catch (e: IOException) {
            throw IOException("Falha ao baixar a mídia: ${e.message}", e)
        }
    }

    /** Usa o token atual e, se o servidor o recusar, entra de novo e repete uma única vez. */
    private suspend fun sendAuthorized(credentials: Credentials, request: Request): String {
        suspend fun sendWith(token: String) = send(
            request.newBuilder()
                .header("Authorization", "Bearer $token")
                .header("X-Device-Id", deviceUuid)
                .build()
        )

        val token = token(credentials, refused = null)
        return try {
            sendWith(token)
        } catch (e: ApiException) {
            if (e.code != "UNAUTHORIZED") throw e
            sendWith(token(credentials, refused = token))
        }
    }

    private suspend fun token(credentials: Credentials, refused: String?): String =
        loginMutex.withLock {
            session?.takeIf { it.credentials == credentials && it.token != refused }?.token
                ?: login(credentials).also { session = Session(credentials, it) }
        }

    private suspend fun login(credentials: Credentials): String {
        val body = jsonBody(LoginRequest(credentials.username, credentials.password))
        val response = send(request(credentials.baseUrl, "api/auth/login", body))
        return decode<LoginResponse>(response).accessToken
    }

    /** Devolve o corpo da resposta ou lança [ApiException] com o erro informado pelo servidor. */
    private suspend fun send(request: Request): String {
        val (successful, body) = withContext(Dispatchers.IO) {
            try {
                http.newCall(request).execute().use { it.isSuccessful to it.body!!.string() }
            } catch (e: IOException) {
                throw IOException("Sem conexão com o servidor", e)
            }
        }
        if (successful) return body
        val error = decode<ErrorResponse>(body)
        throw ApiException(error.error, error.message)
    }

    private inline fun <reified T> decode(body: String): T = try {
        json.decodeFromString<T>(body)
    } catch (e: SerializationException) {
        throw IOException("Resposta inesperada do servidor", e)
    }

    private fun request(baseUrl: String, path: String, body: RequestBody? = null): Request {
        val url = baseUrl.toHttpUrlOrNull()?.newBuilder()?.addPathSegments(path)?.build()
            ?: throw IOException("Endereço do servidor inválido")
        return Request.Builder().url(url).apply { if (body != null) post(body) }.build()
    }

    private inline fun <reified T> jsonBody(value: T): RequestBody =
        json.encodeToString(value).toRequestBody("application/json".toMediaType())

    private companion object {
        const val HTTP_PARTIAL = 206
        const val HTTP_RANGE_NOT_SATISFIABLE = 416
    }
}
