package com.elevadormidia.player.data.settings

import android.content.Context
import androidx.core.content.edit
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Credentials(
    val baseUrl: String,
    val username: String,
    val password: String
) {
    val isComplete: Boolean
        get() = baseUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()
}

data class AppSettings(
    val credentials: Credentials,
    /** Dispositivo do painel ao qual este aparelho está ligado. */
    val linkedDeviceId: Long?
)

class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(
        AppSettings(
            credentials = Credentials(
                baseUrl = prefs.getString(KEY_BASE_URL, null) ?: DEFAULT_BASE_URL,
                username = prefs.getString(KEY_USERNAME, null).orEmpty(),
                password = prefs.getString(KEY_PASSWORD, null).orEmpty()
            ),
            linkedDeviceId = prefs.getLong(KEY_LINKED_DEVICE, NOT_LINKED).takeIf { it != NOT_LINKED }
        )
    )
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    /** UUID deste aparelho, gerado uma única vez na instalação. */
    val deviceUuid: String = prefs.getString(KEY_DEVICE_UUID, null)
        ?: UUID.randomUUID().toString().also { prefs.edit { putString(KEY_DEVICE_UUID, it) } }

    /** Diferença entre o relógio do servidor e o do aparelho; nulo antes da primeira consulta. */
    var clockOffsetMs: Long?
        get() = if (prefs.contains(KEY_CLOCK_OFFSET)) prefs.getLong(KEY_CLOCK_OFFSET, 0) else null
        set(value) = prefs.edit { if (value != null) putLong(KEY_CLOCK_OFFSET, value) }

    fun link(credentials: Credentials, deviceId: Long) {
        prefs.edit {
            putString(KEY_BASE_URL, credentials.baseUrl)
            putString(KEY_USERNAME, credentials.username)
            putString(KEY_PASSWORD, credentials.password)
            putLong(KEY_LINKED_DEVICE, deviceId)
        }
        _settings.value = AppSettings(credentials, deviceId)
    }

    /** Esquece o usuário. O endereço do servidor e o UUID do aparelho continuam os mesmos. */
    fun signOut() {
        prefs.edit {
            remove(KEY_USERNAME)
            remove(KEY_PASSWORD)
            remove(KEY_LINKED_DEVICE)
        }
        val credentials = _settings.value.credentials.copy(username = "", password = "")
        _settings.value = AppSettings(credentials, linkedDeviceId = null)
    }

    fun unlink() {
        prefs.edit { remove(KEY_LINKED_DEVICE) }
        _settings.value = _settings.value.copy(linkedDeviceId = null)
    }

    private companion object {
        const val DEFAULT_BASE_URL = "https://midiacondo.yourmatetec.com.br"
        const val NOT_LINKED = -1L
        const val KEY_BASE_URL = "base_url"
        const val KEY_USERNAME = "username"
        const val KEY_PASSWORD = "password"
        const val KEY_LINKED_DEVICE = "linked_device_id"
        const val KEY_DEVICE_UUID = "device_uuid"
        const val KEY_CLOCK_OFFSET = "clock_offset_ms"
    }
}
