package com.ldq.rdp.ui.ios

import android.content.Context
import androidx.compose.ui.platform.LocalContext
import com.ldq.rdp.rdp.SdCardRedirectSupport
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ldq.rdp.model.AndroidResolutionPolicy
import com.ldq.rdp.model.CodecMode
import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.model.DeviceDisplayResolver
import com.ldq.rdp.model.IdlePrewarmMode
import com.ldq.rdp.model.PunchStrength
import com.ldq.rdp.model.RelayPoolEntry
import com.ldq.rdp.model.isFreeP2PRelayEntry
import com.ldq.rdp.model.SessionProtocol
import com.ldq.rdp.model.TouchInputMode
import com.ldq.rdp.model.TransportMode
import com.ldq.rdp.model.expandRelayPoolIds
import com.ldq.rdp.input.PreferredScreenKeyboard
import com.ldq.rdp.ui.home.ProfileEditorFormState
import com.ldq.rdp.model.buildVideoEncoderOptions
import com.ldq.rdp.model.resolveVideoEncoderSubtitle
import com.ldq.rdp.ui.home.ProfileSettingsSection
import com.ldq.rdp.ui.components.shouldShowAccessibilityRestrictedSettingsGuide
import com.ldq.rdp.ui.security.DeviceConnectAuthGate
import com.ldq.rdp.ui.theme.AppBackground
import com.ldq.rdp.ui.theme.SurfaceBase
import com.ldq.rdp.ui.theme.TextPrimary
import kotlin.math.roundToInt

/**
 * iOS restyle of the per-device section editors ("网络与线路", "显示与画质", ...).
 *
 * The old page was a Material dialog capped at 500dp with floating-label fields, chip rows and a
 * "取消 / 保存" footer. It is now a full page: grouped inset cards, one primary action and the same
 * drill-down language as the rest of the app.
 */
@Composable
internal fun IosSectionEditorPage(
  title: String,
  section: ProfileSettingsSection,
  form: ProfileEditorFormState,
  resolutionPresets: List<DeviceDisplayResolver.ResolutionPreset>,
  relayPool: List<RelayPoolEntry>,
  accessibilityEnabled: Boolean,
  multiControlEnabled: Boolean,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenPoolSettings: () -> Unit,
  onRequireAuthChangedImmediately: ((Boolean) -> Unit)? = null,
  onDismissForSubAction: () -> Unit,
  onShowA11yGuide: () -> Unit,
  onDismiss: () -> Unit,
  onSave: (ConnectionProfile) -> Unit,
) {
  val blocker = if (section == ProfileSettingsSection.NETWORK) form.saveBlocker() else null
  BackHandler { onDismiss() }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(AppBackground)
      .statusBarsPadding()
      .navigationBarsPadding()
      .imePadding(),
  ) {
    IosNavBar(title = title, onBack = onDismiss)

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = Ios.gutter)
        .padding(top = 16.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      when (section) {
        ProfileSettingsSection.DISPLAY -> DisplaySection(form, resolutionPresets)
        ProfileSettingsSection.INPUT -> InputSection(
          form = form,
          accessibilityEnabled = accessibilityEnabled,
          multiControlEnabled = multiControlEnabled,
          onOpenAccessibilitySettings = onOpenAccessibilitySettings,
          onShowA11yGuide = onShowA11yGuide,
        )
        ProfileSettingsSection.SECURITY -> SecuritySection(
          form = form,
          onRequireAuthChangedImmediately = onRequireAuthChangedImmediately,
        )
        ProfileSettingsSection.NETWORK -> NetworkSection(
          form = form,
          relayPool = relayPool,
          onDismissForSubAction = onDismissForSubAction,
          onOpenPoolSettings = onOpenPoolSettings,
        )
        ProfileSettingsSection.P2P -> P2PSection(form)
        ProfileSettingsSection.MORE -> MoreSection(form)
      }
    }

    SectionActionBar(
      blocker = blocker,
      enabled = blocker == null,
      onSave = { onSave(form.buildSavedProfile()) },
    )
  }
}

