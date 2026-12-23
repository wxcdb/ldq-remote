package com.ldq.rdp.ui.ios

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.ldq.rdp.R
import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.tunnel.HostTrustedClient
import com.ldq.rdp.model.TransportMode
import com.ldq.rdp.model.normalizeHostOs
import com.ldq.rdp.tunnel.HostProbeStatus
import com.ldq.rdp.ui.home.ProfileSettingsSection
import com.ldq.rdp.ui.home.canOpenStandaloneFileTransfer
import com.ldq.rdp.ui.home.formatDeviceDetailResolutionAndFps
import com.ldq.rdp.ui.home.formatDeviceDetailProtocolAndTransport
import com.ldq.rdp.ui.home.formatDeviceDetailStatusLabel
import com.ldq.rdp.ui.session.RemoteSessionActivity
import androidx.compose.foundation.border
import com.ldq.rdp.ui.theme.LocalLdqPalette
import com.ldq.rdp.ui.theme.SurfaceBase
import com.ldq.rdp.ui.theme.TextMuted
import com.ldq.rdp.ui.theme.TextPrimary
import com.ldq.rdp.ui.theme.TextSecondary
import kotlinx.coroutines.delay

/**
 * iOS style device page. Replaces the old modal dialog: it is a full screen destination with a
 * sticky nav bar, a gradient hero card, a quick action strip, grouped info rows and shortcuts.
 */
