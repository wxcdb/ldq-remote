package com.ldq.rdp.ui.ios

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ldq.rdp.model.RelayPoolEntry
import com.ldq.rdp.model.isFreeP2PRelayEntry
import com.ldq.rdp.ui.theme.AppBackground
import com.ldq.rdp.ui.theme.TextPrimary

/**
 * Unified iOS style relay-nodes page used by both the bottom "云节点" tab, the
 * "输入配对码" page and the per-device node pickers. A single "已启用" set drives both new-device pairing
 * defaults and the relays this device mounts as a host.
 */
@Composable
fun IosRelayPoolPage(
  title: String,
  entries: List<RelayPoolEntry>,
  enabledIds: List<String>,
  onBack: () -> Unit,
  onToggle: (List<String>) -> Unit,
  onAdd: () -> Unit,
  onEdit: (RelayPoolEntry) -> Unit,
  onDelete: (String) -> Unit,
  onSyncFreeNodes: (() -> Unit)? = null,
  syncing: Boolean = false,
  syncingStatus: String? = null,
  syncingIsError: Boolean = false,
  onDismissStatus: (() -> Unit)? = null,
) {
  var pendingDelete by remember { mutableStateOf<String?>(null) }
  val isEmpty = entries.isEmpty()
  val enabledSet = enabledIds.map { it.trim() }.toSet()
  val enabledCount = entries.count { it.id in enabledSet }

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
        IosCircleButton(IosGlyph.PLUS, onClick = onAdd, size = 32.dp, iconSize = 16.dp)
      },
    )

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = Ios.gutter)
        .padding(top = 16.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      IosCard {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Ios.tint().copy(alpha = 0.12f)),
              contentAlignment = Alignment.Center,
            ) {
              IosIcon(IosGlyph.CLOUD, Ios.tint(), Modifier.size(23.dp), strokeWidth = 1.9f)
            }
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = if (isEmpty) "还没有云节点" else "${entries.size} 个云节点",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
              )
              Text(
                text = if (isEmpty) {
                  "未添加节点时只能在同一局域网内连接"
                } else {
                  "已启用 $enabledCount 个 · 用于新设备配对与本机被控挂载"
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = Ios.secondaryLabel(),
              )
            }
            if (syncing) {
              IosStatusPill(text = "同步中", color = Ios.orange(), showDot = false)
            }
          }

          Text(
            text = "启用的节点用于新设备配对和本机被控挂载；未启用时仅在同一局域网直连。节点只在中继转发时承载加密流量，看不到你的屏幕，也无法解密内容。",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = Ios.tertiaryLabel(),
          )

          IosPrimaryButton(
            text = if (isEmpty) "添加第一个节点" else "添加节点",
            height = 44.dp,
            onClick = onAdd,
          )
        }
      }

      if (!isEmpty) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          IosGroupLabel(text = "节点", trailing = "已启用 $enabledCount/${entries.size}")
          IosCard {
            entries.forEachIndexed { index, entry ->
              if (index > 0) IosSeparator(startInset = 58.dp)
              val enabled = entry.id in enabledSet
              val official = isFreeP2PRelayEntry(entry)
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .iosClickable {
                    if (syncing) return@iosClickable
                    pendingDelete = null
                    val clean = enabledIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                    val next = if (enabled) {
                      clean.filterNot { it == entry.id }
                    } else {
                      clean + entry.id
                    }
                    onToggle(next)
                  }
                  .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(32.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(9.dp))
                    .background(Ios.tint().copy(alpha = 0.12f)),
                  contentAlignment = Alignment.Center,
                ) {
                  IosIcon(IosGlyph.CLOUD, Ios.tint(), Modifier.size(18.dp), strokeWidth = 1.9f)
                }
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(
                      text = entry.name.ifBlank { entry.addr },
                      style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                      color = TextPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f, fill = false),
                    )
                    if (official) {
                      Text(
                        text = "官方",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Ios.green(),
                        modifier = Modifier
                          .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                          .background(Ios.green().copy(alpha = 0.12f))
                          .padding(horizontal = 6.dp, vertical = 1.dp),
                      )
                    }
                  }
                  Text(
                    text = entry.addr,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = Ios.tertiaryLabel(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (!official) {
                  Box(
                    modifier = Modifier
                      .size(30.dp)
                      .clip(CircleShape)
                      .iosClickable {
                        pendingDelete = null
                        onEdit(entry)
                      },
                    contentAlignment = Alignment.Center,
                  ) {
                    IosIcon(IosGlyph.PENCIL, Ios.tertiaryLabel(), Modifier.size(16.dp))
                  }
                }
                if (pendingDelete == entry.id) {
                  IosTextButton(
                    text = "确认删除",
                    color = Ios.red(),
                    onClick = {
                      pendingDelete = null
                      onDelete(entry.id)
                    },
                  )
                } else {
                  Box(
                    modifier = Modifier
                      .size(30.dp)
                      .clip(CircleShape)
                      .iosClickable { pendingDelete = entry.id },
                    contentAlignment = Alignment.Center,
                  ) {
                    IosIcon(
                      IosGlyph.TRASH,
                      Ios.tertiaryLabel().copy(alpha = 0.85f),
                      Modifier.size(16.dp),
                      strokeWidth = 1.9f,
                    )
                  }
                }
                Box(
                  modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (enabled) Ios.tint() else Ios.fill()),
                  contentAlignment = Alignment.Center,
                ) {
                  if (enabled) {
                    IosIcon(IosGlyph.CHECK, com.ldq.rdp.ui.theme.AccentOnWhite, Modifier.size(14.dp), strokeWidth = 2.8f)
                  }
                }
              }
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IosGroupLabel("节点来源")
        IosCard {
          if (onSyncFreeNodes != null) {
            IosRow(
              title = if (syncing) "正在同步免费节点…" else "同步 LDQ 免费 P2P 节点",
              subtitle = "拉取公开节点并合并到列表",
              glyph = IosGlyph.REFRESH,
              glyphTint = Ios.green(),
              showChevron = !syncing,
              trailing = if (syncing) {
                {
                  CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 1.8.dp,
                    color = Ios.tint(),
                  )
                }
              } else {
                null
              },
              onClick = if (syncing) null else onSyncFreeNodes,
            )
          }
        }
      }

      if (!syncingStatus.isNullOrBlank()) {
        IosCard(color = (if (syncingIsError) Ios.red() else Ios.green()).copy(alpha = 0.10f)) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = syncingStatus,
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
              color = if (syncingIsError) Ios.red() else Ios.green(),
              modifier = Modifier.weight(1f),
            )
            if (onDismissStatus != null) {
              IosTextButton(
                text = "关闭",
                color = if (syncingIsError) Ios.red() else Ios.green(),
                onClick = onDismissStatus,
              )
            }
          }
        }
      }

      Text(
        text = "点击节点可切换启用状态；勾选后本机会挂载到该节点，新设备配对也会默认使用。删除节点不会影响已保存的设备。",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
        color = Ios.tertiaryLabel(),
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }
  }
}
