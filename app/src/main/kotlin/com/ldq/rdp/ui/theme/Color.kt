package com.ldq.rdp.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class LdqColorPalette(
  val isLight: Boolean,
  val appBackground: Color,
  val surfaceBase: Color,
  val surfaceElevated: Color,
  val surfaceSubtle: Color,
  val hairlineBorder: Color,
  val borderStrong: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val textMuted: Color,
  val accentWhite: Color,
  val accentOnWhite: Color,
  val accentCool: Color,
  val statusSuccess: Color,
  val statusWarning: Color,
  val statusDanger: Color,
  val cardOfflineBg: Color,
  val cardOfflineBorder: Color,
  val bannerWarningText: Color,
  val controlledAccent: Color,
  val controlledPanelBg: Color,
  val controlledPanelBorder: Color,
  val controlledBtnText: Color,
  val controlledSummaryText: Color,
  val controlledChevronTint: Color,
  val remotePanelBg: Color,
  val remotePanelBorder: Color,
  val portForwardAccent: Color,
  val portForwardPanelBg: Color,
  val portForwardPanelBorder: Color,
  val markdownLink: Color,
  val markdownInlineCodeBg: Color,
  val osWindowsBgOnline: Color,
  val osWindowsFgOnline: Color,
  val osMacBgOnline: Color,
  val osMacFgOnline: Color,
  val osAndroidBg: Color,
  val osAndroidFg: Color,
  val dragGhostBgReady: Color,
  val dragGhostBgIdle: Color,
  val dirStroke: Color,
  val dirFill: Color,
  val driveAccent: Color,
)

// "渡" dark palette: deep teal-black canvas, layered dark teal surfaces, single lime accent.
val DarkLdqPalette = LdqColorPalette(
  isLight = false,
  appBackground = Color(0xFF0B1112),
  surfaceBase = Color(0xFF121B1C),
  surfaceElevated = Color(0xFF182526),
  surfaceSubtle = Color(0xFF10191A),
  hairlineBorder = Color(0xFF243031),
  borderStrong = Color(0xFF334344),
  textPrimary = Color(0xFFEDF2E8),
  textSecondary = Color(0xFF93A39E),
  textMuted = Color(0xFF637672),
  accentWhite = Color(0xFFD8FF3E),
  accentOnWhite = Color(0xFF101705),
  accentCool = Color(0xFFD8FF3E),
  statusSuccess = Color(0xFFD8FF3E),
  statusWarning = Color(0xFFFFB65C),
  statusDanger = Color(0xFFFF6B5E),
  cardOfflineBg = Color(0xFF0E1516),
  cardOfflineBorder = Color(0xFF223031),
  bannerWarningText = Color(0xFFFFC46B),
  controlledAccent = Color(0xFF5FD6C8),
  controlledPanelBg = Color(0xFF0E2425),
  controlledPanelBorder = Color(0x555FD6C8),
  controlledBtnText = Color(0xFFBFEFE8),
  controlledSummaryText = Color(0xFF9FE0D6),
  controlledChevronTint = Color(0xFF5FD6C8),
  remotePanelBg = Color(0xFF13261E),
  remotePanelBorder = Color(0x55D8FF3E),
  portForwardAccent = Color(0xFF7FB7FF),
  portForwardPanelBg = Color(0xFF111E29),
  portForwardPanelBorder = Color(0x557FB7FF),
  markdownLink = Color(0xFF5FD6C8),
  markdownInlineCodeBg = Color(0xFF203031),
  osWindowsBgOnline = Color(0x26D8FF3E),
  osWindowsFgOnline = Color(0xFFD8FF3E),
  osMacBgOnline = Color(0x1AEDF2E8),
  osMacFgOnline = Color(0xFFEDF2E8),
  osAndroidBg = Color(0x245FD6C8),
  osAndroidFg = Color(0xFF5FD6C8),
  dragGhostBgReady = Color(0xEE102822),
  dragGhostBgIdle = Color(0xEE203031),
  dirStroke = Color(0xFFFFB65C),
  dirFill = Color(0xFFFFB65C).copy(alpha = 0.22f),
  driveAccent = Color(0xFF7FB7FF),
)

