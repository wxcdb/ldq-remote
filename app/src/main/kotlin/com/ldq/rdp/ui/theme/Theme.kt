package com.ldq.rdp.ui.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeMode(val wireName: String, val displayLabel: String) {
  LIGHT("light", "浅色"),
  DARK("dark", "深色"),
  SYSTEM("system", "跟随系统");

  companion object {
    fun fromWire(raw: String?): AppThemeMode = when (raw?.trim()?.lowercase()) {
      "light" -> LIGHT
      "dark" -> DARK
      else -> SYSTEM
    }
  }
}

/**
 * UI text size, applied as a multiplier on top of the system font scale.
 *
 * The iOS ramp (17sp body / 32sp large title) reads a notch larger on phones than what most
 * Android users are used to, so every step is shifted down: the default ("紧凑", 0.85×) lands on
 * a 14.5sp body, and "标准" (0.92×) on 15.6sp — both close to the 15~16sp that Android apps use.
 * Everything is implemented by shrinking the Compose font scale, which keeps dp spacing, icons and
 * hit targets untouched — only glyphs get smaller.
 */
enum class AppTextSize(
  val wireName: String,
  val displayLabel: String,
  val scale: Float,
  val hint: String,
) {
  SMALLER("smaller", "更小", 0.76f, "正文约 13sp，适合喜欢紧凑列表"),
  COMPACT("compact", "紧凑", 0.83f, "正文约 14.1sp，默认"),
  STANDARD("standard", "标准", 0.90f, "正文约 15.3sp，接近常见 Android 字号"),
  LARGER("larger", "更大", 0.98f, "正文约 16.7sp，适合大屏或视力较弱");

  companion object {
    val default: AppTextSize = COMPACT

    fun fromWire(raw: String?): AppTextSize {
      val key = raw?.trim()?.lowercase()
      return entries.firstOrNull { it.wireName == key } ?: default
    }
  }
}

object AppTextSizePreferences {
  private const val PREFS_NAME = "ldq_ui_prefs"
  private const val KEY_TEXT_SIZE = "ui_text_size"

  private val stateLock = Any()

  @Volatile
  private var stateFlow: MutableStateFlow<AppTextSize>? = null

  fun loadTextSize(context: Context): AppTextSize {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return AppTextSize.fromWire(prefs.getString(KEY_TEXT_SIZE, AppTextSize.default.wireName))
  }

  fun textSizeFlow(context: Context): StateFlow<AppTextSize> {
    stateFlow?.let { return it.asStateFlow() }
    return synchronized(stateLock) {
      val existing = stateFlow
      if (existing != null) {
        existing.asStateFlow()
      } else {
        val created = MutableStateFlow(loadTextSize(context))
        stateFlow = created
        created.asStateFlow()
      }
    }
  }

  fun setTextSize(context: Context, size: AppTextSize) {
    val appCtx = context.applicationContext
    appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_TEXT_SIZE, size.wireName)
      .apply()
    synchronized(stateLock) {
      val flow = stateFlow
      if (flow != null) {
        flow.value = size
      } else {
        stateFlow = MutableStateFlow(size)
      }
    }
  }
}

object AppThemePreferences {
  private const val PREFS_NAME = "ldq_ui_prefs"
  private const val KEY_THEME_MODE = "ui_theme_mode"

  private val stateLock = Any()

  @Volatile
  private var stateFlow: MutableStateFlow<AppThemeMode>? = null

  fun loadThemeMode(context: Context): AppThemeMode {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return AppThemeMode.fromWire(prefs.getString(KEY_THEME_MODE, AppThemeMode.DARK.wireName))
  }

  fun themeFlow(context: Context): StateFlow<AppThemeMode> {
    stateFlow?.let { return it.asStateFlow() }
    return synchronized(stateLock) {
      val existing = stateFlow
      if (existing != null) {
        existing.asStateFlow()
      } else {
        val created = MutableStateFlow(loadThemeMode(context))
        stateFlow = created
        created.asStateFlow()
      }
    }
  }

  fun setThemeMode(context: Context, mode: AppThemeMode) {
    val appCtx = context.applicationContext
    appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_THEME_MODE, mode.wireName)
      .apply()
    synchronized(stateLock) {
      val flow = stateFlow
      if (flow != null) {
        flow.value = mode
      } else {
        stateFlow = MutableStateFlow(mode)
      }
    }
  }
}

