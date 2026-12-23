package com.elevadormidia.player.ui.player

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.elevadormidia.player.data.InfoRepository
import com.elevadormidia.player.data.PlaylistRepository
import com.elevadormidia.player.data.ServerClock
import com.elevadormidia.player.data.api.ApiException
import com.elevadormidia.player.data.api.InfoResponse
import com.elevadormidia.player.data.settings.AppSettings
import com.elevadormidia.player.data.settings.SettingsStore
import com.elevadormidia.player.model.MediaItem
import com.elevadormidia.player.model.Playlist
import java.io.IOException
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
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
    private val infoRepository: InfoRepository,
    private val settingsStore: SettingsStore,
    private val clock: ServerClock
) : ViewModel() {

    val playlist: StateFlow<Playlist?> = repository.playlist

    private val _slide = MutableStateFlow<Slide>(Slide.Loading)
    val slide: StateFlow<Slide> = _slide.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)

    /** Motivo da última consulta ter falhado, ou nulo se deu certo. */
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    val info: StateFlow<InfoResponse?> = infoRepository.info

    /** Hora certa, sem os segundos. */
    val now: StateFlow<LocalDateTime> = flow {
        while (true) {
            emit(currentMinute())
            delay(1.seconds)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), currentMinute())

    private val queue = PlaybackQueue()
    private var sequence = 0L

    init {
        viewModelScope.launch {
            repository.restore()
            infoRepository.restore()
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

    private fun currentMinute() = clock.now().truncatedTo(ChronoUnit.MINUTES)

    private suspend fun keepInSync(settings: AppSettings) {
        if (settings.linkedDeviceId == null) return
        val credentials = settings.credentials
        var interval = 60.seconds
        while (true) {
            val error = failureOf {
                interval = repository.sync(credentials).seconds.coerceAtLeast(10.seconds)
                repository.reportPlays(credentials)
            }
            _syncError.value = error?.message
            when {
                error is ApiException && error.isLoginRefused -> delay(LOGIN_REFUSED_WAIT)
                error is ApiException && error.isDeviceNotLinked -> settingsStore.unlink()
                // A barra é um complemento: a falha dela não é tratada como falha do player.
                else -> failureOf { infoRepository.refreshIfDue(credentials) }
            }
            delay(interval)
        }
    }

    private suspend fun failureOf(action: suspend () -> Unit): IOException? = try {
        action()
        null
    } catch (e: IOException) {
        Log.w(TAG, "Falha ao sincronizar", e)
        e
    }

    private companion object {
        const val TAG = "PlayerViewModel"

        /** O servidor bloqueia o login por 15 minutos depois de muitas tentativas erradas. */
        val LOGIN_REFUSED_WAIT = 15.minutes
    }
}
