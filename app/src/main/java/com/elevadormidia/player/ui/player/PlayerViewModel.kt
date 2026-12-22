package com.elevadormidia.player.ui.player

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.elevadormidia.player.data.PlaylistRepository
import com.elevadormidia.player.data.ServerClock
import com.elevadormidia.player.data.api.ApiException
import com.elevadormidia.player.data.settings.AppSettings
import com.elevadormidia.player.data.settings.SettingsStore
import com.elevadormidia.player.model.MediaItem
import com.elevadormidia.player.model.Playlist
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** O que está na tela. */
sealed interface Slide {
    /** [sequence] distingue duas exibições seguidas da mesma mídia. */
    data class Media(val sequence: Long, val item: MediaItem) : Slide

    /** Não há propaganda para exibir. [filePath] é nulo se a imagem padrão não foi baixada. */
    data class Default(val filePath: String?) : Slide

    data object Loading : Slide
}

class PlayerViewModel(
    private val repository: PlaylistRepository,
    private val settingsStore: SettingsStore,
    private val clock: ServerClock
) : ViewModel() {

    val playlist: StateFlow<Playlist?> = repository.playlist

    private val _slide = MutableStateFlow<Slide>(Slide.Loading)
    val slide: StateFlow<Slide> = _slide.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)

    /** Motivo da última consulta ter falhado, ou nulo se deu certo. */
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val queue = PlaybackQueue()
    private var sequence = 0L

    init {
        viewModelScope.launch {
            repository.restore()
            settingsStore.settings.collectLatest(::keepInSync)
        }
        viewModelScope.launch {
            // A propaganda na tela termina antes de a playlist nova entrar.
            repository.playlist.collect { if (it == null || _slide.value !is Slide.Media) showNext() }
        }
    }

    /** Chamado quando [slide] termina. Só conta como exibição se apareceu inteira. */
    fun onFinished(slide: Slide.Media, completed: Boolean) {
        if (slide != _slide.value) return
        if (completed) viewModelScope.launch { repository.recordPlay(slide.item) }
        showNext()
    }

    private fun showNext() {
        val playlist = repository.playlist.value
        val item = playlist?.let { queue.next(it, clock.now()) }
        _slide.value = when {
            playlist == null -> Slide.Loading
            item == null -> Slide.Default(playlist.defaultImage?.filePath)
            else -> Slide.Media(sequence++, item)
        }
    }

    private suspend fun keepInSync(settings: AppSettings) {
        if (settings.linkedDeviceId == null) return
        var interval = 60.seconds
        while (true) {
            var wait: Duration
            try {
                interval = repository.sync(settings.credentials).seconds.coerceAtLeast(10.seconds)
                wait = interval
                repository.reportPlays(settings.credentials)
                _syncError.value = null
            } catch (e: IOException) {
                Log.w(TAG, "Falha ao sincronizar", e)
                _syncError.value = e.message
                wait = interval
                if (e is ApiException && e.isDeviceNotLinked) settingsStore.unlink()
                if (e is ApiException && e.isLoginRefused) wait = LOGIN_REFUSED_WAIT
            }
            delay(wait)
        }
    }

    private companion object {
        const val TAG = "PlayerViewModel"

        /** O servidor bloqueia o login por 15 minutos depois de muitas tentativas erradas. */
        val LOGIN_REFUSED_WAIT = 15.minutes
    }
}