private val DarkColorScheme = darkColorScheme(
  primary = DarkLdqPalette.accentWhite,
  onPrimary = DarkLdqPalette.accentOnWhite,
  primaryContainer = DarkLdqPalette.surfaceElevated,
  onPrimaryContainer = DarkLdqPalette.textPrimary,
  secondary = DarkLdqPalette.surfaceElevated,
  onSecondary = DarkLdqPalette.textPrimary,
  secondaryContainer = DarkLdqPalette.surfaceElevated,
  onSecondaryContainer = DarkLdqPalette.textPrimary,
  background = DarkLdqPalette.appBackground,
  onBackground = DarkLdqPalette.textPrimary,
  surface = DarkLdqPalette.surfaceBase,
  onSurface = DarkLdqPalette.textPrimary,
  surfaceVariant = DarkLdqPalette.surfaceSubtle,
  onSurfaceVariant = DarkLdqPalette.textSecondary,
  outline = DarkLdqPalette.hairlineBorder,
  outlineVariant = DarkLdqPalette.hairlineBorder,
  error = DarkLdqPalette.statusDanger,
  onError = DarkLdqPalette.textPrimary,
)

private val LightColorScheme = lightColorScheme(
  primary = LightLdqPalette.accentWhite,
  onPrimary = LightLdqPalette.accentOnWhite,
  primaryContainer = LightLdqPalette.surfaceElevated,
  onPrimaryContainer = LightLdqPalette.textPrimary,
  secondary = LightLdqPalette.surfaceElevated,
  onSecondary = LightLdqPalette.textPrimary,
  secondaryContainer = LightLdqPalette.surfaceElevated,
  onSecondaryContainer = LightLdqPalette.textPrimary,
  background = LightLdqPalette.appBackground,
  onBackground = LightLdqPalette.textPrimary,
  surface = LightLdqPalette.surfaceBase,
  onSurface = LightLdqPalette.textPrimary,
  surfaceVariant = LightLdqPalette.surfaceSubtle,
  onSurfaceVariant = LightLdqPalette.textSecondary,
  outline = LightLdqPalette.hairlineBorder,
  outlineVariant = LightLdqPalette.hairlineBorder,
  error = LightLdqPalette.statusDanger,
  onError = LightLdqPalette.accentOnWhite,
)

fun isNightModeUiMask(uiMode: Int): Boolean =
  (uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

fun resolveEffectiveLightTheme(mode: AppThemeMode, uiMode: Int): Boolean =
  resolveEffectiveLightTheme(mode, systemInDarkTheme = isNightModeUiMask(uiMode))

fun resolveEffectiveLightTheme(mode: AppThemeMode, systemInDarkTheme: Boolean): Boolean =
  when (mode) {
    AppThemeMode.LIGHT -> true
    AppThemeMode.DARK -> false
    AppThemeMode.SYSTEM -> !systemInDarkTheme
  }

/**
 * iOS type ramp. Sizes follow the Human Interface Guidelines so every screen built from
 * MaterialTheme.typography lands on the same rhythm as the reference design.
 *
 * 全站只用这 8 档，不要再在业务代码里写 `.copy(fontSize = …)` 造中间值：
 *
 * | 用途           | 样式          | 字号 |
 * |----------------|---------------|------|
 * | 页面大标题     | headlineLarge | 26   |
 * | 子页/弹窗标题  | titleLarge    | 20   |
 * | 列表行标题     | bodyLarge     | 17   |
 * | 正文/分组标题  | bodyMedium    | 15   |
 * | 次要说明       | bodySmall     | 13   |
 * | 辅助文字       | labelMedium   | 12   |
 * | 注脚           | labelSmall    | 11   |
 * | tab/徽标       | 10            | 10   |
 */
private val IosTypography = Typography(
  displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 41.sp, letterSpacing = 0.2.sp),
  displayMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp),
  displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
  headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.3).sp),
  headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
  headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
  titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 25.sp),
  titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
  titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp),
  bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 22.sp),
  bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 20.sp),
  bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
  labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp),
  labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp),
  labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)

@Composable
fun LdqRemoteTheme(
  themeMode: AppThemeMode? = null,
  textSize: AppTextSize? = null,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val persistedMode by AppThemePreferences.themeFlow(context).collectAsStateWithLifecycle()
  val persistedTextSize by AppTextSizePreferences.textSizeFlow(context).collectAsStateWithLifecycle()
  val resolvedMode = themeMode ?: persistedMode
  val resolvedTextSize = textSize ?: persistedTextSize
  val systemDark = isSystemInDarkTheme()
  val isLight = resolveEffectiveLightTheme(resolvedMode, systemDark)
  val palette = if (isLight) LightLdqPalette else DarkLdqPalette
  val colorScheme = if (isLight) LightColorScheme else DarkColorScheme
  val baseDensity = LocalDensity.current
  val scaledDensity = remember(baseDensity, resolvedTextSize) {
    Density(density = baseDensity.density, fontScale = baseDensity.fontScale * resolvedTextSize.scale)
  }

  CompositionLocalProvider(
    LocalLdqPalette provides palette,
    LocalDensity provides scaledDensity,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = IosTypography,
      content = content,
    )
  }
}