// "渡" light palette: warm paper canvas with deep teal as the tint; the lime is reserved for dark.
val LightLdqPalette = LdqColorPalette(
  isLight = true,
  appBackground = Color(0xFFF0F3EC),
  surfaceBase = Color(0xFFFFFFFF),
  surfaceElevated = Color(0xFFE6EBE1),
  surfaceSubtle = Color(0xFFF6F8F2),
  hairlineBorder = Color(0xFFD9E0D5),
  borderStrong = Color(0xFFC0CBBE),
  textPrimary = Color(0xFF0E1A18),
  textSecondary = Color(0xFF4E625D),
  textMuted = Color(0xFF7D908A),
  accentWhite = Color(0xFF1D5955),
  accentOnWhite = Color(0xFFF3F8EE),
  accentCool = Color(0xFF1D5955),
  statusSuccess = Color(0xFF3F7A00),
  statusWarning = Color(0xFFB25E00),
  statusDanger = Color(0xFFC9392E),
  cardOfflineBg = Color(0xFFF5F7F1),
  cardOfflineBorder = Color(0xFFD9E0D5),
  bannerWarningText = Color(0xFF8A4A00),
  controlledAccent = Color(0xFF1D5955),
  controlledPanelBg = Color(0xFFEAF3F1),
  controlledPanelBorder = Color(0xFFB5D2CD),
  controlledBtnText = Color(0xFF13413E),
  controlledSummaryText = Color(0xFF164B47),
  controlledChevronTint = Color(0xFF1D5955),
  remotePanelBg = Color(0xFFEDF5EA),
  remotePanelBorder = Color(0xFFB7D6A8),
  portForwardAccent = Color(0xFF3F6FA8),
  portForwardPanelBg = Color(0xFFEEF3F9),
  portForwardPanelBorder = Color(0xFFC2D3E6),
  markdownLink = Color(0xFF1D5955),
  markdownInlineCodeBg = Color(0xFFE9EEE5),
  osWindowsBgOnline = Color(0x261D5955),
  osWindowsFgOnline = Color(0xFF1D5955),
  osMacBgOnline = Color(0x14000000),
  osMacFgOnline = Color(0xFF0E1A18),
  osAndroidBg = Color(0x1A1D7A6E),
  osAndroidFg = Color(0xFF1D7A6E),
  dragGhostBgReady = Color(0xF5E4F0E9),
  dragGhostBgIdle = Color(0xF5FFFFFF),
  dirStroke = Color(0xFFB25E00),
  dirFill = Color(0xFFB25E00).copy(alpha = 0.16f),
  driveAccent = Color(0xFF3F6FA8),
)

val LocalLdqPalette = staticCompositionLocalOf { DarkLdqPalette }

val AppBackground: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.appBackground
val SurfaceBase: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.surfaceBase
val SurfaceElevated: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.surfaceElevated
val SurfaceSubtle: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.surfaceSubtle
val HairlineBorder: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.hairlineBorder
val BorderStrong: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.borderStrong

val TextPrimary: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.textPrimary
val TextSecondary: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.textSecondary
val TextMuted: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.textMuted

val AccentWhite: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.accentWhite
val AccentOnWhite: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.accentOnWhite
val AccentCool: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.accentCool

val StatusSuccess: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.statusSuccess
val StatusWarning: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.statusWarning
val StatusDanger: Color
  @Composable @ReadOnlyComposable get() = LocalLdqPalette.current.statusDanger

// Kept as semantic aliases for theme stability.
val SkyBlue: Color
  @Composable @ReadOnlyComposable get() = AccentCool
val DeepSlate: Color
  @Composable @ReadOnlyComposable get() = AppBackground
val PanelSlate: Color
  @Composable @ReadOnlyComposable get() = SurfaceBase
val BorderSlate: Color
  @Composable @ReadOnlyComposable get() = HairlineBorder
val MintGreen: Color
  @Composable @ReadOnlyComposable get() = StatusSuccess
val AmberWarn: Color
  @Composable @ReadOnlyComposable get() = StatusWarning
