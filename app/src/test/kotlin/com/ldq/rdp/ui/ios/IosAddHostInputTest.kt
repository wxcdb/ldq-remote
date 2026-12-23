package com.ldq.rdp.ui.ios

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.ui.theme.AppThemeMode
import com.ldq.rdp.ui.theme.LdqRemoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Regression guard for the "typed characters disappear immediately" bug reported on the add-host
 * page: the host screen recreates its draft [ConnectionProfile] on every recomposition (the default
 * id is a fresh UUID), which used to reset the form state mid-typing.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class IosAddHostInputTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun typedNameSurvivesHostRecomposition() {
    var hostTicks by mutableIntStateOf(0)

    composeRule.setContent {
      LdqRemoteTheme(themeMode = AppThemeMode.LIGHT) {
        // Reading the tick makes this content lambda the recomposition scope, exactly like
        // HomeScreen recomposing while the add-host page is open.
        val ignored = hostTicks
        remember(ignored) { Unit }
        IosAddHostFlow(
          initial = ConnectionProfile(name = "", host = ""),
          resolutionPresets = emptyList(),
          relayPool = emptyList(),
          defaultRelayIds = emptyList(),
          onOpenPoolSettings = {},
          onDismiss = {},
          onSave = {},
        )
      }
    }

    composeRule.onNode(hasSetTextAction()).performTextInput("办公室电脑")
    composeRule.waitForIdle()
    composeRule.onNode(hasSetTextAction()).assertTextContains("办公室电脑")

    // Simulate background updates (probe results, BLE status) recomposing the host screen.
    hostTicks = 1
    composeRule.waitForIdle()
    composeRule.onNode(hasSetTextAction()).assertTextContains("办公室电脑")

    hostTicks = 2
    composeRule.waitForIdle()
    composeRule.onNode(hasSetTextAction()).assertTextContains("办公室电脑")
    composeRule.onNodeWithText("保存并添加").assertExists()
  }
}
