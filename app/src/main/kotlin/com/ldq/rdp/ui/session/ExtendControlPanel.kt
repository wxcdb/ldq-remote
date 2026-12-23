package com.ldq.rdp.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ldq.rdp.input.PreferredScreenKeyboard
import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.model.DeviceDisplayResolver
import com.ldq.rdp.rdp.ConnectionStats
import com.ldq.rdp.rdp.DirectStreamProtocol
import com.ldq.rdp.ui.ios.IosGlyph
import com.ldq.rdp.ui.ios.IosIcon
import com.ldq.rdp.ui.ios.iosClickable
import com.ldq.rdp.ui.theme.LocalLdqPalette
import com.ldq.rdp.ui.theme.TextMuted
import com.ldq.rdp.ui.theme.TextPrimary
import com.ldq.rdp.ui.theme.TextSecondary
import kotlin.math.roundToInt

data class ExtendUiState(
  val enabled: Boolean = false,
  val sessionId: String = "",
  val hostName: String = "",
  val placement: Int = DirectStreamProtocol.EXTEND_PLACEMENT_RIGHT,
  val orientation: String = "landscape",
  val width: Int = 1920,
  val height: Int = 1080,
  val nativeWidth: Int = 1920,
  val nativeHeight: Int = 1080,
  val fps: Int = 60,
  val bitrateMbps: Int = 14,
  val scalePercent: Int = 125,
  val adaptiveCutout: Boolean = false,
  val nativeMode: Boolean = true,
  val viewOnly: Boolean = false,
  val tabletMultiTouch: Boolean = true,
  val virtualMouse: Boolean = false,
  val touchTab: Int = 0, // 0 = 屏幕触控, 1 = 鼠标指针
  val customBitrateTab: Boolean = false,
)

private enum class ExtendPanelPage(val title: String) {
  HOME("控制面板"),
  DISPLAY("显示与画质"),
  INPUT("触控与指针"),
  MORE("更多设置"),
}

