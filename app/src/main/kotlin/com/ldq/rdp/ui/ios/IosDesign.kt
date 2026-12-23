package com.ldq.rdp.ui.ios

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ldq.rdp.ui.theme.AccentOnWhite
import com.ldq.rdp.ui.theme.AppBackground
import com.ldq.rdp.ui.theme.LocalLdqPalette
import com.ldq.rdp.ui.theme.SurfaceBase
import com.ldq.rdp.ui.theme.TextMuted
import com.ldq.rdp.ui.theme.TextPrimary
import com.ldq.rdp.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * iOS Human Interface Guideline tokens.
 *
 * The app keeps its existing [com.ldq.rdp.ui.theme.LdqColorPalette] semantic names so hundreds of
 * call sites keep working, but every value is tuned to the iOS look: grouped background, hairline
 * separators, tint blue, system green/red/orange and flat white cards with 12dp corner radius.
 */
object Ios {
  val cardRadius = 16.dp
  val cardRadiusLarge = 22.dp
  val rowMinHeight = 52.dp
  /** 页面左右外边距。20dp 在手机上留白偏宽，卡片显得窄，统一收到 14dp。 */
  val gutter = 16.dp
  val separatorInset = 16.dp
  /** 等宽小标签字距，用于 "01 / 当前会话" 这类编号分节标签。 */
  val microTracking = 1.3.sp

  /** 等宽小标签样式：编号、英文栏目名、状态元信息统一走它。 */
  @Composable
  fun micro(): TextStyle = MaterialTheme.typography.labelSmall.copy(
    fontFamily = FontFamily.Monospace,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = microTracking,
  )

  @Composable
  fun tint(): Color = LocalLdqPalette.current.accentCool

  @Composable
  fun green(): Color = LocalLdqPalette.current.statusSuccess

  @Composable
  fun red(): Color = LocalLdqPalette.current.statusDanger

  @Composable
  fun orange(): Color = LocalLdqPalette.current.statusWarning

  @Composable
  fun secondaryLabel(): Color = TextSecondary

  @Composable
  fun tertiaryLabel(): Color = TextMuted

  @Composable
  fun fill(): Color = LocalLdqPalette.current.surfaceElevated

  @Composable
  fun separator(): Color = LocalLdqPalette.current.hairlineBorder.copy(alpha = 0.7f)
}

/** No-ripple click for iOS-like tap feedback (rows/tiles). */
@Composable
fun Modifier.iosClickable(
  enabled: Boolean = true,
  onClick: () -> Unit,
): Modifier {
  val interaction = remember { MutableInteractionSource() }
  return this.then(
    Modifier.clickableNoRipple(interaction, enabled, onClick)
  )
}

@Composable
private fun Modifier.clickableNoRipple(
  interaction: MutableInteractionSource,
  enabled: Boolean,
  onClick: () -> Unit,
): Modifier {
  return this.clickable(
    interactionSource = interaction,
    indication = null,
    enabled = enabled,
    onClick = onClick,
  )
}

/* ------------------------------------------------------------------------------------------ */
/* Glyphs — hand drawn SF Symbols-ish line icons                                              */
/* ------------------------------------------------------------------------------------------ */

enum class IosGlyph {
  CHEVRON_LEFT,
  CHEVRON_RIGHT,
  CHEVRON_DOWN,
  CHEVRON_UP,
  ELLIPSIS,
  ELLIPSIS_VERTICAL,
  PLUS,
  PENCIL,
  MONITOR,
  MONITOR_PLUS,
  WINDOWS,
  ANDROID,
  BOLT,
  GRID,
  DEVICES,
  CLOUD,
  PEOPLE,
  PERSON,
  DISPLAY,
  KEYBOARD,
  LOCK,
  NETWORK,
  FOLDER,
  TRASH,
  DOWNLOAD,
  REFRESH,
  CHECK,
  XMARK,
  INFO,
  SHIELD,
  LINK,
  TERMINAL,
  POWER,
  MOUSE,
  WIFI,
  MIC,
  APPEARANCE,
  TEXT_SIZE,
  QR_CODE,
  CAMERA,
  EYE,
  EYE_SLASH,
  ROTATE,
  ZOOM_FIT,
}

