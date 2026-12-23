package com.elevadormidia.player.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.elevadormidia.player.data.InfoRepository
import com.elevadormidia.player.data.PlaylistRepository
import com.elevadormidia.player.data.api.DeviceOption
import com.elevadormidia.player.data.api.PlayerApi
import com.elevadormidia.player.data.settings.AppSettings
import com.elevadormidia.player.data.settings.Credentials
import com.elevadormidia.player.data.settings.SettingsStore
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val busy: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    /** Dispositivos para escolher, ou nulo antes de entrar. */
    val devices: List<DeviceOption>? = null
)

class SettingsViewModel(
    private val api: PlayerApi,
    private val repository: PlaylistRepository,
    private val infoRepository: InfoRepository,
    private val settingsStore: SettingsStore
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsStore.settings
    val deviceUuid: String = settingsStore.deviceUuid

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    fun testConnection(baseUrl: String) = run {
        api.checkHealth(baseUrl)
        _state.update { it.copy(message = "Conexão OK") }
    }

    fun signIn(credentials: Credentials) = run {
        val devices = api.devices(credentials)
        _state.update { it.copy(devices = devices) }
    }

    fun chooseDevice(credentials: Credentials, device: DeviceOption, onLinked: () -> Unit) = run {
        api.linkDevice(credentials, device.id)
        if (repository.playlist.value?.deviceId != device.id) clearDeviceData()
        settingsStore.link(credentials, device.id)
        reset()
        onLinked()
    }

    /** No painel, o dispositivo continua ligado a este aparelho até o administrador trocá-lo. */
    fun signOut() = run {
        settingsStore.signOut()
        clearDeviceData()
        reset()
    }

    /** A lista de dispositivos só vale para o usuário que a carregou. */
    fun reset() {
        _state.value = SettingsUiState()
    }

    private suspend fun clearDeviceData() {
        repository.clear()
        infoRepository.clear()
    }

    /** Uma ação por vez. Os botões continuam ativos: desativados, perderiam o foco do controle remoto. */
    private fun run(action: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, message = null, isError = false) }
        viewModelScope.launch {
            try {
                action()
            } catch (e: IOException) {
                _state.update { it.copy(message = e.message, isError = true) }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }
}
