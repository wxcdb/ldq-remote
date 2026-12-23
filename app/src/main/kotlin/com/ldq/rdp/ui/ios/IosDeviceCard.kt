package com.ldq.rdp.ui.ios

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.model.normalizeHostOs
import com.ldq.rdp.tunnel.HostProbeStatus
import com.ldq.rdp.ui.theme.AccentOnWhite
import com.ldq.rdp.ui.theme.LocalLdqPalette
import com.ldq.rdp.ui.theme.StatusSuccess
import com.ldq.rdp.ui.theme.TextPrimary

/**
 * 0.6.31 紧凑横排设备卡：左侧 128x88 封面缩略图 + 在线胶囊，中间名称与元信息，右侧进入箭头。
 *
 *  [ 128x88 壁纸/渐变 | 名称 (17sp)        › ]
 *  [ 在线 pill         | 主机 · 传输方式      ]
 */
@Composable
fun IosDeviceCard(
  profile: ConnectionProfile,
  isLiveSession: Boolean,
  probeStatus: HostProbeStatus?,
  wallpaperBitmap: ImageBitmap?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  hasStandalonePortForward: Boolean = false,
) {
  val isOnline = isLiveSession || probeStatus?.online == true
  val isProbed = isLiveSession || probeStatus?.probed == true
  val isOffline = isProbed && !isOnline
  val hostOs = normalizeHostOs(probeStatus?.hostOs).ifBlank { normalizeHostOs(profile.hostOs) }
  val name = profile.name.ifBlank {
    when (hostOs) {
      "darwin" -> "Mac 主机"
      "android" -> "Android 设备"
      else -> profile.host.ifBlank { "远程主机" }
    }
  }
  val meta = buildString {
    val target = profile.host.trim()
    append(target.ifEmpty { "远程主机" })
    when {
      profile.sessionProtocol.name == "DIRECT_STREAM" && profile.transportMode.name == "RELAY_ONLY" -> append(" · 串流中继")
      profile.sessionProtocol.name == "DIRECT_STREAM" -> append(" · 串流 P2P")
      profile.transportMode.name == "DIRECT_TCP" -> append(" · RDP 直连")
      profile.transportMode.name == "RELAY_ONLY" -> append(" · RDP 中继")
      else -> append(" · RDP P2P")
    }
  }

  IosCard(modifier = modifier) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(88.dp)
        .alpha(if (isOffline) 0.82f else 1f)
        .iosClickable(onClick = onClick),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .width(128.dp)
          .fillMaxHeight(),
      ) {
        if (wallpaperBitmap != null) {
          Image(
            bitmap = wallpaperBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxSize()
              .alpha(if (isOffline) 0.88f else 1f),
          )
        } else {
          val dark = !LocalLdqPalette.current.isLight
          val colors = when (hostOs) {
            "darwin" -> if (dark) listOf(Color(0xFF5A6472), Color(0xFF39414C)) else listOf(Color(0xFFC3CBD9), Color(0xFF8A98AC))
            "android" -> if (dark) listOf(Color(0xFF4C6D57), Color(0xFF2F4A38)) else listOf(Color(0xFFA9D6B6), Color(0xFF6FAF87))
            else -> if (dark) listOf(Color(0xFF5B6870), Color(0xFF39444B)) else listOf(Color(0xFFAFC0CB), Color(0xFF7C93A1))
          }
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(Brush.linearGradient(colors)),
            contentAlignment = Alignment.Center,
          ) {
            IosIcon(
              glyph = when (hostOs) {
                "android" -> IosGlyph.ANDROID
                else -> IosGlyph.MONITOR
              },
              tint = Color.White.copy(alpha = 0.85f),
              modifier = Modifier.size(34.dp),
              strokeWidth = 1.7f,
            )
          }
        }
        if (isOnline) {
          Row(
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(8.dp)
              .clip(RoundedCornerShape(50))
              .background(Color.Black.copy(alpha = 0.42f))
              .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Box(
              modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(Color(0xFF32D74B)),
            )
            Text(
              text = if (isLiveSession) "会话中" else "在线",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
              color = Color.White,
            )
          }
        }
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .padding(start = 16.dp, end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = name,
          style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, fontWeight = FontWeight.Normal),
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = meta,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = Ios.tertiaryLabel(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (hasStandalonePortForward) {
            Text(
              text = "端口映射中",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
              color = StatusSuccess,
              modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(StatusSuccess.copy(alpha = 0.14f))
                .padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
      }

      IosIcon(
        glyph = IosGlyph.CHEVRON_RIGHT,
        tint = Ios.tertiaryLabel().copy(alpha = 0.5f),
        modifier = Modifier
          .padding(end = 14.dp)
          .size(15.dp),
        strokeWidth = 2.6f,
      )
    }
  }
}
/**
 * 程序化设备封面：深青底 + 荧光绿光晕 + 同心弧线 + 细网格，用来代替原型图里的大幅摄影图，
 * 不增加任何位图体积。设备详情页、配对页的卡片也复用它。
 */
