package com.elevadormidia.player.ui.settings

import android.app.Application
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.elevadormidia.player.data.settings.AppSettings
import com.elevadormidia.player.data.settings.Credentials
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp")
class SettingsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private var settings by mutableStateOf(
        AppSettings(Credentials("https://exemplo.com.br", "telas.aurora", "segredo"), linkedDeviceId = 1)
    )
    private var signOuts = 0

    private fun show() = compose.setContent {
        SettingsScreen(
            settings = settings,
            deviceUuid = "uuid",
            state = SettingsUiState(),
            syncError = null,
            onTestConnection = {},
            onSignIn = {},
            onChooseDevice = { _, _ -> },
            onCredentialsChanged = {},
            onSignOut = {
                signOuts++
                settings = AppSettings(Credentials("https://exemplo.com.br", "", ""), linkedDeviceId = null)
            },
            onBack = {}
        )
    }

    @Test
    fun `sair pede confirmacao`() {
        show()
        compose.onNodeWithText("Sair").performScrollTo().performClick()
        compose.onNodeWithText("Cancelar").performClick()
        assertEquals(0, signOuts)
        compose.onNodeWithText("telas.aurora").assertIsDisplayed()
    }

    @Test
    fun `sair esvazia o login e mantem o servidor`() {
        show()
        compose.onNodeWithText("Sair").performScrollTo().performClick()
        compose.onNode(hasAnyAncestor(isDialog()) and hasText("Sair")).performClick()

        assertEquals(1, signOuts)
        compose.onNodeWithText("telas.aurora").assertDoesNotExist()
        compose.onNodeWithText("Voltar").assertDoesNotExist()
        compose.onNodeWithText("https://exemplo.com.br").assertIsDisplayed()
    }

    @Test
    fun `sem permissao para abrir sozinho leva ate ela`() {
        ShadowSettings.setCanDrawOverlays(false)
        show()
        compose.onNodeWithText("Permitir").performClick()

        val started = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, started.action)
    }

    @Test
    fun `aparelho sem a tela da permissao diz onde procurar`() {
        ShadowSettings.setCanDrawOverlays(false)
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).checkActivities(true)
        show()
        compose.onNodeWithText("Permitir").performClick()

        compose.onNodeWithText("Procure a permissão", substring = true).assertIsDisplayed()
    }

    @Test
    fun `com permissao avisa que abre sozinho`() {
        ShadowSettings.setCanDrawOverlays(true)
        show()
        compose.onNodeWithText("O app abre sozinho quando o aparelho liga.").assertIsDisplayed()
        compose.onNodeWithText("Permitir").assertDoesNotExist()
    }
}