@Composable
fun IosIcon(
  glyph: IosGlyph,
  tint: Color,
  modifier: Modifier = Modifier.size(20.dp),
  strokeWidth: Float = 1.9f,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    // strokeWidth is expressed in dp so icons stay crisp at every size (a fixed pixel ratio
    // made big icons look like solid blocks and small ones too heavy).
    val stroke = Stroke(
      width = strokeWidth.dp.toPx(),
      cap = StrokeCap.Round,
      join = StrokeJoin.Round,
    )
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
      drawLine(
        color = tint,
        start = Offset(w * x1, h * y1),
        end = Offset(w * x2, h * y2),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
      )
    }
    fun roundRect(x: Float, y: Float, rw: Float, rh: Float, r: Float) {
      drawRoundRect(
        color = tint,
        topLeft = Offset(w * x, h * y),
        size = Size(w * rw, h * rh),
        cornerRadius = CornerRadius(w * r, w * r),
        style = stroke,
      )
    }

    when (glyph) {
      IosGlyph.CHEVRON_LEFT -> {
        val p = Path().apply {
          moveTo(w * 0.62f, h * 0.24f); lineTo(w * 0.34f, h * 0.5f); lineTo(w * 0.62f, h * 0.76f)
        }
        drawPath(p, tint, style = stroke)
      }
      IosGlyph.CHEVRON_RIGHT -> {
        val p = Path().apply {
          moveTo(w * 0.40f, h * 0.24f); lineTo(w * 0.68f, h * 0.5f); lineTo(w * 0.40f, h * 0.76f)
        }
        drawPath(p, tint, style = stroke)
      }
      IosGlyph.CHEVRON_DOWN -> {
        val p = Path().apply {
          moveTo(w * 0.24f, h * 0.40f); lineTo(w * 0.5f, h * 0.66f); lineTo(w * 0.76f, h * 0.40f)
        }
        drawPath(p, tint, style = stroke)
      }
      IosGlyph.CHEVRON_UP -> {
        val p = Path().apply {
          moveTo(w * 0.24f, h * 0.60f); lineTo(w * 0.5f, h * 0.34f); lineTo(w * 0.76f, h * 0.60f)
        }
        drawPath(p, tint, style = stroke)
      }
      IosGlyph.ELLIPSIS -> {
        val r = w * 0.085f
        drawCircle(tint, r, Offset(w * 0.5f, h * 0.5f))
        drawCircle(tint, r * 0.92f, Offset(w * 0.26f, h * 0.5f))
        drawCircle(tint, r * 0.92f, Offset(w * 0.74f, h * 0.5f))
      }
      IosGlyph.ELLIPSIS_VERTICAL -> {
        val r = w * 0.085f
        drawCircle(tint, r, Offset(w * 0.5f, h * 0.24f))
        drawCircle(tint, r, Offset(w * 0.5f, h * 0.5f))
        drawCircle(tint, r, Offset(w * 0.5f, h * 0.76f))
      }
      IosGlyph.PLUS -> {
        line(0.5f, 0.2f, 0.5f, 0.8f)
        line(0.2f, 0.5f, 0.8f, 0.5f)
      }
      IosGlyph.XMARK -> {
        line(0.26f, 0.26f, 0.74f, 0.74f)
        line(0.74f, 0.26f, 0.26f, 0.74f)
      }
      IosGlyph.CHECK -> {
        val p = Path().apply {
          moveTo(w * 0.22f, h * 0.52f); lineTo(w * 0.42f, h * 0.72f); lineTo(w * 0.78f, h * 0.30f)
        }
        drawPath(p, tint, style = stroke)
      }
      IosGlyph.PENCIL -> {
        val body = Path().apply {
          moveTo(w * 0.22f, h * 0.78f)
          lineTo(w * 0.30f, h * 0.56f)
          lineTo(w * 0.68f, h * 0.18f)
          lineTo(w * 0.82f, h * 0.32f)
          lineTo(w * 0.44f, h * 0.70f)
          close()
        }
        drawPath(body, tint, style = stroke)
        line(0.30f, 0.56f, 0.44f, 0.70f)
      }
      IosGlyph.MONITOR -> {
        roundRect(0.10f, 0.16f, 0.80f, 0.54f, 0.05f)
        line(0.5f, 0.70f, 0.5f, 0.80f)
        line(0.40f, 0.82f, 0.60f, 0.82f)
      }
      IosGlyph.MONITOR_PLUS -> {
        roundRect(0.08f, 0.20f, 0.66f, 0.46f, 0.06f)
        line(0.41f, 0.66f, 0.41f, 0.80f)
        line(0.26f, 0.82f, 0.56f, 0.82f)
        line(0.84f, 0.56f, 0.84f, 0.86f)
        line(0.69f, 0.71f, 0.99f, 0.71f)
      }
      IosGlyph.QR_CODE -> {
        roundRect(0.10f, 0.10f, 0.30f, 0.30f, 0.05f)
        roundRect(0.60f, 0.10f, 0.30f, 0.30f, 0.05f)
        roundRect(0.10f, 0.60f, 0.30f, 0.30f, 0.05f)
        drawRect(tint, Offset(w * 0.17f, h * 0.17f), Size(w * 0.16f, h * 0.16f))
        drawRect(tint, Offset(w * 0.67f, h * 0.17f), Size(w * 0.16f, h * 0.16f))
        drawRect(tint, Offset(w * 0.17f, h * 0.67f), Size(w * 0.16f, h * 0.16f))
        drawRect(tint, Offset(w * 0.58f, h * 0.58f), Size(w * 0.13f, h * 0.13f))
        drawRect(tint, Offset(w * 0.77f, h * 0.60f), Size(w * 0.13f, h * 0.10f))
        drawRect(tint, Offset(w * 0.60f, h * 0.79f), Size(w * 0.10f, h * 0.11f))
      }
      IosGlyph.CAMERA -> {
        roundRect(0.08f, 0.26f, 0.84f, 0.54f, 0.10f)
        roundRect(0.36f, 0.14f, 0.28f, 0.14f, 0.05f)
        drawCircle(tint, radius = w * 0.155f, center = Offset(w * 0.5f, h * 0.53f), style = stroke)
      }
      IosGlyph.EYE -> {
        val shape = Path().apply {
          moveTo(w * 0.10f, h * 0.52f)
          cubicTo(w * 0.28f, h * 0.24f, w * 0.72f, h * 0.24f, w * 0.90f, h * 0.52f)
          cubicTo(w * 0.72f, h * 0.80f, w * 0.28f, h * 0.80f, w * 0.10f, h * 0.52f)
          close()
        }
        drawPath(shape, tint, style = stroke)
        drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.5f, h * 0.52f), style = stroke)
      }
      IosGlyph.EYE_SLASH -> {
        val shape = Path().apply {
          moveTo(w * 0.10f, h * 0.52f)
          cubicTo(w * 0.28f, h * 0.24f, w * 0.72f, h * 0.24f, w * 0.90f, h * 0.52f)
          cubicTo(w * 0.72f, h * 0.80f, w * 0.28f, h * 0.80f, w * 0.10f, h * 0.52f)
          close()
        }
        drawPath(shape, tint, style = stroke)
        drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.5f, h * 0.52f), style = stroke)
        line(0.16f, 0.14f, 0.84f, 0.88f)
      }
      IosGlyph.ROTATE -> {
        drawArc(
          color = tint,
          startAngle = -70f,
          sweepAngle = 275f,
          useCenter = false,
          style = stroke,
          topLeft = Offset(w * 0.2f, h * 0.2f),
          size = Size(w * 0.6f, h * 0.6f),
        )
        val head = Path().apply {
          moveTo(w * 0.70f, h * 0.12f)
          lineTo(w * 0.92f, h * 0.20f)
          lineTo(w * 0.71f, h * 0.32f)
          close()
        }
        drawPath(head, tint)
      }
      IosGlyph.ZOOM_FIT -> {
        line(0.20f, 0.36f, 0.20f, 0.20f)
        line(0.20f, 0.20f, 0.36f, 0.20f)
        line(0.64f, 0.20f, 0.80f, 0.20f)
        line(0.80f, 0.20f, 0.80f, 0.36f)
        line(0.80f, 0.64f, 0.80f, 0.80f)
        line(0.80f, 0.80f, 0.64f, 0.80f)
        line(0.36f, 0.80f, 0.20f, 0.80f)
        line(0.20f, 0.80f, 0.20f, 0.64f)
        drawCircle(tint, radius = w * 0.10f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
      }
      IosGlyph.APPEARANCE -> {
        drawCircle(tint, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
        drawArc(
          color = tint,
          startAngle = 90f,
          sweepAngle = 180f,
          useCenter = true,
          topLeft = Offset(w * 0.16f, h * 0.16f),
          size = Size(w * 0.68f, h * 0.68f),
        )
      }
      IosGlyph.TEXT_SIZE -> {
        // "Aa": a large glyph next to a small one, the way iOS labels type size.
        line(0.08f, 0.80f, 0.26f, 0.24f)
        line(0.26f, 0.24f, 0.44f, 0.80f)
        line(0.15f, 0.60f, 0.37f, 0.60f)
        drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.68f, h * 0.66f), style = stroke)
        line(0.80f, 0.50f, 0.80f, 0.78f)
      }
      IosGlyph.MIC -> {
        roundRect(0.39f, 0.14f, 0.22f, 0.40f, 0.11f)
        val cup = Path().apply {
          moveTo(w * 0.26f, h * 0.52f)
          cubicTo(w * 0.26f, h * 0.74f, w * 0.37f, h * 0.80f, w * 0.5f, h * 0.80f)
          cubicTo(w * 0.63f, h * 0.80f, w * 0.74f, h * 0.74f, w * 0.74f, h * 0.52f)
        }
        drawPath(cup, tint, style = stroke)
        line(0.5f, 0.80f, 0.5f, 0.88f)
        line(0.38f, 0.88f, 0.62f, 0.88f)
      }
      IosGlyph.DISPLAY -> {
        roundRect(0.08f, 0.18f, 0.84f, 0.52f, 0.05f)
        line(0.24f, 0.34f, 0.52f, 0.34f)
        line(0.24f, 0.50f, 0.68f, 0.50f)
        line(0.5f, 0.70f, 0.5f, 0.82f)
        line(0.36f, 0.84f, 0.64f, 0.84f)
      }
      IosGlyph.WINDOWS -> {
        val cell = 0.36f
        listOf(0.10f, 0.54f).forEach { x ->
          listOf(0.10f, 0.54f).forEach { y ->
            drawRect(
              color = tint,
              topLeft = Offset(w * x, h * y),
              size = Size(w * cell, h * cell),
            )
          }
        }
      }
      IosGlyph.ANDROID -> {
        val head = Path().apply {
          moveTo(w * 0.16f, h * 0.62f)
          cubicTo(w * 0.16f, h * 0.30f, w * 0.84f, h * 0.30f, w * 0.84f, h * 0.62f)
          close()
        }
        drawPath(head, tint)
        line(0.28f, 0.36f, 0.20f, 0.20f)
        line(0.72f, 0.36f, 0.80f, 0.20f)
        drawCircle(Color.White, w * 0.045f, Offset(w * 0.36f, h * 0.47f))
        drawCircle(Color.White, w * 0.045f, Offset(w * 0.64f, h * 0.47f))
        drawRoundRect(
          color = tint,
          topLeft = Offset(w * 0.16f, h * 0.66f),
          size = Size(w * 0.68f, h * 0.10f),
          cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
        )
      }
      IosGlyph.BOLT -> {
        val p = Path().apply {
          moveTo(w * 0.56f, h * 0.08f)
          lineTo(w * 0.26f, h * 0.54f)
          lineTo(w * 0.48f, h * 0.54f)
          lineTo(w * 0.42f, h * 0.92f)
          lineTo(w * 0.74f, h * 0.44f)
          lineTo(w * 0.52f, h * 0.44f)
          close()
        }
        drawPath(p, tint, style = stroke)
      }
      IosGlyph.GRID -> {
        val cell = 0.20f
        val step = 0.30f
        val start = 0.10f
        for (i in 0..2) {
          for (j in 0..2) {
            drawRoundRect(
              color = tint,
              topLeft = Offset(w * (start + i * step), h * (start + j * step)),
              size = Size(w * cell, h * cell),
              cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
            )
          }
        }
      }
      IosGlyph.DEVICES -> {
        roundRect(0.06f, 0.22f, 0.56f, 0.40f, 0.05f)
        line(0.22f, 0.76f, 0.46f, 0.76f)
        roundRect(0.62f, 0.38f, 0.30f, 0.46f, 0.05f)
      }
      IosGlyph.CLOUD -> {
        val p = Path().apply {
          moveTo(w * 0.30f, h * 0.76f)
          cubicTo(w * 0.10f, h * 0.76f, w * 0.08f, h * 0.48f, w * 0.28f, h * 0.46f)
          cubicTo(w * 0.30f, h * 0.24f, w * 0.64f, h * 0.20f, w * 0.68f, h * 0.44f)
          cubicTo(w * 0.90f, h * 0.44f, w * 0.92f, h * 0.76f, w * 0.70f, h * 0.76f)
          close()
        }
        drawPath(p, tint, style = stroke)
      }
      IosGlyph.PEOPLE -> {
        drawCircle(tint, w * 0.13f, Offset(w * 0.34f, h * 0.36f), style = stroke)
        drawCircle(tint, w * 0.11f, Offset(w * 0.72f, h * 0.40f), style = stroke)
        val p = Path().apply {
          moveTo(w * 0.12f, h * 0.80f)
          cubicTo(w * 0.14f, h * 0.58f, w * 0.56f, h * 0.58f, w * 0.58f, h * 0.80f)
        }
        drawPath(p, tint, style = stroke)
        val p2 = Path().apply {
          moveTo(w * 0.62f, h * 0.78f)
          cubicTo(w * 0.64f, h * 0.64f, w * 0.88f, h * 0.64f, w * 0.90f, h * 0.78f)
        }
        drawPath(p2, tint, style = stroke)
      }
      IosGlyph.PERSON -> {
        drawCircle(tint, w * 0.16f, Offset(w * 0.5f, h * 0.32f), style = stroke)
        val p = Path().apply {
          moveTo(w * 0.18f, h * 0.84f)
          cubicTo(w * 0.20f, h * 0.56f, w * 0.80f, h * 0.56f, w * 0.82f, h * 0.84f)
        }
        drawPath(p, tint, style = stroke)
      }
      IosGlyph.KEYBOARD -> {
        roundRect(0.08f, 0.28f, 0.84f, 0.44f, 0.07f)
        line(0.22f, 0.44f, 0.30f, 0.44f)
        line(0.40f, 0.44f, 0.48f, 0.44f)
        line(0.58f, 0.44f, 0.66f, 0.44f)
        line(0.30f, 0.58f, 0.70f, 0.58f)
      }
      IosGlyph.LOCK -> {
        roundRect(0.22f, 0.44f, 0.56f, 0.40f, 0.08f)
        val p = Path().apply {
          moveTo(w * 0.34f, h * 0.44f)
          lineTo(w * 0.34f, h * 0.32f)
          cubicTo(w * 0.34f, h * 0.10f, w * 0.66f, h * 0.10f, w * 0.66f, h * 0.32f)
          lineTo(w * 0.66f, h * 0.44f)
        }
        drawPath(p, tint, style = stroke)
      }
      IosGlyph.NETWORK -> {
        drawCircle(tint, w * 0.34f, Offset(w * 0.5f, h * 0.5f), style = stroke)
        drawOval(
          color = tint,
          topLeft = Offset(w * 0.36f, h * 0.16f),
          size = Size(w * 0.28f, h * 0.68f),
          style = stroke,
        )
        line(0.16f, 0.5f, 0.84f, 0.5f)
      }
      IosGlyph.FOLDER -> {
        val p = Path().apply {
          moveTo(w * 0.12f, h * 0.30f)
          lineTo(w * 0.42f, h * 0.30f)
          lineTo(w * 0.50f, h * 0.40f)
          lineTo(w * 0.88f, h * 0.40f)
          lineTo(w * 0.88f, h * 0.78f)
          lineTo(w * 0.12f, h * 0.78f)
          close()
        }
        drawPath(p, tint, style = stroke)
      }
      IosGlyph.TRASH -> {
        line(0.16f, 0.28f, 0.84f, 0.28f)
        line(0.40f, 0.18f, 0.60f, 0.18f)
        val p = Path().apply {
          moveTo(w * 0.24f, h * 0.28f)
          lineTo(w * 0.30f, h * 0.86f)
          lineTo(w * 0.70f, h * 0.86f)
          lineTo(w * 0.76f, h * 0.28f)
        }
        drawPath(p, tint, style = stroke)
        line(0.44f, 0.42f, 0.44f, 0.72f)
        line(0.56f, 0.42f, 0.56f, 0.72f)
      }
      IosGlyph.DOWNLOAD -> {
        line(0.5f, 0.14f, 0.5f, 0.66f)
        val p = Path().apply {
          moveTo(w * 0.30f, h * 0.46f); lineTo(w * 0.5f, h * 0.68f); lineTo(w * 0.70f, h * 0.46f)
        }
        drawPath(p, tint, style = stroke)
        line(0.22f, 0.86f, 0.78f, 0.86f)
      }
      IosGlyph.REFRESH -> {
        drawArc(
          color = tint,
          startAngle = 50f,
          sweepAngle = 270f,
          useCenter = false,
          topLeft = Offset(w * 0.16f, h * 0.16f),
          size = Size(w * 0.68f, h * 0.68f),
          style = stroke,
        )
        val head = Path().apply {
          moveTo(w * 0.84f, h * 0.12f)
          lineTo(w * 0.84f, h * 0.36f)
          lineTo(w * 0.60f, h * 0.30f)
          close()
        }
        drawPath(head, tint)
      }
      IosGlyph.INFO -> {
        drawCircle(tint, w * 0.36f, Offset(w * 0.5f, h * 0.5f), style = stroke)
        line(0.5f, 0.46f, 0.5f, 0.70f)
        drawCircle(tint, w * 0.045f, Offset(w * 0.5f, h * 0.32f))
      }
      IosGlyph.TERMINAL -> {
        roundRect(0.10f, 0.14f, 0.80f, 0.72f, 0.10f)
        line(0.26f, 0.36f, 0.42f, 0.50f)
        line(0.42f, 0.50f, 0.26f, 0.64f)
        line(0.52f, 0.64f, 0.74f, 0.64f)
      }
      IosGlyph.SHIELD -> {
        val p = Path().apply {
          moveTo(w * 0.5f, h * 0.10f)
          lineTo(w * 0.84f, h * 0.24f)
          lineTo(w * 0.84f, h * 0.52f)
          cubicTo(w * 0.84f, h * 0.74f, w * 0.66f, h * 0.86f, w * 0.5f, h * 0.92f)
          cubicTo(w * 0.34f, h * 0.86f, w * 0.16f, h * 0.74f, w * 0.16f, h * 0.52f)
          lineTo(w * 0.16f, h * 0.24f)
          close()
        }
        drawPath(p, tint, style = stroke)
      }
      IosGlyph.LINK -> {
        val p = Path().apply {
          moveTo(w * 0.42f, h * 0.58f)
          lineTo(w * 0.58f, h * 0.42f)
        }
        drawPath(p, tint, style = stroke)
        roundRect(0.12f, 0.50f, 0.34f, 0.30f, 0.14f)
        roundRect(0.54f, 0.20f, 0.34f, 0.30f, 0.14f)
      }
      IosGlyph.POWER -> {
        drawCircle(tint, w * 0.30f, Offset(w * 0.5f, h * 0.56f), style = stroke)
        line(0.5f, 0.14f, 0.5f, 0.44f)
      }
      IosGlyph.MOUSE -> {
        val p = Path().apply {
          moveTo(w * 0.5f, h * 0.12f)
          cubicTo(w * 0.28f, h * 0.12f, w * 0.22f, h * 0.34f, w * 0.22f, h * 0.56f)
          lineTo(w * 0.22f, h * 0.72f)
          cubicTo(w * 0.22f, h * 0.88f, w * 0.78f, h * 0.88f, w * 0.78f, h * 0.72f)
          lineTo(w * 0.78f, h * 0.56f)
          cubicTo(w * 0.78f, h * 0.34f, w * 0.72f, h * 0.12f, w * 0.5f, h * 0.12f)
          close()
        }
        drawPath(p, tint, style = stroke)
        line(0.5f, 0.16f, 0.5f, 0.42f)
      }
      IosGlyph.WIFI -> {
        val p = Path().apply {
          arcTo(
            androidx.compose.ui.geometry.Rect(Offset(w * 0.10f, h * 0.24f), Size(w * 0.80f, h * 0.56f)),
            200f,
            140f,
            true,
          )
        }
        drawPath(p, tint, style = stroke)
        val p2 = Path().apply {
          arcTo(
            androidx.compose.ui.geometry.Rect(Offset(w * 0.26f, h * 0.40f), Size(w * 0.48f, h * 0.40f)),
            200f,
            140f,
            true,
          )
        }
        drawPath(p2, tint, style = stroke)
        drawCircle(tint, w * 0.055f, Offset(w * 0.5f, h * 0.78f))
      }
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Layout primitives                                                                          */
/* ------------------------------------------------------------------------------------------ */

