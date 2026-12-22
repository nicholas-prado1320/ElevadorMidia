package com.elevadormidia.player.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.elevadormidia.player.data.api.DeviceOption
import com.elevadormidia.player.data.settings.AppSettings
import com.elevadormidia.player.data.settings.Credentials
import com.elevadormidia.player.model.ScreenType

/** Servidor, login e escolha do dispositivo. [onBack] é nulo enquanto não há para onde voltar. */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    deviceUuid: String,
    state: SettingsUiState,
    syncError: String?,
    onTestConnection: (baseUrl: String) -> Unit,
    onSignIn: (Credentials) -> Unit,
    onChooseDevice: (Credentials, DeviceOption) -> Unit,
    onCredentialsChanged: () -> Unit,
    onBack: (() -> Unit)?
) {
    var baseUrl by rememberSaveable { mutableStateOf(settings.credentials.baseUrl) }
    var username by rememberSaveable { mutableStateOf(settings.credentials.username) }
    var password by rememberSaveable { mutableStateOf(settings.credentials.password) }
    val credentials = Credentials(baseUrl.trim(), username.trim(), password)

    Surface(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Configurações", style = MaterialTheme.typography.headlineMedium)
                if (syncError != null) {
                    Text(
                        "Última atualização falhou: $syncError",
                        color = MaterialTheme.colorScheme.error
                    )
                }

                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it; onCredentialsChanged() },
                    label = { Text("Endereço do servidor") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; onCredentialsChanged() },
                    label = { Text("Usuário do tipo Dispositivo") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; onCredentialsChanged() },
                    label = { Text("Senha") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { onTestConnection(credentials.baseUrl) },
                        enabled = !state.busy && credentials.baseUrl.isNotBlank()
                    ) { Text("Testar conexão") }
                    Button(
                        onClick = { onSignIn(credentials) },
                        enabled = !state.busy && credentials.isComplete
                    ) { Text("Entrar") }
                    if (onBack != null) TextButton(onClick = onBack) { Text("Voltar") }
                }

                if (state.busy) Text("Aguarde…")
                if (state.message != null) {
                    Text(
                        state.message,
                        color = if (state.isError) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )
                }

                if (state.devices != null) {
                    DeviceList(
                        devices = state.devices,
                        linkedDeviceId = settings.linkedDeviceId,
                        enabled = !state.busy,
                        onChoose = { onChooseDevice(credentials, it) }
                    )
                }

                Column {
                    Text("UUID deste aparelho", style = MaterialTheme.typography.labelMedium)
                    SelectionContainer {
                        Text(deviceUuid, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceList(
    devices: List<DeviceOption>,
    linkedDeviceId: Long?,
    enabled: Boolean,
    onChoose: (DeviceOption) -> Unit
) {
    Text("Escolha o dispositivo", style = MaterialTheme.typography.titleMedium)
    if (devices.isEmpty()) {
        Text("Nenhum dispositivo livre nesta empresa. Cadastre um no painel e entre de novo.")
    }
    devices.forEach { device ->
        OutlinedCard(
            onClick = { onChoose(device) },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(device.name, style = MaterialTheme.typography.titleSmall)
                val screen = when (device.screenType) {
                    ScreenType.VERTICAL -> "tela vertical"
                    ScreenType.HORIZONTAL -> "tela horizontal"
                }
                val current = if (device.id == linkedDeviceId) ", ligado a este aparelho" else ""
                Text("${device.areaName}, $screen$current", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
