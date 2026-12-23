package com.ldq.rdp.ui.ios

import androidx.compose.ui.platform.LocalContext
import com.ldq.rdp.rdp.SdCardRedirectSupport
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ldq.rdp.model.AndroidResolutionPolicy
import com.ldq.rdp.model.CodecMode
import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.model.DeviceDisplayResolver
import com.ldq.rdp.model.RelayPoolEntry
import com.ldq.rdp.model.isFreeP2PRelayEntry
import com.ldq.rdp.model.SessionProtocol
import com.ldq.rdp.model.TouchInputMode
import com.ldq.rdp.model.TransportMode
import com.ldq.rdp.ui.components.AccessibilityPermissionGuideDialog
import com.ldq.rdp.ui.components.shouldShowAccessibilityRestrictedSettingsGuide
import com.ldq.rdp.ui.home.ProfileEditorFormState
import com.ldq.rdp.ui.theme.AppBackground
import com.ldq.rdp.ui.theme.SurfaceBase
import com.ldq.rdp.ui.theme.TextMuted
import com.ldq.rdp.ui.theme.TextPrimary
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AddHostRoute {
  ROOT,
  CONNECTION,
  RELAYS,
  CREDENTIALS,
  DISPLAY,
  RESOLUTION,
  INPUT,
  SECURITY,
  MORE,
}

/**
 * "Add remote host" flow, rebuilt as an iOS style drill-down instead of one endless form.
 *
 * The root page only carries identity + four entry rows (connection, cloud nodes, credentials,
 * display, input, security, extras). Every technical knob lives on its own pushed page, so the
 * first screen answers "what am I adding and can I hit save yet" instead of scrolling ten screens.
 */
