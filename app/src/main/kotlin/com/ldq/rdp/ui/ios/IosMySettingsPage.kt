package com.ldq.rdp.ui.ios

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ldq.rdp.data.AppDevicePreferences
import com.ldq.rdp.data.ProfileRepository
import com.ldq.rdp.model.RelayPoolEntry
import com.ldq.rdp.tunnel.AndroidNetworkPolicy
import com.ldq.rdp.update.AndroidUpdateInfo
import com.ldq.rdp.update.DEFAULT_RELEASE_REPO_URL
import com.ldq.rdp.ui.components.ReleaseNotesMarkdown
import com.ldq.rdp.ui.components.minimalTextFieldColors
import com.ldq.rdp.ui.theme.AppTextSize
import com.ldq.rdp.ui.theme.AppTextSizePreferences
import com.ldq.rdp.ui.theme.AppThemeMode
import com.ldq.rdp.ui.theme.AppThemePreferences
import com.ldq.rdp.ui.theme.TextPrimary
import kotlin.math.roundToInt

/** Every destination reachable from the "我的" tab. */
enum class IosSettingsRoute {
  HOME,
  ADD_SCAN,
  ADD_PIN,
  RELAY,
  RELAY_FORM,
  NETWORK_POLICY,
  THEME,
  TEXT_SIZE,
  UPDATE,
}

/* ------------------------------------------------------------------------------------------ */
/* Root: "我的"                                                                                */
/* ------------------------------------------------------------------------------------------ */

@Composable
fun IosMySettingsPage(
  versionName: String,
  updateInfo: AndroidUpdateInfo?,
  updateChecking: Boolean,
  onBack: () -> Unit,
  onNavigate: (IosSettingsRoute) -> Unit,
  onManualAddHost: () -> Unit,
) {
  val context = LocalContext.current
  val deviceName = remember(context) { AppDevicePreferences.loadDeviceName(context) }
  val themeMode by AppThemePreferences.themeFlow(context).collectAsStateWithLifecycle()
  val textSize by AppTextSizePreferences.textSizeFlow(context).collectAsStateWithLifecycle()

  IosPage(title = "我的", onBack = onBack) {
    // Identity card -------------------------------------------------------------
    IosCard {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(
          modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1D5955), Color(0xFF0D2423)))),
          contentAlignment = Alignment.Center,
        ) {
          IosIcon(IosGlyph.MONITOR, Ios.tint(), Modifier.size(26.dp), strokeWidth = 1.8f)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = deviceName,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "远程控制客户端 · v$versionName",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = Ios.secondaryLabel(),
          )
        }
      }
    }

    // Add device ---------------------------------------------------------------
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("添加设备")
      IosCard {
        IosRow(
          title = "扫码配对",
          subtitle = "扫描对方屏幕上的配对二维码",
          glyph = IosGlyph.CAMERA,
          glyphTint = Ios.tint(),
          showChevron = true,
          onClick = { onNavigate(IosSettingsRoute.ADD_SCAN) },
        )
        IosSeparator(startInset = 58.dp)
        IosRow(
          title = "输入配对码",
          subtitle = "输入对方屏幕上的一次性配对码",
          glyph = IosGlyph.KEYBOARD,
          glyphTint = com.ldq.rdp.ui.theme.LocalLdqPalette.current.controlledAccent,
          showChevron = true,
          onClick = { onNavigate(IosSettingsRoute.ADD_PIN) },
        )
        IosSeparator(startInset = 58.dp)
        IosRow(
          title = "手动添加主机",
          subtitle = "已有房间标识、密钥或直连 IP",
          glyph = IosGlyph.PLUS,
          glyphTint = Ios.orange(),
          showChevron = true,
          onClick = onManualAddHost,
        )
      }
    }

    // Network policy ------------------------------------------------------------
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("网络")
      IosCard {
        IosRow(
          title = "网络策略",
          subtitle = "虚拟组网自动发现与流量计费模式",
          glyph = IosGlyph.NETWORK,
          glyphTint = com.ldq.rdp.ui.theme.LocalLdqPalette.current.portForwardAccent,
          showChevron = true,
          onClick = { onNavigate(IosSettingsRoute.NETWORK_POLICY) },
        )
      }
    }

    // Appearance ----------------------------------------------------------------
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("外观")
      IosCard {
        IosRow(
          title = "主题",
          subtitle = "浅色、深色或跟随系统",
          glyph = IosGlyph.APPEARANCE,
          glyphTint = com.ldq.rdp.ui.theme.LocalLdqPalette.current.portForwardAccent,
          value = themeMode.displayLabel,
          showChevron = true,
          onClick = { onNavigate(IosSettingsRoute.THEME) },
        )
        IosSeparator(startInset = 58.dp)
        IosRow(
          title = "文字大小",
          subtitle = "界面字号整体缩放",
          glyph = IosGlyph.TEXT_SIZE,
          glyphTint = Ios.tint(),
          value = textSize.displayLabel,
          showChevron = true,
          onClick = { onNavigate(IosSettingsRoute.TEXT_SIZE) },
        )
      }
    }

    // Other ---------------------------------------------------------------------
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("其他")
      IosCard {
        IosRow(
          title = "版本与更新",
          subtitle = when {
            updateChecking -> "正在检查…"
            updateInfo?.hasUpdate == true -> "可更新到 v${updateInfo.latestVersion}"
            updateInfo != null -> "已是最新版本"
            else -> "检查新版本与更新说明"
          },
          glyph = IosGlyph.DOWNLOAD,
          glyphTint = Ios.green(),
          value = "v$versionName",
          showChevron = true,
          trailing = if (updateInfo?.hasUpdate == true) {
            {
              Box(
                modifier = Modifier
                  .size(8.dp)
                  .clip(CircleShape)
                  .background(Ios.red()),
              )
            }
          } else {
            null
          },
          onClick = { onNavigate(IosSettingsRoute.UPDATE) },
        )
      }
    }

    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = "LDQ Remote · 远程控制客户端\n版本 v$versionName · arm64-v8a",
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
      color = Ios.tertiaryLabel(),
      modifier = Modifier.fillMaxWidth(),
      textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Network policy                                                                             */
