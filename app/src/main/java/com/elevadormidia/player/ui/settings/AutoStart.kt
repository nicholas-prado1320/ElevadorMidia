package com.elevadormidia.player.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** Do Android 10 em diante, só pode se abrir sozinho o app com permissão de aparecer sobre os outros. */
private fun Context.canStartOnBoot() =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(this)

/** Diz se o app abre sozinho quando o aparelho liga e, se não abre, leva até a permissão que falta. */
@Composable
internal fun AutoStart() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(context.canStartOnBoot()) }
    var screenMissing by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = context.canStartOnBoot() }

    if (allowed) {
        Text("O app abre sozinho quando o aparelho liga.")
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Para o app abrir sozinho quando o aparelho liga, permita que ele apareça sobre outros apps.")
        if (screenMissing) {
            Text("Este aparelho não abre essa tela por aqui. Procure a permissão nas configurações dele, em Apps.")
        } else {
            Button(
                onClick = { screenMissing = !context.openOverlayPermission() },
                modifier = Modifier.focusOutline(ButtonDefaults.shape)
            ) { Text("Permitir") }
        }
    }
}

private fun Context.openOverlayPermission(): Boolean = try {
    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri()))
    true
} catch (_: ActivityNotFoundException) {
    false
}