/** Full screen page: grouped background + sticky 44dp nav bar + scrollable body. */
@Composable
fun IosPage(
  title: String,
  onBack: (() -> Unit)? = null,
  trailing: @Composable RowScope.() -> Unit = {},
  showDivider: Boolean = true,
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
    IosNavBar(title = title, onBack = onBack, trailing = trailing, showDivider = showDivider)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = Ios.gutter)
        .padding(top = 18.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
      content = content,
    )
  }
}

typealias RowScope = androidx.compose.foundation.layout.RowScope

@Composable
fun IosNavBar(
  title: String,
  onBack: (() -> Unit)? = null,
  trailing: @Composable RowScope.() -> Unit = {},
  showDivider: Boolean = true,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(44.dp)
        .padding(horizontal = 6.dp),
    ) {
      if (onBack != null) {
        Box(
          modifier = Modifier
            .align(Alignment.CenterStart)
            .size(40.dp)
            .clip(CircleShape)
            .iosClickable(onClick = onBack),
          contentAlignment = Alignment.Center,
        ) {
          IosIcon(glyph = IosGlyph.CHEVRON_LEFT, tint = TextPrimary, modifier = Modifier.size(23.dp), strokeWidth = 2.6f)
        }
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.align(Alignment.Center),
      )
      Row(
        modifier = Modifier.align(Alignment.CenterEnd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        content = trailing,
      )
    }
    if (showDivider) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(0.5.dp)
          .background(Ios.separator()),
      )
    }
  }
}