/* ------------------------------------------------------------------------------------------ */

@Composable
fun IosNetworkPolicyPage(onBack: () -> Unit) {
  val context = LocalContext.current
  val repo = remember(context) { ProfileRepository(context) }
  var overlayDiscovery by remember { mutableStateOf(repo.isOverlayDiscoveryEnabled()) }
  var meteredMode by remember { mutableStateOf(repo.getMeteredMode()) }
  val meteredOptions = listOf(
    Triple(AndroidNetworkPolicy.MODE_AUTO, "自动判断", "由系统判断当前网络是否计费"),
    Triple(AndroidNetworkPolicy.MODE_ON, "按计费网络处理", "始终限制大流量直连与中继"),
    Triple(AndroidNetworkPolicy.MODE_OFF, "按不计费网络处理", "始终允许所有直连与中继方式"),
  )

  IosPage(title = "网络策略", onBack = onBack) {
    IosCard {
      IosSwitchRow(
        title = "自动发现虚拟组网",
        subtitle = "在 VPN 或虚拟组网内自动发现可直连的对端",
        checked = overlayDiscovery,
        onCheckedChange = {
          overlayDiscovery = it
          repo.setOverlayDiscoveryEnabled(it)
        },
      )
    }
    IosFootnote("关闭后连接时不再读取虚拟网卡地址，仅使用局域网发现、P2P 与中继节点。")

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("流量计费模式")
      IosCard {
        meteredOptions.forEachIndexed { index, option ->
          if (index > 0) IosSeparator(startInset = 16.dp)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .iosClickable {
                meteredMode = option.first
                repo.setMeteredMode(option.first)
              }
              .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = option.second,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                color = TextPrimary,
              )
              Text(
                text = option.third,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = Ios.secondaryLabel(),
              )
            }
            if (meteredMode == option.first) {
              IosIcon(IosGlyph.CHECK, Ios.tint(), Modifier.size(19.dp), strokeWidth = 2.6f)
            }
          }
        }
      }
    }
    IosFootnote("仅影响控制端建立连接时的方式选择；已建立的会话不会被中断。")
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Theme page                                                                                 */
/* ------------------------------------------------------------------------------------------ */