/**
 * 无线副屏（扩展屏幕）控制面板。
 *
 * 与会话控制面板（[RemoteSessionControlPanelCard]）共用同一套外壳与版式：
 * - 停靠在屏幕边缘（竖屏贴底三分之一、横屏贴右三分之一），由 [SessionPanelHost] 承载
 * - HOME 页没有标题栏/收起按钮，直接从「快捷键」分组开始；点面板外区域收起
 * - 子页顶部只保留返回行（返回箭头 + 页标题）
 * - 内容全部由 [SheetSection] / [SheetRow] / [SheetSwitch] / [SheetSegmented] / [SheetChip] / [SheetTile] 构成
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExtendControlPanelCard(
  state: ExtendUiState,
  isConnected: Boolean,
  stats: ConnectionStats,
  keyboardActive: Boolean,
  preferredScreenKeyboard: PreferredScreenKeyboard = PreferredScreenKeyboard.SYSTEM,
  onSelectPreferredScreenKeyboard: (PreferredScreenKeyboard) -> Unit = {},
  showStatsHud: Boolean,
  mouseSensitivity: Float,
  isPortraitOrientation: Boolean,
  panelWidth: Dp,
  panelMaxHeight: Dp,
  fillContainer: Boolean = true,
  isInteractive: Boolean = true,
  modifier: Modifier = Modifier,
  onDismiss: () -> Unit,
  onUpdateState: (ExtendUiState, Boolean) -> Unit,
  onSensitivityChanged: (Float) -> Unit,
  onToggleStatsHud: (Boolean) -> Unit,
  onOpenKeyboard: () -> Unit,
  onShowDesktop: () -> Unit,
  onTaskView: () -> Unit,
  onSyncClipboard: () -> Unit,
  onDisconnect: () -> Unit,
) {
  val context = LocalContext.current
  val palette = LocalLdqPalette.current
  var page by remember { mutableStateOf(ExtendPanelPage.HOME) }
  // 切换子页时列表回到顶部，与会话面板一致。
  val contentScrollState = rememberScrollState()
  LaunchedEffect(page) { contentScrollState.scrollTo(0) }
  var expandRes by remember { mutableStateOf(false) }
  var expandScale by remember { mutableStateOf(false) }
  var localSens by remember(mouseSensitivity) { mutableFloatStateOf(mouseSensitivity.coerceIn(0.2f, 2.5f)) }
  val latestState by rememberUpdatedState(state)

  val sheetShape = if (isPortraitOrientation) {
    RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
  } else {
    RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp)
  }

  val touchSummary = when {
    state.viewOnly -> "仅观看"
    state.touchTab != 0 -> "鼠标指针"
    state.virtualMouse -> "虚拟鼠标"
    state.tabletMultiTouch -> "平板触控"
    else -> "屏幕触控"
  }
  val orientationLabel = if (state.orientation == "portrait") "纵向" else "横向"
  val (orientedNatW, orientedNatH) = DeviceDisplayResolver.resolveExtendNativeSize(
    context = context,
    orientation = state.orientation,
    adaptiveCutout = state.adaptiveCutout,
  )
  val resolutionSummary = if (state.nativeMode) {
    "跟随当前 (${orientedNatW}×${orientedNatH})"
  } else {
    "${state.width}×${state.height}"
  }
  val codecText = stats.codecLabel.takeIf { it.isNotBlank() && it != "--" } ?: "协商中"

  fun applyOrientation(target: String) {
    if (latestState.orientation == target) return
    val cur = latestState
    val (nw, nh) = if (cur.nativeMode) {
      DeviceDisplayResolver.resolveExtendNativeSize(context, target, cur.adaptiveCutout)
    } else {
      DeviceDisplayResolver.normalizeExtendSize(cur.width, cur.height, target)
    }
    onUpdateState(cur.copy(orientation = target, width = nw, height = nh), true)
  }

  fun applyAdaptiveCutout(enabled: Boolean) {
    val cur = latestState
    val (nw, nh) = if (cur.nativeMode) {
      DeviceDisplayResolver.resolveExtendNativeSize(context, cur.orientation, enabled)
    } else {
      cur.width to cur.height
    }
    onUpdateState(cur.copy(adaptiveCutout = enabled, width = nw, height = nh), cur.nativeMode)
  }

  Surface(
    modifier = modifier
      .then(
        if (fillContainer) {
          Modifier.fillMaxSize()
        } else {
          Modifier.width(panelWidth).heightIn(max = panelMaxHeight)
        },
      )
      .pointerInput(isInteractive) {
        if (isInteractive) {
          detectTapGestures { }
        }
      },
    shape = sheetShape,
    color = palette.surfaceBase,
    shadowElevation = 0.dp,
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // 与会话面板一致：HOME 页没有标题栏，子页顶部只保留返回行。
      if (page != ExtendPanelPage.HOME) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 12.dp, top = 10.dp, bottom = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .iosClickable {
                page = ExtendPanelPage.HOME
                expandRes = false
                expandScale = false
              }
              .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            IosIcon(
              glyph = IosGlyph.CHEVRON_LEFT,
              tint = TextPrimary,
              modifier = Modifier.size(19.dp),
              strokeWidth = 2.2f,
            )
            Text(
              text = page.title,
              style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
              ),
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Box(modifier = Modifier.weight(1f, fill = false)) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(contentScrollState),
        ) {
          when (page) {
            ExtendPanelPage.HOME -> {
              SheetSection(title = "快捷键") {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    SheetChip(
                      label = "显示桌面",
                      selected = false,
                      enabled = !state.viewOnly,
                      onClick = onShowDesktop,
                      modifier = Modifier.weight(1f),
                    )
                    SheetChip(
                      label = "所有窗口",
                      selected = false,
                      enabled = !state.viewOnly,
                      onClick = onTaskView,
                      modifier = Modifier.weight(1f),
                    )
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    SheetChip(
                      label = "同步剪贴板",
                      selected = false,
                      onClick = onSyncClipboard,
                      modifier = Modifier.weight(1f),
                    )
                    SheetChip(
                      label = "退出副屏",
                      selected = false,
                      danger = true,
                      onClick = {
                        onDismiss()
                        onDisconnect()
                      },
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }

              SheetSection(title = "输入") {
                Box(modifier = Modifier.padding(bottom = 10.dp)) {
                  SheetSegmented(
                    options = listOf("屏幕触控", "鼠标指针"),
                    selectedIndex = state.touchTab.coerceIn(0, 1),
                    onSelect = { idx ->
                      onUpdateState(latestState.copy(touchTab = idx), false)
                    },
                  )
                }
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  SheetTile(
                    glyph = IosGlyph.KEYBOARD,
                    label = if (keyboardActive) "收起键盘" else "键盘",
                    active = keyboardActive,
                    enabled = !state.viewOnly,
                    onClick = {
                      onDismiss()
                      onOpenKeyboard()
                    },
                    modifier = Modifier.weight(1f),
                  )
                  SheetTile(
                    glyph = IosGlyph.ROTATE,
                    label = "旋转",
                    active = state.orientation == "portrait",
                    onClick = {
                      applyOrientation(if (latestState.orientation == "portrait") "landscape" else "portrait")
                    },
                    modifier = Modifier.weight(1f),
                  )
                  SheetTile(
                    glyph = if (state.viewOnly) IosGlyph.EYE_SLASH else IosGlyph.EYE,
                    label = "仅观看",
                    active = state.viewOnly,
                    onClick = {
                      onUpdateState(latestState.copy(viewOnly = !latestState.viewOnly), false)
                    },
                    modifier = Modifier.weight(1f),
                  )
                }
                Text(
                  text = if (state.touchTab == 0) {
                    "轻点左键 · 长按右键 · 双指滚动"
                  } else {
                    "滑动移光标 · 轻点左键 · 双指右键 · 双指滚动"
                  },
                  style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                  color = TextMuted,
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                )
              }

              SheetSection(title = "连接") {
                SheetInfoRow(title = "主机", value = state.hostName.ifBlank { "无线副屏" })
                SheetSeparator()
                SheetInfoRow(title = "状态", value = if (isConnected) "已连接" else "连接中…")
                SheetSeparator()
                SheetInfoRow(title = "编码", value = codecText)
                SheetSeparator()
                SheetSwitch(
                  title = "网络信息",
                  subtitle = "在画面顶部显示实时码率与帧率",
                  checked = showStatsHud,
                  onCheckedChange = onToggleStatsHud,
                )
              }

              SheetSection(title = "显示") {
                SheetRow(
                  title = "分辨率",
                  value = resolutionSummary,
                  onClick = {
                    expandRes = true
                    expandScale = false
                    page = ExtendPanelPage.DISPLAY
                  },
                )
                SheetSeparator()
                SheetRow(
                  title = "显示缩放",
                  value = if (state.scalePercent <= 0) "默认" else "${state.scalePercent}%",
                  onClick = {
                    expandScale = true
                    expandRes = false
                    page = ExtendPanelPage.DISPLAY
                  },
                )
                SheetSeparator()
                SheetRow(
                  title = "屏幕方向",
                  value = orientationLabel,
                  onClick = {
                    expandRes = false
                    expandScale = false
                    page = ExtendPanelPage.DISPLAY
                  },
                )
                SheetSeparator()
                SheetSwitch(
                  title = "自适应防遮挡",
                  subtitle = "跟随当前显示屏分辨率时避开摄像头遮挡区域",
                  checked = state.adaptiveCutout,
                  onCheckedChange = { enabled -> applyAdaptiveCutout(enabled) },
                )
              }

              SheetSection(title = "更多") {
                SheetRow(
                  title = "触控与指针",
                  value = touchSummary,
                  onClick = { page = ExtendPanelPage.INPUT },
                )
                SheetSeparator()
                SheetRow(title = "更多设置", onClick = { page = ExtendPanelPage.MORE })
              }
            }

            ExtendPanelPage.DISPLAY -> {
              SheetSection(title = "画面") {
                SheetRow(
                  title = "分辨率",
                  value = resolutionSummary,
                  expanded = expandRes,
                  onClick = {
                    expandRes = !expandRes
                    if (expandRes) expandScale = false
                  },
                )
                if (expandRes) {
                  FlowRow(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(top = 2.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    SheetChip(
                      label = "跟随当前 (${orientedNatW}×${orientedNatH})",
                      selected = state.nativeMode,
                      onClick = {
                        onUpdateState(
                          latestState.copy(
                            nativeMode = true,
                            width = orientedNatW,
                            height = orientedNatH,
                          ),
                          true,
                        )
                        expandRes = false
                      },
                    )
                    listOf(1920 to 1080, 2560 to 1440, 2560 to 1600, 3840 to 2160).forEach { (pw, ph) ->
                      val (rw, rh) = if (state.orientation == "portrait") ph to pw else pw to ph
                      SheetChip(
                        label = "${rw}×${rh}",
                        selected = !state.nativeMode && state.width == rw && state.height == rh,
                        onClick = {
                          onUpdateState(
                            latestState.copy(nativeMode = false, width = rw, height = rh),
                            true,
                          )
                          expandRes = false
                        },
                      )
                    }
                  }
                }
                SheetSeparator()
                SheetRow(
                  title = "显示缩放",
                  value = if (state.scalePercent <= 0) "默认" else "${state.scalePercent}%",
                  expanded = expandScale,
                  onClick = {
                    expandScale = !expandScale
                    if (expandScale) expandRes = false
                  },
                )
                if (expandScale) {
                  FlowRow(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(top = 2.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    listOf(100, 125, 150, 175, 200).forEach { pct ->
                      SheetChip(
                        label = "${pct}%",
                        selected = state.scalePercent == pct,
                        onClick = {
                          onUpdateState(latestState.copy(scalePercent = pct), true)
                          expandScale = false
                        },
                      )
                    }
                  }
                }
                SheetSeparator()
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Text(
                    text = "屏幕方向",
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    color = TextPrimary,
                  )
                  SheetSegmented(
                    options = listOf("横向", "纵向"),
                    selectedIndex = if (state.orientation == "portrait") 1 else 0,
                    onSelect = { idx -> applyOrientation(if (idx == 1) "portrait" else "landscape") },
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
              }

              SheetSection(title = "帧率与画质") {
                val fpsPresets = listOf(30, 60, 90, 120)
                val fpsIdx = fpsPresets.indexOf(state.fps).coerceAtLeast(0)
                SheetSegmented(
                  options = fpsPresets.map { "${it}fps" },
                  selectedIndex = fpsIdx,
                  onSelect = { idx ->
                    onUpdateState(latestState.copy(fps = fpsPresets[idx]), true)
                  },
                  modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "目标码率",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = TextPrimary,
                  )
                  Text(
                    text = "${state.bitrateMbps} Mbps",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    fontFamily = FontFamily.Monospace,
                    color = TextSecondary,
                  )
                }
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  listOf(
                    8 to "高清 8M",
                    10 to "自动 10M",
                    14 to "超清 14M",
                    30 to "原画 30M",
                    60 to "60M",
                    120 to "120M",
                    200 to "200M",
                  ).forEach { (mbps, lbl) ->
                    SheetChip(
                      label = lbl,
                      selected = state.bitrateMbps == mbps,
                      onClick = {
                        onUpdateState(latestState.copy(bitrateMbps = mbps), true)
                      },
                    )
                  }
                }
                Spacer(modifier = Modifier.height(6.dp))
                SheetSlider(
                  value = ConnectionProfile.bitrateMbpsToSliderProgress(state.bitrateMbps),
                  onValueChange = { v ->
                    onUpdateState(
                      latestState.copy(
                        bitrateMbps = ConnectionProfile.sliderProgressToBitrateMbps(v),
                      ),
                      false,
                    )
                  },
                  onValueChangeFinished = { onUpdateState(latestState, true) },
                  valueRange = 0f..1f,
                )
                val estMbPerMin = (state.bitrateMbps * 7.5).roundToInt()
                Text(
                  text = "使用流量时，预估消耗：$estMbPerMin MB/分钟",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                  color = TextMuted,
                  modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                )
              }

              SheetSection(title = "屏幕适配") {
                SheetSwitch(
                  title = "自适应防遮挡",
                  subtitle = "跟随当前显示屏分辨率时避开摄像头遮挡区域",
                  checked = state.adaptiveCutout,
                  onCheckedChange = { enabled -> applyAdaptiveCutout(enabled) },
                )
              }
            }

            ExtendPanelPage.INPUT -> {
              SheetSection(title = "触控") {
                Box(modifier = Modifier.padding(bottom = 10.dp)) {
                  SheetSegmented(
                    options = listOf("屏幕触控", "鼠标指针"),
                    selectedIndex = state.touchTab.coerceIn(0, 1),
                    onSelect = { idx ->
                      onUpdateState(latestState.copy(touchTab = idx), false)
                    },
                  )
                }
                if (state.touchTab == 0) {
                  SheetSwitch(
                    title = "平板触控模式",
                    subtitle = "支持多点触控，不抢占电脑实体鼠标位置",
                    checked = state.tabletMultiTouch,
                    onCheckedChange = { checked ->
                      onUpdateState(
                        latestState.copy(
                          tabletMultiTouch = checked,
                          virtualMouse = if (checked) false else latestState.virtualMouse,
                        ),
                        false,
                      )
                    },
                  )
                  SheetSeparator()
                  SheetSwitch(
                    title = "虚拟鼠标",
                    subtitle = "滑动屏幕直接控制副屏上的鼠标指针",
                    checked = state.virtualMouse,
                    onCheckedChange = { checked ->
                      onUpdateState(
                        latestState.copy(
                          virtualMouse = checked,
                          tabletMultiTouch = if (checked) false else latestState.tabletMultiTouch,
                        ),
                        false,
                      )
                    },
                  )
                } else {
                  val tenths = (localSens * 10f).roundToInt().coerceIn(2, 25)
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "指针移动灵敏度",
                      style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                      color = TextPrimary,
                    )
                    Text(
                      text = "${tenths / 10}.${tenths % 10}x",
                      style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                      fontFamily = FontFamily.Monospace,
                      color = TextSecondary,
                    )
                  }
                  Spacer(modifier = Modifier.height(6.dp))
                  SheetSlider(
                    value = localSens,
                    onValueChange = { localSens = ((it * 10f).roundToInt() / 10f).coerceIn(0.2f, 2.5f) },
                    onValueChangeFinished = { onSensitivityChanged(localSens) },
                    valueRange = 0.2f..2.5f,
                  )
                  Text(
                    text = "单指移动/点击 · 长按拖拽 · 双指右键/滚轮/缩放 · 三指切窗",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = TextMuted,
                    modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
                  )
                }
              }

              SheetSection(title = "屏幕键盘") {
                Box(modifier = Modifier.padding(bottom = 10.dp)) {
                  SheetSegmented(
                    options = listOf("系统键盘", "电脑键盘"),
                    selectedIndex = if (preferredScreenKeyboard == PreferredScreenKeyboard.PC) 1 else 0,
                    onSelect = { idx ->
                      onSelectPreferredScreenKeyboard(
                        if (idx == 1) PreferredScreenKeyboard.PC else PreferredScreenKeyboard.SYSTEM,
                      )
                    },
                  )
                }
                Text(
                  text = if (preferredScreenKeyboard == PreferredScreenKeyboard.PC) {
                    "点击悬浮键盘按钮时弹出电脑键盘，支持完整物理键位"
                  } else {
                    "点击悬浮键盘按钮时弹出手机系统输入法与快捷工具栏"
                  },
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                  color = TextMuted,
                  modifier = Modifier.padding(bottom = 10.dp),
                )
              }

              SheetSection(title = "交互保护") {
                SheetSwitch(
                  title = "仅观看模式",
                  subtitle = "关闭屏幕触控与手势响应，仅作为扩展屏幕浏览",
                  checked = state.viewOnly,
                  onCheckedChange = { enabled ->
                    onUpdateState(latestState.copy(viewOnly = enabled), false)
                  },
                )
              }
            }

            ExtendPanelPage.MORE -> {
              SheetSection(title = "会话辅助") {
                SheetSwitch(
                  title = "左上角状态监控",
                  subtitle = "显示时长、帧率、带宽与网络延迟",
                  checked = showStatsHud,
                  onCheckedChange = onToggleStatsHud,
                )
                SheetSeparator()
                SheetSwitch(
                  title = "仅观看模式",
                  subtitle = "关闭屏幕触控与手势响应，仅作为扩展屏幕浏览",
                  checked = state.viewOnly,
                  onCheckedChange = { enabled ->
                    onUpdateState(latestState.copy(viewOnly = enabled), false)
                  },
                )
                SheetSeparator()
                SheetSwitch(
                  title = "自适应防遮挡",
                  subtitle = "跟随当前显示屏分辨率时避开摄像头遮挡区域",
                  checked = state.adaptiveCutout,
                  onCheckedChange = { enabled -> applyAdaptiveCutout(enabled) },
                )
              }
            }
          }
          Spacer(modifier = Modifier.height(4.dp))
        }

        Box(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(8.dp)
            .background(
              Brush.verticalGradient(
                colors = listOf(palette.surfaceBase, palette.surfaceBase.copy(alpha = 0f)),
              ),
            ),
        )
        Box(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(8.dp)
            .background(
              Brush.verticalGradient(
                colors = listOf(palette.surfaceBase.copy(alpha = 0f), palette.surfaceBase),
              ),
            ),
        )
      }
    }
  }
}