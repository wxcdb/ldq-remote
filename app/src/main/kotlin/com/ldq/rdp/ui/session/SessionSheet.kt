package com.ldq.rdp.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ldq.rdp.ui.components.MinimalGlyph
import com.ldq.rdp.ui.ios.Ios
import com.ldq.rdp.ui.ios.IosGlyph
import com.ldq.rdp.ui.ios.IosIcon
import com.ldq.rdp.ui.ios.IosSegmented
import com.ldq.rdp.ui.ios.IosSeparator
import com.ldq.rdp.ui.ios.IosSlider
import com.ldq.rdp.ui.ios.IosSwitch
import com.ldq.rdp.ui.ios.iosClickable
import com.ldq.rdp.ui.theme.LocalLdqPalette
import com.ldq.rdp.ui.theme.TextMuted
import com.ldq.rdp.ui.theme.TextPrimary
import com.ldq.rdp.ui.theme.TextSecondary

/** Corner radius shared by every surface inside the session sheet. */
private val SheetRadius = 14.dp

/** Horizontal gutter used by section titles. */
internal val SheetGutter = 18.dp

/** Inner horizontal inset of a grouped card (rows sit on this line). */
private val SheetContentInset = 16.dp

/**
 * Full-screen host for the rebuilt session control panel.
 *
 * The sheet is docked to one screen edge and always takes exactly a third of the screen:
 * the bottom third in portrait, the right third in landscape.
 */
@Composable
internal fun SessionPanelHost(
  isPortrait: Boolean,
  revealProgress: Float,
  content: @Composable (panelWidth: Dp, panelHeight: Dp) -> Unit,
) {
  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val panelWidth = if (isPortrait) maxWidth else maxWidth / 3f
    val panelHeight = if (isPortrait) maxHeight / 3f else maxHeight
    val density = LocalDensity.current
    val hiddenOffset = with(density) {
      if (isPortrait) panelHeight.toPx() else panelWidth.toPx()
    }
    val progress = revealProgress.coerceIn(0f, 1f)
    val offset = hiddenOffset * (1f - progress)
    val shape = if (isPortrait) {
      RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    } else {
      RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp)
    }
    val alignment = if (isPortrait) Alignment.BottomCenter else Alignment.CenterEnd

    Box(
      modifier = Modifier
        .align(alignment)
        .width(panelWidth)
        .height(panelHeight)
        .graphicsLayer {
          translationY = if (isPortrait) offset else 0f
          translationX = if (isPortrait) 0f else offset
          alpha = (0.35f + progress * 0.65f).coerceIn(0f, 1f)
        }
        .clip(shape)
        .background(LocalLdqPalette.current.surfaceBase),
    ) {
      content(panelWidth, panelHeight)
    }
  }
}

/**
 * Thin translucent grip pinned to the screen edge. Tapping it (or dragging it inwards) opens the
 * session control panel; it replaces the two draggable floating icons.
 */
@Composable
internal fun SessionPanelGrip(
  isPortrait: Boolean,
  visible: Boolean,
  bottomInsetPx: Int = 0,
  onOpen: () -> Unit,
  overlayKey: String = "session_panel_grip",
  overlayRegistry: OverlayBoundsRegistry,
) {
  if (!visible) return
  val density = LocalDensity.current
  val currentOnOpen by rememberUpdatedState(onOpen)
  val gripColor = if (LocalLdqPalette.current.isLight) {
    Color.Black.copy(alpha = 0.16f)
  } else {
    Color.White.copy(alpha = 0.26f)
  }
  val hitWidth = 84.dp
  val hitHeight = 28.dp
  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    // Fully flush with the screen edge: only the keyboard / accessory bar height is reserved,
    // the previous extra 10dp gutter (plus centring the pill inside the hit area) is gone.
    val edgeInset = with(density) { bottomInsetPx.toDp() }
    val modifier = if (isPortrait) {
      Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = edgeInset)
        .width(hitWidth)
        .height(hitHeight)
    } else {
      Modifier
        .align(Alignment.CenterEnd)
        .width(hitHeight)
        .height(hitWidth)
    }
    Box(
      modifier = modifier
        .then(Modifier.registerBlockingOverlay(overlayRegistry, overlayKey))
        .pointerInput(isPortrait) {
          detectTapGestures(onTap = { currentOnOpen() })
        },
      // The pill sits on the very edge of its hit area instead of being centred in it,
      // which is what used to leave a visible gap against the screen border.
      contentAlignment = if (isPortrait) Alignment.BottomCenter else Alignment.CenterEnd,
    ) {
      Box(
        modifier = Modifier
          .then(
            if (isPortrait) Modifier.width(56.dp).height(4.dp) else Modifier.width(4.dp).height(56.dp)
          )
          .background(gripColor, RoundedCornerShape(50)),
      )
    }
  }
}