@Composable
fun IosAddHostFlow(
  initial: ConnectionProfile,
  resolutionPresets: List<DeviceDisplayResolver.ResolutionPreset>,
  relayPool: List<RelayPoolEntry>,
  defaultRelayIds: List<String>,
  accessibilityEnabled: Boolean = true,
  multiControlEnabled: Boolean = false,
  title: String = "添加远程主机",
  onOpenAccessibilitySettings: () -> Unit = {},
  onOpenAppDetailsSettings: () -> Unit = {},
  onOpenPoolSettings: () -> Unit,
  onDismiss: () -> Unit,
  onSave: (ConnectionProfile) -> Unit,
) {
  // Deliberately not keyed on `initial`: callers build a fresh template profile whose id is a
  // random UUID, so keying the remember on it would rebuild the form on every host recomposition
  // and wipe whatever the user just typed. The page's own composition lifetime owns the draft.
  val form = remember {
    ProfileEditorFormState(initial, relayPool, defaultRelayIds)
  }
  val stack = remember { mutableStateListOf<AddHostRoute>() }
  val route = stack.lastOrNull() ?: AddHostRoute.ROOT
  var showA11yGuide by remember { mutableStateOf(false) }

  val saveBlocker = form.saveBlocker()

  fun push(target: AddHostRoute) {
    stack.add(target)
  }

  fun pop() {
    if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
  }

  BackHandler {
    if (stack.isEmpty()) onDismiss() else pop()
  }

  LaunchedEffect(accessibilityEnabled) {
    if (accessibilityEnabled) showA11yGuide = false
  }

  val submit = {
    if (saveBlocker == null) onSave(form.buildSavedProfile())
  }

  when (route) {
    AddHostRoute.ROOT -> AddHostRootPage(
      form = form,
      title = title,
      saveBlocker = saveBlocker,
      onBack = onDismiss,
      onSave = submit,
      onNavigate = ::push,
    )

    AddHostRoute.CONNECTION -> AddHostConnectionPage(
      form = form,
      onBack = ::pop,
    )

    AddHostRoute.RELAYS -> AddHostRelayPage(
      form = form,
      relayPool = relayPool,
      onBack = ::pop,
      onOpenPoolSettings = {
        onDismiss()
        onOpenPoolSettings()
      },
    )

    AddHostRoute.CREDENTIALS -> AddHostCredentialsPage(
      form = form,
      onBack = ::pop,
    )

    AddHostRoute.DISPLAY -> AddHostDisplayPage(
      form = form,
      resolutionPresets = resolutionPresets,
      onBack = ::pop,
      onOpenResolution = { push(AddHostRoute.RESOLUTION) },
    )

    AddHostRoute.RESOLUTION -> AddHostResolutionPage(
      form = form,
      resolutionPresets = resolutionPresets,
      onBack = ::pop,
    )

    AddHostRoute.INPUT -> AddHostInputPage(
      form = form,
      accessibilityEnabled = accessibilityEnabled,
      multiControlEnabled = multiControlEnabled,
      onBack = ::pop,
      onOpenAccessibilitySettings = onOpenAccessibilitySettings,
      onShowA11yGuide = { showA11yGuide = true },
    )

    AddHostRoute.SECURITY -> AddHostSecurityPage(form = form, onBack = ::pop)

    AddHostRoute.MORE -> AddHostMorePage(form = form, onBack = ::pop)
  }

  if (showA11yGuide) {
    AccessibilityPermissionGuideDialog(
      onOpenAccessibilitySettings = onOpenAccessibilitySettings,
      onOpenAppDetailsSettings = onOpenAppDetailsSettings,
      onDismiss = { showA11yGuide = false },
    )
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Root                                                                                                                                  */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun AddHostRootPage(
  form: ProfileEditorFormState,
  title: String,
  saveBlocker: String?,
  onBack: () -> Unit,
  onSave: () -> Unit,
  onNavigate: (AddHostRoute) -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(AppBackground)
      .statusBarsPadding()
      .imePadding(),
  ) {
    IosNavBar(
      title = title,
      onBack = onBack,
      trailing = {
        IosTextButton(
          text = "保存",
          color = if (saveBlocker == null) Ios.tint() else Ios.tertiaryLabel(),
          onClick = { if (saveBlocker == null) onSave() },
        )
      },
    )

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = Ios.gutter)
        .padding(top = 14.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Text(
        text = "填写被控端信息后保存。配对过的设备会自动锁定证书，不必再手动填写凭据。",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
        color = Ios.tertiaryLabel(),
        modifier = Modifier.padding(horizontal = 4.dp),
      )

      IosCard {
        IosFieldRow(
          label = "名称",
          value = form.name,
          onValueChange = { form.name = it.take(48) },
          placeholder = "例如 办公室电脑",
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IosGroupLabel("连接")
        IosCard {
          IosRow(
            title = "连接方式",
            value = connectionSummary(form),
            showChevron = true,
            onClick = { onNavigate(AddHostRoute.CONNECTION) },
          )
          IosSeparator(16.dp)
          IosRow(
            title = "云节点",
            value = nodeSummary(form),
            showChevron = true,
            onClick = { onNavigate(AddHostRoute.RELAYS) },
          )
          IosSeparator(16.dp)
          IosRow(
            title = "配对凭据",
            value = credentialSummary(form),
            showChevron = true,
            onClick = { onNavigate(AddHostRoute.CREDENTIALS) },
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IosGroupLabel("画面与操作")
        IosCard {
          IosRow(
            title = "显示与画质",
            value = displaySummary(form),
            showChevron = true,
            onClick = { onNavigate(AddHostRoute.DISPLAY) },
          )
          IosSeparator(16.dp)
          IosRow(
            title = "键鼠与触控",
            value = inputSummary(form),
            showChevron = true,
            onClick = { onNavigate(AddHostRoute.INPUT) },
          )
          IosSeparator(16.dp)
          IosRow(
            title = "安全与隐私",
            value = securitySummary(form),
            showChevron = true,
            onClick = { onNavigate(AddHostRoute.SECURITY) },
          )
          IosSeparator(16.dp)
          IosRow(
            title = "更多设置",
            value = moreSummary(form),
            showChevron = true,
            onClick = { onNavigate(AddHostRoute.MORE) },
          )
        }
      }

      Text(
        text = "保存后可在设备详情页继续调整任意一项。",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp),
        color = Ios.tertiaryLabel(),
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }

    AddHostActionBar(
      blocker = saveBlocker,
      buttonText = "保存并添加",
      enabled = saveBlocker == null,
      onClick = onSave,
    )
  }
}

@Composable
private fun AddHostActionBar(
  blocker: String?,
  buttonText: String,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(0.5.dp)
        .background(Ios.separator()),
    )
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(SurfaceBase)
        .navigationBarsPadding()
        .padding(horizontal = Ios.gutter, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (!blocker.isNullOrBlank()) {
        Text(
          text = blocker,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp),
          color = Ios.orange(),
          modifier = Modifier.padding(horizontal = 4.dp),
        )
      }
      IosPrimaryButton(
        text = buttonText,
        enabled = enabled,
        onClick = onClick,
      )
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Sub page shell                                                                                                                                   */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun AddHostSubPage(
  title: String,
  onBack: () -> Unit,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(AppBackground)
      .statusBarsPadding()
      .navigationBarsPadding()
      .imePadding(),
  ) {
    IosNavBar(
      title = title,
      onBack = onBack,
      trailing = { IosTextButton(text = "完成", onClick = onBack) },
    )
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = Ios.gutter)
        .padding(top = 16.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
      content = content,
    )
  }
}

@Composable
private fun AddHostGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    IosGroupLabel(title)
    IosCard(content = content)
  }
}

@Composable
private fun AddHostFootnote(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp),
    color = Ios.tertiaryLabel(),
    modifier = Modifier.padding(horizontal = 4.dp),
  )
}

