package com.ldq.rdp.ui.session

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.model.SessionProtocol
import com.ldq.rdp.rdp.ConnectionStats
import com.ldq.rdp.rdp.RdpSessionState
import androidx.compose.ui.unit.dp
import com.ldq.rdp.ui.theme.AppThemeMode
import com.ldq.rdp.ui.theme.LdqRemoteTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the rebuilt session control sheet (bottom third in portrait, right third in landscape)
 * so the layout can be eyeballed without a device.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class SessionPanelScreenshotTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<ComponentActivity>()

  private val outputDir = File("/workspace/ldq-remote-ios/screenshots").apply { mkdirs() }

  private val demoProfile = ConnectionProfile(
    id = "demo",
    name = "办公室主机",
    host = "192.168.1.20",
    username = "ldq",
    password = "demo",
    tunnelServer = "192.168.1.20",
  )

  private val demoStats = ConnectionStats(
    rttMs = 38.0,
    fps = 60,
    codecLabel = "H.264",
    transportLabel = "UDP · 66 ms",
    targetBitrateMbps = 14,
  )

  @Test
  fun portraitSheet() {
    composeRule.setContent { PanelDemo(isPortrait = true) }
    capture("40-session-panel-portrait")
  }

  @Test
  @Config(qualifiers = "w852dp-h393dp-xxhdpi")
  fun landscapeSheet() {
    composeRule.setContent { PanelDemo(isPortrait = false) }
    capture("41-session-panel-landscape")
  }

  @Test
  @Config(qualifiers = "w852dp-h393dp-xxhdpi")
  fun landscapeSheetDark() {
    composeRule.setContent { PanelDemo(isPortrait = false, dark = true) }
    capture("42-session-panel-landscape-dark")
  }

  @Test
  @Config(qualifiers = "w852dp-h393dp-xxhdpi")
  fun displayPage() {
    composeRule.setContent { PanelDemo(isPortrait = false, page = ControlPanelPage.DISPLAY) }
    capture("44-panel-display")
  }

  @Test
  @Config(qualifiers = "w852dp-h393dp-xxhdpi")
  fun networkPage() {
    composeRule.setContent { PanelDemo(isPortrait = false, page = ControlPanelPage.NETWORK) }
    capture("45-panel-network")
  }

  @Test
  @Config(qualifiers = "w852dp-h393dp-xxhdpi")
  fun inputPage() {
    composeRule.setContent { PanelDemo(isPortrait = false, page = ControlPanelPage.INPUT) }
    capture("46-panel-input")
  }

  @Test
  @Config(qualifiers = "w852dp-h393dp-xxhdpi")
  fun morePage() {
    composeRule.setContent { PanelDemo(isPortrait = false, page = ControlPanelPage.MORE) }
    capture("47-panel-more")
  }

  @Test
  @Config(qualifiers = "w500dp-h2000dp-xhdpi")
  fun homeOnlyKeepsCommonQuickActions() {
    composeRule.setContent { PanelDemo(isPortrait = false) }
    composeRule.onNodeWithText("仅观看").assertExists()
    composeRule.onNodeWithText("声音").assertExists()
    composeRule.onNodeWithText("旋转").assertExists()
    composeRule.onNodeWithText("分辨率").assertExists()
    composeRule.onNodeWithText("缩放").assertExists()
    composeRule.onNodeWithText("线路").assertExists()
    composeRule.onNodeWithText("编码").assertExists()
    composeRule.onNodeWithText("画质").assertExists()
    composeRule.onNodeWithText("状态监控").assertExists()
    composeRule.onNodeWithText("更多设置").assertDoesNotExist()
    composeRule.onNodeWithText("键鼠与触控").assertDoesNotExist()
    composeRule.onNodeWithText("安全与隐私").assertDoesNotExist()
    composeRule.onNodeWithText("桌面缩放").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = "w500dp-h2000dp-xhdpi")
  fun resolutionQuickEntryOpensDisplayPage() {
    composeRule.setContent { PanelDemo(isPortrait = false) }
    composeRule.onNodeWithText("分辨率").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("显示与画质").assertExists()
  }

  @Test
  @Config(qualifiers = "w500dp-h2000dp-xhdpi")
  fun routeQuickEntryOpensNetworkPage() {
    composeRule.setContent { PanelDemo(isPortrait = false) }
    composeRule.onNodeWithText("线路").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("网络与线路").assertExists()
  }

  @Test
  @Config(qualifiers = "w500dp-h2000dp-xhdpi")
  fun rdpMoreHidesAudioAndHudDuplicates() {
    composeRule.setContent { PanelDemo(isPortrait = false, page = ControlPanelPage.MORE) }
    composeRule.onNodeWithText("麦克风重定向").assertExists()
    composeRule.onNodeWithText("音频重定向").assertDoesNotExist()
    composeRule.onNodeWithText("左上角状态监控").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = "w852dp-h393dp-xxhdpi")
  fun networkPageDark() {
    composeRule.setContent { PanelDemo(isPortrait = false, dark = true, page = ControlPanelPage.NETWORK) }
    capture("48-panel-network-dark")
  }

  @Test
  @Config(qualifiers = "w500dp-h2000dp-xhdpi")
  fun tallSheetShowsEverySection() {
    composeRule.setContent {
      LdqRemoteTheme(themeMode = AppThemeMode.LIGHT) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF2B4A6F))) {
          Box(modifier = Modifier.align(androidx.compose.ui.Alignment.CenterEnd)) {
            RemoteSessionControlPanelCard(
              profile = demoProfile,
              sessionState = RdpSessionState.Connected(
                width = demoProfile.width,
                height = demoProfile.height,
                label = "办公室主机",
              ),
              stats = demoStats,
              elapsedSeconds = 754L,
              networkLabel = "网络一般 · 66 ms · UDP",
              a11yEnabled = true,
              a11yBypassed = false,
              multiControlEnabled = false,
              isConnected = true,
              isMuted = false,
              viewOnly = false,
              isPortraitOrientation = false,
              hasOverlayPermission = true,
              softKeyboardActive = false,
              imeVisible = false,
              showStatsHud = true,
              onToggleStatsHud = {},
              androidKeepUnlocked = false,
              androidDimScreen = false,
              panelWidth = 400.dp,
              panelMaxHeight = 1400.dp,
              muteLocked = true,
              fillContainer = false,
              onDismissPanel = {},
              onDisconnect = {},
              onToggleMute = {},
              onToggleViewOnly = {},
              onToggleSoftKeyboard = {},
              onEnterOrExitFloating = {},
              onToggleScreenOrientation = {},
              onSendWinKey = {},
              onSendCtrlAltDel = {},
              onSendAndroidNav = {},
              onToggleAndroidKeepUnlocked = {},
              onToggleAndroidDimScreen = {},
              onSyncClipboard = {},
              onApplySettings = { _, _ -> },
              onSwitchTransportMode = { true },
              onReconnect = {},
              onOpenFileTransfer = {},
              onOpenAccessibilityGuide = {},
              onOpenAccessibilitySettings = {},
              onOpenTouchpadGestureGuide = {},
            )
          }
        }
      }
    }
    capture("43-session-panel-tall")
  }

  @Composable
  private fun PanelDemo(
    isPortrait: Boolean,
    dark: Boolean = false,
    page: ControlPanelPage = ControlPanelPage.HOME,
  ) {
    LdqRemoteTheme(themeMode = if (dark) AppThemeMode.DARK else AppThemeMode.LIGHT) {
      Box(modifier = Modifier.fillMaxSize().background(Color(0xFF2B4A6F))) {
        SessionPanelHost(
          isPortrait = isPortrait,
          revealProgress = 1f,
        ) { width, height ->
          RemoteSessionControlPanelCard(
            profile = demoProfile,
            sessionState = RdpSessionState.Connected(width = demoProfile.width, height = demoProfile.height, label = "办公室主机"),
            stats = demoStats,
            elapsedSeconds = 754L,
            networkLabel = "网络一般 · 66 ms · UDP",
            a11yEnabled = true,
            a11yBypassed = false,
            multiControlEnabled = false,
            isConnected = true,
            isMuted = false,
            initialPage = page,
            viewOnly = false,
            isPortraitOrientation = isPortrait,
            hasOverlayPermission = false,
            softKeyboardActive = false,
            imeVisible = false,
            showStatsHud = true,
            onToggleStatsHud = {},
            androidKeepUnlocked = false,
            androidDimScreen = false,
            panelWidth = width,
            panelMaxHeight = height,
            muteLocked = demoProfile.sessionProtocol != SessionProtocol.DIRECT_STREAM,
            fillContainer = true,
            onDismissPanel = {},
            onDisconnect = {},
            onToggleMute = {},
            onToggleViewOnly = {},
            onToggleSoftKeyboard = {},
            onEnterOrExitFloating = {},
            onToggleScreenOrientation = {},
            onSendWinKey = {},
            onSendCtrlAltDel = {},
            onSendAndroidNav = {},
            onToggleAndroidKeepUnlocked = {},
            onToggleAndroidDimScreen = {},
            onSyncClipboard = {},
            onApplySettings = { _, _ -> },
            onSwitchTransportMode = { true },
            onReconnect = {},
            onOpenFileTransfer = {},
            onOpenAccessibilityGuide = {},
            onOpenAccessibilitySettings = {},
            onOpenTouchpadGestureGuide = {},
          )
        }
      }
    }
  }

  private fun capture(name: String) {
    val view: View = composeRule.activity.window.decorView
    if (view.width <= 0 || view.height <= 0) {
      view.measure(
        View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY),
      )
      view.layout(0, 0, view.measuredWidth, view.measuredHeight)
      composeRule.waitForIdle()
    }
    val bitmap: Bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
    view.draw(Canvas(bitmap))
    File(outputDir, "$name.png").outputStream().use { out ->
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
  }
}