/**
 * Flat section: a muted caption followed by rows separated by hairlines, no card, no radius.
 * This mirrors desktop-side control panels (e.g. the Windows/macOS remote settings sheet).
 */
@Composable
internal fun SheetSection(
  title: String,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    if (title.isNotBlank()) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
        color = TextMuted,
        modifier = Modifier.padding(start = SheetGutter, end = SheetGutter, top = 18.dp, bottom = 4.dp),
      )
    }
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = SheetContentInset),
      content = content,
    )
  }
}

/** Plain grouped row: title on the left, value + chevron on the right. */
@Composable
@Suppress("UNUSED_PARAMETER")
internal fun SheetRow(
  title: String,
  value: String = "",
  onClick: () -> Unit,
  expanded: Boolean? = null,
  leadingGlyph: MinimalGlyph? = null,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .then(Modifier.iosClickable(onClick = onClick))
      .heightIn(min = 52.dp)
      .padding(vertical = 13.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
      color = TextPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (value.isNotBlank()) {
      Text(
        text = value,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
        color = TextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.End,
        modifier = Modifier.weight(2f),
      )
    }
    IosIcon(
      glyph = if (expanded == true) IosGlyph.CHEVRON_DOWN else IosGlyph.CHEVRON_RIGHT,
      tint = TextMuted.copy(alpha = 0.7f),
      modifier = Modifier
        .padding(start = 6.dp)
        .size(13.dp),
      strokeWidth = 2.4f,
    )
  }
}

/** Grouped row without chevron and without click handling (pure information). */
@Composable
internal fun SheetInfoRow(
  title: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 52.dp)
      .padding(vertical = 13.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
      color = TextPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyLarge.copy(fontSize = 13.sp),
      color = TextSecondary,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.End,
      modifier = Modifier.weight(2.4f),
    )
  }
}

/** Grouped switch row, iOS green track. */
@Composable
internal fun SheetSwitch(
  title: String,
  subtitle: String? = null,
  checked: Boolean,
  enabled: Boolean = true,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .then(if (enabled) Modifier.iosClickable { onCheckedChange(!checked) } else Modifier)
      .heightIn(min = 52.dp)
      .padding(vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
        color = if (enabled) TextPrimary else TextMuted,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
          color = TextMuted,
        )
      }
    }
    IosSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
  }
}

/** Thin separator inset like iOS Settings. */
@Composable
internal fun SheetSeparator(startInset: Dp = 0.dp) {
  IosSeparator(startInset = startInset)
}

/** Blue iOS segmented control. */
@Composable
internal fun SheetSegmented(
  options: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isLight = LocalLdqPalette.current.isLight
  val track = Color(0xFF767680).copy(alpha = if (isLight) 0.12f else 0.26f)
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(top = 8.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(track)
      .padding(3.dp)
      .height(34.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    options.forEachIndexed { index, label ->
      val selected = index == selectedIndex
      Box(
        modifier = Modifier
          .weight(1f)
          .height(34.dp)
          .clip(RoundedCornerShape(8.dp))
          .then(if (selected) Modifier.background(Ios.tint()) else Modifier)
          .iosClickable { onSelect(index) },
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge.copy(
            fontSize = if (options.size >= 4) 12.sp else 13.sp,
            fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Medium,
          ),
          color = if (selected) com.ldq.rdp.ui.theme.AccentOnWhite else TextPrimary,
          maxLines = 1,
        )
      }
    }
  }
}

/** Rounded chip used for preset pickers. */
@Composable
internal fun SheetChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  danger: Boolean = false,
) {
  val palette = LocalLdqPalette.current
  val bg = when {
    !enabled -> palette.surfaceSubtle.copy(alpha = 0.6f)
    selected -> Ios.tint()
    danger -> Ios.red().copy(alpha = 0.12f)
    else -> if (palette.isLight) Color(0xFFEFEFF4) else palette.surfaceElevated
  }
  val fg = when {
    !enabled -> TextMuted.copy(alpha = 0.6f)
    selected -> com.ldq.rdp.ui.theme.AccentOnWhite
    danger -> Ios.red()
    else -> TextPrimary
  }
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(50))
      .background(bg)
      .then(if (enabled) Modifier.iosClickable(onClick = onClick) else Modifier)
      .height(32.dp)
      .padding(horizontal = 12.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp,
        fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal,
      ),
      color = fg,
      maxLines = 1,
      softWrap = false,
    )
  }
}

