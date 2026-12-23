package com.ldq.rdp.ui.ios

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ldq.rdp.host.AndroidHostCoordinator
import com.ldq.rdp.host.AndroidHostImeService
import com.ldq.rdp.host.AndroidHostMode
import com.ldq.rdp.host.AndroidHostPreferences
import com.ldq.rdp.host.defaultAndroidHostDeviceName
import com.ldq.rdp.host.summarizeAndroidHostPermissions
import com.ldq.rdp.model.AndroidResolutionPolicy
import com.ldq.rdp.model.DeviceDisplayResolver
import com.ldq.rdp.model.RelayPoolEntry
import com.ldq.rdp.tunnel.TunnelClientManager
import com.ldq.rdp.ui.components.AccessibilityPermissionGuideDialog
import com.ldq.rdp.ui.components.minimalTextFieldColors
import com.ldq.rdp.ui.theme.TextPrimary
import kotlinx.coroutines.delay

/* ------------------------------------------------------------------------------------------ */
/* Host actions — launchers + coordinator calls shared by every host settings page            */
/* ------------------------------------------------------------------------------------------ */

class HostActions internal constructor(
  val startOnline: () -> Unit,
  val stopOnline: () -> Unit,
  val stopSharing: () -> Unit,
  val requestProjection: () -> Unit,
  val requestAudio: () -> Unit,
  val requestNotifications: (openSettingsIfBlocked: Boolean) -> Unit,
  val copy: (label: String, text: String) -> Unit,
  val toast: (String) -> Unit,
  val openIme: () -> Unit,
  val openAccessibility: () -> Unit,
  val openBatteryOptimization: () -> Unit,
  val openWriteSettings: () -> Unit,
  val openAllFiles: () -> Unit,
)

val LocalHostActions = staticCompositionLocalOf<HostActions?> { null }