/* ------------------------------------------------------------------------------------------ */
/* Connection                                                                                                                                     */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun AddHostConnectionPage(
  form: ProfileEditorFormState,
  onBack: () -> Unit,
) {
  var revealPassword by remember { mutableStateOf(false) }
  AddHostSubPage(title = "连接方式", onBack = onBack) {
    AddHostGroup("会话模式") {
      SessionProtocol.entries.forEachIndexed { index, proto ->
        if (index > 0) IosSeparator(16.dp)
        IosChoiceRow(
          title = proto.displayName,
          subtitle = if (proto == SessionProtocol.DIRECT_STREAM) {
            "低延迟视频串流，支持虚拟屏、隐私屏与自动解锁"
          } else {
            "传统远程桌面协议，需要 Windows 账号密码登录"
          },
          selected = form.sessionProtocol == proto,
          enabled = !form.isStreamOnlyHost,
          onClick = {
            form.sessionProtocol = proto
            if (proto == SessionProtocol.DIRECT_STREAM &&
              form.transportMode == TransportMode.DIRECT_TCP
            ) {
              form.transportMode = TransportMode.P2P_FIRST
            }
          },
        )
      }
    }

    if (form.isStreamOnlyHost) {
      AddHostFootnote(
        if (form.isAndroidHost) {
          "Android 被控端仅支持原生低延迟串流，无法切到 RDP 桌面。"
        } else {
          "macOS 主机仅支持原生低延迟串流，无法切到 RDP 桌面。"
        },
      )
    }

    if (form.sessionProtocol == SessionProtocol.RDP) {
      AddHostGroup("Windows 账号") {
        IosFieldRow(
          label = "用户名",
          value = form.username,
          onValueChange = { form.username = it },
          placeholder = "Administrator",
        )
        IosSeparator(16.dp)
        IosFieldRow(
          label = "域",
          value = form.domain,
          onValueChange = { form.domain = it },
          placeholder = "可选",
        )
        IosSeparator(16.dp)
        IosInputRow(
          label = "密码",
          value = form.password,
          onValueChange = { form.password = it },
          placeholder = "登录密码",
          password = true,
          revealed = revealPassword,
          onToggleReveal = { revealPassword = !revealPassword },
        )
      }
      if (form.username.isBlank() || form.password.isBlank()) {
        AddHostFootnote("RDP 模式需填写 Windows 用户名与登录密码，否则 NLA 认证会被取消。")
      }
    }

    AddHostGroup("传输方式") {
      TransportMode.availableFor(form.sessionProtocol).forEachIndexed { index, mode ->
        if (index > 0) IosSeparator(16.dp)
        IosChoiceRow(
          title = mode.displayName,
          subtitle = when (mode) {
            TransportMode.P2P_FIRST -> "优先 UDP 打洞直连，失败时按需回落到中继"
            TransportMode.RELAY_ONLY -> "始终经云节点转发，适合严格 NAT 环境"
            TransportMode.DIRECT_TCP -> "同一局域网内直接连接被控端 RDP 端口"
          },
          selected = form.transportMode == mode,
          onClick = {
            form.transportMode = mode
            if (mode == TransportMode.DIRECT_TCP && form.host.isBlank()) {
              form.host = form.initial.host
            }
          },
        )
      }
    }

    if (form.transportMode == TransportMode.P2P_FIRST) {
      AddHostGroup("打洞策略") {
        IosSwitchRow(
          title = "自动切换中继",
          subtitle = "直连质量劣化时自动切到更优的中继线路",
          checked = form.autoSwitchRelay,
          onCheckedChange = { form.autoSwitchRelay = it },
        )
        IosSeparator(16.dp)
        IosSwitchRow(
          title = "强力 P2P 打洞",
          subtitle = "常规打洞失败后检测 NAT 并升级多端口穿透",
          checked = form.aggressivePunch,
          onCheckedChange = { form.aggressivePunch = it },
        )
      }
    }

    if (form.transportMode == TransportMode.DIRECT_TCP) {
      AddHostGroup("被控端地址") {
        IosFieldRow(
          label = "地址",
          value = form.host,
          onValueChange = { form.host = it },
          placeholder = "192.168.1.10",
        )
        IosSeparator(16.dp)
        IosFieldRow(
          label = "端口",
          value = form.portText,
          onValueChange = { form.portText = it.filter(Char::isDigit).take(5) },
          placeholder = "3389",
          keyboardType = KeyboardType.Number,
        )
      }
      AddHostFootnote("直连模式不经过 LDQ 云节点，仅适合两台设备在同一网络内。")
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Cloud nodes                                                                                                                                    */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun AddHostRelayPage(
  form: ProfileEditorFormState,
  relayPool: List<RelayPoolEntry>,
  onBack: () -> Unit,
  onOpenPoolSettings: () -> Unit,
) {
  AddHostSubPage(title = "云节点", onBack = onBack) {
    val direct = form.transportMode == TransportMode.DIRECT_TCP
    if (direct) {
      AddHostFootnote("当前为直连模式，云节点不参与连接。切换到 P2P 或中继模式后可在此选择节点。")
    } else if (relayPool.isEmpty()) {
      IosCard {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 22.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier = Modifier
              .size(50.dp)
              .clip(CircleShape)
              .background(Ios.tint().copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
          ) {
            IosIcon(IosGlyph.CLOUD, Ios.tint(), Modifier.size(24.dp), strokeWidth = 1.8f)
          }
          Text(
            text = "还没有云节点",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
            color = TextPrimary,
          )
          Text(
            text = "未选择节点时只能通过局域网发现设备。",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = Ios.tertiaryLabel(),
          )
          IosPrimaryButton(text = "去添加节点", height = 44.dp, onClick = onOpenPoolSettings)
        }
      }
    } else {
      AddHostGroup("可用节点") {
        val enabledSet = form.selectedPoolIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        relayPool.forEachIndexed { index, entry ->
          if (index > 0) IosSeparator(16.dp)
          val selected = entry.id in enabledSet
          val official = isFreeP2PRelayEntry(entry)
          IosCheckRow(
            title = entry.name.ifBlank { entry.addr },
            subtitle = if (official) "官方 · ${entry.addr}" else entry.addr,
            selected = selected,
            onClick = {
              val clean = form.selectedPoolIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
              form.selectedPoolIds = if (selected) {
                clean.filterNot { it == entry.id }
              } else {
                clean + entry.id
              }
            },
          )
        }
      }

      val count = form.selectedNodeCount()
      AddHostFootnote(
        when {
          form.effectiveTransport() == TransportMode.RELAY_ONLY && count == 0 ->
            "中继模式至少需要选择一个云节点。"
          count == 0 && form.tunnelToken.isNotBlank() ->
            "未选择云节点，保存后仅能通过局域网连接。"
          count == 0 ->
            "建议至少选择一个云节点，跨网连接需要它协助打洞。"
          else ->
            "已选择 $count 个节点。打洞成功时流量走 P2P 直连，失败才经节点转发。"
        },
      )

      IosCard {
        IosRow(
          title = "管理云节点",
          subtitle = "添加、编辑或删除节点",
          glyph = IosGlyph.CLOUD,
          showChevron = true,
          onClick = onOpenPoolSettings,
        )
      }
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Credentials                                                                                                                                    */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun AddHostCredentialsPage(
  form: ProfileEditorFormState,
  onBack: () -> Unit,
) {
  AddHostSubPage(title = "配对凭据", onBack = onBack) {
    AddHostGroup("房间") {
      IosFieldRow(
        label = "房间标识",
        value = form.tunnelRoom,
        onValueChange = { form.tunnelRoom = it.take(64) },
        placeholder = "win-pc",
      )
      IosSeparator(16.dp)
      IosFieldRow(
        label = "房间密钥",
        value = form.tunnelToken,
        onValueChange = { form.tunnelToken = it },
        placeholder = "留空自动获取",
        password = true,
      )
    }

    AddHostGroup("证书") {
      IosFieldRow(
        label = "证书指纹",
        value = form.peerCertFingerprint,
        onValueChange = { form.peerCertFingerprint = it },
        placeholder = "配对后自动锁定",
        monospace = true,
        trailing = if (form.peerCertFingerprint.isNotBlank()) {
          {
            IosTextButton(
              text = "清除",
              color = Ios.red(),
              onClick = { form.peerCertFingerprint = "" },
            )
          }
        } else {
          null
        },
      )
    }

    AddHostFootnote(
      if (form.peerCertFingerprint.isNotBlank()) {
        "已锁定对方证书指纹，连接时会校验，防止中间人替换被控端。"
      } else {
        "首次连接会自动记录并锁定对方证书指纹。手动填写后可跳过首次信任提示。"
      },
    )
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Display                                                                                                                                        */
/* ------------------------------------------------------------------------------------------ */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddHostDisplayPage(
  form: ProfileEditorFormState,
  resolutionPresets: List<DeviceDisplayResolver.ResolutionPreset>,
  onBack: () -> Unit,
  onOpenResolution: () -> Unit,
) {
  AddHostSubPage(title = "显示与画质", onBack = onBack) {
    AddHostGroup("画面") {
      IosRow(
        title = "分辨率",
        value = currentResolutionLabel(form, resolutionPresets),
        showChevron = true,
        onClick = onOpenResolution,
      )
    }
    AddHostFootnote(resolutionHint(form))

    if (form.sessionProtocol == SessionProtocol.DIRECT_STREAM) {
      AddHostGroup("目标帧率") {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ConnectionProfile.FPS_PRESETS.forEach { fps ->
              IosChip(
                text = "$fps fps",
                selected = form.streamFps == fps,
                onClick = { form.streamFps = fps },
              )
            }
          }
        }
      }
    } else {
      AddHostGroup("图形编码") {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            CodecMode.entries.forEach { mode ->
              IosChip(
                text = if (mode == CodecMode.AUTO) "自动" else mode.shortLabel,
                selected = form.codecMode == mode,
                onClick = { form.codecMode = mode },
              )
            }
          }
        }
      }
    }

    if (!form.isAndroidHost) {
      AddHostGroup("显示缩放") {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ConnectionProfile.UNIFIED_SCALE_PRESETS.forEach { preset ->
              IosChip(
                text = if (preset == 0) "跟随电脑" else "$preset%",
                selected = form.unifiedScalePercent == preset,
                onClick = { form.unifiedScalePercent = preset },
              )
            }
          }
        }
      }
    }

    AddHostGroup("目标码率") {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ConnectionProfile.BITRATE_PRESETS_MBPS.forEach { mbps ->
            IosChip(
              text = if (mbps == 0) "自动" else "${mbps} Mbps",
              selected = form.targetBitrateMbps == mbps,
              onClick = { form.targetBitrateMbps = mbps },
            )
          }
        }
        if (form.targetBitrateMbps > 0) {
          IosSlider(
            value = form.targetBitrateMbps.coerceIn(1, 100).toFloat(),
            valueRange = 1f..100f,
            onValueChange = { form.targetBitrateMbps = it.roundToInt().coerceIn(1, 100) },
          )
        }
      }
    }

    if (form.sessionProtocol == SessionProtocol.DIRECT_STREAM && !form.isAndroidHost) {
      AddHostGroup("虚拟显示器") {
        IosSwitchRow(
          title = "虚拟屏模式",
          subtitle = if (form.isMacOsHost) {
            "创建匹配比例的 HiDPI 虚拟桌面，不干扰物理屏"
          } else {
            "按本机比例创建虚拟屏，画面 1:1 填充"
          },
          checked = form.useVirtualDisplay,
          onCheckedChange = { form.useVirtualDisplay = it },
        )
      }
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Resolution                                                                                                                                     */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun AddHostResolutionPage(
  form: ProfileEditorFormState,
  resolutionPresets: List<DeviceDisplayResolver.ResolutionPreset>,
  onBack: () -> Unit,
) {
  AddHostSubPage(title = "分辨率", onBack = onBack) {
    if (form.isAndroidHost) {
      val options = remember(form.hostScreenWidth, form.hostScreenHeight) {
        AndroidResolutionPolicy.buildOptions(
          hostScreenWidth = form.hostScreenWidth,
          hostScreenHeight = form.hostScreenHeight,
          forHostDevice = false,
        )
      }
      val effectiveMode = remember(
        form.androidResolutionMode,
        form.hostScreenWidth,
        form.hostScreenHeight,
      ) {
        AndroidResolutionPolicy.resolveEffectiveOptionMode(
          storedMode = form.androidResolutionMode,
          hostScreenWidth = form.hostScreenWidth,
          hostScreenHeight = form.hostScreenHeight,
        )
      }
      AddHostGroup("按被控端屏幕") {
        options.forEachIndexed { index, option ->
          if (index > 0) IosSeparator(16.dp)
          IosChoiceRow(
            title = option.label,
            subtitle = if (option.mode == AndroidResolutionPolicy.MODE_AUTO) {
              "跟随本机窗口大小，不改变被控端"
            } else {
              null
            },
            selected = effectiveMode == option.mode,
            onClick = {
              form.androidResolutionMode = option.mode
              form.width = option.width
              form.height = option.height
            },
          )
        }
      }
      AddHostFootnote("被控端会根据上限等比缩放，不会拉伸画面。")
    } else {
      val native = resolutionPresets.filter { it.editorLabel.contains("原生") }
      val standard = resolutionPresets.filterNot { it.editorLabel.contains("原生") }

      if (native.isNotEmpty()) {
        AddHostGroup("本机比例") {
          native.forEachIndexed { index, preset ->
            if (index > 0) IosSeparator(16.dp)
            IosChoiceRow(
              title = preset.editorLabel,
              selected = form.width == preset.width && form.height == preset.height,
              onClick = {
                form.width = preset.width
                form.height = preset.height
              },
            )
          }
        }
        AddHostFootnote("等比缩放不改变画面比例，文字与图标不会变形。")
      }

      AddHostGroup("标准分辨率") {
        standard.forEachIndexed { index, preset ->
          if (index > 0) IosSeparator(16.dp)
          IosChoiceRow(
            title = preset.editorLabel,
            selected = form.width == preset.width && form.height == preset.height,
            onClick = {
              form.width = preset.width
              form.height = preset.height
            },
          )
        }
      }
      AddHostFootnote("目标分辨率高于被控端屏幕时，被控端会等比降采样。")
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Input                                                                                                                                          */
/* ------------------------------------------------------------------------------------------ */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddHostInputPage(
  form: ProfileEditorFormState,
  accessibilityEnabled: Boolean,
  multiControlEnabled: Boolean,
  onBack: () -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onShowA11yGuide: () -> Unit,
) {
  AddHostSubPage(title = "键鼠与触控", onBack = onBack) {
    val orderedModes = if (form.isAndroidHost) {
      listOf(TouchInputMode.DIRECT_TOUCH, TouchInputMode.FULLSCREEN_TOUCHPAD)
    } else {
      TouchInputMode.entries
    }
    AddHostGroup("触控手势") {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          orderedModes.forEach { mode ->
            IosChip(
              text = if (form.isAndroidHost) {
                if (mode == TouchInputMode.DIRECT_TOUCH) "原生触控" else "触控板"
              } else {
                mode.displayName
              },
              selected = form.touchInputMode == mode,
              onClick = { form.touchInputMode = mode },
            )
          }
        }
        Text(
          text = when {
            form.isAndroidHost && form.touchInputMode == TouchInputMode.DIRECT_TOUCH ->
              "单指单击 / 滑动惯性滚动 · 双指精确滚动 · 长按拖拽 · 三指键盘"
            form.touchInputMode == TouchInputMode.FULLSCREEN_TOUCHPAD ->
              "单指移动 · 轻触左键 · 双指右键 / 滚动 · 三指键盘 / 四指中键"
            else ->
              "指尖点击即左键，绝对定位到被控端光标"
          },
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
          color = Ios.tertiaryLabel(),
        )
      }
    }

    if (!form.isAndroidHost || form.touchInputMode == TouchInputMode.FULLSCREEN_TOUCHPAD) {
      val sensTenths = (form.mouseSensitivity * 10f).roundToInt().coerceIn(2, 25)
      AddHostGroup("指针") {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "移动灵敏度",
              style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
              color = TextPrimary,
            )
            Text(
              text = "${sensTenths / 10}.${sensTenths % 10}x",
              style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
              color = Ios.secondaryLabel(),
            )
          }
          IosSlider(
            value = form.mouseSensitivity,
            valueRange = 0.2f..2.5f,
            onValueChange = {
              form.mouseSensitivity = ((it * 10f).roundToInt() / 10f).coerceIn(0.2f, 2.5f)
            },
          )
        }
      }
    }

    IosCard {
      if (!form.isAndroidHost) {
        IosSwitchRow(
          title = "沉浸式鼠标",
          subtitle = "锁定光标，避免滑到边缘触发系统手势",
          checked = form.usePointerCapture,
          onCheckedChange = { form.usePointerCapture = it },
        )
        IosSeparator(16.dp)
      }
      IosSwitchRow(
        title = "全键盘按键拦截",
        subtitle = when {
          form.isAndroidHost -> "远控时接管外接键盘的 Esc、Win 等系统键"
          form.isMacOsHost -> "远控时接管 Cmd、Option+Tab 等组合键"
          else -> "远控时接管 Win、Alt+Tab 等组合键"
        },
        checked = form.interceptSystemKeys,
        onCheckedChange = { enabled ->
          form.interceptSystemKeys = enabled
          if (enabled && !accessibilityEnabled) {
            if (shouldShowAccessibilityRestrictedSettingsGuide(accessibilityEnabled = false)) {
              onShowA11yGuide()
            } else {
              onOpenAccessibilitySettings()
            }
          }
        },
      )
    }

    if (form.interceptSystemKeys && (!accessibilityEnabled || multiControlEnabled)) {
      IosCard {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          IosIcon(
            IosGlyph.SHIELD,
            Ios.orange(),
            Modifier.size(20.dp),
            strokeWidth = 1.9f,
          )
          Text(
            text = if (!accessibilityEnabled) {
              "系统无障碍服务未开启：点此查看开启与解除「受限设置」的引导，才能全局拦截快捷键。"
            } else {
              "检测到三星「多重控制」已开启，需关闭后再重开无障碍服务。"
            },
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = Ios.orange(),
            modifier = Modifier
              .weight(1f)
              .iosClickable(enabled = !accessibilityEnabled) {
                if (shouldShowAccessibilityRestrictedSettingsGuide(accessibilityEnabled = false)) {
                  onShowA11yGuide()
                } else {
                  onOpenAccessibilitySettings()
                }
              },
          )
        }
      }
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Security                                                                                                                                       */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun AddHostSecurityPage(
  form: ProfileEditorFormState,
  onBack: () -> Unit,
) {
  AddHostSubPage(title = "安全与隐私", onBack = onBack) {
    if (form.isAndroidHost) {
      AddHostGroup("由被控端控制") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          IosIcon(IosGlyph.ANDROID, Ios.green(), Modifier.size(20.dp), strokeWidth = 1.8f)
          Text(
            text = "Android 被控端的控制权限、仅共享模式与悬浮光圈，由对方本机的「本机被控服务」统一控制，这里无需设置。",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp),
            color = Ios.secondaryLabel(),
            modifier = Modifier.weight(1f),
          )
        }
      }
    } else if (form.sessionProtocol == SessionProtocol.DIRECT_STREAM) {
      AddHostGroup("连接时") {
        IosSwitchRow(
          title = "隐私屏",
          subtitle = if (form.isMacOsHost) {
            "黑屏遮罩覆盖 Mac 物理屏并锁住光标"
          } else {
            "熄灭被控电脑的物理显示器"
          },
          checked = form.privacyScreen && form.useVirtualDisplay,
          enabled = form.useVirtualDisplay,
          onCheckedChange = { form.privacyScreen = it },
        )
        IosSeparator(16.dp)
        IosSwitchRow(
          title = "自动解锁登录",
          subtitle = if (form.isMacOsHost) {
            "检测到锁屏时自动输入下方 Mac 密码"
          } else {
            "检测到锁屏时自动输入下方 PIN / 密码"
          },
          checked = form.autoUnlockWindows,
          onCheckedChange = { form.autoUnlockWindows = it },
        )
      }

      if (form.autoUnlockWindows) {
        IosCard {
          IosFieldRow(
            label = "解锁密码",
            value = form.unlockPassword,
            onValueChange = { form.unlockPassword = it },
            placeholder = if (form.isMacOsHost) "Mac 登录密码" else "锁屏 PIN / 密码",
            password = true,
          )
        }
        AddHostFootnote("密码只在加密隧道内发送，不写入被控端。留空则锁屏时需手动解锁。")
      }

      AddHostGroup("断开后") {
        IosSwitchRow(
          title = "自动锁屏",
          subtitle = if (form.isMacOsHost) {
            "主动断开或掉线后锁定 Mac"
          } else {
            "主动断开或掉线后恢复屏幕并锁定 Windows"
          },
          checked = form.lockOnDisconnect,
          onCheckedChange = { form.lockOnDisconnect = it },
        )
      }

      if (!form.useVirtualDisplay) {
        AddHostFootnote("开启「虚拟屏模式」后才能启用隐私屏。")
      }
    } else {
      AddHostGroup("传统 RDP 模式") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          IosIcon(IosGlyph.INFO, Ios.tertiaryLabel(), Modifier.size(20.dp), strokeWidth = 1.8f)
          Text(
            text = "隐私屏、自动解锁与断开锁屏仅在串流模式下可用。RDP 会话本身由 Windows 的登录策略控制。",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp),
            color = Ios.secondaryLabel(),
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* More                                                                                                                                           */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun AddHostMorePage(
  form: ProfileEditorFormState,
  onBack: () -> Unit,
) {
  val streamOnly = form.sessionProtocol == SessionProtocol.DIRECT_STREAM
  val context = LocalContext.current
  AddHostSubPage(title = "更多设置", onBack = onBack) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("声音与设备")
      IosCard {
        IosSwitchRow(
          title = "音频重定向",
          subtitle = "被控端静音，声音转发到本机播放",
          checked = form.redirectAudio,
          onCheckedChange = { form.redirectAudio = it },
        )
        IosSeparator(16.dp)
        IosSwitchRow(
          title = "麦克风重定向",
          subtitle = if (streamOnly) {
            "串流模式暂不支持手机麦克风上行"
          } else {
            "把手机麦克风作为主机的录音设备，连接时生效"
          },
          checked = form.redirectMicrophone && !streamOnly,
          enabled = !streamOnly,
          onCheckedChange = { form.redirectMicrophone = it },
        )
        IosSeparator(16.dp)
        IosSwitchRow(
          title = "摄像头重定向",
          subtitle = if (streamOnly) {
            "串流模式暂不支持手机摄像头上行"
          } else {
            "把手机摄像头作为主机的摄像头，连接时生效"
          },
          checked = form.redirectCamera && !streamOnly,
          enabled = !streamOnly,
          onCheckedChange = { form.redirectCamera = it },
        )
        IosSeparator(16.dp)
        IosSwitchRow(
          title = "SD 卡重定向",
          subtitle = if (streamOnly) {
            "串流模式暂不支持手机存储映射"
          } else {
            "把手机存储映射为被控端的 SDCard 磁盘，需授予「全部文件访问」"
          },
          checked = form.redirectSdCard && !streamOnly,
          enabled = !streamOnly,
          onCheckedChange = { enabled ->
            form.redirectSdCard = enabled
            if (enabled && !SdCardRedirectSupport.hasAllFilesAccess()) {
              SdCardRedirectSupport.requestAllFilesAccess(context)
            }
          },
        )
        IosSeparator(16.dp)
        IosSwitchRow(
          title = "失焦时静音",
          subtitle = if (streamOnly) {
            "仅聚焦或全屏的窗口出声"
          } else {
            "RDP 模式只能整体静音，无法按窗口控制"
          },
          checked = form.muteWhenUnfocused && streamOnly,
          enabled = streamOnly,
          onCheckedChange = { form.muteWhenUnfocused = it },
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("输入")
      IosCard {
        IosSwitchRow(
          title = "阻止被控端输入",
          subtitle = if (streamOnly) {
            "远控时不响应被控端的物理键鼠"
          } else {
            "RDP 模式登录后无法屏蔽本机键鼠"
          },
          checked = form.blockHostInput && streamOnly,
          enabled = streamOnly,
          onCheckedChange = { form.blockHostInput = it },
        )
      }
    }

    AddHostFootnote(
      if (streamOnly) {
        "这些选项只影响本次远控，连接后也可以在会话工具条里调整。"
      } else {
        "当前是 Windows RDP 桌面模式，带灰的选项切换为「串流模式」后可用。"
      },
    )
  }
}

private fun currentResolutionLabel(
  form: ProfileEditorFormState,
  presets: List<DeviceDisplayResolver.ResolutionPreset>,
): String {
  if (form.isAndroidHost) {
    val options = AndroidResolutionPolicy.buildOptions(
      hostScreenWidth = form.hostScreenWidth,
      hostScreenHeight = form.hostScreenHeight,
      forHostDevice = false,
    )
    val mode = AndroidResolutionPolicy.resolveEffectiveOptionMode(
      storedMode = form.androidResolutionMode,
      hostScreenWidth = form.hostScreenWidth,
      hostScreenHeight = form.hostScreenHeight,
    )
    return options.firstOrNull { it.mode == mode }?.label ?: "${form.width}×${form.height}"
  }
  val preset = presets.firstOrNull { it.width == form.width && it.height == form.height }
  return preset?.editorLabel?.substringBefore(" (") ?: "${form.width}×${form.height}"
}

private fun resolutionHint(form: ProfileEditorFormState): String =
  if (form.isAndroidHost) {
    "被控端按此上限等比输出画面"
  } else {
    "按被控端显卡能力输出，超出会等比降采样"
  }

/* ------------------------------------------------------------------------------------------ */
/* Building blocks                                                                                                                                */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun IosFieldRow(
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String = "",
  password: Boolean = false,
  monospace: Boolean = false,
  keyboardType: KeyboardType = KeyboardType.Text,
  enabled: Boolean = true,
  trailing: (@Composable () -> Unit)? = null,
) {
  val textStyle = MaterialTheme.typography.bodyLarge.copy(
    fontSize = if (monospace) 13.sp else 17.sp,
    color = if (enabled) TextPrimary else Ios.tertiaryLabel(),
    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
    textAlign = TextAlign.End,
  )
  // 聚焦后把本行滚到键盘上方，等 IME 动画收尾再补一次。
  val bringIntoView = remember { BringIntoViewRequester() }
  val scope = rememberCoroutineScope()
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .bringIntoViewRequester(bringIntoView)
      .heightIn(min = 48.dp)
      .padding(horizontal = 16.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
      color = if (enabled) TextPrimary else Ios.tertiaryLabel(),
      maxLines = 1,
      modifier = Modifier.width(80.dp),
    )
    BasicTextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = true,
      enabled = enabled,
      textStyle = textStyle,
      cursorBrush = SolidColor(Ios.tint()),
      keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
      visualTransformation = if (password) {
        PasswordVisualTransformation()
      } else {
        VisualTransformation.None
      },
      modifier = Modifier
        .weight(1f)
        .onFocusChanged { state ->
          if (state.isFocused) {
            scope.launch {
              bringIntoView.bringIntoView()
              delay(320)
              bringIntoView.bringIntoView()
            }
          }
        },
      decorationBox = { inner ->
        Box(
          modifier = Modifier.fillMaxWidth(),
          contentAlignment = Alignment.CenterEnd,
        ) {
          if (value.isEmpty() && placeholder.isNotEmpty()) {
            Text(
              text = placeholder,
              style = textStyle.copy(color = Ios.tertiaryLabel(), fontFamily = FontFamily.Default),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              textAlign = TextAlign.End,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          inner()
        }
      },
    )
    if (trailing != null) trailing()
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Summaries shown as row values                                                                                                     */
/* ------------------------------------------------------------------------------------------ */

private fun connectionSummary(form: ProfileEditorFormState): String {
  val proto = if (form.sessionProtocol == SessionProtocol.DIRECT_STREAM) "串流" else "RDP"
  val transport = when (form.transportMode) {
    TransportMode.P2P_FIRST -> "P2P 优先"
    TransportMode.RELAY_ONLY -> "仅中继"
    TransportMode.DIRECT_TCP -> "直连"
  }
  return "$proto · $transport"
}

private fun nodeSummary(form: ProfileEditorFormState): String {
  if (form.transportMode == TransportMode.DIRECT_TCP) return "不需要"
  val count = form.selectedNodeCount()
  return when {
    count > 0 -> "$count 个"
    form.hasLegacyFallbackRelay -> "已保存"
    else -> "未选择"
  }
}

private fun credentialSummary(form: ProfileEditorFormState): String = when {
  form.peerCertFingerprint.isNotBlank() -> "已绑定"
  form.tunnelToken.isNotBlank() -> "已填写"
  else -> "待填写"
}

private fun displaySummary(form: ProfileEditorFormState): String {
  val size = if (form.isAndroidHost && form.androidResolutionMode == AndroidResolutionPolicy.MODE_AUTO) {
    "自动"
  } else {
    "${form.width}×${form.height}"
  }
  val fps = if (form.sessionProtocol == SessionProtocol.DIRECT_STREAM) " · ${form.streamFps}fps" else ""
  return size + fps
}

private fun inputSummary(form: ProfileEditorFormState): String {
  val mode = if (form.touchInputMode == TouchInputMode.DIRECT_TOUCH) "触摸" else "触控板"
  val sens = (form.mouseSensitivity * 10f).roundToInt()
  return if (form.touchInputMode == TouchInputMode.DIRECT_TOUCH) {
    mode
  } else {
    "$mode · ${sens / 10}.${sens % 10}x"
  }
}

private fun securitySummary(form: ProfileEditorFormState): String {
  if (form.isAndroidHost) return "由被控端控制"
  if (form.sessionProtocol != SessionProtocol.DIRECT_STREAM) return "RDP 策略"
  val on = buildList {
    if (form.privacyScreen) add("隐私屏")
    if (form.autoUnlockWindows) add("自动解锁")
    if (form.lockOnDisconnect) add("断开锁屏")
  }
  return if (on.isEmpty()) "默认" else on.take(2).joinToString(" · ")
}

private fun moreSummary(form: ProfileEditorFormState): String {
  val on = buildList {
    if (form.redirectAudio) add("音频重定向")
    if (form.redirectMicrophone) add("麦克风")
    if (form.redirectCamera) add("摄像头")
    if (form.redirectSdCard && form.sessionProtocol != SessionProtocol.DIRECT_STREAM) add("SD 卡")
    if (form.muteWhenUnfocused) add("失焦静音")
    if (form.blockHostInput) add("阻止输入")
  }
  return if (on.isEmpty()) "默认" else on.take(2).joinToString(" · ")
}