@Composable
fun DuCoverArt(
  hostOs: String,
  modifier: Modifier = Modifier,
  dimmed: Boolean = false,
  showGlyph: Boolean = true,
) {
  val isLight = LocalLdqPalette.current.isLight
  val base = if (isLight) {
    when (hostOs) {
      "darwin" -> listOf(Color(0xFFD4E3DD), Color(0xFFA9C3BC), Color(0xFFDCE7E1))
      "android" -> listOf(Color(0xFFD5E8CB), Color(0xFFA5C9A3), Color(0xFFDDEBD5))
      else -> listOf(Color(0xFFD3E3DF), Color(0xFFA3C2BD), Color(0xFFD9E6E2))
    }
  } else {
    when (hostOs) {
      "darwin" -> listOf(Color(0xFF1B343A), Color(0xFF112226), Color(0xFF080F10))
      "android" -> listOf(Color(0xFF1A3D2D), Color(0xFF10261E), Color(0xFF070F0C))
      else -> listOf(Color(0xFF15403E), Color(0xFF0E2928), Color(0xFF071010))
    }
  }
  val halo = if (isLight) Color(0xFF1D5955) else Color(0xFFD8FF3E)
  val line = if (isLight) Color(0xFF0E1A18) else Color(0xFFEDF2E8)
  Box(modifier = modifier.clipToBounds()) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      drawRect(
        brush = Brush.linearGradient(
          colors = base,
          start = Offset(0f, 0f),
          end = Offset(w, h),
        )
      )
      val focus = Offset(w * 0.74f, h * 0.46f)
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(halo.copy(alpha = if (dimmed) 0.07f else 0.20f), Color.Transparent),
          center = focus,
          radius = w * 0.52f,
        ),
        radius = w * 0.52f,
        center = focus,
      )
      val arcPaint = Stroke(width = 1.dp.toPx())
      listOf(0.20f, 0.34f, 0.50f, 0.70f).forEachIndexed { index, ratio ->
        drawCircle(
          color = line.copy(alpha = if (index == 2) 0.13f else 0.07f),
          radius = w * ratio,
          center = focus,
          style = arcPaint,
        )
      }
      // 斜向细网格，只铺在右侧 2/3，左侧保持干净留给状态胶囊
      val step = 26.dp.toPx()
      var x = w * 0.28f
      while (x < w + h) {
        drawLine(
          color = line.copy(alpha = 0.05f),
          start = Offset(x, 0f),
          end = Offset(x - h * 0.55f, h),
          strokeWidth = 1f,
        )
        x += step
      }
      drawLine(
        color = line.copy(alpha = 0.06f),
        start = Offset(0f, h * 0.82f),
        end = Offset(w, h * 0.62f),
        strokeWidth = 1f,
      )
      // 霓虹绿细线点缀
      drawLine(
        color = halo.copy(alpha = if (dimmed) 0.25f else 0.75f),
        start = Offset(w * 0.56f, h * 0.70f),
        end = Offset(w * 0.88f, h * 0.56f),
        strokeWidth = 1.6.dp.toPx(),
      )
      drawCircle(
        color = halo.copy(alpha = if (dimmed) 0.35f else 0.95f),
        radius = 2.dp.toPx(),
        center = Offset(w * 0.88f, h * 0.56f),
      )
    }
    if (showGlyph) {
      IosIcon(
        glyph = when (hostOs) {
          "android" -> IosGlyph.ANDROID
          "darwin" -> IosGlyph.MONITOR
          else -> IosGlyph.MONITOR
        },
        tint = line.copy(alpha = if (isLight) 0.16f else 0.20f),
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .padding(end = 26.dp)
          .size(92.dp),
        strokeWidth = 1.1f,
      )
    }
  }
}

/** Small inline notice used for update / pairing feedback instead of snackbars and dialogs. */
@Composable
fun IosInlineNotice(
  text: String,
  color: Color = Ios.tint(),
  action: String? = null,
  onAction: (() -> Unit)? = null,
  onDismiss: (() -> Unit)? = null,
) {
  val shape = RoundedCornerShape(14.dp)
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .background(color.copy(alpha = 0.10f))
      .border(BorderStroke(1.dp, color.copy(alpha = 0.24f)), shape)
      .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    IosIcon(IosGlyph.INFO, color, Modifier.size(15.dp))
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp),
      color = color,
      modifier = Modifier.weight(1f),
      maxLines = 3,
      overflow = TextOverflow.Ellipsis,
    )
    if (action != null && onAction != null) {
      IosTextButton(text = action, onClick = onAction, color = color)
    } else if (onDismiss != null) {
      Box(
        modifier = Modifier
          .size(22.dp)
          .clip(CircleShape)
          .iosClickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
      ) {
        IosIcon(IosGlyph.XMARK, color.copy(alpha = 0.8f), Modifier.size(12.dp), strokeWidth = 2.4f)
      }
    }
  }
}

/** Rounded empty state used when no device has been paired yet. */
@Composable
fun IosEmptyState(title: String, message: String, actionText: String, onAction: () -> Unit) {
  IosCard(modifier = Modifier.heightIn(min = 0.dp), radius = Ios.cardRadiusLarge) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 30.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .size(60.dp)
          .clip(RoundedCornerShape(18.dp))
          .background(Ios.tint().copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
      ) {
        IosIcon(IosGlyph.DEVICES, Ios.tint(), Modifier.size(28.dp), strokeWidth = 1.7f)
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
        color = TextPrimary,
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
        color = Ios.tertiaryLabel(),
      )
      IosPrimaryButton(
        text = actionText,
        onClick = onAction,
        modifier = Modifier.padding(top = 8.dp),
        height = 46.dp,
      )
    }
  }
}