/** Large title header used on tab roots: mono kicker + oversized bold title. */
@Composable
fun IosLargeHeader(
  title: String,
  subtitle: String? = null,
  kicker: String? = null,
  trailing: @Composable RowScope.() -> Unit = {},
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    if (!kicker.isNullOrBlank()) {
      Row(
        modifier = Modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
      ) {
        Box(
          modifier = Modifier
            .size(width = 5.dp, height = 5.dp)
            .clip(CircleShape)
            .background(Ios.tint()),
        )
        Text(
          text = kicker,
          style = Ios.micro(),
          color = Ios.secondaryLabel(),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = Ios.micro(),
            color = Ios.tertiaryLabel(),
            modifier = Modifier.padding(top = 4.dp),
          )
        }
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = trailing,
      )
    }
  }
}

/** Grouped card container: 12dp radius, flat fill, hairline inner separators. */
@Composable
fun IosCard(
  modifier: Modifier = Modifier,
  radius: Dp = Ios.cardRadius,
  color: Color = SurfaceBase,
  content: @Composable ColumnScope.() -> Unit,
) {
  val palette = LocalLdqPalette.current
  val isLight = palette.isLight
  val shape = RoundedCornerShape(radius)
  Column(
    modifier = modifier
      .fillMaxWidth()
      .shadow(
        elevation = if (isLight) 1.dp else 0.dp,
        shape = shape,
        ambientColor = Color.Black.copy(alpha = 0.10f),
        spotColor = Color.Black.copy(alpha = 0.10f),
      )
      .clip(shape)
      .background(color)
      .border(BorderStroke(1.dp, palette.hairlineBorder), shape),
    content = content,
  )
}