@Composable
private fun SectionActionBar(blocker: String?, enabled: Boolean, onSave: () -> Unit) {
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
      IosPrimaryButton(text = "保存", enabled = enabled, onClick = onSave)
    }
  }
}

@Composable
private fun SectionGroup(title: String, trailing: String? = null, content: @Composable ColumnScope.() -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    IosGroupLabel(title, trailing)
    IosCard(content = content)
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Display                                                                                                                                        */
/* ------------------------------------------------------------------------------------------ */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DisplaySection(
  form: ProfileEditorFormState,
  presets: List<DeviceDisplayResolver.ResolutionPreset>,
) {
  val (encoderOptions, selectedEncoder) = remember(form.hostVideoEncoders, form.videoEncoder) {
    buildVideoEncoderOptions(form.hostVideoEncoders, form.videoEncoder)
  }
  if (form.isAndroidHost) {
    val options = remember(form.hostScreenWidth, form.hostScreenHeight) {
      AndroidResolutionPolicy.buildOptions(
        hostScreenWidth = form.hostScreenWidth,
        hostScreenHeight = form.hostScreenHeight,
        forHostDevice = false,
      )
    }
    val mode = remember(form.androidResolutionMode, form.hostScreenWidth, form.hostScreenHeight) {
      AndroidResolutionPolicy.resolveEffectiveOptionMode(
        storedMode = form.androidResolutionMode,
        hostScreenWidth = form.hostScreenWidth,
        hostScreenHeight = form.hostScreenHeight,
      )
    }
    SectionGroup("分辨率") {
      options.forEachIndexed { index, option ->
        if (index > 0) IosSeparator(16.dp)
        IosChoiceRow(
          title = option.label,
          subtitle = if (option.mode == AndroidResolutionPolicy.MODE_AUTO) "跟随本机窗口" else null,
          selected = mode == option.mode,
          onClick = {
            form.androidResolutionMode = option.mode
            form.width = option.width
            form.height = option.height
          },
        )
      }
    }
  } else {
    val matched = presets.any { it.width == form.width && it.height == form.height }
    SectionGroup("分辨率") {
      if (!matched) {
        IosChoiceRow(
          title = "自定义 ${form.width}×${form.height}",
          selected = true,
          onClick = {},
        )
        IosSeparator(16.dp)
      }
      presets.forEachIndexed { index, preset ->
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
  }

  if (form.sessionProtocol == SessionProtocol.DIRECT_STREAM) {
    SectionGroup("目标帧率") {
      ChipRow {
        ConnectionProfile.FPS_PRESETS.forEach { fps ->
          IosChip(
            text = "$fps fps",
            selected = form.streamFps == fps,
            onClick = { form.streamFps = fps },
          )
        }
      }
    }
  } else {
    SectionGroup("图形编码") {
      ChipRow {
        CodecMode.entries.forEach { codec ->
          IosChip(
            text = if (codec == CodecMode.AUTO) "自动" else codec.shortLabel,
            selected = form.codecMode == codec,
            onClick = { form.codecMode = codec },
          )
        }
      }
    }
  }

  if (!form.isAndroidHost) {
    SectionGroup("显示缩放") {
      ChipRow {
        ConnectionProfile.UNIFIED_SCALE_PRESETS.forEach { preset ->
          IosChip(
            text = if (preset == 0) "默认" else "$preset%",
            selected = form.unifiedScalePercent == preset,
            onClick = { form.unifiedScalePercent = preset },
          )
        }
      }
    }
  }

  SectionGroup(
    title = "目标码率",
    trailing = if (form.targetBitrateMbps <= 0) "自动" else "${form.targetBitrateMbps} Mbps",
  ) {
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

  if (form.sessionProtocol == SessionProtocol.DIRECT_STREAM) {
    SectionGroup("串流编码") {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "编码格式",
          style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
          color = TextPrimary,
        )
        IosSegmented(
          items = listOf("HEVC 优先", "H.264"),
          selectedIndex = if (form.preferHevc) 0 else 1,
          onSelect = { idx -> form.preferHevc = idx == 0 },
        )
      }
      if (form.initial.isWindowsHost) {
        IosSeparator(16.dp)
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "编码设备",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            color = TextPrimary,
          )
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            encoderOptions.forEach { option ->
              IosChip(
                text = option.label,
                selected = selectedEncoder == option.id && option.enabled,
                onClick = if (option.enabled) ({ form.videoEncoder = option.id }) else null,
              )
            }
          }
          Text(
            text = resolveVideoEncoderSubtitle(
              caps = form.hostVideoEncoders,
              selectedEncoder = selectedEncoder,
              activeEncoderName = "",
              activeCodec = "",
            ),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
            color = Ios.secondaryLabel(),
          )
        }
      }
    }
  }

  if (form.sessionProtocol == SessionProtocol.DIRECT_STREAM && !form.isAndroidHost) {
    IosCard {
      IosSwitchRow(
        title = "虚拟屏模式",
        subtitle = if (form.isMacOsHost) {
          "用 macOS 原生虚拟显示器创建匹配比例的 HiDPI 桌面"
        } else {
          "按本机比例创建虚拟屏，画面 1:1 填充"
        },
        checked = form.useVirtualDisplay,
        onCheckedChange = { form.useVirtualDisplay = it },
      )
    }
  }

  if (form.isAndroidHost) {
    SectionGroup("被控端") {
      IosSwitchRow(
        title = "保持被控端解锁",
        subtitle = "防止被控端自动熄屏锁定",
        checked = form.androidKeepUnlocked,
        onCheckedChange = { form.androidKeepUnlocked = it },
      )
      IosSeparator(16.dp)
      IosSwitchRow(
        title = "降低被控端亮度",
        subtitle = "将被控端的屏幕亮度调到最低",
        checked = form.androidDimScreen,
        onCheckedChange = { form.androidDimScreen = it },
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(content: @Composable FlowRowScope.() -> Unit) {
  FlowRow(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    content = content,
  )
}

private typealias FlowRowScope = androidx.compose.foundation.layout.FlowRowScope

/* ------------------------------------------------------------------------------------------ */
/* Input                                                                                                                                          */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun InputSection(
  form: ProfileEditorFormState,
  accessibilityEnabled: Boolean,
  multiControlEnabled: Boolean,
  onOpenAccessibilitySettings: () -> Unit,
  onShowA11yGuide: () -> Unit,
) {
  val orderedModes = if (form.isAndroidHost) {
    listOf(TouchInputMode.DIRECT_TOUCH, TouchInputMode.FULLSCREEN_TOUCHPAD)
  } else {
    TouchInputMode.entries
  }
  SectionGroup("触控手势") {
    orderedModes.forEachIndexed { index, mode ->
      if (index > 0) IosSeparator(16.dp)
      IosChoiceRow(
        title = if (form.isAndroidHost) {
          if (mode == TouchInputMode.DIRECT_TOUCH) "原生触控" else "触控板"
        } else {
          mode.displayName
        },
        subtitle = when {
          form.isAndroidHost && mode == TouchInputMode.DIRECT_TOUCH ->
            "手指直接操作被控端屏幕，单指滑动惯性滚动"
          mode == TouchInputMode.FULLSCREEN_TOUCHPAD ->
            "单指移动、轻触左键、双指滚动"
          else -> "指尖点击即左键绝对定位"
        },
        selected = form.touchInputMode == mode,
        onClick = { form.touchInputMode = mode },
      )
    }
  }

  if (form.touchInputMode == TouchInputMode.FULLSCREEN_TOUCHPAD) {
    SectionGroup("触控板手势") {
      IosSwitchRow(
        title = "自然滚动",
        subtitle = "双指滑动方向与内容滚动方向一致",
        checked = form.naturalScroll,
        onCheckedChange = { form.naturalScroll = it },
      )
      if (!form.isAndroidHost) {
        IosSeparator(16.dp)
        IosSwitchRow(
          title = "三指拖移",
          subtitle = "三指滑动直接按住左键拖拽窗口或框选，多任务手势由四指触发",
          checked = form.threeFingerDrag,
          onCheckedChange = { form.threeFingerDrag = it },
        )
      }
      IosSeparator(16.dp)
      IosSwitchRow(
        title = "指针加速",
        subtitle = "慢滑精准微调，快滑轻松跨屏",
        checked = form.pointerAcceleration,
        onCheckedChange = { form.pointerAcceleration = it },
      )
      IosSeparator(16.dp)
      IosSwitchRow(
        title = "显示鼠标按键",
        subtitle = "在屏幕底部显示悬浮鼠标左键与右键",
        checked = form.showTouchpadMouseButtons,
        onCheckedChange = { form.showTouchpadMouseButtons = it },
      )
    }
  } else if (form.supportsWindowsNativeTouch) {
    SectionGroup("Windows 原生触屏") {
      IosSwitchRow(
        title = "增强手势",
        subtitle = "开启双指滚轮/右键与三四指手势，关闭后仅透传给 Windows 多点触控",
        checked = form.windowsNativeTouchGestures,
        onCheckedChange = { form.windowsNativeTouchGestures = it },
      )
      if (form.windowsNativeTouchGestures) {
        IosSeparator(16.dp)
        IosSwitchRow(
          title = "自然滚动",
          subtitle = "双指平行滑动方向与内容滚动方向一致",
          checked = form.naturalScroll,
          onCheckedChange = { form.naturalScroll = it },
        )
      }
    }
  }

  if (!form.isAndroidHost || form.touchInputMode == TouchInputMode.FULLSCREEN_TOUCHPAD) {
    val tenths = (form.mouseSensitivity * 10f).roundToInt().coerceIn(2, 25)
    SectionGroup(title = "指针灵敏度", trailing = "${tenths / 10}.${tenths % 10}x") {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp),
      ) {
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

  if (!form.isAndroidHost) {
    val physTenths = (form.physicalMouseSensitivity * 10f).roundToInt().coerceIn(2, 25)
    if (form.usePointerCapture) {
      SectionGroup(title = "物理鼠标指针灵敏度", trailing = "${physTenths / 10}.${physTenths % 10}x") {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
          IosSlider(
            value = form.physicalMouseSensitivity,
            valueRange = 0.2f..2.5f,
            onValueChange = {
              form.physicalMouseSensitivity = ((it * 10f).roundToInt() / 10f).coerceIn(0.2f, 2.5f)
            },
          )
        }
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
      subtitle = if (form.isAndroidHost) {
        "接管 Esc、Win 等系统快捷键"
      } else if (form.isMacOsHost) {
        "接管 Cmd 与 Option+Tab 组合键"
      } else {
        "接管 Win 与 Alt+Tab 组合键"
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

  if (!form.isAndroidHost && !form.usePointerCapture) {
    IosFootnote("当前为标准鼠标绝对定位，开启「沉浸式鼠标」后可调节物理鼠标指针灵敏度。")
  }

  if (form.supportsWindowsNativeTouch) {
    SectionGroup("手写笔") {
      IosSwitchRow(
        title = "Windows 手写笔",
        subtitle = "自动识别安卓手写笔，支持悬停、压感、倾角与防误触",
        checked = form.windowsNativeStylus,
        onCheckedChange = { form.windowsNativeStylus = it },
      )
      if (form.windowsNativeStylus) {
        IosSeparator(16.dp)
        IosSwitchRow(
          title = "侧键橡皮擦",
          subtitle = "按住手写笔侧键切换为橡皮擦",
          checked = form.stylusSideButtonAsEraser,
          onCheckedChange = { form.stylusSideButtonAsEraser = it },
        )
      }
    }
  }

  if (form.interceptSystemKeys && (!accessibilityEnabled || multiControlEnabled)) {
    IosCard {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .iosClickable(
            enabled = !accessibilityEnabled,
            onClick = {
              if (shouldShowAccessibilityRestrictedSettingsGuide(accessibilityEnabled = false)) {
                onShowA11yGuide()
              } else {
                onOpenAccessibilitySettings()
              }
            },
          )
          .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
      ) {
        IosIcon(
          glyph = IosGlyph.INFO,
          tint = Ios.orange(),
          modifier = Modifier
            .padding(top = 1.dp)
            .size(16.dp),
          strokeWidth = 1.9f,
        )
        Text(
          text = if (!accessibilityEnabled) {
            "无障碍服务未开启，全局快捷键拦截暂时无效。轻点查看开启方法。"
          } else {
            "检测到三星「多重控制」已开启，需关闭后重新开启无障碍服务。"
          },
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp),
          color = Ios.orange(),
        )
      }
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Security                                                                                                                                       */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun SecuritySection(
  form: ProfileEditorFormState,
  onRequireAuthChangedImmediately: ((Boolean) -> Unit)? = null,
) {
  val context = LocalContext.current
  var reveal by remember { mutableStateOf(false) }

  SectionGroup("连接验证") {
    IosCard {
      IosSwitchRow(
        title = "连接前验证",
        subtitle = "新建连接（远控、终端、双向文件传输、独立端口映射）前验证指纹或锁屏密码",
        checked = form.requireAuthBeforeConnect,
        onCheckedChange = { targetEnabled ->
          if (targetEnabled != form.requireAuthBeforeConnect) {
            val deviceLabel = form.initial.name.ifBlank {
              form.initial.tunnelRoom.ifBlank { form.initial.host }
            }
            DeviceConnectAuthGate.toggleRequireAuthWithPrompt(
              context = context,
              targetEnabled = targetEnabled,
              deviceLabel = deviceLabel,
            ) { nextEnabled ->
              form.requireAuthBeforeConnect = nextEnabled
              onRequireAuthChangedImmediately?.invoke(nextEnabled)
            }
          }
        },
      )
    }
  }

  if (form.isAndroidHost) {
    IosCard {
      Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
      ) {
        IosIcon(
          glyph = IosGlyph.SHIELD,
          tint = Ios.tertiaryLabel(),
          modifier = Modifier
            .padding(top = 1.dp)
            .size(17.dp),
          strokeWidth = 1.8f,
        )
        Text(
          text = "Android 被控端的远控权限、仅共享模式与悬浮光圈由被控端本机的「设置 → 本机被控服务」控制。",
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
          color = Ios.secondaryLabel(),
        )
      }
    }
    return
  }

  if (form.sessionProtocol != SessionProtocol.DIRECT_STREAM) {
    IosCard {
      Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
      ) {
        IosIcon(
          glyph = IosGlyph.SHIELD,
          tint = Ios.tertiaryLabel(),
          modifier = Modifier
            .padding(top = 1.dp)
            .size(17.dp),
          strokeWidth = 1.8f,
        )
        Text(
          text = "当前是 Windows RDP 桌面模式。隐私屏、自动解锁与断开锁屏只在串流模式下可用。",
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
          color = Ios.secondaryLabel(),
        )
      }
    }
    return
  }

  IosCard {
    IosSwitchRow(
      title = "隐私屏模式",
      subtitle = if (form.isMacOsHost) {
        "连接时用黑屏遮罩覆盖 Mac，断开自动恢复"
      } else {
        "连接时熄灭被控端物理显示器"
      },
      checked = form.privacyScreen && form.useVirtualDisplay,
      enabled = form.useVirtualDisplay,
      onCheckedChange = { form.privacyScreen = it },
    )
    IosSeparator(16.dp)
    IosSwitchRow(
      title = "断开后自动锁屏",
      subtitle = if (form.isMacOsHost) "断开或掉线后锁定 Mac" else "断开或掉线后恢复屏幕并锁定 Windows",
      checked = form.lockOnDisconnect,
      onCheckedChange = { form.lockOnDisconnect = it },
    )
    IosSeparator(16.dp)
    IosSwitchRow(
      title = if (form.isMacOsHost) "自动解锁 Mac" else "自动解锁 Windows",
      subtitle = "检测到锁屏界面时自动输入下面的密码",
      checked = form.autoUnlockWindows,
      onCheckedChange = { form.autoUnlockWindows = it },
    )
    if (form.autoUnlockWindows) {
      IosSeparator(16.dp)
      IosInputRow(
        label = "锁屏密码",
        value = form.unlockPassword,
        onValueChange = { form.unlockPassword = it },
        placeholder = "未填写",
        password = true,
        revealed = reveal,
        onToggleReveal = { reveal = !reveal },
      )
    }
  }

  if (!form.useVirtualDisplay && !form.autoUnlockWindows) {
    IosFootnote("开启虚拟屏后可使用隐私屏；自动解锁需要先填写锁屏密码。")
  } else if (form.autoUnlockWindows && form.unlockPassword.isBlank()) {
    IosFootnote("未填写解锁密码，遇到锁屏时需要手动解锁。")
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Network                                                                                                                                        */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun NetworkSection(
  form: ProfileEditorFormState,
  relayPool: List<RelayPoolEntry>,
  onDismissForSubAction: () -> Unit,
  onOpenPoolSettings: () -> Unit,
) {
  var revealPassword by remember { mutableStateOf(false) }
  var revealToken by remember { mutableStateOf(false) }

  if (form.isStreamOnlyHost) {
    SectionGroup("会话模式") {
      IosChoiceRow(
        title = SessionProtocol.DIRECT_STREAM.displayName,
        subtitle = if (form.isAndroidHost) "Android 被控端仅支持原生串流" else "macOS 主机仅支持原生串流",
        selected = true,
        enabled = false,
        onClick = {},
      )
    }
  } else {
    SectionGroup("会话模式") {
      SessionProtocol.entries.forEachIndexed { index, proto ->
        if (index > 0) IosSeparator(16.dp)
        IosChoiceRow(
          title = proto.displayName,
          subtitle = if (proto == SessionProtocol.DIRECT_STREAM) {
            "低延迟视频串流，支持虚拟屏与隐私屏"
          } else {
            "传统远程桌面，需要 Windows 账号密码"
          },
          selected = form.sessionProtocol == proto,
          onClick = {
            form.sessionProtocol = proto
            if (proto == SessionProtocol.DIRECT_STREAM && form.transportMode == TransportMode.DIRECT_TCP) {
              form.transportMode = TransportMode.P2P_FIRST
            }
          },
        )
      }
    }
  }

  if (form.sessionProtocol == SessionProtocol.RDP) {
    SectionGroup("Windows 账号") {
      IosInputRow(
        label = "用户名",
        value = form.username,
        onValueChange = { form.username = it },
        placeholder = "Administrator",
      )
      IosSeparator(16.dp)
      IosInputRow(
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
  }

  SectionGroup("传输方式") {
    TransportMode.availableFor(form.sessionProtocol).forEachIndexed { index, mode ->
      if (index > 0) IosSeparator(16.dp)
      IosChoiceRow(
        title = mode.displayName,
        subtitle = when (mode) {
          TransportMode.P2P_FIRST -> "优先 UDP 打洞直连，失败时回落中继"
          TransportMode.RELAY_ONLY -> "始终经云节点转发，适合严格 NAT"
          TransportMode.DIRECT_TCP -> "局域网内直接连接 RDP 端口"
        },
        selected = form.transportMode == mode,
        onClick = {
          form.transportMode = mode
          val currentRelays = expandRelayPoolIds(relayPool, form.selectedPoolIds)
          if (
            mode == TransportMode.DIRECT_TCP &&
            ConnectionProfile.isDirectTargetMirroringTunnelServer(
              form.host,
              currentRelays.joinToString(",") { it.addr },
              form.initial.tunnelPort.coerceIn(1, 65535),
              currentRelays,
            )
          ) {
            form.host = ""
          }
        },
      )
    }
  }

  if (form.transportMode == TransportMode.P2P_FIRST) {
    IosCard {
      IosSwitchRow(
        title = "自动切换中继",
        subtitle = "直连质量变差时自动换到更优线路",
        checked = form.autoSwitchRelay,
        onCheckedChange = { form.autoSwitchRelay = it },
      )
    }
  }

  if (form.transportMode == TransportMode.DIRECT_TCP) {
    SectionGroup("被控端地址") {
      IosInputRow(
        label = "地址",
        value = form.host,
        onValueChange = { form.host = it },
        placeholder = "192.168.1.10",
      )
      IosSeparator(16.dp)
      IosInputRow(
        label = "端口",
        value = form.portText,
        onValueChange = { form.portText = it.filter(Char::isDigit).take(5) },
        placeholder = "3389",
        monospace = true,
      )
    }
    IosFootnote("直连不经过云节点，只适合同一网络内的设备。")
    return
  }

  val selectedCount = form.selectedNodeCount()
  SectionGroup(
    title = "云节点",
    trailing = if (selectedCount > 0) "$selectedCount 个" else "未选择",
  ) {
    if (relayPool.isEmpty()) {
      IosRow(
        title = "还没有云节点",
        subtitle = "添加后可用于跨网打洞与中继",
        glyph = IosGlyph.CLOUD,
        showChevron = true,
        onClick = {
          onDismissForSubAction()
          onOpenPoolSettings()
        },
      )
    } else {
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
      IosSeparator(16.dp)
      IosRow(
        title = "管理云节点",
        showChevron = true,
        onClick = {
          onDismissForSubAction()
          onOpenPoolSettings()
        },
      )
    }
  }

  if (selectedCount == 0 && !form.hasLegacyFallbackRelay) {
    IosFootnote(
      if (form.effectiveTransport() == TransportMode.RELAY_ONLY) {
        "中继模式至少需要选择一个云节点。"
      } else {
        "未选择节点时只能在同一局域网内连接。"
      },
    )
  }

  SectionGroup("房间与证书") {
    IosInputRow(
      label = "房间",
      value = form.tunnelRoom,
      onValueChange = { form.tunnelRoom = it.take(64) },
      placeholder = "win-pc",
    )
    IosSeparator(16.dp)
    IosInputRow(
      label = "密钥",
      value = form.tunnelToken,
      onValueChange = { form.tunnelToken = it },
      placeholder = "留空自动获取",
      password = true,
      revealed = revealToken,
      onToggleReveal = { revealToken = !revealToken },
    )
    IosSeparator(16.dp)
    IosInputRow(
      label = "证书",
      value = form.peerCertFingerprint,
      onValueChange = { form.peerCertFingerprint = it },
      placeholder = "配对后自动锁定",
      monospace = true,
      fontSize = 13,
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
  IosFootnote("首次连接会自动记录对方证书指纹，之后连接都会校验。")
}

/* ------------------------------------------------------------------------------------------ */
/* P2P                                                                                                                                            */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun P2PSection(form: ProfileEditorFormState) {
  val prewarmOpts = IdlePrewarmMode.entries
  val strengthOpts = PunchStrength.entries
  if (form.transportMode != TransportMode.P2P_FIRST) {
    IosFootnote("当前传输模式为「${form.transportMode.displayName}」，以下 P2P 策略仅在「P2P 直连」模式下生效。")
  }
  SectionGroup("预热策略") {
    IosCard {
      Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "空闲隧道预热",
          style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
          color = TextPrimary,
        )
        IosSegmented(
          items = prewarmOpts.map { it.displayName },
          selectedIndex = prewarmOpts.indexOf(form.idlePrewarmMode).coerceAtLeast(0),
          onSelect = { idx -> form.idlePrewarmMode = prewarmOpts[idx] },
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          text = form.idlePrewarmMode.description,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
          color = Ios.secondaryLabel(),
        )
      }
    }
  }
  SectionGroup("打洞能力") {
    IosCard {
      Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "P2P 打洞强度",
          style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
          color = TextPrimary,
        )
        IosSegmented(
          items = strengthOpts.map { it.displayName },
          selectedIndex = strengthOpts.indexOf(form.punchStrength).coerceAtLeast(0),
          onSelect = { idx ->
            val next = strengthOpts[idx]
            form.punchStrength = next
            form.aggressivePunch = next != PunchStrength.GENTLE
          },
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          text = form.punchStrength.description,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
          color = Ios.secondaryLabel(),
        )
      }
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* More                                                                                                                                           */
/* ------------------------------------------------------------------------------------------ */

@Composable
private fun MoreSection(form: ProfileEditorFormState) {
  val streamOnly = form.sessionProtocol == SessionProtocol.DIRECT_STREAM
  val context = LocalContext.current
  val uiPrefs = remember(context) {
    context.getSharedPreferences("ldq_ui_prefs", Context.MODE_PRIVATE)
  }
  var preferredScreenKeyboard by remember {
    mutableStateOf(
      PreferredScreenKeyboard.fromStorage(uiPrefs.getString("preferred_screen_keyboard", null)),
    )
  }
  var showStatsHud by remember {
    mutableStateOf(uiPrefs.getBoolean("show_stats_hud", true))
  }
  var androidBottomNavEnabled by remember {
    mutableStateOf(uiPrefs.getBoolean("android_host_bottom_nav_enabled", false))
  }
  var androidEdgeGesturesEnabled by remember {
    mutableStateOf(uiPrefs.getBoolean("android_host_edge_gestures_enabled", true))
  }

  IosCard {
    IosInputRow(
      label = "备注名称",
      value = form.name,
      onValueChange = { form.name = it.take(48) },
      placeholder = "例如 办公室",
    )
  }

  SectionGroup("会话辅助") {
    IosSwitchRow(
      title = "左上角状态监控",
      subtitle = "显示时长、帧率、带宽与网络延迟",
      checked = showStatsHud,
      onCheckedChange = { enabled ->
        showStatsHud = enabled
        uiPrefs.edit().putBoolean("show_stats_hud", enabled).apply()
      },
    )
    if (!form.isAndroidHost) {
      IosSeparator(16.dp)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "屏幕键盘",
          style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
          color = TextPrimary,
        )
        IosSegmented(
          items = listOf("系统键盘", "电脑键盘"),
          selectedIndex = if (preferredScreenKeyboard == PreferredScreenKeyboard.PC) 1 else 0,
          onSelect = { idx ->
            val next = if (idx == 1) PreferredScreenKeyboard.PC else PreferredScreenKeyboard.SYSTEM
            preferredScreenKeyboard = next
            uiPrefs.edit().putString("preferred_screen_keyboard", next.storageValue).apply()
          },
        )
        Text(
          text = if (preferredScreenKeyboard == PreferredScreenKeyboard.PC) {
            "点击悬浮键盘按钮时弹出电脑键盘，支持完整物理键位"
          } else {
            "点击悬浮键盘按钮时弹出手机系统输入法与快捷工具栏"
          },
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
          color = Ios.secondaryLabel(),
        )
      }
    }
  }

  SectionGroup("声音与设备") {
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

  SectionGroup("输入") {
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

  if (form.isAndroidHost) {
    SectionGroup("Android 被控端") {
      IosSwitchRow(
        title = "底部导航按钮",
        subtitle = "在画面底部显示安卓导航按钮",
        checked = androidBottomNavEnabled,
        onCheckedChange = { enabled ->
          androidBottomNavEnabled = enabled
          uiPrefs.edit().putBoolean("android_host_bottom_nav_enabled", enabled).apply()
        },
      )
      IosSeparator(16.dp)
      IosSwitchRow(
        title = "画布边缘手势辅助",
        subtitle = "左右边缘滑动返回 · 顶/底边呼出通知与桌面",
        checked = androidEdgeGesturesEnabled,
        onCheckedChange = { enabled ->
          androidEdgeGesturesEnabled = enabled
          uiPrefs.edit().putBoolean("android_host_edge_gestures_enabled", enabled).apply()
        },
      )
    }
  }

  if (!streamOnly) {
    IosFootnote("带灰的选项切换到「串流模式」后可用。")
  }
}