@Composable
internal fun IosDeviceDetailPage(
  profile: ConnectionProfile,
  isLiveSession: Boolean,
  isProbing: Boolean,
  probeStatus: HostProbeStatus?,
  localFingerprint: String,
  kickingSessionId: String?,
  kickFeedbackMessage: String?,
  kickFeedbackIsError: Boolean,
  wallpaperBitmap: ImageBitmap?,
  wallpaperError: String?,
  matchedClient: HostTrustedClient? = null,
  onToggleAllowControlMe: ((Boolean) -> Unit)? = null,
  onBack: () -> Unit,
  onConnect: () -> Unit,
  onKickController: (String) -> Unit,
  onOpenSection: (ProfileSettingsSection) -> Unit,
  onOpenAdvanced: () -> Unit,
  onOpenFileTransfer: () -> Unit,
  onDelete: () -> Unit,
  onOpenTerminal: () -> Unit = {},
  onToggleAllowIdleAccessMe: ((Boolean) -> Unit)? = null,
  onToggleAllowIdleTerminalMe: ((Boolean) -> Unit)? = null,
  isStandalonePortForwardActive: Boolean = false,
  onOpenPortForward: (() -> Unit)? = null,
) {
  val isOnline = isLiveSession || (probeStatus?.online == true)
  val isProbed = isLiveSession || (probeStatus?.probed == true)
  val isOffline = isProbed && !isOnline
  val peerControlDenied = !isLiveSession && isOnline && (probeStatus?.controlDenied == true)
  val heroEnabled = isOnline && !peerControlDenied
  val isProbingNow = isProbing && !isLiveSession
  val hostOs = normalizeHostOs(probeStatus?.hostOs).ifBlank { normalizeHostOs(profile.hostOs) }
  val isPaired = profile.transportMode != TransportMode.DIRECT_TCP && profile.peerCertFingerprint.isNotBlank()
  val hasManualTunnel = profile.transportMode != TransportMode.DIRECT_TCP && profile.tunnelToken.isNotBlank()
  val displayName = profile.name.ifBlank {
    when (hostOs) {
      "darwin" -> "Mac 主机"
      "android" -> "Android 设备"
      else -> "Windows 主机"
    }
  }
  val statusLabel = if (!isOnline && isProbingNow) {
    "检测中"
  } else {
    formatDeviceDetailStatusLabel(
      profile = profile,
      isLiveSession = isLiveSession,
      isOnline = isOnline,
      isOffline = isOffline,
      isPaired = isPaired,
      hasManualTunnel = hasManualTunnel,
      probeStatus = probeStatus,
    )
  }
  val statusColor = when {
    peerControlDenied -> Ios.red()
    isOnline -> Ios.green()
    isProbingNow -> Ios.orange()
    isOffline -> Ios.tertiaryLabel()
    isPaired -> Ios.green()
    hasManualTunnel || profile.transportMode == TransportMode.DIRECT_TCP -> Ios.orange()
    else -> Ios.tertiaryLabel()
  }
  val (resolutionLabelRaw, resolutionValueRaw) = formatDeviceDetailResolutionAndFps(profile)
  // Reference page labels this row simply "分辨率" and spaces the multiplication sign.
  val resolutionLabel = if (resolutionLabelRaw == "目标分辨率") "分辨率" else resolutionLabelRaw
  val resolutionValue = resolutionValueRaw.replace("×", " × ")
  val connectionValue = formatDeviceDetailProtocolAndTransport(
    profile = profile,
    isOnline = isOnline,
    probeStatus = probeStatus,
  )
  val addressValue = if (profile.transportMode == TransportMode.DIRECT_TCP) {
    "${profile.host}:${profile.port}"
  } else {
    profile.tunnelServer.substringBefore(',').trim().ifBlank { "P2P 直连" }
  }
  val activeControllers = if (isOnline) {
    probeStatus?.activeControllers.orEmpty().filter { ctrl ->
      ctrl.clientFp.isBlank() || ctrl.clientFp != localFingerprint
    }
  } else {
    emptyList()
  }

  val appContext = androidx.compose.ui.platform.LocalContext.current
  var confirmDelete by remember { mutableStateOf(false) }
  var controlTimerNowMs by remember(profile.id) { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(activeControllers.size) {
    if (activeControllers.isNotEmpty()) {
      while (true) {
        controlTimerNowMs = System.currentTimeMillis()
        delay(1000L)
      }
    }
  }


  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(com.ldq.rdp.ui.theme.AppBackground)
      .statusBarsPadding(),
  ) {
    /* ---------------- nav bar: back · name ---------------- */
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(52.dp)
        .padding(start = 10.dp, end = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .iosClickable(onClick = onBack),
        contentAlignment = Alignment.Center,
      ) {
        IosIcon(IosGlyph.CHEVRON_LEFT, TextPrimary, Modifier.size(23.dp), strokeWidth = 2.6f)
      }

      Text(
        text = displayName,
        style = MaterialTheme.typography.titleLarge.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )

    }

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = Ios.gutter)
        .padding(top = 4.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      /* ---------------- hero + quick actions ---------------- */
      val fileTransferEnabled = heroEnabled && canOpenStandaloneFileTransfer(profile)
      val isTerminalHostSupported = hostOs.isBlank() || hostOs == "windows" || hostOs == "darwin"
      val idleTerminalAllowed = isLiveSession ||
        (isOnline && probeStatus?.controlDenied != true && probeStatus?.idleTerminalAllowed == true)
      val terminalEnabled = fileTransferEnabled && isTerminalHostSupported && idleTerminalAllowed
      IosCard(radius = Ios.cardRadiusLarge) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.72f)
            .heightIn(min = 200.dp, max = 265.dp)
            .iosClickable(enabled = heroEnabled, onClick = onConnect),
        ) {
          DuCoverArt(
            hostOs = hostOs,
            modifier = Modifier.fillMaxSize(),
            dimmed = !isOnline,
            showGlyph = wallpaperBitmap == null,
          )
          if (!isOnline) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF081011).copy(alpha = if (isProbingNow) 0.28f else 0.46f)),
            )
          }
          if (wallpaperBitmap != null) {
            Image(
              bitmap = wallpaperBitmap,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.10f)),
            )
          }
          // 底部渐变压暗，保证「进入桌面」在任意壁纸上都清晰可读。
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  0f to Color.Transparent,
                  0.48f to Color.Transparent,
                  1f to Color(0xFF081011).copy(alpha = 0.68f),
                ),
              ),
          )
          Row(
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .padding(bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = when {
                isLiveSession -> "回到桌面"
                peerControlDenied -> "对方未允许控制"
                isOnline -> "进入桌面"
                isProbingNow -> "正在检测…"
                else -> "设备离线"
              },
              style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp,
                shadow = androidx.compose.ui.graphics.Shadow(
                  color = Color.Black.copy(alpha = 0.55f),
                  offset = androidx.compose.ui.geometry.Offset(0f, 2f),
                  blurRadius = 8f,
                ),
              ),
              color = if (heroEnabled) Color.White else Color(0xFFEDF2E8).copy(alpha = 0.78f),
              maxLines = 1,
            )
            if (heroEnabled) {
              IosIcon(
                glyph = IosGlyph.CHEVRON_RIGHT,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.6f,
              )
            }
          }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IosQuickAction(ProfileSettingsSection.DISPLAY.tileLabel, IosGlyph.DISPLAY, Modifier.weight(1f)) {
              onOpenSection(ProfileSettingsSection.DISPLAY)
            }
            IosQuickActionDivider()
            IosQuickAction(ProfileSettingsSection.INPUT.tileLabel, IosGlyph.KEYBOARD, Modifier.weight(1f)) {
              onOpenSection(ProfileSettingsSection.INPUT)
            }
            IosQuickActionDivider()
            IosQuickAction(ProfileSettingsSection.SECURITY.tileLabel, IosGlyph.SHIELD, Modifier.weight(1f)) {
              onOpenSection(ProfileSettingsSection.SECURITY)
            }
          }
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(0.5.dp)
              .background(Ios.separator()),
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IosQuickAction(ProfileSettingsSection.NETWORK.tileLabel, IosGlyph.NETWORK, Modifier.weight(1f)) {
              onOpenSection(ProfileSettingsSection.NETWORK)
            }
            IosQuickActionDivider()
            IosQuickAction(
              label = "终端",
              glyph = IosGlyph.TERMINAL,
              enabled = terminalEnabled,
              modifier = Modifier.weight(1f),
              onClick = onOpenTerminal,
            )
            IosQuickActionDivider()
            IosQuickAction(
              label = "文件传输",
              glyph = IosGlyph.FOLDER,
              enabled = fileTransferEnabled,
              modifier = Modifier.weight(1f),
              onClick = onOpenFileTransfer,
            )
          }
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(0.5.dp)
              .background(Ios.separator()),
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IosQuickAction(
              label = "端口映射",
              glyph = IosGlyph.LINK,
              enabled = onOpenPortForward != null,
              modifier = Modifier.weight(1f),
              onClick = { onOpenPortForward?.invoke() },
            )
            IosQuickActionDivider()
            IosQuickAction(
              label = ProfileSettingsSection.P2P.tileLabel,
              glyph = IosGlyph.LINK,
              modifier = Modifier.weight(1f),
            ) {
              onOpenSection(ProfileSettingsSection.P2P)
            }
            IosQuickActionDivider()
            IosQuickAction(ProfileSettingsSection.MORE.tileLabel, IosGlyph.GRID, Modifier.weight(1f), onClick = onOpenAdvanced)
          }
        }
      }

      /* ---------------- device info ---------------- */
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IosGroupTitle("设备信息")
        IosCard {
          IosValueRow("地址", addressValue)
          IosSeparator(startInset = 16.dp)
          IosValueRow("用户名", profile.username.ifBlank { "—" })
          IosSeparator(startInset = 16.dp)
          IosValueRow(resolutionLabel, resolutionValue)
        }

      }

      /* ---------------- shortcuts ---------------- */
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IosGroupTitle("快捷方式")
        IosCard {
          IosRow(
            title = "添加到桌面",
            subtitle = "在桌面一键直达这台设备",
            glyph = IosGlyph.MONITOR_PLUS,
            showChevron = true,
            onClick = { pinDeviceShortcut(appContext, profile) },
          )

        }
      }

      /* ---------------- remote controllers ---------------- */
      if (activeControllers.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          IosSectionHeader("正在控制此设备", trailing = "${activeControllers.size} 台")
          IosCard {
            activeControllers.forEachIndexed { index, ctrl ->
              if (index > 0) IosSeparator(startInset = 16.dp)
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Ios.tint().copy(alpha = 0.12f)),
                  contentAlignment = Alignment.Center,
                ) {
                  IosIcon(IosGlyph.PEOPLE, Ios.tint(), Modifier.size(17.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = ctrl.deviceName.ifBlank { "未知控制端" },
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val minutes = ((controlTimerNowMs - ctrl.startedAtMs) / 60000L).coerceAtLeast(0L)
                  Text(
                    text = if (ctrl.startedAtMs > 0L) "已连接 ${minutes.coerceAtLeast(1)} 分钟" else "实时控制中",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = Ios.tertiaryLabel(),
                  )
                }
                IosTextButton(
                  text = if (kickingSessionId == ctrl.sessionId || kickingSessionId == "__ALL__") "断开中…" else "断开",
                  color = Ios.red(),
                  onClick = { onKickController(ctrl.sessionId) },
                )
              }
            }
            if (!kickFeedbackMessage.isNullOrBlank()) {
              IosSeparator(startInset = 16.dp)
              Text(
                text = kickFeedbackMessage,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = if (kickFeedbackIsError) Ios.red() else Ios.green(),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
              )
            }
          }
        }
      }

      /* ---------------- trust / permission ---------------- */
      if (matchedClient != null && onToggleAllowControlMe != null) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          IosSectionHeader("权限")
          IosCard {
            IosSwitchRow(
              title = "允许该设备控制本机",
              subtitle = if (matchedClient.controlDenied) {
                "已禁止：对方可以看到本机在线，但无法发起远控或文件传输"
              } else {
                "已允许：对方可以发起远程控制与文件传输"
              },
              checked = !matchedClient.controlDenied,
              onCheckedChange = onToggleAllowControlMe,
            )
            if (!matchedClient.controlDenied && onToggleAllowIdleAccessMe != null) {
              IosSeparator(startInset = 16.dp)
              IosSwitchRow(
                title = "未远控时允许查看文件或转发端口",
                subtitle = if (matchedClient.idleAccessDenied) {
                  "已禁止：仅在远控进行中才能访问本机"
                } else {
                  "已允许：未远控时也能访问文件与转发端口"
                },
                checked = !matchedClient.idleAccessDenied,
                onCheckedChange = onToggleAllowIdleAccessMe,
              )
              if (onToggleAllowIdleTerminalMe != null) {
                IosSeparator(startInset = 16.dp)
                IosSwitchRow(
                  title = "未远控时允许使用远程终端",
                  subtitle = if (matchedClient.idleTerminalAllowed) {
                    "已允许：对方可在未远控时打开终端"
                  } else {
                    "已禁止：仅在远控进行中才能打开终端"
                  },
                  checked = matchedClient.idleTerminalAllowed,
                  onCheckedChange = onToggleAllowIdleTerminalMe,
                )
              }
            }
          }
        }
      }

      if (wallpaperBitmap == null && !wallpaperError.isNullOrBlank()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Ios.orange().copy(alpha = 0.10f))
            .padding(horizontal = 14.dp, vertical = 11.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IosIcon(IosGlyph.INFO, Ios.orange(), Modifier.size(16.dp))
          Text(
            text = "壁纸同步失败：$wallpaperError。若连接已失效，请返回首页重新配对。",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp),
            color = Ios.orange(),
            modifier = Modifier.weight(1f),
          )
        }
      }

      /* ---------------- danger zone ---------------- */
      IosCard {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .iosClickable {
              if (confirmDelete) onDelete() else confirmDelete = true
            },
          contentAlignment = Alignment.Center,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = if (confirmDelete) "再次点击确认删除" else "删除设备",
              style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
              color = Ios.red(),
            )
            if (confirmDelete) {
              Text(
                text = "将同时解除配对并移除本机保存的密钥",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = Ios.tertiaryLabel(),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))
    }
  }
}

