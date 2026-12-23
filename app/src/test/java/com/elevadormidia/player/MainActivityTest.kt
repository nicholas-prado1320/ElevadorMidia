package com.elevadormidia.player

import android.content.Context
import android.view.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.core.content.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun abreComDispositivoEscolhido() {
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit(commit = true) {
                putString("base_url", "http://localhost:1")
                putString("username", "telas.aurora")
                putString("password", "segredo")
                putLong("linked_device_id", 1)
            }
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun fecha() = scenario.close()

    private fun hold(keyCode: Int) = scenario.onActivity {
        it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        it.dispatchKeyEvent(
            KeyEvent(0, 0, KeyEvent.ACTION_DOWN, keyCode, 1, 0, 0, 0, KeyEvent.FLAG_LONG_PRESS)
        )
        it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun assertPlaying() =
        compose.onNodeWithText("Configurações").assertDoesNotExist()

    @Test
    fun `toque nunca sai das propagandas`() {
        compose.onNode(isRoot()).performTouchInput {
            click()
            longClick(durationMillis = 10_000)
            swipeUp()
        }
        assertPlaying()
    }

    @Test
    fun `voltar nao fecha o app`() {
        scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
            assertFalse(it.isFinishing)
        }
        assertPlaying()
    }

    @Test
    fun `segurar ok no controle abre as configuracoes`() {
        assertPlaying()
        hold(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.onNodeWithText("Configurações").assertIsDisplayed()

        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        assertPlaying()
    }
}
