package com.elevadormidia.player.data

import com.elevadormidia.player.data.api.InfoResponse
import com.elevadormidia.player.data.api.PlayerApi
import com.elevadormidia.player.data.settings.Credentials
import java.io.File
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Clima, cotações, notícias e contato mostrados na barra. */
class InfoRepository(private val api: PlayerApi, infoFile: File) {

    private val infoFile = JsonFile(infoFile, InfoResponse.serializer())
    private var nextRefresh: TimeMark? = null

    private val _info = MutableStateFlow<InfoResponse?>(null)

    /** As últimas informações recebidas. Podem estar vencidas: ver [InfoResponse.isValidAt]. */
    val info: StateFlow<InfoResponse?> = _info.asStateFlow()

    suspend fun restore() = withContext(Dispatchers.IO) { _info.value = infoFile.read() }

    /** Consulta o servidor apenas se o intervalo pedido por ele já passou. */
    suspend fun refreshIfDue(credentials: Credentials) = withContext(Dispatchers.IO) {
        if (nextRefresh?.hasNotPassedNow() == true) return@withContext
        val response = api.info(credentials)
        nextRefresh = TimeSource.Monotonic.markNow() + response.refreshSeconds.seconds
        infoFile.write(response)
        _info.value = response
    }

    /** Descarta as informações, que são da cidade da empresa anterior. */
    suspend fun clear() = withContext(Dispatchers.IO) {
        nextRefresh = null
        infoFile.delete()
        _info.value = null
    }
}
