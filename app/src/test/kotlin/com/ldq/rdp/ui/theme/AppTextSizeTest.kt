package com.ldq.rdp.ui.theme

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AppTextSizeTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<ComponentActivity>()

  private val context: Context get() = ApplicationProvider.getApplicationContext()

  @Test
  fun defaultsToCompactAndPersistsSelection() {
    assertEquals(AppTextSize.COMPACT, AppTextSize.default)
    assertEquals(AppTextSize.COMPACT, AppTextSize.fromWire(null))
    assertEquals(AppTextSize.COMPACT, AppTextSize.fromWire("  "))
    // 四档必须递增，且「标准」的正文要落在 14.5~16sp（17sp 基准 × 0.85~0.94）。
    val scales = AppTextSize.entries.map { it.scale }
    assertEquals(scales.sorted(), scales)
    val standardBody = 17f * AppTextSize.STANDARD.scale
    assertTrue("标准档正文应约 15sp，实际 $standardBody", standardBody in 14.5f..16f)
    assertEquals(AppTextSize.STANDARD, AppTextSize.fromWire("STANDARD"))

    AppTextSizePreferences.setTextSize(context, AppTextSize.LARGER)
    assertEquals(AppTextSize.LARGER, AppTextSizePreferences.loadTextSize(context))
    assertEquals(AppTextSize.LARGER, AppTextSizePreferences.textSizeFlow(context).value)

    AppTextSizePreferences.setTextSize(context, AppTextSize.COMPACT)
    assertEquals(AppTextSize.COMPACT, AppTextSizePreferences.loadTextSize(context))
  }

  @Test
  fun themeAppliesScaleToFontScaleOnly() {
    var fontScale by mutableFloatStateOf(-1f)
    var density by mutableFloatStateOf(-1f)

    composeRule.setContent {
      LdqRemoteTheme(themeMode = AppThemeMode.LIGHT, textSize = AppTextSize.COMPACT) {
        fontScale = LocalDensity.current.fontScale
        density = LocalDensity.current.density
      }
    }
    composeRule.waitForIdle()

    assertEquals(AppTextSize.COMPACT.scale, fontScale, 0.001f)
    // dp -> px conversion must not change, otherwise every card and icon would shrink too.
    assertEquals(composeRule.activity.resources.displayMetrics.density, density, 0.001f)
  }
}
