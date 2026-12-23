package com.elevadormidia.player

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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

class MainActivity : ComponentActivity() {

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
        var editing by rememberSaveable { mutableStateOf(false) }

        LaunchedEffect(playlist?.screenType) {
            requestedOrientation = when (playlist?.screenType) {
                ScreenType.VERTICAL -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                ScreenType.HORIZONTAL -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                null -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }

        val linked = settings.linkedDeviceId != null
        if (linked && !editing) {
            val slide by playerViewModel.slide.collectAsStateWithLifecycle()
            val info by playerViewModel.info.collectAsStateWithLifecycle()
            val now by playerViewModel.now.collectAsStateWithLifecycle()
            PlayerScreen(
                slide = slide,
                syncError = syncError,
                info = info,
                now = now,
                onFinished = playerViewModel::onFinished,
                onOpenSettings = { editing = true }
            )
        } else {
            val close = {
                settingsViewModel.reset()
                editing = false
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