/** Slider with the iOS look (thin tinted track, white thumb). */
@Composable
internal fun SheetSlider(
  value: Float,
  onValueChange: (Float) -> Unit,
  valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
  onValueChangeFinished: (() -> Unit)? = null,
  enabled: Boolean = true,
  modifier: Modifier = Modifier,
) {
  IosSlider(
    value = value,
    onValueChange = { if (enabled) onValueChange(it) },
    valueRange = valueRange,
    onValueChangeFinished = if (enabled) onValueChangeFinished else null,
  )
}

/** Big square quick action tile (keyboard / rotate / reset zoom). */
@Composable
internal fun SheetTile(
  glyph: IosGlyph,
  label: String,
  active: Boolean = false,
  enabled: Boolean = true,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalLdqPalette.current
  val bg = if (active) Ios.tint().copy(alpha = 0.14f) else palette.surfaceElevated
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(SheetRadius))
      .background(if (enabled) bg else bg.copy(alpha = 0.5f))
      .then(if (enabled) Modifier.iosClickable(onClick = onClick) else Modifier)
      .height(64.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    IosIcon(
      glyph = glyph,
      tint = if (!enabled) TextMuted else if (active) Ios.tint() else TextPrimary,
      modifier = Modifier.size(22.dp),
      strokeWidth = 1.9f,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
      color = if (!enabled) TextMuted else if (active) Ios.tint() else TextSecondary,
      maxLines = 1,
    )
  }
}

/** Small text button used inside cards (e.g. secondary actions). */
@Composable
internal fun SheetTextAction(
  text: String,
  onClick: () -> Unit,
  tint: Color = Ios.tint(),
  enabled: Boolean = true,
) {
  Text(
    text = text,
    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
    color = if (enabled) tint else TextMuted,
    modifier = Modifier
      .then(if (enabled) Modifier.iosClickable(onClick = onClick) else Modifier)
      .padding(horizontal = 4.dp, vertical = 6.dp),
    maxLines = 1,
  )
}


/**
 * iOS-style grabber at the top of the sheet. The header row (title / close button) is gone,
 * so the grabber is the only dismiss affordance on the home page: tap it to fold the panel.
 */
@Composable
internal fun SheetDragHandle(onDismiss: () -> Unit) {
  val isLight = LocalLdqPalette.current.isLight
  val barColor = if (isLight) Color(0xFFC7C7CC) else Color(0xFF48484A)
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(24.dp)
      .pointerInput(Unit) {
        detectTapGestures(onTap = { onDismiss() })
      },
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .width(36.dp)
        .height(4.dp)
        .background(barColor, RoundedCornerShape(50)),
    )
  }
}

/** Neutral pill button used for the inline actions at the top of a sheet page. */
@Composable
internal fun SheetActionButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  val palette = LocalLdqPalette.current
  Box(
    modifier = modifier
      .height(40.dp)
      .clip(RoundedCornerShape(11.dp))
      .background(palette.surfaceElevated)
      .border(0.5.dp, palette.hairlineBorder, RoundedCornerShape(11.dp))
      .then(if (enabled) Modifier.iosClickable(onClick = onClick) else Modifier),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
      color = if (enabled) Ios.tint() else TextMuted,
      maxLines = 1,
      softWrap = false,
    )
  }
}

/** One metric shown inside [SheetMetricsGrid]. */
internal data class SheetMetric(
  val label: String,
  val value: String,
  val detail: String = "",
  val valueColor: Color? = null,
)

/**
 * Compact two-column metric grid. Values are never ellipsized: the label / value / detail
 * triple keeps every field on its own line so the numbers stay readable at a third of the screen.
 */
@Composable
internal fun SheetMetricsGrid(
  metrics: List<SheetMetric>,
  columns: Int = 2,
  modifier: Modifier = Modifier,
) {
  val palette = LocalLdqPalette.current
  val tileBg = if (palette.isLight) Color(0xFFF2F2F7) else palette.surfaceElevated
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    metrics.chunked(columns.coerceAtLeast(1)).forEach { rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        rowItems.forEach { metric ->
          Column(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(12.dp))
              .background(tileBg)
              .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
          ) {
            Text(
              text = metric.label,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
              color = TextMuted,
              maxLines = 1,
              softWrap = false,
            )
            Text(
              text = metric.value,
              style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
              color = metric.valueColor ?: TextPrimary,
              maxLines = 1,
              softWrap = false,
            )
            if (metric.detail.isNotBlank()) {
              Text(
                text = metric.detail,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 14.sp),
                color = TextMuted,
                maxLines = 2,
                softWrap = true,
              )
            }
          }
        }
        // Keep the last row aligned when it holds an odd number of tiles.
        repeat(columns.coerceAtLeast(1) - rowItems.size) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }
}
