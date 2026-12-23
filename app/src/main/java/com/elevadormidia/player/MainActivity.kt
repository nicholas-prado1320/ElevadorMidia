package com.elevadormidia.player

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.elevadormidia.player.model.ScreenType
import com.elevadormidia.player.ui.player.PlayerScreen
import com.elevadormidia.player.ui.player.PlayerViewModel
import com.elevadormidia.player.ui.settings.SettingsScreen
import com.elevadormidia.player.ui.settings.SettingsViewModel
import com.elevadormidia.player.ui.theme.ElevadorMidiaTheme

/** OK do controle remoto. O volume serve para testar em um celular ou tablet, que não têm controle. */
private val SETTINGS_KEYS = setOf(
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER,
    KeyEvent.KEYCODE_VOLUME_UP
)

class MainActivity : ComponentActivity() {

    private var settingsOpen by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        val container = (application as ElevadorMidiaApp).container
        setContent {
            ElevadorMidiaTheme { App(container) }
        }
    }

    /** As configurações só abrem segurando uma tecla: nada na tela pode levar o público até elas. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode in SETTINGS_KEYS && event.repeatCount > 0) {
            if (event.isLongPress) settingsOpen = true
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    @Composable
    private fun App(container: AppContainer) {
        val playerViewModel = viewModel<PlayerViewModel>(factory = viewModelFactory {
            initializer {
                PlayerViewModel(
                    container.repository,
                    container.infoRepository,
                    container.settingsStore,
                    container.clock
                )
            }
        })
        val settingsViewModel = viewModel<SettingsViewModel>(factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    container.api,
                    container.repository,
                    container.infoRepository,
                    container.settingsStore
                )
            }
        })

        val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
        val syncError by playerViewModel.syncError.collectAsStateWithLifecycle()
        val playlist by playerViewModel.playlist.collectAsStateWithLifecycle()

        LaunchedEffect(playlist?.screenType) {
            requestedOrientation = when (playlist?.screenType) {
                ScreenType.VERTICAL -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                ScreenType.HORIZONTAL -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                null -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }

        val linked = settings.linkedDeviceId != null
        if (linked && !settingsOpen) {
            // O Voltar fecharia o app.
            BackHandler {}
            val slide by playerViewModel.slide.collectAsStateWithLifecycle()
            val info by playerViewModel.info.collectAsStateWithLifecycle()
            val now by playerViewModel.now.collectAsStateWithLifecycle()
            PlayerScreen(
                slide = slide,
                syncError = syncError,
                info = info,
                now = now,
                onFinished = playerViewModel::onFinished
            )
        } else {
            val close = {
                settingsViewModel.reset()
                settingsOpen = false
            }
            val state by settingsViewModel.state.collectAsStateWithLifecycle()
            BackHandler(enabled = linked, onBack = close)
            SettingsScreen(
                settings = settings,
                deviceUuid = settingsViewModel.deviceUuid,
                state = state,
                syncError = syncError,
                onTestConnection = settingsViewModel::testConnection,
                onSignIn = settingsViewModel::signIn,
                onChooseDevice = { credentials, device ->
                    settingsViewModel.chooseDevice(credentials, device, onLinked = close)
                },
                onCredentialsChanged = settingsViewModel::reset,
                onSignOut = settingsViewModel::signOut,
                onBack = close
            )
        }
    }
}
