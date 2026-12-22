package com.elevadormidia.player.data

import android.util.AtomicFile
import android.util.Log
import androidx.core.util.readText
import androidx.core.util.writeText
import com.elevadormidia.player.data.api.PlayerApi
import com.elevadormidia.player.data.api.PlaylistResponse
import com.elevadormidia.player.data.media.MediaCache
import com.elevadormidia.player.data.plays.PlayStore
import com.elevadormidia.player.data.settings.Credentials
import com.elevadormidia.player.model.DefaultImage
import com.elevadormidia.player.model.MediaItem
import com.elevadormidia.player.model.Playlist
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

class PlaylistRepository(
    private val api: PlayerApi,
    private val cache: MediaCache,
    private val plays: PlayStore,
    private val clock: ServerClock,
    playlistFile: File
) {

    // Uma queda de energia no meio da gravação não pode estragar a playlist salva.
    private val playlistFile = AtomicFile(playlistFile)

    private val _playlist = MutableStateFlow<Playlist?>(null)

    /** Playlist em vigor, com todos os arquivos já baixados. */
    val playlist: StateFlow<Playlist?> = _playlist.asStateFlow()

    /** Recupera a última playlist salva, para o player abrir mesmo sem internet. */
    suspend fun restore() = withContext(Dispatchers.IO) {
        try {
            _playlist.value = Json.decodeFromString<Playlist>(playlistFile.readText())
        } catch (_: FileNotFoundException) {
            // Primeira abertura: ainda não há playlist.
        } catch (e: SerializationException) {
            Log.w(TAG, "Playlist salva ilegível; aguardando a próxima consulta", e)
        }
    }

    /**
     * Consulta o servidor e, se a playlist mudou, troca para a nova só depois de baixar todos os
     * arquivos. Devolve em quantos segundos consultar de novo.
     */
    suspend fun sync(credentials: Credentials): Int = withContext(Dispatchers.IO) {
        val remote = api.playlist(credentials)
        clock.update(remote.serverTime)
        if (!isCurrent(remote)) replaceWith(remote)
        remote.device.refreshSeconds
    }

    /** Envia as horas já encerradas. O que falhar fica guardado para a próxima tentativa. */
    suspend fun reportPlays(credentials: Credentials) = withContext(Dispatchers.IO) {
        while (true) {
            val hours = plays.closedHours(clock.now(), MAX_HOURS_PER_REQUEST)
            if (hours.isEmpty()) break
            api.sendPlays(credentials, hours)
            plays.delete(hours)
        }
    }

    suspend fun recordPlay(item: MediaItem) = withContext(Dispatchers.IO) {
        plays.record(item.id, item.durationSeconds, clock.now())
    }

    /** Descarta o que é do dispositivo anterior, para não exibir nem contar no novo. */
    suspend fun clear() = withContext(Dispatchers.IO) {
        playlistFile.delete()
        _playlist.value = null
        plays.clear()
    }

    private fun isCurrent(remote: PlaylistResponse): Boolean {
        val current = _playlist.value ?: return false
        return current.version == remote.playlistVersion &&
            current.deviceId == remote.device.id &&
            current.screenType == remote.device.screenType &&
            current.defaultImage?.url == remote.device.defaultImageUrl
    }

    private suspend fun replaceWith(remote: PlaylistResponse) {
        val previous = _playlist.value
        val items = remote.items.map { item ->
            MediaItem(
                id = item.id,
                title = item.name,
                type = item.mediaType,
                durationSeconds = item.durationSeconds,
                filePath = cache.fetch(item.url, item.checksum).path,
                endsAt = item.endsAt
            )
        }
        val new = Playlist(
            version = remote.playlistVersion,
            deviceId = remote.device.id,
            screenType = remote.device.screenType,
            defaultImage = fetchDefaultImage(remote.device.defaultImageUrl),
            items = items
        )
        playlistFile.writeText(Json.encodeToString(new))
        _playlist.value = new
        // A mídia na tela ainda pode ser da playlist anterior, então ela só sai na próxima troca.
        cache.retainOnly((filesOf(new) + filesOf(previous)).toSet())
    }

    /** Sem ela a playlist ainda pode rodar; a próxima consulta tenta de novo. */
    private suspend fun fetchDefaultImage(url: String): DefaultImage? = try {
        DefaultImage(url, cache.fetch(url, checksum = null).path)
    } catch (e: IOException) {
        Log.w(TAG, "Falha ao baixar a imagem padrão", e)
        null
    }

    private fun filesOf(playlist: Playlist?): List<File> =
        playlist?.run { items.map { it.filePath } + listOfNotNull(defaultImage?.filePath) }
            .orEmpty()
            .map(::File)

    private companion object {
        const val TAG = "PlaylistRepository"
        const val MAX_HOURS_PER_REQUEST = 200
    }
}