@Composable
fun IosSectionHeader(
  text: String,
  trailing: String? = null,
  modifier: Modifier = Modifier,
  collapsed: Boolean? = null,
  onClick: (() -> Unit)? = null,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .then(if (onClick != null) Modifier.iosClickable(onClick = onClick) else Modifier)
      .padding(start = 0.dp, end = 0.dp, top = 2.dp, bottom = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier = Modifier
          .size(width = 3.dp, height = 11.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(Ios.tint().copy(alpha = 0.9f)),
      )
      Text(
        text = text,
        style = Ios.micro().copy(fontSize = 12.sp, lineHeight = 16.sp),
        color = TextPrimary.copy(alpha = 0.86f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
      )
      if (collapsed != null) {
        IosIcon(
          glyph = if (collapsed) IosGlyph.CHEVRON_DOWN else IosGlyph.CHEVRON_UP,
          tint = Ios.tertiaryLabel(),
          modifier = Modifier.size(13.dp),
          strokeWidth = 2.0f,
        )
      }
    }
    if (!trailing.isNullOrBlank()) {
      Text(
        text = trailing,
        style = Ios.micro(),
        color = Ios.tertiaryLabel(),
      )
    }
  }
}

@Composable
fun IosGroupTitle(text: String, trailing: String? = null, modifier: Modifier = Modifier) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(start = 2.dp, end = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier = Modifier
          .size(width = 3.dp, height = 10.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(Ios.tint().copy(alpha = 0.9f)),
      )
      Text(
        text = text,
        style = Ios.micro().copy(fontSize = 12.sp, lineHeight = 16.sp),
        color = TextPrimary.copy(alpha = 0.86f),
      )
    }
    if (!trailing.isNullOrBlank()) {
      Text(
        text = trailing,
        style = Ios.micro(),
        color = Ios.tertiaryLabel(),
      )
    }
  }
}