@Composable
private fun IosQuickAction(
  label: String,
  glyph: IosGlyph,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .then(if (enabled) Modifier.iosClickable(onClick = onClick) else Modifier)
      .padding(vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    IosIcon(
      glyph = glyph,
      tint = when {
        !enabled -> TextMuted.copy(alpha = 0.55f)
        LocalLdqPalette.current.isLight -> Color(0xFF1C1C1E)
        else -> Ios.tint()
      },
      modifier = Modifier.size(24.dp),
      strokeWidth = 2.2f,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp),
      color = if (enabled) TextPrimary else TextMuted.copy(alpha = 0.55f),
      maxLines = 1,
    )
  }
}

@Composable
private fun IosQuickActionDivider() {
  Box(
    modifier = Modifier
      .width(0.5.dp)
      .height(36.dp)
      .background(Ios.separator()),
  )
}

@Composable
private fun IosValueRow(label: String, value: String) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
      color = TextSecondary,
      modifier = Modifier.weight(1f),
      maxLines = 1,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
      color = TextPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/** Pins a launcher shortcut that jumps straight into the remote session of this device. */
private fun pinDeviceShortcut(context: Context, profile: ConnectionProfile) {
  runCatching {
    val intent = RemoteSessionActivity.createIntent(context, profile.id).apply {
      action = Intent.ACTION_VIEW
    }
    val shortcut = ShortcutInfoCompat.Builder(context, "device-${profile.id}")
      .setShortLabel(profile.name.ifBlank { "远程桌面" }.take(12))
      .setLongLabel("连接 ${profile.name.ifBlank { "远程桌面" }}")
      .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
      .setIntent(intent)
      .build()
    ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
  }
}
