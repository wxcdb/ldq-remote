package com.ldq.rdp.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.model.PortForwardDirection
import com.ldq.rdp.model.PortForwardRule
import com.ldq.rdp.model.PortForwardStatus
import com.ldq.rdp.model.TransportMode
import com.ldq.rdp.model.normalizePortForwardRules
import com.ldq.rdp.rdp.StatsCalculator
import com.ldq.rdp.tunnel.StandalonePortForwardSessionUi
import com.ldq.rdp.ui.components.MinimalChip
import com.ldq.rdp.ui.components.MinimalSwitchRow
import com.ldq.rdp.ui.session.PortForwardRuleEditorContent
import com.ldq.rdp.ui.theme.BorderStrong
import com.ldq.rdp.ui.theme.HairlineBorder
import com.ldq.rdp.ui.theme.StatusDanger
import com.ldq.rdp.ui.theme.StatusSuccess
import com.ldq.rdp.ui.theme.StatusWarning
import com.ldq.rdp.ui.theme.SurfaceBase
import com.ldq.rdp.ui.theme.SurfaceElevated
import com.ldq.rdp.ui.theme.SurfaceSubtle
import com.ldq.rdp.ui.theme.TextMuted
import com.ldq.rdp.ui.theme.TextPrimary
import com.ldq.rdp.ui.theme.TextSecondary