/** Small grey caption above a grouped card — the iOS Settings section label. */
@Composable
fun IosGroupLabel(text: String, trailing: String? = null, modifier: Modifier = Modifier) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(start = 4.dp, end = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier = Modifier
          .size(width = 3.dp, height = 10.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(Ios.tint().copy(alpha = 0.9f)),
      )
      Text(
        text = text,
        style = Ios.micro().copy(fontSize = 12.sp, lineHeight = 16.sp),
        color = Ios.secondaryLabel(),
      )
    }
    if (!trailing.isNullOrBlank()) {
      Text(
        text = trailing,
        style = Ios.micro(),
        color = Ios.tertiaryLabel(),
      )
    }
  }
}

@Composable
fun IosSeparator(startInset: Dp = Ios.separatorInset) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(start = startInset)
      .height(0.5.dp)
      .background(Ios.separator()),
  )
}

/**
 * Generic iOS list row: leading glyph tile, title, optional subtitle, optional value, chevron.
 */
@Composable
fun IosRow(
  title: String,
  subtitle: String? = null,
  value: String? = null,
  glyph: IosGlyph? = null,
  glyphTint: Color = Ios.tint(),
  glyphBackground: Color? = null,
  showChevron: Boolean = false,
  danger: Boolean = false,
  trailing: (@Composable () -> Unit)? = null,
  onClick: (() -> Unit)? = null,
  minHeight: Dp = Ios.rowMinHeight,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .then(if (onClick != null) Modifier.iosClickable(onClick = onClick) else Modifier)
      .heightIn(min = minHeight)
      .padding(horizontal = 16.dp, vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (glyph != null) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(glyphBackground ?: glyphTint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
      ) {
        IosIcon(glyph = glyph, tint = glyphTint, modifier = Modifier.size(20.dp), strokeWidth = 1.8f)
      }
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
        color = if (danger) Ios.red() else TextPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 15.sp, lineHeight = 19.sp),
          color = Ios.tertiaryLabel(),
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (value != null) {
      Text(
        text = value,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
        color = Ios.secondaryLabel(),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    trailing?.invoke()
    if (showChevron) {
      IosIcon(
        glyph = IosGlyph.CHEVRON_RIGHT,
        tint = Ios.tertiaryLabel().copy(alpha = 0.55f),
        modifier = Modifier.size(14.dp),
        strokeWidth = 2.4f,
      )
    }
  }
}

/** iOS style switch: green track when on, spring animation. */
@Composable
fun IosSwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  enabled: Boolean = true,
) {
  val trackColor by animateColorAsState(
    targetValue = when {
      !enabled -> LocalLdqPalette.current.borderStrong.copy(alpha = 0.55f)
      checked -> Ios.green()
      else -> LocalLdqPalette.current.borderStrong.copy(alpha = 0.45f)
    },
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "track",
  )
  val offset by animateFloatAsState(
    targetValue = if (checked) 1f else 0f,
    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
    label = "knob",
  )
  Box(
    modifier = Modifier
      .size(width = 46.dp, height = 26.dp)
      .alpha(if (enabled) 1f else 0.85f)
      .clip(RoundedCornerShape(13.dp))
      .background(trackColor)
      .then(
        if (enabled) {
          Modifier.iosClickable { onCheckedChange(!checked) }
        } else {
          Modifier
        }
      ),
    contentAlignment = Alignment.CenterStart,
  ) {
    val palette = LocalLdqPalette.current
    val knobColor = if (checked && !palette.isLight) palette.accentOnWhite else Color.White
    Box(
      modifier = Modifier
        .padding(horizontal = 2.dp)
        .graphicsLayer { translationX = offset * 20.dp.toPx() }
        .size(22.dp)
        .shadow(1.dp, CircleShape)
        .background(knobColor, CircleShape),
    )
  }
}

/** Switch row: title + subtitle on the left, switch on the right. */
@Composable
fun IosSwitchRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  subtitle: String? = null,
  enabled: Boolean = true,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .then(
        if (enabled) Modifier.iosClickable { onCheckedChange(!checked) } else Modifier
      )
      .padding(horizontal = 16.dp, vertical = 12.dp),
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
    IosSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
  }
}

/** Big tinted filled button (iOS "进入桌面" / primary action). */
@Composable
fun IosPrimaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  color: Color = Ios.tint(),
  contentColor: Color = AccentOnWhite,
  height: Dp = 52.dp,
) {
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()
  val bg by animateColorAsState(
    targetValue = when {
      !enabled -> color.copy(alpha = 0.35f)
      pressed -> color.copy(alpha = 0.82f)
      else -> color
    },
    label = "btn",
  )
  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(height)
      .clip(RoundedCornerShape(50))
      .background(bg)
      .iosClickable(enabled = enabled, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
      color = contentColor,
      maxLines = 1,
    )
  }
}

/** Text-only accent button. */
@Composable
fun IosTextButton(
  text: String,
  onClick: () -> Unit,
  color: Color = Ios.tint(),
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .iosClickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
      color = color,
      maxLines = 1,
    )
  }
}

/** Rounded status pill, e.g. 在线 / 离线 / 检测中. */
@Composable
fun IosStatusPill(
  text: String,
  color: Color,
  filled: Boolean = false,
  modifier: Modifier = Modifier,
  onDark: Boolean = false,
  showDot: Boolean = true,
) {
  val bg = when {
    filled -> color
    onDark -> Color.Black.copy(alpha = 0.45f)
    else -> color.copy(alpha = 0.12f)
  }
  val fg = if (filled) AccentOnWhite else if (onDark) Color.White else color
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(50))
      .background(bg)
      .padding(horizontal = 9.dp, vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    if (showDot) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(if (onDark && !filled) color else if (filled) AccentOnWhite else color),
      )
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
      color = fg,
      maxLines = 1,
    )
  }
}

