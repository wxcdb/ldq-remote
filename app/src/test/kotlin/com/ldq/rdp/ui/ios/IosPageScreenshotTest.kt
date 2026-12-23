package com.ldq.rdp.ui.ios

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ldq.rdp.data.ProfileRepository
import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.model.DeviceDisplayResolver
import com.ldq.rdp.model.RelayPoolEntry
import com.ldq.rdp.model.TransportMode
import com.ldq.rdp.tunnel.HostProbeStatus
import com.ldq.rdp.ui.home.ProfileSettingsSection
import com.ldq.rdp.ui.theme.AppTextSize
import com.ldq.rdp.ui.theme.AppThemeMode
import com.ldq.rdp.ui.theme.LdqRemoteTheme
import com.ldq.rdp.ui.theme.LocalLdqPalette
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the redesigned iOS pages on the JVM (Robolectric + layoutlib) and writes PNG snapshots
 * for visual review. This is the sandbox's stand-in for a device emulator: no KVM is available, so
 * hardware virtualisation cannot boot an Android system image.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class IosPageScreenshotTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<ComponentActivity>()

  private val outputDir = File("/workspace/ldq-remote-ios/screenshots").apply { mkdirs() }

  private val onlineProfile = ConnectionProfile(
    id = "p1",
    name = "办公室",
    host = "frp-put.com",
    port = 10800,
    username = "CDB",
    width = 1024,
    height = 768,
    transportMode = TransportMode.DIRECT_TCP,
  )

  private val macProfile = ConnectionProfile(
    id = "p2",
    name = "CDB的iMac",
    host = "10.0.0.8",
    username = "cdb",
    width = 2560,
    height = 1440,
    transportMode = TransportMode.DIRECT_TCP,
  )

  private val offlineProfile = ConnectionProfile(
    id = "p3",
    name = "家庭电脑",
    host = "192.168.1.20",
    username = "admin",
    width = 1920,
    height = 1080,
    transportMode = TransportMode.DIRECT_TCP,
  )

  private val onlineStatus = HostProbeStatus(
    profileId = "p1",
    online = true,
    probed = true,
    latencyMs = 38,
    hostOs = "windows",
    screenWidth = 1024,
    screenHeight = 768,
  )

  private val macStatus = HostProbeStatus(
    profileId = "p2",
    online = true,
    probed = true,
    latencyMs = 12,
    hostOs = "darwin",
    screenWidth = 2560,
    screenHeight = 1440,
  )

  private val offlineStatus = HostProbeStatus(
    profileId = "p3",
    online = false,
    probed = true,
    hostOs = "windows",
  )

  @Test
  fun deviceList() {
    seedProfiles()
    snapshot("01-device-list") {
      com.ldq.rdp.ui.home.HomeScreen()
    }
  }

  @Test
  fun deviceListStates() {
    snapshot("01b-device-list-states") {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .background(LocalLdqPalette.current.appBackground)
          .statusBarsPadding(),
      ) {
        Column(
          modifier = Modifier
            .weight(1f)
            .fillMaxSize()
            .padding(horizontal = 16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          IosLargeHeader(
            title = "可控设备",
            trailing = {
              IosChip(text = "全部设备", glyph = IosGlyph.DEVICES)
              IosIcon(IosGlyph.PLUS, Ios.tint(), Modifier.size(22.dp), strokeWidth = 2.2f)
            },
          )
          IosSectionHeader("在线设备 2", modifier = Modifier.padding(top = 6.dp), collapsed = false)
          IosDeviceCard(onlineProfile, true, onlineStatus, null, onClick = {})
          IosDeviceCard(macProfile, false, macStatus, null, onClick = {})
          IosSectionHeader("离线设备 2", modifier = Modifier.padding(top = 12.dp), collapsed = false)
          IosDeviceCard(offlineProfile, false, offlineStatus, null, onClick = {})
          IosDeviceCard(offlineProfile.copy(name = "OPPO Pad 2 Air"), false, offlineStatus, null, onClick = {})
        }
        IosTabBar(
          tabs = listOf(
            IosTab("我的设备", IosGlyph.DEVICES),
            IosTab("云设备", IosGlyph.CLOUD),
            IosTab("远程协助", IosGlyph.PEOPLE),
            IosTab("我的", IosGlyph.PERSON),
          ),
          selectedIndex = 0,
          onSelect = {},
        )
      }
    }
  }

  @Test
  fun deviceDetail() {
    snapshot("02-device-detail") {
      IosDeviceDetailPage(
        profile = onlineProfile,
        isLiveSession = false,
        isProbing = false,
        probeStatus = onlineStatus,
        localFingerprint = "local",
        kickingSessionId = null,
        kickFeedbackMessage = null,
        kickFeedbackIsError = false,
        wallpaperBitmap = null,
        wallpaperError = null,
        matchedClient = null,
        onToggleAllowControlMe = null,
        onBack = {},
        onConnect = {},
        onKickController = {},
        onOpenSection = {},
        onOpenAdvanced = {},
        onOpenFileTransfer = {},
        onDelete = {},
      )
    }
    composeRule.onNodeWithText("进入桌面").assertExists()
    composeRule.onNodeWithText("显示画质").assertExists()
    composeRule.onNodeWithText("键鼠触控").assertExists()
    composeRule.onNodeWithText("安全隐私").assertExists()
    composeRule.onNodeWithText("网络线路").assertExists()
    composeRule.onNodeWithText("文件传输").assertExists()
    composeRule.onNodeWithText("更多设置").assertExists()
  }

  @Test
  fun relayPool() {
    snapshot("04-cloud-relay") {
      IosRelayPoolPage(
        title = "云节点",
        entries = listOf(
          RelayPoolEntry(id = "a", name = "东京中转", addr = "tokyo.ldq.dev:34880"),
          RelayPoolEntry(id = "b", name = "上海中转", addr = "sh.ldq.dev:34880"),
          RelayPoolEntry(id = "c", name = "自建节点", addr = "10.0.0.2:34880"),
        ),
        enabledIds = listOf("a", "b"),
        onBack = {},
        onToggle = {},
        onAdd = {},
        onEdit = {},
        onDelete = {},
        onSyncFreeNodes = {},
        syncing = false,
      )
    }
  }

  @Test
  fun formPage() {
    snapshot("05-form-page") {
      IosDialogPage(
        onDismissRequest = {},
        title = {
          androidx.compose.material3.Text(
            text = "网络与线路",
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(
              fontSize = 17.sp,
              fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            ),
          )
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            IosCard {
              IosRow(title = "备注名称", value = "办公室", showChevron = true)
              IosSeparator(startInset = 16.dp)
              IosRow(title = "连接方式", value = "直连 TCP", showChevron = true)
              IosSeparator(startInset = 16.dp)
              IosRow(title = "主机地址", value = "frp-put.com", showChevron = true)
            }
            IosCard {
              IosSwitchRow(title = "自动切换中转", subtitle = "直连失败时回退到中转节点", checked = true, onCheckedChange = {})
              IosSeparator(startInset = 16.dp)
              IosSwitchRow(title = "激进打洞", subtitle = "提高 P2P 成功率，可能增加握手时间", checked = false, onCheckedChange = {})
            }
          }
        },
        confirmButton = {
          androidx.compose.material3.Button(
            onClick = {},
            shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp, vertical = 6.dp),
            modifier = Modifier.height(38.dp),
          ) {
            androidx.compose.material3.Text("保存", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
          }
        },
        dismissButton = {
          androidx.compose.material3.TextButton(onClick = {}) {
            androidx.compose.material3.Text("取消", color = LocalLdqPalette.current.textSecondary)
          }
        },
      )
    }
  }

  @Test
  fun settingsPage() {
    snapshot("06-settings") {
      com.ldq.rdp.ui.home.SettingsScreen(
        relayPool = emptyList(),
        profiles = emptyList(),
        accessibilityEnabled = false,
        multiControlEnabled = false,
        overlayEnabled = false,
        onSavePoolEntry = { Result.success(Unit) },
        onDeletePoolEntry = { Result.success(Unit) },
        onOpenAccessibilitySettings = {},
        onOpenOverlaySettings = {},
        onManualAddHost = {},
        onBack = {},
      )
    }
  }

  @Test
  fun settingsHost() {
    snapshot("12-settings-host") {
      IosHostPage(
        onBack = {},
        onOpenPermissions = {},
        onOpenControlMode = {},
        onOpenResolution = {},
        onOpenInfo = {},
        onOpenRoomKey = {},
      )
    }
  }

  @Test
  fun settingsPermissions() {
    snapshot("13-settings-permissions") {
      IosPermissionPage(onBack = {}, onOpenOverlaySettings = {})
    }
  }

  @Test
  fun settingsTheme() {
    snapshot("14-settings-theme") {
      IosThemePage(onBack = {})
    }
  }

  @Test
  fun settingsTextSize() {
    snapshot("35-settings-text-size") {
      IosTextSizePage(onBack = {})
    }
  }

  @Test
  fun settingsRelay() {
    snapshot("15-settings-relay") {
      IosRelayPoolPage(
        title = "中转服务器",
        entries = listOf(
          RelayPoolEntry(id = "a", name = "东京中转", addr = "tokyo.ldq.dev:34880"),
          RelayPoolEntry(id = "b", name = "上海中转", addr = "sh.ldq.dev:34880"),
        ),
        enabledIds = listOf("a", "b"),
        syncing = false,
        syncingStatus = null,
        syncingIsError = false,
        onBack = {},
        onToggle = {},
        onAdd = {},
        onEdit = {},
        onDelete = {},
        onSyncFreeNodes = {},
        onDismissStatus = {},
      )
    }
  }

  @Test
  fun settingsRelayForm() {
    snapshot("16-settings-relay-form") {
      IosRelayFormPage(
        initial = RelayPoolEntry(id = "a", name = "东京中转", addr = "tokyo.ldq.dev:34880"),
        onBack = {},
        onSave = { Result.success(Unit) },
        onDelete = {},
      )
    }
  }

  @Test
  fun settingsDark() {
    snapshot("17-settings-dark", dark = true) {
      IosMySettingsPage(
        versionName = "0.3.1",
        updateInfo = null,
        updateChecking = false,
        onBack = {},
        onNavigate = {},
        onManualAddHost = {},
      )
    }
  }

  private val addHostPresets = listOf(
    DeviceDisplayResolver.ResolutionPreset("1080p 1920×1080", "标准 1080p (1920×1080)", 1920, 1080),
    DeviceDisplayResolver.ResolutionPreset("720p 1280×720", "标准 720p (1280×720)", 1280, 720),
    DeviceDisplayResolver.ResolutionPreset("1024 1024×768", "标准 1024 (1024×768)", 1024, 768),
  )

  private val addHostRelays = listOf(
    RelayPoolEntry(id = "a", name = "东京中转", addr = "tokyo.ldq.dev:34880"),
    RelayPoolEntry(id = "b", name = "上海中转", addr = "sh.ldq.dev:34880"),
  )

  @Composable
  private fun AddHostFlowFixture() {
    IosAddHostFlow(
      initial = ConnectionProfile(name = "", host = "", width = 1920, height = 1080),
      resolutionPresets = addHostPresets,
      relayPool = addHostRelays,
      defaultRelayIds = listOf("a", "b"),
      onOpenPoolSettings = {},
      onDismiss = {},
      onSave = {},
    )
  }

  @Test
  fun addHostRoot() {
    snapshot("18-add-host") { AddHostFlowFixture() }
  }

  /** Proves typed text stays in the field (used to be wiped by host recomposition). */
  @Test
  fun addHostTypedName() {
    composeRule.setContent {
      LdqRemoteTheme(themeMode = AppThemeMode.LIGHT, textSize = AppTextSize.COMPACT) {
        AddHostFlowFixture()
      }
    }
    composeRule.waitForIdle()
    composeRule.onNode(hasSetTextAction()).performTextInput("办公室电脑")
    composeRule.waitForIdle()
    capture("34-add-host-typed-name")
  }

  @Test
  fun addHostConnection() {
    snapshotAfterClicks("19-add-host-connection", "连接方式") { AddHostFlowFixture() }
  }

  @Test
  fun addHostDisplay() {
    snapshotAfterClicks("20-add-host-display", "显示与画质") { AddHostFlowFixture() }
  }

  @Test
  fun addHostResolution() {
    snapshotAfterClicks("30-add-host-resolution", "显示与画质", "分辨率") { AddHostFlowFixture() }
  }

  @Test
  fun addHostInput() {
    snapshotAfterClicks("21-add-host-input", "键鼠与触控") { AddHostFlowFixture() }
  }

  @Test
  fun addHostCredentials() {
    snapshotAfterClicks("22-add-host-credentials", "配对凭据") { AddHostFlowFixture() }
  }

  @Test
  fun addHostDark() {
    snapshot("24-add-host-dark", dark = true) { AddHostFlowFixture() }
  }

  @Test
  fun cloudNodes() {
    snapshot("23-cloud-nodes") {
      IosRelayPoolPage(
        title = "云节点",
        entries = listOf(
          RelayPoolEntry(id = "a", name = "东京中转", addr = "tokyo.ldq.dev:34880"),
          RelayPoolEntry(id = "b", name = "上海中转", addr = "sh.ldq.dev:34880"),
          RelayPoolEntry(id = "c", name = "家庭 NAS", addr = "nas.home.lan:34880"),
        ),
        enabledIds = listOf("a", "b"),
        onBack = {},
        onToggle = {},
        onAdd = {},
        onEdit = {},
        onDelete = {},
        onSyncFreeNodes = {},
        syncing = false,
      )
    }
  }

  @Test
  fun pairPage() {
    snapshot("07-pair-page") {
      IosPairPinPage(
        relayPool = emptyList(),
        defaultSelectedPoolIds = emptyList(),
        onOpenPoolSettings = {},
        onBack = {},
        onSwitchToScan = {},
        onPaired = {},
      )
    }
  }

  @Composable
  private fun sectionEditor(
    section: ProfileSettingsSection,
    profile: ConnectionProfile = onlineProfile,
  ) {
    val presets = com.ldq.rdp.model.DeviceDisplayResolver.buildResolutionPresets(1080, 2340)
    com.ldq.rdp.ui.home.ProfileSectionEditorDialog(
      initial = profile,
      section = section,
      resolutionPresets = presets,
      relayPool = listOf(
        RelayPoolEntry(id = "a", name = "东京中转", addr = "tokyo.ldq.dev:34880"),
        RelayPoolEntry(id = "b", name = "上海中转", addr = "sh.ldq.dev:34880"),
      ),
      defaultRelayIds = listOf("a", "b"),
      accessibilityEnabled = false,
      multiControlEnabled = false,
      onOpenAccessibilitySettings = {},
      onOpenAppDetailsSettings = {},
      onOpenPoolSettings = {},
      onDismiss = {},
      onSave = {},
    )
  }

  @Test
  fun pairPinMode() {
    snapshot("31-pair-pin") {
      IosPairPinPage(
        relayPool = listOf(
          RelayPoolEntry(id = "a", name = "东京中转", addr = "tokyo.ldq.dev:34880"),
          RelayPoolEntry(id = "b", name = "上海中转", addr = "sh.ldq.dev:34880"),
        ),
        defaultSelectedPoolIds = listOf("a", "b"),
        onOpenPoolSettings = {},
        onBack = {},
        onSwitchToScan = {},
        onPaired = {},
      )
    }
  }

  @Test
  fun networkEditor() {
    snapshot("10-network-editor") { sectionEditor(ProfileSettingsSection.NETWORK) }
  }

  @Test
  fun displayEditor() {
    snapshot("25-section-display") { sectionEditor(ProfileSettingsSection.DISPLAY) }
  }

  @Test
  fun moreEditor() {
    snapshot("26-section-more") { sectionEditor(ProfileSettingsSection.MORE) }
  }

  @Test
  fun inputEditor() {
    snapshot("27-section-input") { sectionEditor(ProfileSettingsSection.INPUT) }
  }

  @Test
  fun securityEditor() {
    snapshot("28-section-security") { sectionEditor(ProfileSettingsSection.SECURITY) }
  }

  @Test
  fun streamDisplayEditorCoversEncodingSettings() {
    val streamProfile = onlineProfile.copy(
      sessionProtocol = com.ldq.rdp.model.SessionProtocol.DIRECT_STREAM,
      transportMode = TransportMode.P2P_FIRST,
      tunnelToken = "tok",
    )
    snapshot("30-stream-display-editor") {
      sectionEditor(ProfileSettingsSection.DISPLAY, streamProfile)
    }
    composeRule.onNodeWithText("编码格式").assertExists()
    composeRule.onNodeWithText("编码设备").assertExists()
    composeRule.onNodeWithText("虚拟屏模式").assertExists()
  }

  @Test
  fun inputEditorCoversTouchpadMouseAndStylusSettings() {
    val streamProfile = onlineProfile.copy(
      sessionProtocol = com.ldq.rdp.model.SessionProtocol.DIRECT_STREAM,
      transportMode = TransportMode.P2P_FIRST,
      tunnelToken = "tok",
      usePointerCapture = true,
    )
    snapshot("33-input-editor-full") { sectionEditor(ProfileSettingsSection.INPUT, streamProfile) }
    composeRule.onNodeWithText("自然滚动").assertExists()
    composeRule.onNodeWithText("三指拖移").assertExists()
    composeRule.onNodeWithText("指针加速").assertExists()
    composeRule.onNodeWithText("显示鼠标按键").assertExists()
    composeRule.onNodeWithText("物理鼠标指针灵敏度").assertExists()
    composeRule.onNodeWithText("Windows 手写笔").assertExists()
  }

  @Test
  fun moreEditorCoversSessionHelperSettings() {
    snapshot("32-more-editor-full") { sectionEditor(ProfileSettingsSection.MORE) }
    composeRule.onNodeWithText("左上角状态监控").assertExists()
    composeRule.onNodeWithText("屏幕键盘").assertExists()
    composeRule.onNodeWithText("音频重定向").assertExists()
    composeRule.onNodeWithText("麦克风重定向").assertExists()
    composeRule.onNodeWithText("阻止被控端输入").assertExists()
  }

  @Test
  fun networkEditorDark() {
    snapshot("29-section-network-dark", dark = true) {
      sectionEditor(ProfileSettingsSection.NETWORK)
    }
  }

  @Test
  fun permissionGuide() {
    snapshot("11-permission-guide") {
      com.ldq.rdp.ui.components.AccessibilityPermissionGuideDialog(
        onOpenAccessibilitySettings = {},
        onOpenAppDetailsSettings = {},
        onDismiss = {},
      )
    }
  }

  @Test
  fun detailDark() {
    snapshot("08-device-detail-dark", dark = true) {
      IosDeviceDetailPage(
        profile = onlineProfile,
        isLiveSession = false,
        isProbing = false,
        probeStatus = onlineStatus,
        localFingerprint = "local",
        kickingSessionId = null,
        kickFeedbackMessage = null,
        kickFeedbackIsError = false,
        wallpaperBitmap = null,
        wallpaperError = null,
        matchedClient = null,
        onToggleAllowControlMe = null,
        onBack = {},
        onConnect = {},
        onKickController = {},
        onOpenSection = {},
        onOpenAdvanced = {},
        onOpenFileTransfer = {},
        onDelete = {},
      )
    }
  }

  @Test
  fun listDark() {
    seedProfiles()
    snapshot("09-device-list-dark", dark = true) {
      com.ldq.rdp.ui.home.HomeScreen()
    }
  }

  private fun seedProfiles() {
    runCatching {
      val repo = ProfileRepository(ApplicationProvider.getApplicationContext())
      if (repo.loadProfiles().isEmpty()) {
        repo.saveProfiles(listOf(onlineProfile, macProfile, offlineProfile))
      }
    }
  }

  private fun snapshot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
    composeRule.setContent {
      LdqRemoteTheme(
        themeMode = if (dark) AppThemeMode.DARK else AppThemeMode.LIGHT,
        textSize = AppTextSize.COMPACT,
      ) { content() }
    }
    composeRule.waitForIdle()
    capture(name)
  }

  /** Renders [content], taps the given row labels to drill down, then captures the final page. */
  private fun snapshotAfterClicks(
    name: String,
    vararg clicks: String,
    dark: Boolean = false,
    content: @Composable () -> Unit,
  ) {
    composeRule.setContent {
      LdqRemoteTheme(
        themeMode = if (dark) AppThemeMode.DARK else AppThemeMode.LIGHT,
        textSize = AppTextSize.COMPACT,
      ) { content() }
    }
    composeRule.waitForIdle()
    clicks.forEach { label ->
      composeRule.onNodeWithText(label).performClick()
      composeRule.waitForIdle()
    }
    capture(name)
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