@Composable
internal fun StandalonePortForwardDialog(
  profile: ConnectionProfile,
  standaloneSession: StandalonePortForwardSessionUi?,
  rcLiveStatuses: List<PortForwardStatus>,
  rcReverseUnsupported: Boolean,
  isRemoteSessionLive: Boolean,
  peerControlDenied: Boolean,
  peerIdleAccessDenied: Boolean = false,
  onToggleStandalone: (Boolean) -> Unit,
  onSaveRules: (List<PortForwardRule>) -> String?,
  onDismiss: () -> Unit,
) {
  var showEditor by remember(profile.id) { mutableStateOf(false) }
  var editingRule by remember(profile.id) { mutableStateOf<PortForwardRule?>(null) }
  var editorEpoch by remember(profile.id) { mutableIntStateOf(0) }
  var inlineNotice by remember(profile.id) { mutableStateOf<String?>(null) }

  val isDirectTcp = profile.transportMode == TransportMode.DIRECT_TCP
  val isStandaloneEnabled = standaloneSession != null
  val liveStatuses = standaloneSession?.statuses ?: rcLiveStatuses
  val revUnsupported = standaloneSession?.reverseUnsupported ?: rcReverseUnsupported
  val hasLiveRunner = isStandaloneEnabled || (isRemoteSessionLive && !isDirectTcp)

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(18.dp),
      color = SurfaceBase,
      border = BorderStroke(1.dp, BorderStrong),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = "TCP 端口映射 · ${profile.name.ifBlank { profile.tunnelRoom.ifBlank { "远端主机" } }}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = when {
                standaloneSession?.connected == true ->
                  "已建立端口映射隧道 (${standaloneSession.modeLabel.ifBlank { "隧道" }})"
                standaloneSession?.connecting == true -> "正在建立端口映射隧道..."
                isRemoteSessionLive && !isDirectTcp -> "当前在远控会话内运行；开启下方独立开关后，断开远控仍将保持映射"
                else -> "不依赖远控状态，断开远控后仍可独立运行"
              },
              style = MaterialTheme.typography.labelSmall,
              color = TextMuted,
            )
          }
          TextButton(
            onClick = {
              if (showEditor) {
                showEditor = false
                editingRule = null
              } else {
                onDismiss()
              }
            },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
          ) {
            Text(if (showEditor) "返回" else "关闭", color = TextSecondary)
          }
        }

        if (showEditor) {
          PortForwardRuleEditorContent(
            existingRule = editingRule,
            existingRules = profile.portForwards,
            editorResetKey = editorEpoch,
            showHeaderTitle = true,
            compactLabels = true,
            onSaveRule = { _, nextRules ->
              val err = onSaveRules(nextRules)
              if (err != null) {
                inlineNotice = err
              } else {
                inlineNotice = null
                showEditor = false
                editingRule = null
              }
            },
            onCancel = {
              showEditor = false
              editingRule = null
            },
          )
        } else {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = SurfaceElevated,
            border = BorderStroke(1.dp, HairlineBorder),
          ) {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
              MinimalSwitchRow(
                title = "独立端口映射",
                subtitle = when {
                  isDirectTcp -> "IP 直连模式未使用加密隧道，无法开启独立端口映射"
                  peerControlDenied && !isStandaloneEnabled -> "对方未允许你控制此设备，无法建立端口映射隧道"
                  peerIdleAccessDenied && !isStandaloneEnabled -> "对方未开启“允许未远控本机时查看文件或转发端口”，无法开启独立端口映射"
                  isStandaloneEnabled -> "已开启：端口映射正在独立通道运行，多设备可同时开启，远控断开也不会中断"
                  else -> "开启后无需连接远控桌面即可运行端口转发，断开远控时也不会中断"
                },
                checked = isStandaloneEnabled,
                enabled = !isDirectTcp && ((!peerControlDenied && !peerIdleAccessDenied) || isStandaloneEnabled),
                onCheckedChange = { checked ->
                  inlineNotice = null
                  onToggleStandalone(checked)
                },
              )
            }
          }

          val bannerErr = inlineNotice ?: standaloneSession?.error
          if (!bannerErr.isNullOrBlank()) {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
              color = StatusDanger.copy(alpha = 0.12f),
              border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.45f)),
            ) {
              Text(
                text = bannerErr,
                style = MaterialTheme.typography.bodySmall,
                color = StatusDanger,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              )
            }
          }

          if (isDirectTcp) {
            Text(
              text = "直连 TCP 模式未使用加密隧道，暂不支持双向端口映射。",
              style = MaterialTheme.typography.bodySmall,
              color = TextMuted,
            )
          } else {
            if (revUnsupported) {
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = StatusWarning.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.4f)),
              ) {
                Text(
                  text = "提示：当前被控端版本较旧，暂不支持反向端口映射（正向映射可用）。",
                  style = MaterialTheme.typography.bodySmall,
                  color = StatusWarning,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "仅绑定 127.0.0.1 · 实时热生效",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
              )
              MinimalChip(
                label = "+ 新增规则",
                selected = true,
                onClick = {
                  editingRule = null
                  editorEpoch++
                  showEditor = true
                },
              )
            }

            if (profile.portForwards.isEmpty()) {
              Text(
                text = "暂无映射规则，点击右上角「+ 新增规则」添加正向或反向端口映射。",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
              )
            } else {
              val statusMap = remember(liveStatuses) { liveStatuses.associateBy { it.ruleId } }
              profile.portForwards.forEachIndexed { idx, rule ->
                val ruleStatus = statusMap[rule.id]
                val isRev = rule.direction == PortForwardDirection.REVERSE
                val title = rule.name.ifBlank { "规则 ${idx + 1}" }
                val mappingDesc = if (isRev) {
                  "被控端 127.0.0.1:${rule.remotePort} → 本机 ${rule.localHost.ifBlank { "127.0.0.1" }}:${rule.localPort}"
                } else {
                  "本机 127.0.0.1:${rule.localPort} → 被控端 ${rule.remoteHost.ifBlank { "127.0.0.1" }}:${rule.remotePort}"
                }
                val statusPair: Pair<String, Color> = when {
                  !rule.enabled -> "已停用" to TextMuted
                  !hasLiveRunner -> "未开启（请开启上方独立开关或进入远控）" to TextMuted
                  ruleStatus != null && ruleStatus.error.isNotBlank() -> ruleStatus.error to StatusDanger
                  ruleStatus != null && ruleStatus.active -> {
                    val tx = StatsCalculator.formatBytesTotal(ruleStatus.bytesTx)
                    val rx = StatsCalculator.formatBytesTotal(ruleStatus.bytesRx)
                    "运行中 · ${ruleStatus.activeConns} 连接 · ↑$tx ↓$rx" to StatusSuccess
                  }
                  else -> "正在同步映射..." to StatusWarning
                }
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(10.dp),
                  color = SurfaceSubtle,
                  border = BorderStroke(1.dp, HairlineBorder),
                ) {
                  Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    MinimalSwitchRow(
                      title = "[${rule.direction.label}] $title",
                      subtitle = mappingDesc,
                      checked = rule.enabled,
                      onCheckedChange = { checked ->
                        val nextRules = normalizePortForwardRules(
                          profile.portForwards.map { r -> if (r.id == rule.id) r.copy(enabled = checked) else r },
                        )
                        val err = onSaveRules(nextRules)
                        if (err != null) inlineNotice = err else inlineNotice = null
                      },
                    )
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = statusPair.first,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusPair.second,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                      )
                      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MinimalChip(
                          label = "编辑",
                          selected = false,
                          onClick = {
                            editingRule = rule
                            editorEpoch++
                            showEditor = true
                          },
                        )
                        MinimalChip(
                          label = "删除",
                          selected = false,
                          onClick = {
                            val nextRules = normalizePortForwardRules(
                              profile.portForwards.filterNot { it.id == rule.id },
                            )
                            val err = onSaveRules(nextRules)
                            if (err != null) inlineNotice = err else inlineNotice = null
                          },
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