/** Capsule chip like "全部设备". */
@Composable
fun IosChip(
  text: String,
  glyph: IosGlyph? = null,
  selected: Boolean = false,
  onClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val bg = if (selected) {
    Ios.tint()
  } else {
    LocalLdqPalette.current.surfaceElevated
  }
  val fg = if (selected) AccentOnWhite else TextPrimary
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(50))
      .background(bg)
      .then(if (onClick != null) Modifier.iosClickable(onClick = onClick) else Modifier)
      .height(34.dp)
      .padding(horizontal = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    if (glyph != null) {
      IosIcon(glyph = glyph, tint = fg, modifier = Modifier.size(16.dp), strokeWidth = 2.0f)
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
      color = fg,
      maxLines = 1,
    )
  }
}

/** Circular icon button used in large-title headers. */
@Composable
fun IosCircleButton(
  glyph: IosGlyph,
  onClick: () -> Unit,
  tint: Color = Ios.tint(),
  background: Color = LocalLdqPalette.current.surfaceElevated,
  size: Dp = 34.dp,
  iconSize: Dp = 18.dp,
) {
  Box(
    modifier = Modifier
      .size(size)
      .clip(CircleShape)
      .background(background)
      .iosClickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    IosIcon(glyph = glyph, tint = tint, modifier = Modifier.size(iconSize), strokeWidth = 2.1f)
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Bottom tab bar                                                                             */
/* ------------------------------------------------------------------------------------------ */

data class IosTab(val label: String, val glyph: IosGlyph)

@Composable
fun IosTabBar(
  tabs: List<IosTab>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalLdqPalette.current
  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(palette.surfaceBase),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(1.dp)
        .background(palette.hairlineBorder),
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .height(62.dp)
        .padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      tabs.forEachIndexed { index, tab ->
        val active = index == selectedIndex
        val color = if (active) Ios.tint() else Ios.tertiaryLabel()
        Column(
          modifier = Modifier
            .weight(1f)
            .fillMaxSize()
            .iosClickable { onSelect(index) },
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(50))
              .background(if (active) Ios.tint().copy(alpha = 0.14f) else Color.Transparent)
              .padding(horizontal = 14.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center,
          ) {
            IosIcon(glyph = tab.glyph, tint = color, modifier = Modifier.size(22.dp), strokeWidth = 1.9f)
          }
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall.copy(
              fontSize = 10.sp,
              fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
              letterSpacing = 0.8.sp,
            ),
            color = color,
            maxLines = 1,
          )
        }
      }
    }
  }
}

/**
 * Drop-in replacement for AlertDialog that renders a full screen page instead of a floating
 * window: sticky nav bar with a back chevron, scrollable body and a pinned action bar.
 *
 * The parameter list intentionally mirrors Material3's AlertDialog so existing call sites only
 * need to swap the function name; the decorative parameters are accepted and ignored.
 */
@Composable
fun IosDialogPage(
  onDismissRequest: () -> Unit,
  title: @Composable () -> Unit,
  text: @Composable () -> Unit,
  confirmButton: @Composable () -> Unit,
  dismissButton: @Composable () -> Unit = {},
  containerColor: Color = Color.Unspecified,
  titleContentColor: Color = Color.Unspecified,
  textContentColor: Color = Color.Unspecified,
  shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(0.dp),
) {
  androidx.activity.compose.BackHandler(onBack = onDismissRequest)
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(AppBackground)
      .statusBarsPadding(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(52.dp)
        .padding(start = 8.dp, end = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .iosClickable(onClick = onDismissRequest),
        contentAlignment = Alignment.Center,
      ) {
        IosIcon(IosGlyph.CHEVRON_LEFT, TextPrimary, Modifier.size(23.dp), strokeWidth = 2.6f)
      }
      Box(modifier = Modifier.weight(1f)) {
        Box(modifier = Modifier.align(Alignment.Center)) {
          androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides TextPrimary,
          ) {
            title()
          }
        }
      }
    }
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .padding(horizontal = Ios.gutter, vertical = 4.dp),
    ) {
      androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.material3.LocalContentColor provides TextPrimary,
      ) {
        text()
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
        .background(SurfaceBase)
        .navigationBarsPadding()
        .padding(horizontal = Ios.gutter, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Box { dismissButton() }
      Box { confirmButton() }
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* Segmented control + input row                                                              */
/* ------------------------------------------------------------------------------------------ */

/**
 * iOS UISegmentedControl: a translucent gray track with a white sliding pill. Used instead of
 * loose chips when the options are a mutually exclusive pair (add device / my code, scan / pin).
 */
@Composable
fun IosSegmented(
  items: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalLdqPalette.current
  val track = palette.surfaceSubtle
  val pill = palette.surfaceElevated
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(50))
      .background(track)
      .border(BorderStroke(1.dp, palette.hairlineBorder), RoundedCornerShape(50))
      .padding(3.dp)
      .height(36.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    items.forEachIndexed { index, label ->
      val selected = index == selectedIndex
      Box(
        modifier = Modifier
          .weight(1f)
          .height(30.dp)
          .then(
            if (selected) {
              Modifier
                .clip(RoundedCornerShape(50))
                .background(pill)
                .border(BorderStroke(1.dp, palette.borderStrong.copy(alpha = 0.7f)), RoundedCornerShape(50))
            } else {
              Modifier
            }
          )
          .iosClickable { onSelect(index) },
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge.copy(
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
          ),
          color = if (selected) TextPrimary else Ios.secondaryLabel(),
          maxLines = 1,
        )
      }
    }
  }
}

/**
 * Inset-grouped text field: fixed-width label on the left, value right aligned. Matches the
 * "备注名称 / 办公室" row in iOS Settings forms without Material's floating label.
 */
