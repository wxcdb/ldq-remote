package com.ldq.rdp.input

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

data class WindowFocusSnapshot(
  val isFocused: Boolean,
  val isApplicationWindow: Boolean,
  val packageName: String?,
)

object WindowFocusEvaluator {
  fun isVisibleInputMethodWindowBounds(
    isInputMethodType: Boolean,
    left: Int,
    top: Int,
    right: Int,
    bottom: Int,
    displayWidth: Int,
    displayHeight: Int,
  ): Boolean {
    if (!isInputMethodType) return false
    if (right <= left || bottom <= top) return false
    if (displayWidth <= 0 || displayHeight <= 0) return true
    return left < displayWidth && right > 0 && top < displayHeight && bottom > 0
  }

  /**
   * Returns true only when Android's focused interactive window(s) all belong to [ownPackageName].
   * Freeform pop-up windows, IMEs, notification shades, or secure overlays cause this to return false.
   */
  fun isRdpWindowFocused(
    ownPackageName: String,
    windows: List<WindowFocusSnapshot>,
    fallbackActivePackage: String? = null,
  ): Boolean {
    val focusedWindows = windows.filter { it.isFocused }
    if (focusedWindows.isEmpty()) {
      return fallbackActivePackage == ownPackageName
    }
    return focusedWindows.all { it.isApplicationWindow && it.packageName == ownPackageName }
  }
}

/**
 * Intercepts global system keyboard shortcuts (Win, Alt+Tab, Esc, etc.) before Android's
 * window manager handles them, strictly while [com.ldq.rdp.ui.session.RemoteSessionActivity]
 * is both window-focused in-process and the top focused OS window.
 */
class RdpAccessibilityService : AccessibilityService() {

  @Volatile private var lastLoggedFocusState: Boolean? = null
  @Volatile private var lastImeWindowVisible: Boolean? = null

  override fun onServiceConnected() {
    super.onServiceConnected()
    activeInstance = this
    RdpInputSessionBridge.setAccessibilityServiceRunning(true)
    refreshRdpWindowFocus()
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    val type = event?.eventType ?: return
    if (
      type == AccessibilityEvent.TYPE_WINDOWS_CHANGED ||
        type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
    ) {
      refreshRdpWindowFocus()
    }
  }

  override fun onInterrupt() {
    RdpInputSessionBridge.releaseAllModifiers()
  }

  override fun onKeyEvent(event: KeyEvent): Boolean {
    if (!RdpInputSessionBridge.hasActiveInterceptSession()) {
      return false
    }

    // Only intercept physical/external keyboards; let soft IME and hardware volume/power pass.
    val isKeyboardSource = (event.source and InputDevice.SOURCE_KEYBOARD) != 0
    if (!isKeyboardSource) {
      return false
    }
    if (event.device?.isVirtual == true) {
      return false
    }

    // Refresh synchronously against AccessibilityManagerService so keys pressed right after
    // tapping a pop-up / freeform window never race ahead of TYPE_WINDOWS_CHANGED.
    val osFocused = refreshRdpWindowFocus()
    if (!osFocused || !RdpInputSessionBridge.shouldAccessibilityIntercept()) {
      return RdpInputSessionBridge.consumeTrackedKeyUpIfHeld(event)
    }

    return RdpInputSessionBridge.handlePhysicalKeyEvent(event, sourceTag = "A11y")
  }

  override fun onUnbind(intent: Intent?): Boolean {
    if (activeInstance === this) {
      activeInstance = null
    }
    updateImeWindowVisible(false)
    RdpInputSessionBridge.setAccessibilityServiceRunning(false)
    RdpInputSessionBridge.updateAccessibilityWindowFocus(false)
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    if (activeInstance === this) {
      activeInstance = null
    }
    updateImeWindowVisible(false)
    RdpInputSessionBridge.setAccessibilityServiceRunning(false)
    RdpInputSessionBridge.updateAccessibilityWindowFocus(false)
    super.onDestroy()
  }

  private fun updateImeWindowVisible(visible: Boolean) {
    imeWindowVisible = visible
    if (lastImeWindowVisible != visible) {
      lastImeWindowVisible = visible
      imeVisibilityListener?.invoke(visible)
    }
  }

  private fun queryDefaultDisplayBounds(): Pair<Int, Int> {
    val dm = resources.displayMetrics
    val display = (getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager)
      ?.getDisplay(android.view.Display.DEFAULT_DISPLAY)
    if (display != null) {
      val real = android.util.DisplayMetrics()
      @Suppress("DEPRECATION")
      display.getRealMetrics(real)
      if (real.widthPixels > 0 && real.heightPixels > 0) {
        return real.widthPixels to real.heightPixels
      }
    }
    return dm.widthPixels to dm.heightPixels
  }