@Composable
fun IosThemePage(onBack: () -> Unit) {
  val context = LocalContext.current
  val current by AppThemePreferences.themeFlow(context).collectAsStateWithLifecycle()
  val options = listOf(
    Triple(AppThemeMode.SYSTEM, "跟随系统", "随系统深浅色自动切换"),
    Triple(AppThemeMode.LIGHT, "浅色", "始终使用浅色外观"),
    Triple(AppThemeMode.DARK, "深色", "始终使用深色外观"),
  )

  IosPage(title = "主题", onBack = onBack) {
    IosCard {
      options.forEachIndexed { index, option ->
        if (index > 0) IosSeparator(startInset = 16.dp)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .iosClickable { AppThemePreferences.setThemeMode(context, option.first) }
            .padding(horizontal = 16.dp, vertical = 13.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = option.second,
              style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
              color = TextPrimary,
            )
            Text(
              text = option.third,
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
              color = Ios.tertiaryLabel(),
            )
          }
          if (current == option.first) {
            IosIcon(IosGlyph.CHECK, Ios.tint(), Modifier.size(19.dp), strokeWidth = 2.6f)
          }
        }
      }
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Text size                                                                                   */
/* ------------------------------------------------------------------------------------------ */

@Composable
fun IosTextSizePage(onBack: () -> Unit) {
  val context = LocalContext.current
  val current by AppTextSizePreferences.textSizeFlow(context).collectAsStateWithLifecycle()

  IosPage(title = "文字大小", onBack = onBack) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("文字大小")
      IosCard {
        AppTextSize.entries.forEachIndexed { index, option ->
          if (index > 0) IosSeparator(startInset = 16.dp)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .iosClickable { AppTextSizePreferences.setTextSize(context, option) }
              .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = option.displayLabel,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                color = TextPrimary,
              )
              Text(
                text = option.hint,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = Ios.secondaryLabel(),
              )
            }
            Text(
              text = "${(option.scale * 100).roundToInt()}%",
              style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
              color = Ios.tertiaryLabel(),
            )
            if (current == option) {
              IosIcon(IosGlyph.CHECK, Ios.tint(), Modifier.size(19.dp), strokeWidth = 2.6f)
            }
          }
        }
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("预览")
      IosCard {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "办公室电脑",
            style = MaterialTheme.typography.bodyLarge.copy(
              fontSize = 17.sp,
              fontWeight = FontWeight.SemiBold,
            ),
            color = TextPrimary,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = "已连接 · 38ms",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = Ios.green(),
          )
        }
        IosSeparator(startInset = 16.dp)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "连接方式",
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
            color = TextPrimary,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = "RDP · P2P 优先",
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
            color = Ios.tertiaryLabel(),
          )
        }
        IosSeparator(startInset = 16.dp)
        Text(
          text = "列表、表单和说明文字都会按所选比例缩放，卡片高度与点击区域保持不变。",
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
          color = Ios.tertiaryLabel(),
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
        )
      }
    }

    IosFootnote("只影响界面文字；远控画面、分辨率与画质设置不受影响，会话界面始终使用标准字号。")
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Relay servers                                                                              */
/* ------------------------------------------------------------------------------------------ */