@Composable
fun IosInputRow(
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  placeholder: String = "",
  password: Boolean = false,
  revealed: Boolean = false,
  monospace: Boolean = false,
  fontSize: Int = 17,
  keyboardType: KeyboardType = KeyboardType.Text,
  capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
  enabled: Boolean = true,
  onToggleReveal: (() -> Unit)? = null,
  trailing: (@Composable () -> Unit)? = null,
) {
  val textStyle = MaterialTheme.typography.bodyLarge.copy(
    fontSize = fontSize.sp,
    color = if (enabled) TextPrimary else Ios.tertiaryLabel(),
    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
    textAlign = TextAlign.End,
  )
  // 页面滚到键盘上方：聚焦后立刻对齐一次，等 IME 动画收尾再补一次，避免输入框被键盘压住。
  val bringIntoView = remember { BringIntoViewRequester() }
  val scope = rememberCoroutineScope()
  val rowModifier = modifier
    .fillMaxWidth()
    .bringIntoViewRequester(bringIntoView)
  Row(
    modifier = rowModifier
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
    )
    BasicTextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = true,
      enabled = enabled,
      textStyle = textStyle,
      cursorBrush = SolidColor(Ios.tint()),
      keyboardOptions = KeyboardOptions(
        keyboardType = keyboardType,
        capitalization = capitalization,
      ),
      visualTransformation = if (password && !revealed) {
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
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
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
    if (onToggleReveal != null) {
      Box(
        modifier = Modifier
          .size(28.dp)
          .clip(RoundedCornerShape(50))
          .iosClickable(onClick = onToggleReveal),
        contentAlignment = Alignment.Center,
      ) {
        IosIcon(
          glyph = if (revealed) IosGlyph.EYE else IosGlyph.EYE_SLASH,
          tint = Ios.tertiaryLabel(),
          modifier = Modifier.size(17.dp),
          strokeWidth = 1.7f,
        )
      }
    }
    if (trailing != null) trailing()
  }
}

/** Gray explanatory footnote that sits under a grouped card, iOS settings style. */
@Composable
fun IosFootnote(text: String, modifier: Modifier = Modifier) {
  Text(
    text = text,
    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp),
    color = Ios.tertiaryLabel(),
    modifier = modifier.padding(horizontal = 4.dp),
  )
}

/** Single-select row with a trailing blue check, iOS Settings style. */
@Composable
fun IosChoiceRow(
  title: String,
  subtitle: String? = null,
  selected: Boolean,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .then(if (enabled) Modifier.iosClickable(onClick = onClick) else Modifier)
      .heightIn(min = 48.dp)
      .padding(horizontal = 16.dp, vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
        color = if (enabled) TextPrimary else Ios.tertiaryLabel(),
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
      IosIcon(
        glyph = IosGlyph.CHECK,
        tint = Ios.tint(),
        modifier = Modifier.size(17.dp),
        strokeWidth = 2.6f,
      )
    }
  }
}

/** Multi-select row with a rounded checkbox. */
@Composable
fun IosCheckRow(
  title: String,
  subtitle: String? = null,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .iosClickable(onClick = onClick)
      .heightIn(min = 48.dp)
      .padding(horizontal = 16.dp, vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
          color = Ios.tertiaryLabel(),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Box(
      modifier = Modifier
        .size(24.dp)
        .clip(RoundedCornerShape(7.dp))
        .background(
          if (selected) Ios.tint() else Ios.tertiaryLabel().copy(alpha = 0.10f)
        ),
      contentAlignment = Alignment.Center,
    ) {
      if (selected) {
        IosIcon(IosGlyph.CHECK, AccentOnWhite, Modifier.size(14.dp), strokeWidth = 3.0f)
      }
    }
  }
}

@Composable
fun IosSlider(
  value: Float,
  onValueChange: (Float) -> Unit,
  valueRange: ClosedFloatingPointRange<Float>,
  onValueChangeFinished: (() -> Unit)? = null,
) {
  val activeColor = Ios.tint()
  val inactiveColor = Ios.fill()
  val borderColor = Ios.tertiaryLabel().copy(alpha = 0.25f)
  val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
  val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
  var widthPx by remember { mutableStateOf(0f) }
  // keep latest callbacks so long-lived pointerInput blocks never invoke stale lambdas
  val latestOnValueChange by rememberUpdatedState(onValueChange)
  val latestOnFinished by rememberUpdatedState(onValueChangeFinished)

  fun emitAt(x: Float) {
    if (widthPx <= 0f) return
    val ratio = (x / widthPx).coerceIn(0f, 1f)
    latestOnValueChange(valueRange.start + ratio * span)
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(36.dp)
      .onSizeChanged { widthPx = it.width.toFloat() }
      .pointerInput(valueRange, widthPx) {
        detectTapGestures { offset ->
          emitAt(offset.x)
          latestOnFinished?.invoke()
        }
      }
      .pointerInput(valueRange, widthPx) {
        detectHorizontalDragGestures(
          onDragStart = { offset -> emitAt(offset.x) },
          onHorizontalDrag = { change, _ -> emitAt(change.position.x) },
          onDragEnd = { latestOnFinished?.invoke() },
          onDragCancel = { latestOnFinished?.invoke() },
        )
      },
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val centerY = size.height / 2f
      val trackHeight = 4.dp.toPx()
      val radius = trackHeight / 2f
      drawRoundRect(
        color = inactiveColor,
        topLeft = Offset(0f, centerY - radius),
        size = Size(size.width, trackHeight),
        cornerRadius = CornerRadius(radius, radius),
      )
      drawRoundRect(
        color = activeColor,
        topLeft = Offset(0f, centerY - radius),
        size = Size(size.width * fraction, trackHeight),
        cornerRadius = CornerRadius(radius, radius),
      )
      val thumbRadius = 11.dp.toPx()
      val thumbX = (size.width * fraction).coerceIn(thumbRadius, size.width - thumbRadius)
      drawCircle(color = Color.White, radius = thumbRadius, center = Offset(thumbX, centerY))
      drawCircle(
        color = borderColor,
        radius = thumbRadius,
        center = Offset(thumbX, centerY),
        style = Stroke(width = 1.dp.toPx()),
      )
    }
  }
}