@Composable
fun rememberHostActions(onOpenAppDetailsSettings: () -> Unit): HostActions {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val appDetails = rememberUpdatedState(onOpenAppDetailsSettings)
  var imeRefreshSeq by remember { mutableIntStateOf(0) }

  fun toast(message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
  }

  LaunchedEffect(Unit) {
    AndroidHostCoordinator.initialize(context)
    AndroidHostCoordinator.refreshHostConfig(context)
    AndroidHostCoordinator.syncStandbyOnForeground(context)
  }

  DisposableEffect(Unit) {
    AndroidHostCoordinator.setUiScreenVisible(true)
    onDispose { AndroidHostCoordinator.setUiScreenVisible(false) }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        AndroidHostCoordinator.refreshCapabilities(context)
        AndroidHostCoordinator.refreshHostConfig(context)
        AndroidHostCoordinator.syncStandbyOnForeground(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(imeRefreshSeq) {
    if (imeRefreshSeq > 0) {
      repeat(8) {
        delay(500L)
        AndroidHostCoordinator.refreshCapabilities(context)
      }
    }
  }

  val projectionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) { result ->
    val data = result.data
    if (result.resultCode == Activity.RESULT_OK && data != null) {
      AndroidHostCoordinator.startWithMediaProjection(context, result.resultCode, data)
    }
  }

  val audioLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    AndroidHostCoordinator.refreshCapabilities(context)
    if (!granted) toast("未授予录音权限，将仅共享屏幕画面（无声）")
  }

  val notificationLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    AndroidHostCoordinator.onNotificationPermissionResult(context)
    if (!granted && !AndroidHostCoordinator.areNotificationsEnabled(context)) {
      val activity = AndroidHostCoordinator.findHostActivity(context)
      val canPromptAgain = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true
      if (!canPromptAgain) {
        toast("请在系统设置中开启通知权限，以显示被控提醒")
        AndroidHostCoordinator.openAppNotificationSettings(context, appDetails.value)
      }
    }
  }

  return HostActions(
    startOnline = {
      AndroidHostCoordinator.startStandby(context, explicit = true)
      if (!AndroidHostCoordinator.areNotificationsEnabled(context)) {
        if (
          Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
          AndroidHostCoordinator.canAutoPromptNotificationPermission(context)
        ) {
          AndroidHostPreferences.markNotificationPermissionPrompted(context, true)
          runCatching { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
      }
    },
    stopOnline = { AndroidHostCoordinator.disableStandby(context) },
    stopSharing = { AndroidHostCoordinator.stopHost(context) },
    requestProjection = {
      runCatching {
        projectionLauncher.launch(AndroidHostCoordinator.createEntireScreenCaptureIntent(context))
      }.onFailure { err ->
        toast("无法拉起屏幕共享授权: ${err.message}")
      }
    },
    requestAudio = { audioLauncher.launch(Manifest.permission.RECORD_AUDIO) },
    requestNotifications = { openSettingsIfBlocked ->
      if (AndroidHostCoordinator.areNotificationsEnabled(context)) {
        AndroidHostCoordinator.openAppNotificationSettings(context, appDetails.value)
      } else if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        AndroidHostCoordinator.canAutoPromptNotificationPermission(context)
      ) {
        AndroidHostPreferences.markNotificationPermissionPrompted(context, true)
        runCatching { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
          .onFailure {
            if (openSettingsIfBlocked) {
              AndroidHostCoordinator.openAppNotificationSettings(context, appDetails.value)
            }
          }
      } else if (openSettingsIfBlocked) {
        AndroidHostCoordinator.openAppNotificationSettings(context, appDetails.value)
      }
    },
    copy = { label, text ->
      val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
      cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    },
    toast = ::toast,
    openIme = {
      if (AndroidHostCoordinator.uiState.value.imeEnabled) {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        if (imm != null) {
          runCatching { AndroidHostImeService.recordCurrentNonLdqImeIfApplicable(context) }
          imm.showInputMethodPicker()
          imeRefreshSeq++
        } else {
          runCatching {
            context.startActivity(
              Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
          }.onFailure { appDetails.value() }
        }
      } else {
        runCatching {
          context.startActivity(
            Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
          )
        }.onFailure { appDetails.value() }
      }
    },
    openAccessibility = {
      runCatching {
        context.startActivity(
          Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
      }.onFailure { appDetails.value() }
    },
    openBatteryOptimization = {
      com.ldq.rdp.ui.components.openBatteryOptimizationSettings(context, appDetails.value)
    },
    openWriteSettings = {
      runCatching {
        context.startActivity(
          Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${context.packageName}"),
          ),
        )
      }.onFailure { appDetails.value() }
    },
    openAllFiles = {
      runCatching {
        context.startActivity(
          Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:${context.packageName}"),
          ),
        )
      }.onFailure { appDetails.value() }
    },
  )
}

/* ------------------------------------------------------------------------------------------ */
/* Host service page                                                                          */
/* ------------------------------------------------------------------------------------------ */

private data class HostStatusView(
  val label: String,
  val detail: String,
  val color: Color,
)

@Composable
private fun hostStatusOf(
  uiState: com.ldq.rdp.host.AndroidHostUiState,
  hostName: String,
): HostStatusView {
  val green = Ios.green()
  val orange = Ios.orange()
  val grey = Ios.secondaryLabel()
  return when {
    uiState.awaitingConsentFrom.isNotBlank() -> HostStatusView(
      label = "等待确认",
      detail = "${uiState.awaitingConsentFrom} 正在请求查看屏幕，请在系统弹窗中允许",
      color = orange,
    )
    uiState.streaming -> {
      val names = uiState.controllers.mapNotNull { it.deviceName.takeIf { n -> n.isNotBlank() } }
      HostStatusView(
        label = "屏幕共享中",
        detail = if (names.isNotEmpty()) "正在向 ${names.joinToString("、")} 共享屏幕" else "正在向已授权设备共享屏幕",
        color = green,
      )
    }
    uiState.hasMediaProjection -> HostStatusView(
      label = "在线",
      detail = "已提前取得录屏权限，控制端可随时直接进入桌面",
      color = green,
    )
    uiState.standbyPausedLocked -> HostStatusView(
      label = "锁屏休眠",
      detail = "设备已锁屏，通道自动休眠，解锁后立即恢复在线",
      color = orange,
    )
    uiState.running || uiState.standbyActive -> HostStatusView(
      label = "在线",
      detail = "亮屏时保持在线，控制端接入时会弹出系统录屏确认",
      color = green,
    )
    uiState.starting -> HostStatusView(
      label = "启动中",
      detail = "正在拉起屏幕共享授权…",
      color = orange,
    )
    else -> HostStatusView(
      label = "未开启",
      detail = "开启后本机（$hostName）会出现在其他设备的列表中",
      color = grey,
    )
  }
}

@Composable
fun IosHostPage(
  onBack: () -> Unit,
  onOpenPermissions: () -> Unit,
  onOpenControlMode: () -> Unit,
  onOpenResolution: () -> Unit,
  onOpenInfo: () -> Unit,
  onOpenRoomKey: () -> Unit,
  overlayDiscoveryEnabled: Boolean = true,
  onToggleOverlayDiscovery: (Boolean) -> Unit = {},
  meteredMode: String = "auto",
  onChangeMeteredMode: (String) -> Unit = {},
) {
  val actions = LocalHostActions.current
  val context = LocalContext.current
  val settings by AndroidHostCoordinator.settings.collectAsStateWithLifecycle()
  val uiState by AndroidHostCoordinator.uiState.collectAsStateWithLifecycle()
  val status = hostStatusOf(uiState, settings.deviceName)
  val hostResScreen = remember(context) { DeviceDisplayResolver.detectRawPhysicalResolution(context) }
  val resMode = remember(settings.resolutionMode) {
    AndroidResolutionPolicy.resolveEffectiveOptionMode(
      storedMode = settings.resolutionMode,
      hostScreenWidth = hostResScreen.first,
      hostScreenHeight = hostResScreen.second,
      forHostDevice = true,
    )
  }

  IosPage(
    title = "本机被控",
    onBack = onBack,
    trailing = {
      IosStatusPill(
        text = status.label,
        color = status.color,
        filled = false,
        showDot = true,
      )
    },
  ) {
    IosCard {
      Column(
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            Box(
              modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(status.color),
            )
            Text(
              text = "被控服务",
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
              color = Ios.secondaryLabel(),
            )
          }
          Text(
            text = status.label,
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
            color = TextPrimary,
          )
          Text(
            text = status.detail,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 15.sp, lineHeight = 20.sp),
            color = Ios.secondaryLabel(),
          )
        }

        if (uiState.streaming && uiState.streamWidth > 0) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IosStatusPill(
              text = uiState.videoCodecLabel.ifBlank { "H.264" },
              color = Ios.tint(),
              showDot = false,
            )
            IosStatusPill(
              text = "${uiState.streamWidth}×${uiState.streamHeight}",
              color = Ios.tint(),
              showDot = false,
            )
            if (uiState.audioCapturing) {
              IosStatusPill(text = "有声", color = Ios.green(), showDot = false)
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          when {
            uiState.hasMediaProjection -> {
              IosPrimaryButton(
                text = "停止共享",
                color = Ios.red(),
                onClick = { actions?.stopSharing?.invoke() },
              )
            }
            uiState.running || uiState.standbyActive -> {
              IosPrimaryButton(
                text = "提前开启录屏授权",
                enabled = !uiState.starting,
                onClick = { actions?.requestProjection?.invoke() },
              )
              Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
              ) {
                IosTextButton(
                  text = "关闭在线",
                  color = Ios.red(),
                  onClick = { actions?.stopOnline?.invoke() },
                )
              }
            }
            else -> {
              IosPrimaryButton(
                text = if (uiState.starting) "正在启动…" else "开启在线",
                enabled = !uiState.starting,
                onClick = { actions?.startOnline?.invoke() },
              )
              Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
              ) {
                IosTextButton(
                  text = "仅提前授权录屏",
                  onClick = { actions?.requestProjection?.invoke() },
                )
              }
            }
          }
        }
      }
    }

    if (uiState.lastError.isNotBlank()) {
      IosCard(color = Ios.red().copy(alpha = 0.10f)) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          IosIcon(IosGlyph.INFO, Ios.red(), Modifier.size(18.dp), strokeWidth = 1.8f)
          Text(
            text = uiState.lastError,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = Ios.red(),
            modifier = Modifier.weight(1f),
          )
          IosTextButton(text = "知道了", color = Ios.red(), onClick = { AndroidHostCoordinator.clearError() })
        }
      }
    }

    if (uiState.autoDegradedFromControl) {
      IosCard(color = Ios.orange().copy(alpha = 0.10f)) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          IosIcon(IosGlyph.SHIELD, Ios.orange(), Modifier.size(18.dp), strokeWidth = 1.8f)
          Text(
            text = if (uiState.accessibilityNeedsRestart) {
              "无障碍服务已失效，当前自动降级为「仅共享」"
            } else {
              "无障碍未开启，当前自动降级为「仅共享」"
            },
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = Ios.orange(),
            modifier = Modifier.weight(1f),
          )
          IosTextButton(text = "处理", color = Ios.orange(), onClick = onOpenPermissions)
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("远程控制")
      IosCard {
        IosRow(
          title = "控制模式",
          subtitle = if (settings.mode == AndroidHostMode.REMOTE_CONTROL) "允许控制端点击、滑动与输入" else "只共享画面并显示指点",
          value = uiState.effectiveMode.label,
          showChevron = true,
          onClick = onOpenControlMode,
        )
        IosSeparator(startInset = 16.dp)
        IosRow(
          title = "画质上限",
          subtitle = "超出则等比缩放",
          value = AndroidResolutionPolicy.formatSummaryLabel(
            mode = resMode,
            hostScreenWidth = hostResScreen.first,
            hostScreenHeight = hostResScreen.second,
          ).substringBefore(" ("),
          showChevron = true,
          onClick = onOpenResolution,
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("共享")
      IosCard {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          IosSwitchRow(
            title = "同步系统声音",
            subtitle = if (uiState.audioPermissionGranted) "把本机媒体音频一起发送" else "需要录音权限才能采集声音",
            checked = settings.audioEnabled,
            onCheckedChange = { enabled ->
              AndroidHostCoordinator.updateSettings(context) { it.copy(audioEnabled = enabled) }
              if (enabled && !uiState.audioPermissionGranted) actions?.requestAudio?.invoke()
            },
          )
          if (settings.audioEnabled && !uiState.audioPermissionGranted) {
            IosRow(
              title = "授予录音权限",
              glyph = IosGlyph.MIC,
              glyphTint = Ios.orange(),
              showChevron = true,
              onClick = { actions?.requestAudio?.invoke() },
            )
          }
          IosSeparator(startInset = 16.dp)
        }
        IosSwitchRow(
          title = "断开后保留录屏权限",
          subtitle = "控制端可直接重连，不再弹系统录屏确认",
          checked = settings.keepStandby,
          onCheckedChange = { enabled ->
            AndroidHostCoordinator.updateSettings(context) { it.copy(keepStandby = enabled) }
          },
        )
        IosSeparator(startInset = 16.dp)
        IosSwitchRow(
          title = "自动发现虚拟组网",
          subtitle = "识别 EasyTier / WireGuard / Tailscale 网卡并直连探测",
          checked = overlayDiscoveryEnabled,
          onCheckedChange = onToggleOverlayDiscovery,
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("网络策略")
      IosCard {
        Column(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "流量计费模式",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
            color = TextPrimary,
          )
          Text(
            text = "检测到蜂窝流量或计费热点时限制后台预热扫端口与强力打洞速率",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = Ios.secondaryLabel(),
          )
          val meteredOptions = listOf("auto", "on", "off")
          IosSegmented(
            items = listOf("自动识别", "始终开启", "关闭"),
            selectedIndex = meteredOptions.indexOf(meteredMode).coerceAtLeast(0),
            onSelect = { idx -> onChangeMeteredMode(meteredOptions[idx]) },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("本机")
      IosCard {
        IosRow(
          title = "本机信息",
          subtitle = "名称、证书指纹与局域网端口",
          glyph = IosGlyph.MONITOR,
          showChevron = true,
          onClick = onOpenInfo,
        )
        IosSeparator(startInset = 58.dp)
        IosRow(
          title = "房间与密钥",
          subtitle = "直连房间标识与密钥",
          glyph = IosGlyph.KEYBOARD,
          glyphTint = Color(0xFF5856D6),
          showChevron = true,
          onClick = onOpenRoomKey,
        )
      }
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Permissions page                                                                           */
/* ------------------------------------------------------------------------------------------ */

@Composable
fun IosPermissionPage(onBack: () -> Unit, onOpenOverlaySettings: () -> Unit) {
  val actions = LocalHostActions.current
  val uiState by AndroidHostCoordinator.uiState.collectAsStateWithLifecycle()
  val summary = remember(
    uiState.accessibilityReady,
    uiState.overlayReady,
    uiState.notificationsEnabled,
    uiState.writeSettingsGranted,
    uiState.storageAllFilesGranted,
    uiState.imeEnabled,
    uiState.imeSelected,
  ) { summarizeAndroidHostPermissions(uiState) }
  var showGuide by remember { mutableStateOf(false) }
  val allReady = summary.grantedCount == summary.totalCount

  IosPage(title = "系统权限", onBack = onBack) {
    IosCard {
      Column(
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "${summary.grantedCount}",
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
            color = if (allReady) Ios.green() else Ios.orange(),
          )
          Text(
            text = "/ ${summary.totalCount} 已授权",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
            color = Ios.secondaryLabel(),
            modifier = Modifier.padding(bottom = 4.dp),
          )
        }
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
            .background(Ios.fill()),
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth(summary.grantedCount.toFloat() / summary.totalCount.coerceAtLeast(1))
              .height(6.dp)
              .clip(RoundedCornerShape(50))
              .background(if (allReady) Ios.green() else Ios.orange()),
          )
        }
        Text(
          text = if (allReady) "全部权限已就绪，可被远程控制。" else summary.summaryLine,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
          color = Ios.secondaryLabel(),
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("本机被控所需")
      IosCard {
        PermissionRow(
          title = "无障碍服务",
          subtitle = when {
            uiState.accessibilityReady -> "用于远程注入点击、滑动与全键盘按键"
            uiState.accessibilityNeedsRestart -> "开关已打开但系统已断开，请关闭后重开"
            else -> "远程操作本机必须开启"
          },
          granted = uiState.accessibilityReady,
          statusLabel = when {
            uiState.accessibilityReady -> "已开启"
            uiState.accessibilityNeedsRestart -> "已失效"
            else -> "未开启"
          },
          required = true,
          onClick = { showGuide = true },
        )
        IosSeparator(startInset = 16.dp)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
          PermissionRow(
            title = "后台不受限制",
            subtitle = "避免系统省电策略强杀，导致在线状态掉线",
            granted = uiState.batteryOptimizationIgnored,
            onClick = { actions?.openBatteryOptimization?.invoke() },
          )
          IosSeparator(startInset = 16.dp)
        }
        PermissionRow(
          title = "通知权限",
          subtitle = "后台在线时在通知栏显示状态与断开按钮",
          granted = uiState.notificationsEnabled,
          onClick = { actions?.requestNotifications?.invoke(true) },
        )
        IosSeparator(startInset = 16.dp)
        PermissionRow(
          title = "悬浮窗权限",
          subtitle = "显示被控指示器与远程指点标记",
          granted = uiState.overlayReady,
          onClick = onOpenOverlaySettings,
        )
        IosSeparator(startInset = 16.dp)
        PermissionRow(
          title = "LDQ 远程输入法",
          subtitle = when {
            uiState.imeSelected -> "正在使用，断开后自动恢复原输入法"
            uiState.imeEnabled -> "已启用，在微信等应用内切换后即可打字"
            else -> "微信等屏蔽无障碍输入的应用内打字"
          },
          granted = uiState.imeSelected,
          statusLabel = when {
            uiState.imeSelected -> "使用中"
            uiState.imeEnabled -> "已启用"
            else -> "未启用"
          },
          onClick = { actions?.openIme?.invoke() },
        )
        IosSeparator(startInset = 16.dp)
        PermissionRow(
          title = "亮度修改权限",
          subtitle = "远控时一键降低亮度，断开后自动恢复",
          granted = uiState.writeSettingsGranted,
          onClick = { actions?.openWriteSettings?.invoke() },
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          IosSeparator(startInset = 16.dp)
          PermissionRow(
            title = "全部文件访问",
            subtitle = "完整互传文件并同步壁纸缩略图",
            granted = uiState.storageAllFilesGranted,
            onClick = { actions?.openAllFiles?.invoke() },
          )
        }
      }
    }

    Text(
      text = "这些权限仅用于本机被控与远程协助，不会收集或上传任何屏幕内容。",
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
      color = Ios.tertiaryLabel(),
      modifier = Modifier.padding(horizontal = 4.dp),
    )
  }

  if (showGuide) {
    AccessibilityPermissionGuideDialog(
      onOpenAccessibilitySettings = { actions?.openAccessibility?.invoke() },
      onOpenAppDetailsSettings = {},
      onDismiss = { showGuide = false },
      serviceNeedsRestart = uiState.accessibilityNeedsRestart,
    )
  }
}

@Composable
private fun PermissionRow(
  title: String,
  subtitle: String,
  granted: Boolean,
  onClick: () -> Unit,
  statusLabel: String = if (granted) "已开启" else "未开启",
  required: Boolean = false,
) {
  val color = if (granted) Ios.green() else Ios.orange()
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .iosClickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (required && !granted) {
          Text(
            text = "必需",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = Ios.orange(),
            modifier = Modifier
              .clip(RoundedCornerShape(50))
              .background(Ios.orange().copy(alpha = 0.12f))
              .padding(horizontal = 6.dp, vertical = 1.dp),
          )
        }
      }
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
        color = Ios.tertiaryLabel(),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Text(
        text = statusLabel,
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
        color = color,
        maxLines = 1,
      )
      IosIcon(
        IosGlyph.CHEVRON_RIGHT,
        Ios.tertiaryLabel().copy(alpha = 0.55f),
        Modifier.size(13.dp),
        strokeWidth = 2.4f,
      )
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Control mode & resolution pages                                                            */
/* ------------------------------------------------------------------------------------------ */

@Composable
fun IosControlModePage(onBack: () -> Unit) {
  val context = LocalContext.current
  val settings by AndroidHostCoordinator.settings.collectAsStateWithLifecycle()

  val options = listOf(
    Triple(AndroidHostMode.REMOTE_CONTROL, "远程控制", "允许控制端点击、滑动、输入文字，并支持全键盘按键"),
    Triple(AndroidHostMode.VIEW_AND_GUIDE, "仅共享", "只传输屏幕画面，在画面上显示控制端的指点标记"),
  )

  IosPage(title = "控制模式", onBack = onBack) {
    IosCard {
      options.forEachIndexed { index, option ->
        if (index > 0) IosSeparator(startInset = 56.dp)
        SelectableRow(
          title = option.second,
          subtitle = option.third,
          selected = settings.mode == option.first,
          onClick = {
            AndroidHostCoordinator.updateSettings(context) { it.copy(mode = option.first) }
          },
        )
      }
    }

    Text(
      text = "远程控制需要无障碍服务；若无障碍未开启或已失效，系统会自动降级为「仅共享」，开启无障碍后自动恢复。",
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
      color = Ios.tertiaryLabel(),
      modifier = Modifier.padding(horizontal = 4.dp),
    )
  }
}

@Composable
fun IosResolutionPage(onBack: () -> Unit) {
  val context = LocalContext.current
  val settings by AndroidHostCoordinator.settings.collectAsStateWithLifecycle()
  val raw = remember { DeviceDisplayResolver.detectRawPhysicalResolution(context) }
  val options = remember(raw) {
    AndroidResolutionPolicy.buildOptions(
      hostScreenWidth = raw.first,
      hostScreenHeight = raw.second,
      forHostDevice = true,
    )
  }
  val effective = remember(settings.resolutionMode, raw) {
    AndroidResolutionPolicy.resolveEffectiveOptionMode(
      storedMode = settings.resolutionMode,
      hostScreenWidth = raw.first,
      hostScreenHeight = raw.second,
      forHostDevice = true,
    )
  }
  val summary = AndroidResolutionPolicy.formatSummaryLabel(
    mode = effective,
    hostScreenWidth = raw.first,
    hostScreenHeight = raw.second,
  )

  IosPage(title = "画质上限", onBack = onBack) {
    IosCard {
      options.forEachIndexed { index, option ->
        if (index > 0) IosSeparator(startInset = 16.dp)
        SelectableRow(
          title = option.label,
          subtitle = if (option.mode == AndroidResolutionPolicy.MODE_NATIVE) "本机原始分辨率" else null,
          selected = effective == option.mode,
          onClick = {
            AndroidHostCoordinator.updateSettings(context) { cur ->
              val nextEdge = AndroidResolutionPolicy.longEdgeCapForMode(option.mode)
                .takeIf { it in 720..3840 } ?: 3840
              cur.copy(resolutionMode = option.mode, maxLongEdge = nextEdge)
            }
          },
        )
      }
    }

    Text(
      text = if (effective == AndroidResolutionPolicy.MODE_NATIVE) {
        "不限制输出上限，最高可达 $summary。"
      } else {
        "当前最高允许输出 $summary；控制端请求更高分辨率时会按此上限缩放。"
      },
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
      color = Ios.tertiaryLabel(),
      modifier = Modifier.padding(horizontal = 4.dp),
    )
  }
}

@Composable
private fun SelectableRow(
  title: String,
  subtitle: String?,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .iosClickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 13.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
        color = TextPrimary,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
          color = Ios.tertiaryLabel(),
        )
      }
    }
    if (selected) {
      IosIcon(IosGlyph.CHECK, Ios.tint(), Modifier.size(19.dp), strokeWidth = 2.6f)
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Local host info & room / key pages                                                         */
/* ------------------------------------------------------------------------------------------ */

@Composable
fun IosHostInfoPage(onBack: () -> Unit) {
  val context = LocalContext.current
  val actions = LocalHostActions.current
  val settings by AndroidHostCoordinator.settings.collectAsStateWithLifecycle()
  val uiState by AndroidHostCoordinator.uiState.collectAsStateWithLifecycle()
  val fieldColors = minimalTextFieldColors()
  var nameDraft by remember(settings.deviceName) { mutableStateOf(settings.deviceName) }
  var saving by remember { mutableStateOf(false) }
  var copied by remember { mutableStateOf(false) }
  val shortFp = TunnelClientManager.shortFingerprint(uiState.fingerprint)

  LaunchedEffect(copied) {
    if (copied) {
      delay(1600L)
      copied = false
    }
  }

  IosPage(title = "本机信息", onBack = onBack) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("名称")
      IosCard {
        Column(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "客户端名称",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = Ios.secondaryLabel(),
          )
          TextField(
            value = nameDraft,
            onValueChange = { nameDraft = it.take(48) },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          Text(
            text = "显示在其他设备的列表与远程电脑上",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = Ios.tertiaryLabel(),
          )
        }
      }
    }

    IosPrimaryButton(
      text = if (saving) "正在保存…" else "保存名称",
      enabled = !saving,
      onClick = {
        val clean = nameDraft.trim().ifBlank { defaultAndroidHostDeviceName(context) }.take(48)
        nameDraft = clean
        saving = true
        AndroidHostCoordinator.saveHostConfig(
          context = context,
          deviceName = clean,
          room = uiState.room,
          token = uiState.hostToken,
        ) { result ->
          saving = false
          result.onSuccess { actions?.toast?.invoke("名称已保存") }
            .onFailure { actions?.toast?.invoke(it.message ?: "保存失败") }
        }
      },
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("安全")
      IosCard {
        Column(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "本机证书指纹",
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
            color = TextPrimary,
          )
          Text(
            text = shortFp.ifBlank { "生成中…" },
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontFamily = FontFamily.Monospace),
            color = Ios.secondaryLabel(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IosSeparator(startInset = 16.dp)
        IosRow(
          title = if (copied) "已复制完整指纹" else "复制完整指纹",
          glyph = IosGlyph.SHIELD,
          glyphTint = Ios.green(),
          showChevron = false,
          onClick = {
            if (uiState.fingerprint.isNotBlank()) {
              actions?.copy?.invoke("ldq-host-fingerprint", uiState.fingerprint)
              copied = true
            }
          },
        )
        if (uiState.lanPairPort > 0) {
          IosSeparator(startInset = 58.dp)
          IosRow(
            title = "局域网配对端口",
            glyph = IosGlyph.WIFI,
            glyphTint = Ios.tint(),
            value = uiState.lanPairPort.toString(),
          )
        }
      }
      Text(
        text = "扫码或配对时两端会自动锁定该指纹，防止中间人劫持。",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
        color = Ios.tertiaryLabel(),
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }
  }
}

@Composable
fun IosRoomKeyPage(onBack: () -> Unit) {
  val context = LocalContext.current
  val actions = LocalHostActions.current
  val uiState by AndroidHostCoordinator.uiState.collectAsStateWithLifecycle()
  val settings by AndroidHostCoordinator.settings.collectAsStateWithLifecycle()
  val fieldColors = minimalTextFieldColors()
  var roomDraft by remember(uiState.room) { mutableStateOf(uiState.room) }
  var tokenDraft by remember(uiState.hostToken) { mutableStateOf(uiState.hostToken) }
  var showToken by remember { mutableStateOf(false) }
  var saving by remember { mutableStateOf(false) }
  var copiedRoom by remember { mutableStateOf(false) }

  LaunchedEffect(copiedRoom) {
    if (copiedRoom) {
      delay(1600L)
      copiedRoom = false
    }
  }

  IosPage(title = "房间与密钥", onBack = onBack) {
    IosCard {
      Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "房间标识",
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
          color = Ios.secondaryLabel(),
        )
        TextField(
          value = roomDraft,
          onValueChange = { roomDraft = it.take(64) },
          singleLine = true,
          colors = fieldColors,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "留空则自动生成「设备名-指纹前缀」",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = Ios.tertiaryLabel(),
            modifier = Modifier.weight(1f),
          )
          IosTextButton(
            text = if (copiedRoom) "已复制" else "复制",
            onClick = {
              val value = roomDraft.trim().ifBlank { uiState.room }
              if (value.isNotBlank()) {
                actions?.copy?.invoke("ldq-host-room", value)
                copiedRoom = true
              }
            },
          )
        }
      }
    }

    IosCard {
      Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "房间密钥",
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
          color = Ios.secondaryLabel(),
        )
        TextField(
          value = tokenDraft,
          onValueChange = { tokenDraft = it.take(128) },
          singleLine = true,
          visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
          colors = fieldColors,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(2.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IosTextButton(text = if (showToken) "隐藏" else "显示", onClick = { showToken = !showToken })
          IosTextButton(
            text = "随机生成",
            onClick = {
              tokenDraft = TunnelClientManager.generateRandomHostTokenHex()
              showToken = true
            },
          )
          Spacer(modifier = Modifier.weight(1f))
          IosTextButton(
            text = "复制",
            onClick = {
              val value = tokenDraft.ifBlank { uiState.hostToken }
              if (value.isNotBlank()) actions?.copy?.invoke("ldq-host-token", value)
            },
          )
        }
        Text(
          text = "至少 12 位；留空保存会自动随机生成",
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
          color = Ios.tertiaryLabel(),
        )
      }
    }

    IosPrimaryButton(
      text = if (saving) "正在保存…" else "保存",
      enabled = !saving,
      onClick = {
        saving = true
        AndroidHostCoordinator.saveHostConfig(
          context = context,
          deviceName = settings.deviceName,
          room = roomDraft,
          token = tokenDraft,
        ) { result ->
          saving = false
          result.onSuccess { saved ->
            roomDraft = saved.room
            tokenDraft = saved.token
            actions?.toast?.invoke(if (uiState.running) "已保存，重新开启共享后生效" else "已保存")
          }.onFailure { actions?.toast?.invoke(it.message ?: "保存失败") }
        }
      },
    )

    Text(
      text = "房间与密钥用于控制端直连本机；修改后已配对的控制端需要重新输入。",
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
      color = Ios.tertiaryLabel(),
      modifier = Modifier.padding(horizontal = 4.dp),
    )
  }
}