@Composable
fun IosRelayFormPage(
  initial: RelayPoolEntry?,
  onBack: () -> Unit,
  onSave: (RelayPoolEntry) -> Result<Unit>,
  onDelete: ((String) -> Unit)?,
) {
  val fieldColors = minimalTextFieldColors()
  var name by remember { mutableStateOf(initial?.name.orEmpty()) }
  var addr by remember { mutableStateOf(initial?.addr.orEmpty()) }
  var token by remember { mutableStateOf(initial?.token.orEmpty()) }
  var error by remember { mutableStateOf<String?>(null) }
  var saving by remember { mutableStateOf(false) }
  var deleteArmed by remember { mutableStateOf(false) }

  IosPage(title = if (initial == null) "添加节点" else "编辑节点", onBack = onBack) {
    IosCard {
      Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        FormField(label = "名称", value = name, onValueChange = { name = it.take(32); error = null }, placeholder = "例如 广州节点")
        FormField(
          label = "中转地址",
          value = addr,
          onValueChange = { addr = it; error = null },
          placeholder = "relay.example.com:34880",
          mono = true,
        )
        FormField(
          label = "服务端密钥（可选）",
          value = token,
          onValueChange = { token = it; error = null },
          placeholder = "无鉴权留空",
          mono = true,
        )
      }
    }

    if (!error.isNullOrBlank()) {
      Text(
        text = error.orEmpty(),
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
        color = Ios.red(),
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }

    IosPrimaryButton(
      text = if (saving) "正在保存…" else "保存",
      enabled = !saving && name.isNotBlank() && addr.isNotBlank(),
      onClick = {
        saving = true
        onSave(
          RelayPoolEntry(
            id = initial?.id.orEmpty(),
            name = name.trim(),
            addr = addr.trim(),
            token = token.trim(),
          ),
        ).onSuccess {
          saving = false
          onBack()
        }.onFailure { err ->
          saving = false
          error = err.message ?: "保存中转节点失败"
        }
      },
    )

    if (initial != null && onDelete != null) {
      IosCard {
        IosRow(
          title = if (deleteArmed) "再次点击确认删除" else "删除此节点",
          danger = true,
          showChevron = false,
          onClick = {
            if (deleteArmed) {
              onDelete(initial.id)
              onBack()
            } else {
              deleteArmed = true
            }
          },
        )
      }
      Text(
        text = "删除后使用该节点的设备会自动回退到其他线路。",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
        color = Ios.tertiaryLabel(),
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }
  }
}

@Composable
private fun FormField(
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String = "",
  mono: Boolean = false,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
      color = Ios.secondaryLabel(),
    )
    TextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = true,
      placeholder = {
        Text(
          text = placeholder,
          style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
          color = Ios.tertiaryLabel(),
        )
      },
      textStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = 17.sp,
        fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
      ),
      colors = minimalTextFieldColors(),
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Version & update page                                                                      */
/* ------------------------------------------------------------------------------------------ */

