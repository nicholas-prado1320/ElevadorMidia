package com.elevadormidia.player.ui.settings

import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.elevadormidia.player.data.api.DeviceOption
import com.elevadormidia.player.data.settings.AppSettings
import com.elevadormidia.player.data.settings.Credentials
import com.elevadormidia.player.model.ScreenType

/** Servidor, login e escolha do dispositivo. */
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
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    val saved = settings.credentials
    var baseUrl by rememberSaveable(saved) { mutableStateOf(saved.baseUrl) }
    var username by rememberSaveable(saved) { mutableStateOf(saved.username) }
    var password by rememberSaveable(saved) { mutableStateOf(saved.password) }
    var confirmingSignOut by rememberSaveable { mutableStateOf(false) }
    val credentials = Credentials(baseUrl.trim(), username.trim(), password)

    if (confirmingSignOut) {
        SignOutDialog(
            onConfirm = {
                confirmingSignOut = false
                onSignOut()
            },
            onDismiss = { confirmingSignOut = false }
        )
    }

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
                AutoStart()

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
                        enabled = credentials.baseUrl.isNotBlank(),
                        modifier = Modifier.focusOutline(ButtonDefaults.shape)
                    ) { Text("Testar conexão") }
                    Button(
                        onClick = { onSignIn(credentials) },
                        enabled = credentials.isComplete,
                        modifier = Modifier.focusOutline(ButtonDefaults.shape)
                    ) { Text("Entrar") }
                }
                if (settings.linkedDeviceId != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(
                            onClick = onBack,
                            modifier = Modifier.focusOutline(ButtonDefaults.textShape)
                        ) { Text("Voltar") }
                        TextButton(
                            onClick = { confirmingSignOut = true },
                            modifier = Modifier.focusOutline(ButtonDefaults.textShape)
                        ) { Text("Sair", color = MaterialTheme.colorScheme.error) }
                    }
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
                        onChoose = { onChooseDevice(credentials, it) }
                    )
                }

                Column {
                    Text("UUID deste aparelho", style = MaterialTheme.typography.labelMedium)
                    Text(deviceUuid, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun SignOutDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sair deste aparelho?") },
        text = { Text("As propagandas param de aparecer até alguém entrar de novo.") },
        confirmButton = {
            TextButton(onConfirm, Modifier.focusOutline(ButtonDefaults.textShape)) { Text("Sair") }
        },
        dismissButton = {
            TextButton(onDismiss, Modifier.focusOutline(ButtonDefaults.textShape)) { Text("Cancelar") }
        }
    )
}

/** Contorna o item escolhido pelo controle remoto. O destaque padrão não se vê de longe. */
@Composable
internal fun Modifier.focusOutline(shape: Shape): Modifier {
    var focused by remember { mutableStateOf(false) }
    val color = if (focused) MaterialTheme.colorScheme.onSurface else Color.Transparent
    return onFocusChanged { focused = it.isFocused }.border(3.dp, color, shape)
}

@Composable
private fun DeviceList(
    devices: List<DeviceOption>,
    linkedDeviceId: Long?,
    onChoose: (DeviceOption) -> Unit
) {
    Text("Escolha o dispositivo", style = MaterialTheme.typography.titleMedium)
    if (devices.isEmpty()) {
        Text("Nenhum dispositivo livre nesta empresa. Cadastre um no painel e entre de novo.")
    }
    devices.forEach { device ->
        OutlinedCard(
            onClick = { onChoose(device) },
            modifier = Modifier.fillMaxWidth().focusOutline(CardDefaults.outlinedShape)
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