  private fun refreshRdpWindowFocus(): Boolean {
    val (snapshots, imeVisible) = runCatching { captureWindowSnapshotsAndIme() }
      .getOrElse { emptyList<WindowFocusSnapshot>() to false }
    updateImeWindowVisible(imeVisible)
    val fallbackPkg = if (snapshots.none { it.isFocused }) {
      readRootPackageName(runCatching { rootInActiveWindow }.getOrNull())
    } else {
      null
    }
    val focusedRdp = WindowFocusEvaluator.isRdpWindowFocused(
      ownPackageName = packageName,
      windows = snapshots,
      fallbackActivePackage = fallbackPkg,
    )
    RdpInputSessionBridge.updateAccessibilityWindowFocus(focusedRdp)
    if (lastLoggedFocusState != focusedRdp) {
      lastLoggedFocusState = focusedRdp
      val focusedSummary = snapshots
        .filter { it.isFocused }
        .joinToString { "${it.packageName ?: "<null>"}(app=${it.isApplicationWindow})" }
      Log.i("RdpA11yFocus", "focusedRdp=$focusedRdp focused=[$focusedSummary] fallback=$fallbackPkg")
    }
    return focusedRdp
  }

  private fun captureWindowSnapshotsAndIme(): Pair<List<WindowFocusSnapshot>, Boolean> {
    val currentWindows = windows ?: return emptyList<WindowFocusSnapshot>() to false
    val (dispW, dispH) = queryDefaultDisplayBounds()
    val bounds = Rect()
    var imeVisible = false
    val activeFallbackPkg by lazy(LazyThreadSafetyMode.NONE) {
      readRootPackageName(runCatching { rootInActiveWindow }.getOrNull())
    }
    val snapshots = currentWindows.map { win ->
      val focused = win.isFocused
      val isApp = win.type == AccessibilityWindowInfo.TYPE_APPLICATION
      val isActive = win.isActive
      if (!imeVisible && win.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
        win.getBoundsInScreen(bounds)
        if (WindowFocusEvaluator.isVisibleInputMethodWindowBounds(
            isInputMethodType = true,
            left = bounds.left,
            top = bounds.top,
            right = bounds.right,
            bottom = bounds.bottom,
            displayWidth = dispW,
            displayHeight = dispH,
          )
        ) {
          imeVisible = true
        }
      }
      val pkg = if (focused) {
        readRootPackageName(runCatching { win.root }.getOrNull())
          ?: if (isApp && isActive) activeFallbackPkg else null
      } else {
        null
      }
      recycleWindowIfNeeded(win)
      WindowFocusSnapshot(
        isFocused = focused,
        isApplicationWindow = isApp,
        packageName = pkg,
      )
    }
    return snapshots to imeVisible
  }

  @Suppress("DEPRECATION")
  private fun readRootPackageName(node: AccessibilityNodeInfo?): String? {
    if (node == null) return null
    return try {
      node.packageName?.toString()
    } finally {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        runCatching { node.recycle() }
      }
    }
  }

  @Suppress("DEPRECATION")
  private fun recycleWindowIfNeeded(win: AccessibilityWindowInfo) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      runCatching { win.recycle() }
    }
  }

  companion object {
    @Volatile
    private var activeInstance: RdpAccessibilityService? = null

    @Volatile
    private var imeWindowVisible: Boolean = false

    @Volatile
    private var imeVisibilityListener: ((Boolean) -> Unit)? = null

    fun isImeWindowVisible(): Boolean = imeWindowVisible

    fun setImeVisibilityListener(listener: ((Boolean) -> Unit)?) {
      imeVisibilityListener = listener
    }

    fun startActivitySafely(intent: Intent, options: Bundle? = null): Boolean {
      val svc = activeInstance ?: return false
      return runCatching {
        if (options != null) {
          svc.startActivity(intent, options)
        } else {
          svc.startActivity(intent)
        }
        true
      }.getOrDefault(false)
    }

    fun isServiceEnabledInSettings(context: Context): Boolean {
      val a11yMasterOn = runCatching {
        Settings.Secure.getInt(
          context.contentResolver,
          Settings.Secure.ACCESSIBILITY_ENABLED,
          0,
        ) == 1
      }.getOrDefault(false)
      if (!a11yMasterOn) return false

      val expectedComponent = ComponentName(context, RdpAccessibilityService::class.java).flattenToString()
      val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      ) ?: return false

      val splitter = TextUtils.SimpleStringSplitter(':')
      splitter.setString(enabledServices)
      while (splitter.hasNext()) {
        if (splitter.next().equals(expectedComponent, ignoreCase = true)) {
          return true
        }
      }
      return false
    }

    fun isServiceBoundInSystem(context: Context): Boolean {
      val appCtx = context.applicationContext
      val am = appCtx.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
      if (!am.isEnabled) return false
      val expected = ComponentName(appCtx, RdpAccessibilityService::class.java)
      val flat = expected.flattenToString()
      val shortFlat = expected.flattenToShortString()
      return runCatching {
        am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any { info ->
          val si = info.resolveInfo?.serviceInfo
          (si != null && si.packageName == expected.packageName && si.name == expected.className) ||
            info.id.equals(flat, ignoreCase = true) ||
            info.id.equals(shortFlat, ignoreCase = true)
        }
      }.getOrDefault(false)
    }

    /**
     * Returns true only when accessibility is enabled in system settings AND the service is
     * actively bound (not sitting in system `Crashed services` after a background/MARs kill).
     */
    fun isServiceEnabled(context: Context): Boolean =
      isServiceEnabledInSettings(context) && isServiceBoundInSystem(context)

    fun isSamsungMultiControlEnabled(context: Context): Boolean {
      return runCatching {
        Settings.System.getInt(context.contentResolver, "multi_control_enabled", 0) == 1
      }.getOrDefault(false)
    }

  }
}