@Composable
fun IosUpdatePage(
  versionName: String,
  updateInfo: AndroidUpdateInfo?,
  updateChecking: Boolean,
  updateDownloading: Boolean,
  updateProgressPct: Int,
  updateDownloadedBytes: Long,
  updateTotalBytes: Long,
  updateError: String?,
  hasDownloadedApk: Boolean,
  canInstallPackages: Boolean,
  mirrorPrefix: String,
  onBack: () -> Unit,
  onCheckUpdate: () -> Unit,
  onDownloadOrInstall: () -> Unit,
  onOpenInstallPermission: () -> Unit,
  onSaveMirror: (String) -> Result<String>,
) {
  val context = LocalContext.current
  var showMirror by remember { mutableStateOf(false) }
  var mirrorDraft by remember(mirrorPrefix) { mutableStateOf(mirrorPrefix) }
  var mirrorMsg by remember { mutableStateOf<String?>(null) }
  var mirrorError by remember { mutableStateOf(false) }

  val stateLabel = when {
    updateChecking -> "检查中…"
    updateDownloading -> "下载中 $updateProgressPct%"
    !updateError.isNullOrBlank() -> "检查失败"
    updateInfo?.hasUpdate == true -> "可更新"
    updateInfo != null -> "已是最新"
    else -> "未检查"
  }
  val stateColor = when {
    updateChecking || updateDownloading -> Ios.orange()
    !updateError.isNullOrBlank() -> Ios.red()
    updateInfo?.hasUpdate == true -> Ios.red()
    updateInfo != null -> Ios.green()
    else -> Ios.secondaryLabel()
  }

  IosPage(title = "版本与更新", onBack = onBack) {
    IosCard {
      IosRow(
        title = "当前版本",
        subtitle = "arm64-v8a · 正式版",
        value = "v$versionName",
      )
      IosSeparator(startInset = 16.dp)
      IosRow(
        title = "检查更新",
        subtitle = when {
          !updateError.isNullOrBlank() -> updateError
          updateInfo?.hasUpdate == true -> "发现新版本 v${updateInfo.latestVersion}"
          updateInfo != null -> "当前已是最新版本"
          else -> "内置公共加速线路并自动切换"
        },
        trailing = {
          IosStatusPill(text = stateLabel, color = stateColor, showDot = false)
        },
        showChevron = !updateChecking && !updateDownloading,
        onClick = if (!updateChecking && !updateDownloading) onCheckUpdate else null,
      )
      IosSeparator(startInset = 16.dp)
      IosRow(
        title = "自定义加速源",
        subtitle = "仅在特殊网络环境下需要设置",
        value = if (mirrorPrefix.isNotBlank()) "已启用" else "自动",
        showChevron = true,
        onClick = { showMirror = !showMirror },
      )
      if (showMirror) {
        Column(
          modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          TextField(
            value = mirrorDraft,
            onValueChange = { mirrorDraft = it; mirrorMsg = null },
            singleLine = true,
            placeholder = { Text("留空自动选择，如 https://ghfast.top/") },
            colors = minimalTextFieldColors(),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (mirrorPrefix.isNotBlank()) {
              IosTextButton(
                text = "恢复自动",
                color = Ios.secondaryLabel(),
                onClick = {
                  onSaveMirror("").onSuccess {
                    mirrorDraft = ""
                    mirrorError = false
                    mirrorMsg = "已恢复自动选择"
                  }
                },
              )
            }
            IosTextButton(
              text = "应用",
              onClick = {
                onSaveMirror(mirrorDraft).onSuccess { saved ->
                  mirrorDraft = saved
                  mirrorError = false
                  mirrorMsg = if (saved.isBlank()) "已恢复自动选择" else "已优先使用：$saved"
                }.onFailure {
                  mirrorError = true
                  mirrorMsg = it.message ?: "加速源格式无效"
                }
              },
            )
          }
          if (!mirrorMsg.isNullOrBlank()) {
            Text(
              text = mirrorMsg.orEmpty(),
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
              color = if (mirrorError) Ios.red() else Ios.green(),
            )
          }
        }
      }
    }

    if (updateDownloading) {
      IosCard {
        Column(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          LinearProgressIndicator(
            progress = { updateProgressPct.coerceIn(0, 100) / 100f },
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(50)),
            color = Ios.tint(),
            trackColor = Ios.fill(),
          )
          val sizeText = if (updateTotalBytes > 0L) {
            String.format(
              "%.1f / %.1f MB",
              updateDownloadedBytes / (1024f * 1024f),
              updateTotalBytes / (1024f * 1024f),
            )
          } else {
            "$updateProgressPct%"
          }
          Text(
            text = "正在下载并校验 APK · $sizeText",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = Ios.secondaryLabel(),
          )
        }
      }
    }

    if (updateInfo?.hasUpdate == true) {
      IosCard {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "新版本 v${updateInfo.latestVersion}",
              style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
              color = TextPrimary,
              modifier = Modifier.weight(1f),
            )
            if (updateInfo.publishedAt.isNotBlank()) {
              Text(
                text = updateInfo.publishedAt.take(10),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = Ios.tertiaryLabel(),
              )
            }
          }
          if (updateInfo.notes.isNotBlank()) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Ios.fill())
                .padding(12.dp),
            ) {
              ReleaseNotesMarkdown(markdown = updateInfo.notes, modifier = Modifier.fillMaxWidth())
            }
          }
        }
      }

      IosPrimaryButton(
        text = when {
          updateDownloading -> "下载中…"
          hasDownloadedApk && !canInstallPackages -> "授权安装应用"
          hasDownloadedApk -> "安装更新"
          else -> "下载并更新"
        },
        enabled = !updateDownloading && !updateChecking,
        onClick = {
          if (hasDownloadedApk && !canInstallPackages) onOpenInstallPermission() else onDownloadOrInstall()
        },
      )
    }

    IosCard {
      IosRow(
        title = "打开发布页",
        subtitle = "在浏览器中查看版本说明",
        glyph = IosGlyph.LINK,
        glyphTint = Ios.tint(),
        showChevron = true,
        onClick = {
          val url = updateInfo?.releasePageUrl?.takeIf { it.isNotBlank() } ?: DEFAULT_RELEASE_REPO_URL
          runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        },
      )
    }
  }
}
