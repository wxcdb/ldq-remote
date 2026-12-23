package com.ldq.rdp.input

import com.ldq.rdp.model.TouchInputMode
import com.ldq.rdp.rdp.RdpMouseButton
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Pure Kotlin state machine mapping Android multi-touch gestures to Windows/macOS precision
 * touchpad mouse actions and multitasking shortcuts.
 *
 * Supported gestures in [TouchInputMode.FULLSCREEN_TOUCHPAD]:
 * - Single-finger move: DPI-normalized relative pointer movement (uniform 1:1 or optional acceleration)
 * - Single-finger tap: immediate left click on release
 * - Single-finger double-tap: rapid two clicks -> native Windows/macOS double click
 * - Single-finger double-tap & drag: tap then hold/slide on second touch -> instant left-button drag
 * - Single-finger long press (>= 380ms stationary): haptic lock + left-button drag (with edge auto-pan)
 * - Two-finger tap: right click
 * - Two-finger pan: vertical/horizontal scroll with axis lock, sub-pixel accumulator, and inertial fling
 * - Two-finger pinch/spread: smooth native touch pinch on Windows stream (fallback Ctrl + MouseWheel steps)
 * - Three-finger tap: show/hide the client on-screen keyboard (both touch modes)
 * - Three-finger swipe (default): Up=Task View, Down=Show Desktop, Left/Right=Live App Switcher
 * - Three-finger drag (optional): zero-delay left-button drag while 3 fingers slide
 * - Four-finger tap: middle click
 * - Four-finger swipe: Up=Task View, Down=Show Desktop, Left/Right=Switch Virtual Desktop
 */
class VirtualTouchpadController(
  private val pointerController: PointerCaptureController,
  private val sink: ActionSink,
  touchInputMode: TouchInputMode = TouchInputMode.FULLSCREEN_TOUCHPAD,
  naturalScroll: Boolean = true,
  density: Float = 2.0f,
  threeFingerDrag: Boolean = false,
  pointerAcceleration: Boolean = false,
  private val enableLongPressDrag: Boolean = true,
  private val referenceTrackpadWidthDp: Float = REFERENCE_TRACKPAD_WIDTH_DP,
  private val usePhysicalPointerSensitivity: Boolean = false,
) {

  data class TouchPoint(
    val id: Int,
    val xPx: Float,
    val yPx: Float,
  )

  enum class TouchAction {
    DOWN,
    POINTER_DOWN,
    MOVE,
    POINTER_UP,
    UP,
    CANCEL,
  }

  enum class HapticCue {
    TAP_CLICK,
    DRAG_LOCK,
    MULTI_GESTURE,
  }

  enum class RemoteShortcut {
    TASK_VIEW,
    SHOW_DESKTOP,
    ALT_TAB_NEXT,
    ALT_TAB_PREV,
    ZOOM_STEP_IN,
    ZOOM_STEP_OUT,
    VIRTUAL_DESKTOP_NEXT,
    VIRTUAL_DESKTOP_PREV,
    NOTIFICATION_CENTER,
    SEARCH,
  }

  interface ActionSink {
    fun moveCursor(x: Int, y: Int)
    fun mouseButton(button: RdpMouseButton, isDown: Boolean, x: Int, y: Int)
    fun scroll(deltaX: Float, deltaY: Float, x: Int, y: Int)
    fun triggerShortcut(shortcut: RemoteShortcut)
    fun haptic(cue: HapticCue)
    fun scheduleTick(delayMs: Long)
    fun cancelTick()

    /** Three-finger tap: show/hide the on-screen keyboard on the client side. */
    fun threeFingerTap() {}

    /** Begins an interactive Alt+Tab / Cmd+Tab switcher session held until [appSwitcherEnd]. */
    fun appSwitcherBegin(forward: Boolean) {
      triggerShortcut(if (forward) RemoteShortcut.ALT_TAB_NEXT else RemoteShortcut.ALT_TAB_PREV)
    }

    /** Advances or reverses the active switcher selection while fingers remain down. */
    fun appSwitcherStep(forward: Boolean) = Unit

    /** Commits ([cancel] = false) or aborts ([cancel] = true) the active switcher session. */
    fun appSwitcherEnd(cancel: Boolean) = Unit

    /**
     * Attempts to start a smooth native multi-touch pinch centered at desktop cursor ([centerX], [centerY]).
     * Returning `false` falls back to discrete [RemoteShortcut.ZOOM_STEP_IN] / [RemoteShortcut.ZOOM_STEP_OUT].
     */
    fun nativePinchBegin(centerX: Int, centerY: Int): Boolean = false

    /** Updates an active native pinch session with the cumulative span ratio relative to pinch start. */
    fun nativePinchUpdate(scaleFactor: Float) = Unit

    /** Finishes or cancels an active native pinch session. */
    fun nativePinchEnd(cancel: Boolean) = Unit
  }

  private enum class ModeState {
    IDLE,
    WAIT_MULTI_OR_MOVE,
    ONE_FINGER_MOVE,
    LONG_PRESS_DRAG,
    TWO_FINGER_MAYBE,
    TWO_FINGER_SCROLL,
    TWO_FINGER_PINCH,
    THREE_FINGER_MAYBE,
    THREE_FINGER_DRAG,
    THREE_FINGER_APP_SWITCH,
    THREE_FINGER_SWIPE_DONE,
    FOUR_FINGER_MAYBE,
    FOUR_FINGER_SWIPE_DONE,
    MULTI_COOLDOWN,
  }

  /** Independent phase machine for [TouchInputMode.DIRECT_TOUCH] (phones operating a desktop). */
  private enum class DirectTouchState {
    IDLE,
    PENDING_TAP,

    /** Single finger slid past the tap slop: wheel scrolling with inertial fling on release. */
    SCROLL_SINGLE,

    /** Long press armed: lifting right-clicks, moving starts a left-button drag. */
    LONG_PRESSED,
    DRAGGING,
    TWO_MAYBE,
    TWO_SCROLL,
    TWO_PINCH,
    THREE_MAYBE,
    COOLDOWN,
  }

  private val DirectTouchState.isTwoFinger: Boolean
    get() = this == DirectTouchState.TWO_MAYBE ||
      this == DirectTouchState.TWO_SCROLL ||
      this == DirectTouchState.TWO_PINCH

  private enum class ScrollAxisLock {
    NONE,
    VERTICAL,
    HORIZONTAL,
    FREE,
  }

  var touchInputMode: TouchInputMode = touchInputMode
    private set

  var naturalScroll: Boolean = naturalScroll
    private set

  var threeFingerDrag: Boolean = threeFingerDrag
    private set

  var pointerAcceleration: Boolean = pointerAcceleration
    private set

  var density: Float = density.coerceAtLeast(0.75f)
  var viewWidthPx: Int = 0
  var viewHeightPx: Int = 0
  var externalPrimaryButtonHeld: Boolean = false

  private var mode: ModeState = ModeState.IDLE

  // Primary finger tracking
  private var primaryId: Int = -1
  private var primaryDownXPx: Float = 0f
  private var primaryDownYPx: Float = 0f
  private var primaryLastXPx: Float = 0f
  private var primaryLastYPx: Float = 0f
  private var primaryLastMoveTimeMs: Long = 0L
  private var pointerSpeedDpPerSec: Float = 0f
  private var downTimeMs: Long = 0L
  private var movedBeyondSlop: Boolean = false
  private var leftButtonDown: Boolean = false
  private var suppressTapForCurrentGesture: Boolean = false

  // Double-tap & drag tracking
  private var lastSingleTapUpTimeMs: Long = 0L
  private var lastSingleTapUpXPx: Float = 0f
  private var lastSingleTapUpYPx: Float = 0f
  private var lastSingleTapWasQuick: Boolean = false
  private var pendingDoubleTapDrag: Boolean = false

  // Direct-touch (phone-as-touchscreen) state
  private var dtState: DirectTouchState = DirectTouchState.IDLE
  private var dtPrimaryId: Int = -1
  private var dtDownXPx: Float = 0f
  private var dtDownYPx: Float = 0f
  private var dtDownTimeMs: Long = 0L
  private var dtDownDesktopX: Int = 0
  private var dtDownDesktopY: Int = 0
  private var dtMoved: Boolean = false
  private var dtScrollLastXPx: Float = 0f
  private var dtScrollLastYPx: Float = 0f
  private var dtHasLastTap: Boolean = false
  private var dtLastTapUpMs: Long = 0L
  private var dtLastTapViewXPx: Float = 0f
  private var dtLastTapViewYPx: Float = 0f
  private var dtLastTapDesktopX: Int = 0
  private var dtLastTapDesktopY: Int = 0

  // Direct-touch three-finger state (on-screen keyboard toggle)
  private val dtThreeStartPoints = mutableMapOf<Int, TouchPoint>()
  private var dtThreeStartMs: Long = 0L
  private var dtThreeCanTap: Boolean = false

  // Multi-finger tracking
  private var multiStartTimeMs: Long = 0L
  private val multiStartPoints = mutableMapOf<Int, TouchPoint>()
  private val multiLastPoints = mutableMapOf<Int, TouchPoint>()
  private var twoFingerStartCentroidXPx: Float = 0f
  private var twoFingerStartCentroidYPx: Float = 0f
  private var twoFingerLastCentroidXPx: Float = 0f
  private var twoFingerLastCentroidYPx: Float = 0f
  private var twoFingerStartSpanPx: Float = 0f
  private var twoFingerLastSpanPx: Float = 0f
  private var twoFingerPinchBaseSpanPx: Float = 0f
  private var twoFingerCanTap: Boolean = false
  private var threeFingerCanTap: Boolean = false
  private var fourFingerCanTap: Boolean = false
  private var threeStartCentroidXPx: Float = 0f
  private var threeStartCentroidYPx: Float = 0f
  private var threeLastCentroidXPx: Float = 0f
  private var threeLastCentroidYPx: Float = 0f
  private var threeSwitchLastCentroidXPx: Float = 0f
  private var fourStartCentroidXPx: Float = 0f
  private var fourStartCentroidYPx: Float = 0f

  // Active continuous sessions
  private var appSwitcherActive: Boolean = false
  private var nativePinchActive: Boolean = false

  // Scroll & pinch state
  private var scrollAxisLock: ScrollAxisLock = ScrollAxisLock.NONE
  private var scrollTravelDp: Float = 0f
  private var scrollAccumX: Float = 0f
  private var scrollAccumY: Float = 0f
  private var scrollLastTimeMs: Long = 0L
  private var scrollVelXNotchPerSec: Float = 0f
  private var scrollVelYNotchPerSec: Float = 0f
  private var pinchAccumDp: Float = 0f

  // Timers / animation
  private var flingActive: Boolean = false
  private var lastTickTimeMs: Long = 0L

  val isDraggingWithLeftButton: Boolean
    get() = leftButtonDown

  val isAppSwitcherActive: Boolean
    get() = appSwitcherActive

  val isIdle: Boolean
    get() = mode == ModeState.IDLE

  val isTwoFingerTapCandidate: Boolean
    get() = mode == ModeState.TWO_FINGER_MAYBE && twoFingerCanTap

  val isThreeFingerTapCandidate: Boolean
    get() = mode == ModeState.THREE_FINGER_MAYBE && threeFingerCanTap

  fun suppressTapForCurrentGesture() {
    suppressTapForCurrentGesture = true
    pendingDoubleTapDrag = false
  }

  /**
   * Starts tracking a single finger that is already resting on the pad (for example after a
   * physical clickpad button release or when pointer capture starts mid-touch) without emitting
   * a synthetic tap click if the finger lifts shortly afterward.
   */
  fun beginSyntheticTouchWithoutTap(eventTimeMs: Long, point: TouchPoint) {
    handleDown(eventTimeMs, point)
    suppressTapForCurrentGesture = true
    pendingDoubleTapDrag = false
    mode = ModeState.ONE_FINGER_MOVE
    sink.cancelTick()
  }

  /**
   * Moves the remote cursor by a normalized delta in `dp` using the same reference width,
   * sensitivity, and optional acceleration curve as single-finger touchpad gliding.
   */
  fun moveCursorByDp(dxDp: Float, dyDp: Float, eventTimeMs: Long) {
    moveTouchpadCursorByPixels(dxDp * density, dyDp * density, eventTimeMs)
  }

  fun updateConfig(
    mode: TouchInputMode,
    naturalScroll: Boolean,
    density: Float,
    threeFingerDrag: Boolean = this.threeFingerDrag,
    pointerAcceleration: Boolean = this.pointerAcceleration,
  ) {
    val modeChanged = this.touchInputMode != mode
    val threeDragChanged = this.threeFingerDrag != threeFingerDrag
    this.touchInputMode = mode
    this.naturalScroll = naturalScroll
    this.threeFingerDrag = threeFingerDrag
    this.pointerAcceleration = pointerAcceleration
    this.density = density.coerceAtLeast(0.75f)
    if (modeChanged || threeDragChanged) {
      reset()
    }
  }

  fun updateViewportSize(widthPx: Int, heightPx: Int) {
    viewWidthPx = widthPx.coerceAtLeast(0)
    viewHeightPx = heightPx.coerceAtLeast(0)
  }

  fun onTouch(
    action: TouchAction,
    changedPointerId: Int,
    eventTimeMs: Long,
    pointers: List<TouchPoint>,
  ) {
    if (action == TouchAction.CANCEL) {
      reset()
      return
    }

    if (touchInputMode == TouchInputMode.DIRECT_TOUCH) {
      handleDirectTouch(action, changedPointerId, eventTimeMs, pointers)
      return
    }

    when (action) {
      TouchAction.DOWN -> handleDown(eventTimeMs, pointers.firstOrNull() ?: return)
      TouchAction.POINTER_DOWN -> handlePointerDown(eventTimeMs, changedPointerId, pointers)
      TouchAction.MOVE -> handleMove(eventTimeMs, pointers)
      TouchAction.POINTER_UP -> handlePointerUp(eventTimeMs, changedPointerId, pointers)
      TouchAction.UP -> handleUp(eventTimeMs, changedPointerId, pointers)
      TouchAction.CANCEL -> reset()
    }
  }

  fun onTick(nowMs: Long) {
    if (touchInputMode == TouchInputMode.DIRECT_TOUCH) {
      onDirectTouchTick(nowMs)
      return
    }

    when (mode) {
      ModeState.WAIT_MULTI_OR_MOVE -> {
        val elapsed = nowMs - downTimeMs
        if (elapsed >= MULTI_PROMOTE_WINDOW_MS) {
          mode = ModeState.ONE_FINGER_MOVE
          if (!movedBeyondSlop) {
            val dragThreshold = when {
              pendingDoubleTapDrag -> DOUBLE_TAP_HOLD_DRAG_MS
              enableLongPressDrag -> LONG_PRESS_DRAG_MS
              else -> null
            }
            if (dragThreshold != null) {
              val remaining = (dragThreshold - elapsed).coerceAtLeast(16L)
              sink.scheduleTick(remaining)
            }
          }
        } else {
          sink.scheduleTick((MULTI_PROMOTE_WINDOW_MS - elapsed).coerceAtLeast(16L))
        }
      }

      ModeState.ONE_FINGER_MOVE -> {
        if (!movedBeyondSlop) {
          if (externalPrimaryButtonHeld) {
            return
          }
          val dragThreshold = when {
            pendingDoubleTapDrag -> DOUBLE_TAP_HOLD_DRAG_MS
            enableLongPressDrag -> LONG_PRESS_DRAG_MS
            else -> null
          } ?: return
          val elapsed = nowMs - downTimeMs
          if (elapsed >= dragThreshold) {
            enterLongPressDrag(nowMs)
          } else {
            sink.scheduleTick((dragThreshold - elapsed).coerceAtLeast(16L))
          }
        }
      }

      ModeState.LONG_PRESS_DRAG -> {
        val dtMs = ((nowMs - lastTickTimeMs).takeIf { lastTickTimeMs > 0L } ?: FRAME_TICK_MS)
          .coerceIn(8L, 48L)
        lastTickTimeMs = nowMs
        if (applyEdgeAutoPan(dtMs, primaryLastXPx, primaryLastYPx)) {
          sink.scheduleTick(FRAME_TICK_MS)
        }
      }

      ModeState.THREE_FINGER_DRAG -> {
        val dtMs = ((nowMs - lastTickTimeMs).takeIf { lastTickTimeMs > 0L } ?: FRAME_TICK_MS)
          .coerceIn(8L, 48L)
        lastTickTimeMs = nowMs
        if (applyEdgeAutoPan(dtMs, threeLastCentroidXPx, threeLastCentroidYPx)) {
          sink.scheduleTick(FRAME_TICK_MS)
        }
      }

      ModeState.IDLE -> {
        if (flingActive) {
          stepScrollFling(nowMs)
        }
      }

      else -> Unit
    }
  }

  private fun onDirectTouchTick(nowMs: Long) {
    when (dtState) {
      DirectTouchState.PENDING_TAP -> {
        if (dtMoved) return
        val elapsed = nowMs - dtDownTimeMs
        if (elapsed >= DT_LONG_PRESS_MS) {
          armDirectTouchLongPress()
        } else {
          sink.scheduleTick((DT_LONG_PRESS_MS - elapsed).coerceAtLeast(16L))
        }
      }
      DirectTouchState.IDLE -> if (flingActive) stepScrollFling(nowMs)
      else -> Unit
    }
  }

  fun reset() {
    sink.cancelTick()
    flingActive = false
    scrollVelXNotchPerSec = 0f
    scrollVelYNotchPerSec = 0f
    lastTickTimeMs = 0L

    if (leftButtonDown) {
      leftButtonDown = false
      sink.mouseButton(RdpMouseButton.LEFT, isDown = false, x = pointerController.cursorX, y = pointerController.cursorY)
    }
    if (appSwitcherActive) {
      appSwitcherActive = false
      sink.appSwitcherEnd(cancel = true)
    }
    if (nativePinchActive) {
      nativePinchActive = false
      sink.nativePinchEnd(cancel = true)
    }

    mode = ModeState.IDLE
    primaryId = -1
    dtState = DirectTouchState.IDLE
    dtPrimaryId = -1
    dtMoved = false
    dtHasLastTap = false
    dtThreeStartPoints.clear()
    dtThreeCanTap = false
    primaryLastMoveTimeMs = 0L
    pointerSpeedDpPerSec = 0f
    movedBeyondSlop = false
    suppressTapForCurrentGesture = false
    pendingDoubleTapDrag = false
    lastSingleTapWasQuick = false
    multiStartPoints.clear()
    multiLastPoints.clear()
    twoFingerCanTap = false
    threeFingerCanTap = false
    fourFingerCanTap = false
    scrollAxisLock = ScrollAxisLock.NONE
    scrollTravelDp = 0f
    scrollAccumX = 0f
    scrollAccumY = 0f
    pinchAccumDp = 0f
    twoFingerPinchBaseSpanPx = 0f
  }

  /**
   * Aborts the active gesture and cancels pending timers without emitting mouse-up callbacks
   * (used when an external synthetic dispatch cancels the in-flight touch stream).
   */
  fun cancelCurrentGesture() {
    sink.cancelTick()
    flingActive = false
    scrollVelXNotchPerSec = 0f
    scrollVelYNotchPerSec = 0f
    lastTickTimeMs = 0L
    leftButtonDown = false
    appSwitcherActive = false
    nativePinchActive = false
    mode = ModeState.IDLE
    primaryId = -1
    primaryLastMoveTimeMs = 0L
    pointerSpeedDpPerSec = 0f
    movedBeyondSlop = false
    suppressTapForCurrentGesture = false
    pendingDoubleTapDrag = false
    lastSingleTapWasQuick = false
    multiStartPoints.clear()
    multiLastPoints.clear()
    twoFingerCanTap = false
    threeFingerCanTap = false
    fourFingerCanTap = false
    scrollAxisLock = ScrollAxisLock.NONE
    scrollTravelDp = 0f
    scrollAccumX = 0f
    scrollAccumY = 0f
    pinchAccumDp = 0f
    twoFingerPinchBaseSpanPx = 0f
  }

  /**
   * Android-style direct touch: the pointer jumps to the finger (absolute positioning) but no
   * cursor is drawn locally, so the remote desktop has to be operated with phone semantics.
   *
   * Gestures:
   * - tap: left click at the touch-down pixel. A tap never scrolls, never presses and holds:
   *   it is exactly one click, so Windows can still pair two of them into a double click.
   * - double tap (<= [DT_DOUBLE_TAP_MS], within [DT_DOUBLE_TAP_SLOP_DP]): second click is replayed
   *   on the exact desktop pixel of the first click, which is what Windows' double-click hit test
   *   requires. Nothing is sent on down except for the very first position update, so no stray
   *   mouse-move can cancel the double click.
   * - single-finger swipe (>= [DT_SINGLE_SCROLL_START_DP]): wheel scrolling, with inertial fling
   *   after release. This is the phone-native "flick the page" gesture; the pointer itself does
   *   not travel with the finger while scrolling.
   * - long press (>= [DT_LONG_PRESS_MS] stationary) then lift: right click at the touch-down pixel.
   * - long press then move: left button down and follow the finger (the drag entry point, since
   *   a plain swipe is spent on scrolling).
   * - two fingers: pan scrolls WITHOUT inertia, pinch zooms (Ctrl + wheel steps)
   * - three-finger tap: shows/hides the on-screen keyboard (same as trackpad mode)
   * - four or more fingers: gesture is dropped, no button is left stuck
   */
  private fun handleDirectTouch(
    action: TouchAction,
    changedPointerId: Int,
    eventTimeMs: Long,
    pointers: List<TouchPoint>,
  ) {
    if (pointers.size >= 4) {
      abortDirectTouch()
      return
    }
    if (dtState == DirectTouchState.THREE_MAYBE) {
      handleDirectTouchThree(action, changedPointerId, eventTimeMs, pointers)
      return
    }
    if (pointers.size >= 3) {
      if (action == TouchAction.DOWN || action == TouchAction.POINTER_DOWN) {
        beginDirectTouchThree(eventTimeMs, pointers)
      } else {
        abortDirectTouch()
      }
      return
    }
    when (action) {
      TouchAction.DOWN -> directTouchDown(eventTimeMs, pointers.firstOrNull() ?: return)
      TouchAction.POINTER_DOWN -> directTouchSecondFingerDown(eventTimeMs, pointers)
      TouchAction.MOVE -> directTouchMove(eventTimeMs, pointers)
      TouchAction.POINTER_UP -> {
        val remaining = pointers.count { it.id != changedPointerId }
        if (dtState.isTwoFinger) {
          if (remaining < 2) endDirectTouchTwoFinger(eventTimeMs)
        } else if (remaining <= 0 || changedPointerId == dtPrimaryId) {
          finishDirectTouchSingle(eventTimeMs)
        }
      }
      TouchAction.UP -> {
        if (dtState.isTwoFinger) endDirectTouchTwoFinger(eventTimeMs) else finishDirectTouchSingle(eventTimeMs)
      }
      TouchAction.CANCEL -> abortDirectTouch()
    }
  }

  private fun directTouchDown(nowMs: Long, point: TouchPoint) {
    // A previous gesture may have been killed without an UP (surface detached, focus stolen).
    // Never start a new gesture with a stuck button.
    releaseLeftButtonIfHeld()
    sink.cancelTick()
    stopFling()

    dtPrimaryId = point.id
    dtDownXPx = point.xPx
    dtDownYPx = point.yPx
    dtDownTimeMs = nowMs
    dtMoved = false

    val slopPx = DT_DOUBLE_TAP_SLOP_DP * density
    val isSecondTap = dtHasLastTap &&
      (nowMs - dtLastTapUpMs) in 0..DT_DOUBLE_TAP_MS &&
      abs(point.xPx - dtLastTapViewXPx) <= slopPx &&
      abs(point.yPx - dtLastTapViewYPx) <= slopPx

    if (isSecondTap) {
      // Replay the click on the first tap's desktop pixel: zero positional drift, and no
      // moveCursor in between, so the service can match it as a double click.
      dtHasLastTap = false
      dtState = DirectTouchState.IDLE
      sink.haptic(HapticCue.TAP_CLICK)
      clickLeftAt(dtLastTapDesktopX, dtLastTapDesktopY)
      return
    }

    // Absolute positioning: the remote pointer follows the very first touch-down point.
    val (rx, ry) = pointerController.moveAbsolute(point.xPx, point.yPx, viewWidthPx, viewHeightPx)
    dtDownDesktopX = rx
    dtDownDesktopY = ry
    sink.moveCursor(rx, ry)

    dtState = DirectTouchState.PENDING_TAP
    sink.scheduleTick(DT_LONG_PRESS_MS)
  }

  private fun directTouchSecondFingerDown(nowMs: Long, pointers: List<TouchPoint>) {
    dtHasLastTap = false
    sink.cancelTick()
    stopFling()
    if (dtState == DirectTouchState.DRAGGING) {
      // Second finger arrives while dragging: end the drag cleanly before scrolling.
      releaseLeftButtonIfHeld()
    }
    if (pointers.size != 2) {
      dtState = DirectTouchState.COOLDOWN
      return
    }

    val p0 = pointers[0]
    val p1 = pointers[1]
    val cx = (p0.xPx + p1.xPx) * 0.5f
    val cy = (p0.yPx + p1.yPx) * 0.5f
    twoFingerStartCentroidXPx = cx
    twoFingerStartCentroidYPx = cy
    twoFingerLastCentroidXPx = cx
    twoFingerLastCentroidYPx = cy
    twoFingerStartSpanPx = hypot(p1.xPx - p0.xPx, p1.yPx - p0.yPx)
    twoFingerLastSpanPx = twoFingerStartSpanPx
    scrollAxisLock = ScrollAxisLock.NONE
    scrollTravelDp = 0f
    scrollAccumX = 0f
    scrollAccumY = 0f
    scrollVelXNotchPerSec = 0f
    scrollVelYNotchPerSec = 0f
    scrollLastTimeMs = nowMs
    pinchAccumDp = 0f
    dtState = DirectTouchState.TWO_MAYBE
  }

  private fun directTouchMove(nowMs: Long, pointers: List<TouchPoint>) {
    when (dtState) {
      DirectTouchState.PENDING_TAP -> {
        val p = pointers.firstOrNull { it.id == dtPrimaryId } ?: pointers.firstOrNull() ?: return
        val distDp = hypot(p.xPx - dtDownXPx, p.yPx - dtDownYPx) / density
        if (distDp < DT_SINGLE_SCROLL_START_DP) return
        // Leaving the tap circle means "swipe the page", not "drag the pointer": everything below
        // this threshold still lifts into a plain click.
        dtMoved = true
        dtHasLastTap = false
        sink.cancelTick()
        beginDirectTouchScroll(nowMs, p)
      }
      DirectTouchState.SCROLL_SINGLE -> {
        val p = pointers.firstOrNull { it.id == dtPrimaryId } ?: pointers.firstOrNull() ?: return
        processSingleFingerScrollMove(nowMs, p.xPx, p.yPx)
      }
      DirectTouchState.LONG_PRESSED -> {
        val p = pointers.firstOrNull { it.id == dtPrimaryId } ?: return
        val distDp = hypot(p.xPx - dtDownXPx, p.yPx - dtDownYPx) / density
        if (distDp < DT_DRAG_SLOP_DP) return
        // Long press locked the gesture, so movement from here is a drag, not a scroll.
        pointerController.moveToDesktop(dtDownDesktopX, dtDownDesktopY)
        leftButtonDown = true
        sink.mouseButton(RdpMouseButton.LEFT, isDown = true, x = dtDownDesktopX, y = dtDownDesktopY)
        dtState = DirectTouchState.DRAGGING
        dragTo(p)
      }
      DirectTouchState.DRAGGING -> {
        val p = pointers.firstOrNull { it.id == dtPrimaryId } ?: return
        dragTo(p)
      }
      DirectTouchState.TWO_MAYBE, DirectTouchState.TWO_SCROLL, DirectTouchState.TWO_PINCH -> {
        moveDirectTouchTwoFinger(nowMs, pointers)
      }
      else -> Unit
    }
  }

  private fun beginDirectTouchScroll(nowMs: Long, p: TouchPoint) {
    dtScrollLastXPx = p.xPx
    dtScrollLastYPx = p.yPx
    scrollAxisLock = ScrollAxisLock.NONE
    scrollTravelDp = 0f
    scrollAccumX = 0f
    scrollAccumY = 0f
    scrollVelXNotchPerSec = 0f
    scrollVelYNotchPerSec = 0f
    scrollLastTimeMs = nowMs
    dtState = DirectTouchState.SCROLL_SINGLE
  }

  private fun processSingleFingerScrollMove(eventTimeMs: Long, xPx: Float, yPx: Float) {
    val dxDp = (xPx - dtScrollLastXPx) / density
    val dyDp = (yPx - dtScrollLastYPx) / density
    dtScrollLastXPx = xPx
    dtScrollLastYPx = yPx
    applyScrollDelta(eventTimeMs, dxDp, dyDp, xPx - dtDownXPx, yPx - dtDownYPx)
  }

  private fun dragTo(point: TouchPoint) {
    val (rx, ry) = pointerController.moveAbsolute(point.xPx, point.yPx, viewWidthPx, viewHeightPx)
    sink.moveCursor(rx, ry)
  }

  private fun moveDirectTouchTwoFinger(nowMs: Long, pointers: List<TouchPoint>) {
    if (pointers.size < 2) {
      dtState = DirectTouchState.COOLDOWN
      return
    }
    val p0 = pointers[0]
    val p1 = pointers[1]
    val cx = (p0.xPx + p1.xPx) * 0.5f
    val cy = (p0.yPx + p1.yPx) * 0.5f
    val curSpan = hypot(p1.xPx - p0.xPx, p1.yPx - p0.yPx)

    when (dtState) {
      DirectTouchState.TWO_MAYBE -> {
        val centroidDispDp =
          hypot(cx - twoFingerStartCentroidXPx, cy - twoFingerStartCentroidYPx) / density
        val spanDeltaDp = abs(curSpan - twoFingerStartSpanPx) / density
        val spanRatio = if (twoFingerStartSpanPx > 1f) curSpan / twoFingerStartSpanPx else 1f
        when {
          spanDeltaDp >= PINCH_START_SPAN_DELTA_DP &&
            (spanRatio >= PINCH_START_RATIO_MAX || spanRatio <= PINCH_START_RATIO_MIN) -> {
            pinchAccumDp = 0f
            twoFingerLastSpanPx = curSpan
            dtState = DirectTouchState.TWO_PINCH
          }
          centroidDispDp >= TWO_FINGER_SCROLL_START_DP -> {
            scrollLastTimeMs = nowMs
            twoFingerLastCentroidXPx = cx
            twoFingerLastCentroidYPx = cy
            dtState = DirectTouchState.TWO_SCROLL
            processTwoFingerScrollMove(nowMs, cx, cy)
          }
        }
        twoFingerLastCentroidXPx = cx
        twoFingerLastCentroidYPx = cy
        twoFingerLastSpanPx = curSpan
      }
      DirectTouchState.TWO_SCROLL -> {
        processTwoFingerScrollMove(nowMs, cx, cy)
        twoFingerLastCentroidXPx = cx
        twoFingerLastCentroidYPx = cy
      }
      DirectTouchState.TWO_PINCH -> {
        pinchAccumDp += (curSpan - twoFingerLastSpanPx) / density
        twoFingerLastSpanPx = curSpan
        emitPendingPinchSteps()
      }
      else -> Unit
    }
  }

  private fun finishDirectTouchSingle(nowMs: Long) {
    var startFling = false
    when (dtState) {
      DirectTouchState.PENDING_TAP -> {
        if (!dtMoved) {
          clickLeftAt(dtDownDesktopX, dtDownDesktopY)
          sink.haptic(HapticCue.TAP_CLICK)
          dtLastTapUpMs = nowMs
          dtLastTapViewXPx = dtDownXPx
          dtLastTapViewYPx = dtDownYPx
          dtLastTapDesktopX = dtDownDesktopX
          dtLastTapDesktopY = dtDownDesktopY
          dtHasLastTap = true
        }
      }
      DirectTouchState.SCROLL_SINGLE -> {
        // Single-finger swipes carry momentum, like flicking a page on the phone.
        maybeStartScrollFling(nowMs)
        startFling = flingActive
      }
      DirectTouchState.LONG_PRESSED -> {
        // Long press with no movement: right click at the touch-down pixel, on release so that
        // long-press-and-drag can still use the left button.
        fireRightClickAt(dtDownDesktopX, dtDownDesktopY)
      }
      DirectTouchState.DRAGGING -> releaseLeftButtonIfHeld()
      else -> Unit
    }
    dtState = DirectTouchState.IDLE
    dtPrimaryId = -1
    dtMoved = false
    sink.cancelTick()
    if (startFling) {
      lastTickTimeMs = nowMs
      sink.scheduleTick(FRAME_TICK_MS)
    }
  }

  private fun endDirectTouchTwoFinger(nowMs: Long) {
    // Two-finger pan is deliberately NOT inertial: it is used to nudge a few lines precisely.
    stopFling()
    dtState = DirectTouchState.IDLE
    dtPrimaryId = -1
    sink.cancelTick()
  }

  private fun abortDirectTouch() {
    sink.cancelTick()
    releaseLeftButtonIfHeld()
    stopFling()
    dtState = DirectTouchState.IDLE
    dtPrimaryId = -1
    dtMoved = false
    dtHasLastTap = false
    dtThreeStartPoints.clear()
    dtThreeCanTap = false
  }
  /**
   * A third finger landing on a fresh tap becomes the keyboard toggle. Growing out of a drag or
   * an active two-finger scroll/pinch is rejected: that is a resting palm, not an intent to type.
   */
  private fun beginDirectTouchThree(nowMs: Long, pointers: List<TouchPoint>) {
    if (dtState == DirectTouchState.DRAGGING ||
      dtState == DirectTouchState.LONG_PRESSED ||
      dtState == DirectTouchState.SCROLL_SINGLE ||
      dtState == DirectTouchState.TWO_SCROLL ||
      dtState == DirectTouchState.TWO_PINCH
    ) {
      abortDirectTouch()
      return
    }
    sink.cancelTick()
    stopFling()
    releaseLeftButtonIfHeld()
    dtPrimaryId = -1
    dtMoved = false
    dtHasLastTap = false
    dtThreeStartPoints.clear()
    pointers.take(3).forEach { dtThreeStartPoints[it.id] = it }
    dtThreeStartMs = nowMs
    dtThreeCanTap = true
    dtState = DirectTouchState.THREE_MAYBE
  }

  private fun handleDirectTouchThree(
    action: TouchAction,
    changedPointerId: Int,
    eventTimeMs: Long,
    pointers: List<TouchPoint>,
  ) {
    when (action) {
      TouchAction.MOVE -> {
        if (!dtThreeCanTap) return
        var maxDispDp = 0f
        dtThreeStartPoints.forEach { (id, start) ->
          val p = pointers.firstOrNull { it.id == id } ?: return@forEach
          val dispDp = hypot(p.xPx - start.xPx, p.yPx - start.yPx) / density
          if (dispDp > maxDispDp) maxDispDp = dispDp
        }
        if (maxDispDp >= DT_THREE_TAP_SLOP_DP) dtThreeCanTap = false
      }

      TouchAction.POINTER_UP, TouchAction.UP -> {
        // Fingers almost never lift on the same frame: only judge the gesture when the last one
        // goes up, so a 1-2-3 lift order still counts as one tap.
        if (pointers.any { it.id != changedPointerId }) return
        val isTap = dtThreeCanTap && (eventTimeMs - dtThreeStartMs) <= DT_THREE_TAP_MAX_MS
        abortDirectTouch()
        if (isTap) {
          sink.haptic(HapticCue.MULTI_GESTURE)
          sink.threeFingerTap()
        }
      }

      TouchAction.DOWN, TouchAction.POINTER_DOWN -> abortDirectTouch()
      TouchAction.CANCEL -> abortDirectTouch()
    }
  }

  private fun armDirectTouchLongPress() {
    if (dtState != DirectTouchState.PENDING_TAP || dtMoved) return
    dtState = DirectTouchState.LONG_PRESSED
    dtHasLastTap = false
    // Haptic confirms "the gesture is locked": lifting right-clicks, moving starts a drag.
    sink.haptic(HapticCue.DRAG_LOCK)
  }

  private fun fireRightClickAt(x: Int, y: Int) {
    pointerController.moveToDesktop(x, y)
    sink.mouseButton(RdpMouseButton.RIGHT, isDown = true, x = x, y = y)
    sink.mouseButton(RdpMouseButton.RIGHT, isDown = false, x = x, y = y)
  }

  private fun clickLeftAt(x: Int, y: Int) {
    pointerController.moveToDesktop(x, y)
    sink.mouseButton(RdpMouseButton.LEFT, isDown = true, x = x, y = y)
    sink.mouseButton(RdpMouseButton.LEFT, isDown = false, x = x, y = y)
  }

  private fun releaseLeftButtonIfHeld() {
    if (!leftButtonDown) return
    leftButtonDown = false
    sink.mouseButton(RdpMouseButton.LEFT, isDown = false, x = pointerController.cursorX, y = pointerController.cursorY)
  }

  private fun handleDown(eventTimeMs: Long, first: TouchPoint) {
    val wasButtonHeld = leftButtonDown
    if (wasButtonHeld) {
      leftButtonDown = false
      sink.mouseButton(RdpMouseButton.LEFT, isDown = false, x = pointerController.cursorX, y = pointerController.cursorY)
    }
    if (appSwitcherActive) {
      appSwitcherActive = false
      sink.appSwitcherEnd(cancel = true)
    }
    if (nativePinchActive) {
      nativePinchActive = false
      sink.nativePinchEnd(cancel = true)
    }
    stopFling()
    sink.cancelTick()

    val withinDoubleTapWindow = !externalPrimaryButtonHeld &&
      lastSingleTapWasQuick &&
      (eventTimeMs - lastSingleTapUpTimeMs) in 1L..DOUBLE_TAP_DRAG_WINDOW_MS &&
      (hypot(first.xPx - lastSingleTapUpXPx, first.yPx - lastSingleTapUpYPx) / density) <= DOUBLE_TAP_DRAG_MAX_DIST_DP
    pendingDoubleTapDrag = withinDoubleTapWindow
    lastSingleTapWasQuick = false

    primaryId = first.id
    primaryDownXPx = first.xPx
    primaryDownYPx = first.yPx
    primaryLastXPx = first.xPx
    primaryLastYPx = first.yPx
    primaryLastMoveTimeMs = eventTimeMs
    pointerSpeedDpPerSec = 0f
    downTimeMs = eventTimeMs
    movedBeyondSlop = false
    suppressTapForCurrentGesture = false

    multiStartPoints.clear()
    multiLastPoints.clear()
    multiStartPoints[first.id] = first
    multiLastPoints[first.id] = first
    twoFingerCanTap = false
    threeFingerCanTap = false
    fourFingerCanTap = false

    mode = ModeState.WAIT_MULTI_OR_MOVE
    sink.scheduleTick(MULTI_PROMOTE_WINDOW_MS)
  }

  private fun handlePointerDown(
    eventTimeMs: Long,
    @Suppress("UNUSED_PARAMETER") changedPointerId: Int,
    pointers: List<TouchPoint>,
  ) {
    if (mode == ModeState.LONG_PRESS_DRAG || mode == ModeState.THREE_FINGER_DRAG) {
      // Ignore accidental palm or secondary touches while actively dragging a window/selection.
      return
    }
    if (mode == ModeState.THREE_FINGER_APP_SWITCH ||
      mode == ModeState.THREE_FINGER_SWIPE_DONE ||
      mode == ModeState.FOUR_FINGER_SWIPE_DONE ||
      mode == ModeState.MULTI_COOLDOWN
    ) {
      return
    }

    val totalCount = pointers.size
    if (totalCount == 2) {
      val canPromoteFromOne =
        mode == ModeState.WAIT_MULTI_OR_MOVE ||
          (mode == ModeState.ONE_FINGER_MOVE &&
            !movedBeyondSlop &&
            (eventTimeMs - downTimeMs) <= LATE_MULTI_PROMOTE_WINDOW_MS)
      if (!canPromoteFromOne) {
        return
      }
      pendingDoubleTapDrag = false
      sink.cancelTick()
      val p0 = pointers[0]
      val p1 = pointers[1]
      multiStartTimeMs = eventTimeMs
      multiStartPoints.clear()
      multiLastPoints.clear()
      multiStartPoints[p0.id] = p0
      multiStartPoints[p1.id] = p1
      multiLastPoints[p0.id] = p0
      multiLastPoints[p1.id] = p1

      twoFingerStartCentroidXPx = (p0.xPx + p1.xPx) * 0.5f
      twoFingerStartCentroidYPx = (p0.yPx + p1.yPx) * 0.5f
      twoFingerLastCentroidXPx = twoFingerStartCentroidXPx
      twoFingerLastCentroidYPx = twoFingerStartCentroidYPx
      twoFingerStartSpanPx = hypot(p1.xPx - p0.xPx, p1.yPx - p0.yPx)
      twoFingerLastSpanPx = twoFingerStartSpanPx
      twoFingerCanTap = true
      threeFingerCanTap = false
      fourFingerCanTap = false
      mode = ModeState.TWO_FINGER_MAYBE
      return
    }

    if (totalCount == 3) {
      if (mode == ModeState.FOUR_FINGER_MAYBE) return
      val canPromoteFromTwo =
        mode == ModeState.TWO_FINGER_MAYBE &&
          (eventTimeMs - multiStartTimeMs) <= THREE_FINGER_PROMOTE_WINDOW_MS &&
          maxDisplacementDp(pointers.take(2)) < THREE_FINGER_TAP_SLOP_DP
      if (!canPromoteFromTwo) {
        if (mode == ModeState.TWO_FINGER_SCROLL || mode == ModeState.TWO_FINGER_PINCH) {
          return
        }
      }
      pendingDoubleTapDrag = false
      sink.cancelTick()
      multiStartTimeMs = eventTimeMs
      multiStartPoints.clear()
      multiLastPoints.clear()
      var sx = 0f
      var sy = 0f
      pointers.take(3).forEach { pt ->
        multiStartPoints[pt.id] = pt
        multiLastPoints[pt.id] = pt
        sx += pt.xPx
        sy += pt.yPx
      }
      threeStartCentroidXPx = sx / 3f
      threeStartCentroidYPx = sy / 3f
      threeLastCentroidXPx = threeStartCentroidXPx
      threeLastCentroidYPx = threeStartCentroidYPx
      threeSwitchLastCentroidXPx = threeStartCentroidXPx
      twoFingerCanTap = false
      threeFingerCanTap = true
      fourFingerCanTap = false
      mode = ModeState.THREE_FINGER_MAYBE
      return
    }

    if (totalCount >= 4) {
      if (mode == ModeState.TWO_FINGER_SCROLL || mode == ModeState.TWO_FINGER_PINCH) {
        return
      }
      val canPromoteToFour =
        mode == ModeState.THREE_FINGER_MAYBE &&
          (eventTimeMs - multiStartTimeMs) <= FOUR_FINGER_PROMOTE_WINDOW_MS &&
          maxDisplacementDp(pointers.take(3)) < FOUR_FINGER_PROMOTE_SLOP_DP ||
          mode == ModeState.TWO_FINGER_MAYBE ||
          mode == ModeState.WAIT_MULTI_OR_MOVE
      if (!canPromoteToFour) {
        return
      }
      pendingDoubleTapDrag = false
      sink.cancelTick()
      multiStartTimeMs = eventTimeMs
      multiStartPoints.clear()
      multiLastPoints.clear()
      var sx = 0f
      var sy = 0f
      pointers.take(4).forEach { pt ->
        multiStartPoints[pt.id] = pt
        multiLastPoints[pt.id] = pt
        sx += pt.xPx
        sy += pt.yPx
      }
      fourStartCentroidXPx = sx / 4f
      fourStartCentroidYPx = sy / 4f
      twoFingerCanTap = false
      threeFingerCanTap = false
      fourFingerCanTap = true
      mode = ModeState.FOUR_FINGER_MAYBE
    }

    if (totalCount >= 4) {
      sink.cancelTick()
      multiStartTimeMs = eventTimeMs
      multiStartPoints.clear()
      multiLastPoints.clear()
      pointers.take(4).forEach { pt ->
        multiStartPoints[pt.id] = pt
        multiLastPoints[pt.id] = pt
      }
      twoFingerCanTap = false
      threeFingerCanTap = false
      fourFingerCanTap = true
      mode = ModeState.FOUR_FINGER_MAYBE
    }
  }

  private fun handleMove(eventTimeMs: Long, pointers: List<TouchPoint>) {
    when (mode) {
      ModeState.WAIT_MULTI_OR_MOVE,
      ModeState.ONE_FINGER_MOVE -> {
        val p = pointers.firstOrNull { it.id == primaryId } ?: pointers.firstOrNull() ?: return
        val distFromDownDp = hypot(p.xPx - primaryDownXPx, p.yPx - primaryDownYPx) / density
        if (!movedBeyondSlop && distFromDownDp >= TOUCH_SLOP_DP) {
          movedBeyondSlop = true
          if (pendingDoubleTapDrag && !externalPrimaryButtonHeld) {
            pendingDoubleTapDrag = false
            enterLongPressDrag(eventTimeMs)
            moveTouchpadCursorByPixels(p.xPx - primaryLastXPx, p.yPx - primaryLastYPx, eventTimeMs)
            primaryLastXPx = p.xPx
            primaryLastYPx = p.yPx
            if (isNearEdge(p.xPx, p.yPx)) {
              sink.scheduleTick(FRAME_TICK_MS)
            }
            return
          }
          pendingDoubleTapDrag = false
          mode = ModeState.ONE_FINGER_MOVE
          sink.cancelTick()
        } else if (mode == ModeState.WAIT_MULTI_OR_MOVE && (eventTimeMs - downTimeMs) >= MULTI_PROMOTE_WINDOW_MS) {
          mode = ModeState.ONE_FINGER_MOVE
          val dragThreshold = when {
            pendingDoubleTapDrag -> DOUBLE_TAP_HOLD_DRAG_MS
            enableLongPressDrag -> LONG_PRESS_DRAG_MS
            else -> null
          }
          if (dragThreshold != null) {
            val remaining = (dragThreshold - (eventTimeMs - downTimeMs)).coerceAtLeast(16L)
            sink.scheduleTick(remaining)
          }
        }

        if (movedBeyondSlop) {
          moveTouchpadCursorByPixels(p.xPx - primaryLastXPx, p.yPx - primaryLastYPx, eventTimeMs)
        }
        primaryLastXPx = p.xPx
        primaryLastYPx = p.yPx
      }

      ModeState.LONG_PRESS_DRAG -> {
        val p = pointers.firstOrNull { it.id == primaryId } ?: return
        moveTouchpadCursorByPixels(p.xPx - primaryLastXPx, p.yPx - primaryLastYPx, eventTimeMs)
        primaryLastXPx = p.xPx
        primaryLastYPx = p.yPx
        lastTickTimeMs = eventTimeMs
        if (isNearEdge(p.xPx, p.yPx)) {
          sink.scheduleTick(FRAME_TICK_MS)
        } else {
          sink.cancelTick()
        }
      }

      ModeState.TWO_FINGER_MAYBE -> {
        if (pointers.size < 2) {
          val rem = pointers.firstOrNull() ?: return
          val start = multiStartPoints[rem.id]
          if (start != null && hypot(rem.xPx - start.xPx, rem.yPx - start.yPx) / density >= TWO_FINGER_TAP_SLOP_DP) {
            twoFingerCanTap = false
            mode = ModeState.MULTI_COOLDOWN
          }
          return
        }
        val activeIds = multiStartPoints.keys.toList()
        val p0 = pointers.firstOrNull { it.id == activeIds.getOrNull(0) } ?: pointers[0]
        val p1 = pointers.firstOrNull { it.id == activeIds.getOrNull(1) } ?: pointers[1]
        val s0 = multiStartPoints[p0.id] ?: p0
        val s1 = multiStartPoints[p1.id] ?: p1

        val d0x = p0.xPx - s0.xPx
        val d0y = p0.yPx - s0.yPx
        val d1x = p1.xPx - s1.xPx
        val d1y = p1.yPx - s1.yPx
        val maxDispDp = maxOf(hypot(d0x, d0y), hypot(d1x, d1y)) / density
        val centroidX = (p0.xPx + p1.xPx) * 0.5f
        val centroidY = (p0.yPx + p1.yPx) * 0.5f
        val centroidDispDp = hypot(centroidX - twoFingerStartCentroidXPx, centroidY - twoFingerStartCentroidYPx) / density

        val curSpan = hypot(p1.xPx - p0.xPx, p1.yPx - p0.yPx)
        val spanDeltaDp = abs(curSpan - twoFingerStartSpanPx) / density
        val spanRatio = if (twoFingerStartSpanPx > 1f) curSpan / twoFingerStartSpanPx else 1f
        val dot = (d0x * d1x) + (d0y * d1y)

        if (maxDispDp >= TWO_FINGER_TAP_SLOP_DP) {
          twoFingerCanTap = false
        }

        if (spanDeltaDp >= PINCH_START_SPAN_DELTA_DP &&
          (spanRatio >= PINCH_START_RATIO_MAX || spanRatio <= PINCH_START_RATIO_MIN) &&
          dot < 0f
        ) {
          twoFingerCanTap = false
          mode = ModeState.TWO_FINGER_PINCH
          twoFingerPinchBaseSpanPx = twoFingerStartSpanPx.coerceAtLeast(1f)
          if (sink.nativePinchBegin(pointerController.cursorX, pointerController.cursorY)) {
            nativePinchActive = true
            sink.nativePinchUpdate((curSpan / twoFingerPinchBaseSpanPx).coerceIn(0.25f, 4.0f))
          } else {
            nativePinchActive = false
            val rawDeltaDp = (curSpan - twoFingerStartSpanPx) / density
            val deadzoneOffset = (PINCH_START_SPAN_DELTA_DP - PINCH_STEP_SPAN_DP).coerceAtLeast(0f)
            pinchAccumDp = if (rawDeltaDp > 0f) rawDeltaDp - deadzoneOffset else rawDeltaDp + deadzoneOffset
            emitPendingPinchSteps()
          }
        } else if (centroidDispDp >= TWO_FINGER_SCROLL_START_DP || (maxDispDp >= TWO_FINGER_SCROLL_START_DP && dot >= 0f)) {
          twoFingerCanTap = false
          scrollAxisLock = ScrollAxisLock.NONE
          scrollTravelDp = 0f
          scrollAccumX = 0f
          scrollAccumY = 0f
          scrollVelXNotchPerSec = 0f
          scrollVelYNotchPerSec = 0f
          scrollLastTimeMs = eventTimeMs
          mode = ModeState.TWO_FINGER_SCROLL
          processTwoFingerScrollMove(eventTimeMs, centroidX, centroidY)
        }

        multiLastPoints[p0.id] = p0
        multiLastPoints[p1.id] = p1
        twoFingerLastCentroidXPx = centroidX
        twoFingerLastCentroidYPx = centroidY
        twoFingerLastSpanPx = curSpan
      }

      ModeState.TWO_FINGER_SCROLL -> {
        if (pointers.size < 2) {
          mode = ModeState.MULTI_COOLDOWN
          return
        }
        val activeIds = multiStartPoints.keys.toList()
        val p0 = pointers.firstOrNull { it.id == activeIds.getOrNull(0) } ?: pointers[0]
        val p1 = pointers.firstOrNull { it.id == activeIds.getOrNull(1) } ?: pointers[1]
        val centroidX = (p0.xPx + p1.xPx) * 0.5f
        val centroidY = (p0.yPx + p1.yPx) * 0.5f
        processTwoFingerScrollMove(eventTimeMs, centroidX, centroidY)
        twoFingerLastCentroidXPx = centroidX
        twoFingerLastCentroidYPx = centroidY
        multiLastPoints[p0.id] = p0
        multiLastPoints[p1.id] = p1
      }

      ModeState.TWO_FINGER_PINCH -> {
        if (pointers.size < 2) {
          finishNativePinch(cancel = false)
          mode = ModeState.MULTI_COOLDOWN
          return
        }
        val activeIds = multiStartPoints.keys.toList()
        val p0 = pointers.firstOrNull { it.id == activeIds.getOrNull(0) } ?: pointers[0]
        val p1 = pointers.firstOrNull { it.id == activeIds.getOrNull(1) } ?: pointers[1]
        val curSpan = hypot(p1.xPx - p0.xPx, p1.yPx - p0.yPx)
        if (nativePinchActive) {
          val base = twoFingerPinchBaseSpanPx.coerceAtLeast(1f)
          sink.nativePinchUpdate((curSpan / base).coerceIn(0.25f, 4.0f))
        } else {
          pinchAccumDp += (curSpan - twoFingerLastSpanPx) / density
          emitPendingPinchSteps()
        }
        twoFingerLastSpanPx = curSpan
      }

      ModeState.THREE_FINGER_MAYBE -> {
        if (maxDisplacementDp(pointers.take(3)) >= THREE_FINGER_TAP_SLOP_DP) {
          threeFingerCanTap = false
        }
        if (pointers.size < 3) {
          if (!threeFingerCanTap) {
            mode = ModeState.MULTI_COOLDOWN
          }
          return
        }
        val (cx, cy) = centroid(pointers.take(3))
        val cdxDp = (cx - threeStartCentroidXPx) / density
        val cdyDp = (cy - threeStartCentroidYPx) / density
        val distDp = hypot(cdxDp, cdyDp)

        if (threeFingerDrag) {
          if (distDp >= THREE_FINGER_DRAG_START_DP && !externalPrimaryButtonHeld) {
            threeFingerCanTap = false
            mode = ModeState.THREE_FINGER_DRAG
            lastTickTimeMs = eventTimeMs
            leftButtonDown = true
            sink.haptic(HapticCue.DRAG_LOCK)
            sink.mouseButton(RdpMouseButton.LEFT, isDown = true, x = pointerController.cursorX, y = pointerController.cursorY)
            moveTouchpadCursorByPixels(cx - threeLastCentroidXPx, cy - threeLastCentroidYPx, eventTimeMs)
            threeLastCentroidXPx = cx
            threeLastCentroidYPx = cy
            if (isNearEdge(cx, cy)) {
              sink.scheduleTick(FRAME_TICK_MS)
            }
          } else {
            threeLastCentroidXPx = cx
            threeLastCentroidYPx = cy
          }
          return
        }

        if (abs(cdxDp) >= abs(cdyDp) && abs(cdxDp) >= THREE_FINGER_SWITCH_START_DP) {
          threeFingerCanTap = false
          appSwitcherActive = true
          threeSwitchLastCentroidXPx = cx
          sink.haptic(HapticCue.MULTI_GESTURE)
          sink.appSwitcherBegin(forward = cdxDp > 0f)
          mode = ModeState.THREE_FINGER_APP_SWITCH
        } else if (abs(cdyDp) > abs(cdxDp) && distDp >= THREE_FINGER_SWIPE_DP) {
          threeFingerCanTap = false
          val shortcut = if (cdyDp < 0f) RemoteShortcut.TASK_VIEW else RemoteShortcut.SHOW_DESKTOP
          sink.haptic(HapticCue.MULTI_GESTURE)
          sink.triggerShortcut(shortcut)
          mode = ModeState.THREE_FINGER_SWIPE_DONE
        }
        threeLastCentroidXPx = cx
        threeLastCentroidYPx = cy
      }

      ModeState.THREE_FINGER_DRAG -> {
        if (pointers.size < 3) {
          releaseLeftDragIfHeld()
          sink.cancelTick()
          mode = ModeState.MULTI_COOLDOWN
          return
        }
        val (cx, cy) = centroid(pointers.take(3))
        moveTouchpadCursorByPixels(cx - threeLastCentroidXPx, cy - threeLastCentroidYPx, eventTimeMs)
        threeLastCentroidXPx = cx
        threeLastCentroidYPx = cy
        lastTickTimeMs = eventTimeMs
        if (isNearEdge(cx, cy)) {
          sink.scheduleTick(FRAME_TICK_MS)
        } else {
          sink.cancelTick()
        }
      }

      ModeState.THREE_FINGER_APP_SWITCH -> {
        if (pointers.size < 3) {
          commitAppSwitcherIfActive()
          mode = ModeState.MULTI_COOLDOWN
          return
        }
        val (cx, _) = centroid(pointers.take(3))
        val deltaDp = (cx - threeSwitchLastCentroidXPx) / density
        if (abs(deltaDp) >= THREE_FINGER_SWITCH_STEP_DP) {
          val steps = (abs(deltaDp) / THREE_FINGER_SWITCH_STEP_DP).toInt().coerceAtLeast(1)
          val forward = deltaDp > 0f
          repeat(steps) {
            sink.haptic(HapticCue.MULTI_GESTURE)
            sink.appSwitcherStep(forward = forward)
          }
          val consumedPx = steps * THREE_FINGER_SWITCH_STEP_DP * density
          threeSwitchLastCentroidXPx += if (forward) consumedPx else -consumedPx
        }
      }

      ModeState.FOUR_FINGER_MAYBE -> {
        if (maxDisplacementDp(pointers.take(4)) >= FOUR_FINGER_TAP_SLOP_DP) {
          fourFingerCanTap = false
        }
        if (pointers.size < 4) {
          if (!fourFingerCanTap) {
            mode = ModeState.MULTI_COOLDOWN
          }
          return
        }
        val (cx, cy) = centroid(pointers.take(4))
        val cdxDp = (cx - fourStartCentroidXPx) / density
        val cdyDp = (cy - fourStartCentroidYPx) / density
        if (abs(cdyDp) >= abs(cdxDp) && abs(cdyDp) >= FOUR_FINGER_SWIPE_DP) {
          fourFingerCanTap = false
          val shortcut = if (cdyDp < 0f) RemoteShortcut.TASK_VIEW else RemoteShortcut.SHOW_DESKTOP
          sink.haptic(HapticCue.MULTI_GESTURE)
          sink.triggerShortcut(shortcut)
          mode = ModeState.FOUR_FINGER_SWIPE_DONE
        } else if (abs(cdxDp) > abs(cdyDp) && abs(cdxDp) >= FOUR_FINGER_SWIPE_DP) {
          fourFingerCanTap = false
          // Natural desktop movement: swiping 4 fingers left moves to the next (right) virtual desktop.
          val shortcut = if (cdxDp < 0f) {
            RemoteShortcut.VIRTUAL_DESKTOP_NEXT
          } else {
            RemoteShortcut.VIRTUAL_DESKTOP_PREV
          }
          sink.haptic(HapticCue.MULTI_GESTURE)
          sink.triggerShortcut(shortcut)
          mode = ModeState.FOUR_FINGER_SWIPE_DONE
        }
      }

      ModeState.FOUR_FINGER_MAYBE -> {
        if (maxDisplacementDp(pointers) >= FOUR_FINGER_TAP_SLOP_DP) {
          fourFingerCanTap = false
        }
      }

      ModeState.IDLE,
      ModeState.THREE_FINGER_SWIPE_DONE,
      ModeState.FOUR_FINGER_SWIPE_DONE,
      ModeState.MULTI_COOLDOWN -> Unit
    }
  }

  private fun handlePointerUp(eventTimeMs: Long, changedPointerId: Int, pointers: List<TouchPoint>) {
    val remainingAfterUp = (pointers.size - 1).coerceAtLeast(0)
    when (mode) {
      ModeState.LONG_PRESS_DRAG -> {
        if (changedPointerId == primaryId) {
          releaseLeftDragIfHeld()
          sink.cancelTick()
          mode = ModeState.MULTI_COOLDOWN
        }
      }

      ModeState.WAIT_MULTI_OR_MOVE,
      ModeState.ONE_FINGER_MOVE -> {
        if (changedPointerId == primaryId) {
          pendingDoubleTapDrag = false
          sink.cancelTick()
          mode = ModeState.MULTI_COOLDOWN
        }
      }

      ModeState.TWO_FINGER_MAYBE -> {
        if ((eventTimeMs - multiStartTimeMs) > MULTI_TAP_MAX_MS) {
          twoFingerCanTap = false
          mode = ModeState.MULTI_COOLDOWN
        }
      }

      ModeState.TWO_FINGER_SCROLL -> {
        if (pointers.size <= 2) {
          maybeStartScrollFling(eventTimeMs)
          mode = ModeState.MULTI_COOLDOWN
        }
      }

      ModeState.TWO_FINGER_PINCH -> {
        if (remainingAfterUp < 2) {
          finishNativePinch(cancel = false)
          mode = ModeState.MULTI_COOLDOWN
        }
      }

      ModeState.THREE_FINGER_MAYBE -> {
        if ((eventTimeMs - multiStartTimeMs) > MULTI_FINGER_TAP_MAX_MS) {
          threeFingerCanTap = false
          mode = ModeState.MULTI_COOLDOWN
        }
      }

      ModeState.THREE_FINGER_DRAG -> {
        if (remainingAfterUp < 3) {
          releaseLeftDragIfHeld()
          sink.cancelTick()
          mode = ModeState.MULTI_COOLDOWN
        }
      }

      ModeState.THREE_FINGER_APP_SWITCH -> {
        if (remainingAfterUp < 3) {
          commitAppSwitcherIfActive()
          mode = ModeState.MULTI_COOLDOWN
        }
      }

      ModeState.FOUR_FINGER_MAYBE -> {
        if ((eventTimeMs - multiStartTimeMs) > FOUR_FINGER_TAP_MAX_MS) {
          fourFingerCanTap = false
          mode = ModeState.MULTI_COOLDOWN
        }
      }

      ModeState.THREE_FINGER_SWIPE_DONE,
      ModeState.FOUR_FINGER_SWIPE_DONE -> {
        mode = ModeState.MULTI_COOLDOWN
      }

      ModeState.FOUR_FINGER_MAYBE -> {
        if ((eventTimeMs - multiStartTimeMs) > MULTI_FINGER_TAP_MAX_MS) {
          fourFingerCanTap = false
          mode = ModeState.MULTI_COOLDOWN
        }
      }

      ModeState.IDLE,
      ModeState.MULTI_COOLDOWN -> Unit
    }
  }

  private fun handleUp(
    eventTimeMs: Long,
    @Suppress("UNUSED_PARAMETER") changedPointerId: Int,
    @Suppress("UNUSED_PARAMETER") pointers: List<TouchPoint>,
  ) {
    when (mode) {
      ModeState.WAIT_MULTI_OR_MOVE,
      ModeState.ONE_FINGER_MOVE -> {
        sink.cancelTick()
        val wasDoubleTapCandidate = pendingDoubleTapDrag
        pendingDoubleTapDrag = false
        if (!suppressTapForCurrentGesture && !movedBeyondSlop && (eventTimeMs - downTimeMs) <= SINGLE_TAP_MAX_MS) {
          val x = pointerController.cursorX
          val y = pointerController.cursorY
          sink.haptic(HapticCue.TAP_CLICK)
          sink.mouseButton(RdpMouseButton.LEFT, isDown = true, x = x, y = y)
          sink.mouseButton(RdpMouseButton.LEFT, isDown = false, x = x, y = y)
          if (!wasDoubleTapCandidate) {
            lastSingleTapUpTimeMs = eventTimeMs
            lastSingleTapUpXPx = primaryLastXPx
            lastSingleTapUpYPx = primaryLastYPx
            lastSingleTapWasQuick = true
          }
        }
      }

      ModeState.LONG_PRESS_DRAG,
      ModeState.THREE_FINGER_DRAG -> {
        sink.cancelTick()
        releaseLeftDragIfHeld()
      }

      ModeState.TWO_FINGER_MAYBE -> {
        if (!suppressTapForCurrentGesture && twoFingerCanTap && (eventTimeMs - multiStartTimeMs) <= MULTI_TAP_MAX_MS) {
          val x = pointerController.cursorX
          val y = pointerController.cursorY
          sink.haptic(HapticCue.MULTI_GESTURE)
          sink.mouseButton(RdpMouseButton.RIGHT, isDown = true, x = x, y = y)
          sink.mouseButton(RdpMouseButton.RIGHT, isDown = false, x = x, y = y)
        }
      }

      ModeState.TWO_FINGER_PINCH -> {
        finishNativePinch(cancel = false)
      }

      ModeState.THREE_FINGER_MAYBE -> {
        if (!suppressTapForCurrentGesture && threeFingerCanTap && (eventTimeMs - multiStartTimeMs) <= MULTI_FINGER_TAP_MAX_MS) {
          sink.haptic(HapticCue.MULTI_GESTURE)
          // Three-finger tap toggles the on-screen keyboard; middle click moved to four fingers
          // so the mouse emulation keeps its full button set.
          sink.threeFingerTap()
        }
      }

      ModeState.THREE_FINGER_APP_SWITCH -> {
        commitAppSwitcherIfActive()
      }

      ModeState.FOUR_FINGER_MAYBE -> {
        if (!suppressTapForCurrentGesture && fourFingerCanTap && (eventTimeMs - multiStartTimeMs) <= MULTI_FINGER_TAP_MAX_MS) {
          val x = pointerController.cursorX
          val y = pointerController.cursorY
          sink.haptic(HapticCue.MULTI_GESTURE)
          sink.mouseButton(RdpMouseButton.MIDDLE, isDown = true, x = x, y = y)
          sink.mouseButton(RdpMouseButton.MIDDLE, isDown = false, x = x, y = y)
        }
      }

      ModeState.TWO_FINGER_SCROLL -> maybeStartScrollFling(eventTimeMs)
      else -> Unit
    }

    mode = ModeState.IDLE
    primaryId = -1
    movedBeyondSlop = false
    suppressTapForCurrentGesture = false
    pendingDoubleTapDrag = false
    multiStartPoints.clear()
    multiLastPoints.clear()
    twoFingerCanTap = false
    threeFingerCanTap = false
    fourFingerCanTap = false
    if (flingActive) {
      lastTickTimeMs = eventTimeMs
      sink.scheduleTick(FRAME_TICK_MS)
    }
  }

  private fun enterLongPressDrag(nowMs: Long) {
    if (leftButtonDown || externalPrimaryButtonHeld) return
    pendingDoubleTapDrag = false
    mode = ModeState.LONG_PRESS_DRAG
    lastTickTimeMs = nowMs
    leftButtonDown = true
    sink.haptic(HapticCue.DRAG_LOCK)
    sink.mouseButton(RdpMouseButton.LEFT, isDown = true, x = pointerController.cursorX, y = pointerController.cursorY)
  }

  private fun releaseLeftDragIfHeld() {
    if (leftButtonDown) {
      leftButtonDown = false
      sink.mouseButton(RdpMouseButton.LEFT, isDown = false, x = pointerController.cursorX, y = pointerController.cursorY)
    }
  }

  private fun commitAppSwitcherIfActive() {
    if (appSwitcherActive) {
      appSwitcherActive = false
      sink.appSwitcherEnd(cancel = false)
    }
  }

  private fun finishNativePinch(cancel: Boolean) {
    if (nativePinchActive) {
      nativePinchActive = false
      sink.nativePinchEnd(cancel = cancel)
    }
  }

  private fun moveTouchpadCursorByPixels(dxPx: Float, dyPx: Float, eventTimeMs: Long) {
    val dxDp = dxPx / density
    val dyDp = dyPx / density
    val distDp = hypot(dxDp, dyDp)
    if (distDp < 0.001f) return

    val dtMs = (eventTimeMs - primaryLastMoveTimeMs).takeIf { primaryLastMoveTimeMs > 0L } ?: FRAME_TICK_MS
    primaryLastMoveTimeMs = eventTimeMs
    val instSpeedDpPerSec = distDp / (dtMs.coerceIn(4L, 80L) / 1000f)
    pointerSpeedDpPerSec = if (pointerSpeedDpPerSec <= 0.01f) {
      instSpeedDpPerSec
    } else {
      pointerSpeedDpPerSec * 0.45f + instSpeedDpPerSec * 0.55f
    }

    val baseDesktopPxPerDp = pointerController.desktopWidth.coerceAtLeast(1280) /
      referenceTrackpadWidthDp.coerceAtLeast(160f)
    val scale = baseDesktopPxPerDp * computePointerGain(pointerSpeedDpPerSec, pointerAcceleration)
    val (x, y) = if (usePhysicalPointerSensitivity) {
      pointerController.moveRelative(dxDp * scale, dyDp * scale)
    } else {
      pointerController.moveTouchpadRelative(dxDp * scale, dyDp * scale)
    }
    sink.moveCursor(x, y)
  }

  private fun processTwoFingerScrollMove(eventTimeMs: Long, centroidXPx: Float, centroidYPx: Float) {
    val dxDp = (centroidXPx - twoFingerLastCentroidXPx) / density
    val dyDp = (centroidYPx - twoFingerLastCentroidYPx) / density
    applyScrollDelta(
      eventTimeMs = eventTimeMs,
      dxDp = dxDp,
      dyDp = dyDp,
      totalDxPx = centroidXPx - twoFingerStartCentroidXPx,
      totalDyPx = centroidYPx - twoFingerStartCentroidYPx,
    )
  }

  /**
   * Shared wheel pipeline for both single-finger swipes and two-finger pans: axis lock, sub-notch
   * accumulator, velocity estimate (used for the single-finger fling only).
   */
  private fun applyScrollDelta(
    eventTimeMs: Long,
    dxDp: Float,
    dyDp: Float,
    totalDxPx: Float,
    totalDyPx: Float,
  ) {
    if (abs(dxDp) < 0.001f && abs(dyDp) < 0.001f) return

    scrollTravelDp += hypot(dxDp, dyDp)
    if (scrollAxisLock == ScrollAxisLock.NONE && scrollTravelDp >= SCROLL_AXIS_LOCK_TRAVEL_DP) {
      val totalDx = abs(totalDxPx)
      val totalDy = abs(totalDyPx)
      scrollAxisLock = when {
        totalDy >= totalDx * SCROLL_AXIS_LOCK_RATIO -> ScrollAxisLock.VERTICAL
        totalDx >= totalDy * SCROLL_AXIS_LOCK_RATIO -> ScrollAxisLock.HORIZONTAL
        else -> ScrollAxisLock.FREE
      }
    }

    val gatedDxDp = if (scrollAxisLock == ScrollAxisLock.VERTICAL) 0f else dxDp
    val gatedDyDp = if (scrollAxisLock == ScrollAxisLock.HORIZONTAL) 0f else dyDp

    // Windows MOUSEEVENTF_WHEEL (+ = scroll UP, - = scroll DOWN).
    // Natural scroll matches physical content dragging: finger UP (dyDp < 0) sends negative wheel.
    val stepY = if (naturalScroll) gatedDyDp / SCROLL_DP_PER_NOTCH else -gatedDyDp / SCROLL_DP_PER_NOTCH
    val stepX = if (naturalScroll) -gatedDxDp / SCROLL_DP_PER_NOTCH else gatedDxDp / SCROLL_DP_PER_NOTCH

    val dtSec = ((eventTimeMs - scrollLastTimeMs).coerceIn(4L, 50L)) / 1000f
    scrollLastTimeMs = eventTimeMs
    val instVx = stepX / dtSec
    val instVy = stepY / dtSec
    scrollVelXNotchPerSec = scrollVelXNotchPerSec * 0.45f + instVx * 0.55f
    scrollVelYNotchPerSec = scrollVelYNotchPerSec * 0.45f + instVy * 0.55f

    accumulateAndDispatchScroll(stepX, stepY)
  }

  private fun emitPendingPinchSteps() {
    while (abs(pinchAccumDp) >= PINCH_STEP_SPAN_DP) {
      if (pinchAccumDp > 0f) {
        pinchAccumDp -= PINCH_STEP_SPAN_DP
        sink.triggerShortcut(RemoteShortcut.ZOOM_STEP_IN)
      } else {
        pinchAccumDp += PINCH_STEP_SPAN_DP
        sink.triggerShortcut(RemoteShortcut.ZOOM_STEP_OUT)
      }
    }
  }

  private fun accumulateAndDispatchScroll(stepX: Float, stepY: Float) {
    scrollAccumX += stepX
    scrollAccumY += stepY

    val emitX = if (abs(scrollAccumX) >= MIN_SCROLL_DISPATCH_NOTCH) quantizeWheelSteps(scrollAccumX) else 0f
    val emitY = if (abs(scrollAccumY) >= MIN_SCROLL_DISPATCH_NOTCH) quantizeWheelSteps(scrollAccumY) else 0f

    if (emitX != 0f || emitY != 0f) {
      scrollAccumX -= emitX
      scrollAccumY -= emitY
      sink.scroll(emitX, emitY, pointerController.cursorX, pointerController.cursorY)
    }
  }

  private fun maybeStartScrollFling(eventTimeMs: Long) {
    val recent = (eventTimeMs - scrollLastTimeMs) <= 80L
    val speedDp = hypot(scrollVelXNotchPerSec, scrollVelYNotchPerSec) * SCROLL_DP_PER_NOTCH
    if (recent && speedDp >= FLING_MIN_SPEED_DP_SEC) {
      flingActive = true
    } else {
      stopFling()
    }
  }

  private fun stepScrollFling(nowMs: Long) {
    val dtMs = ((nowMs - lastTickTimeMs).takeIf { lastTickTimeMs > 0L } ?: FRAME_TICK_MS)
      .coerceIn(8L, 48L)
    lastTickTimeMs = nowMs

    val dtSec = dtMs / 1000f
    val stepX = scrollVelXNotchPerSec * dtSec
    val stepY = scrollVelYNotchPerSec * dtSec
    accumulateAndDispatchScroll(stepX, stepY)

    val damping = exp(kotlin.math.ln(FLING_FRICTION_PER_16MS.toDouble()) * (dtMs / 16.0)).toFloat()
    scrollVelXNotchPerSec *= damping
    scrollVelYNotchPerSec *= damping

    val remainingDpPerSec = hypot(scrollVelXNotchPerSec, scrollVelYNotchPerSec) * SCROLL_DP_PER_NOTCH
    if (remainingDpPerSec < FLING_STOP_SPEED_DP_SEC) {
      stopFling()
    } else {
      sink.scheduleTick(FRAME_TICK_MS)
    }
  }

  private fun stopFling() {
    flingActive = false
    scrollVelXNotchPerSec = 0f
    scrollVelYNotchPerSec = 0f
  }

  private fun isNearEdge(xPx: Float, yPx: Float): Boolean {
    if (viewWidthPx <= 0 || viewHeightPx <= 0) return false
    val marginPx = EDGE_PAN_ZONE_DP * density
    return xPx < marginPx || xPx > viewWidthPx - marginPx ||
      yPx < marginPx || yPx > viewHeightPx - marginPx
  }

  private fun applyEdgeAutoPan(dtMs: Long, xPx: Float, yPx: Float): Boolean {
    if (viewWidthPx <= 0 || viewHeightPx <= 0) return false
    val marginPx = EDGE_PAN_ZONE_DP * density
    var ex = 0f
    var ey = 0f
    if (xPx < marginPx) {
      ex = -((marginPx - xPx) / marginPx).coerceIn(0f, 1f)
    } else if (xPx > viewWidthPx - marginPx) {
      ex = ((xPx - (viewWidthPx - marginPx)) / marginPx).coerceIn(0f, 1f)
    }
    if (yPx < marginPx) {
      ey = -((marginPx - yPx) / marginPx).coerceIn(0f, 1f)
    } else if (yPx > viewHeightPx - marginPx) {
      ey = ((yPx - (viewHeightPx - marginPx)) / marginPx).coerceIn(0f, 1f)
    }
    if (ex == 0f && ey == 0f) return false

    val factor = (dtMs / 16f) * EDGE_PAN_MAX_DP_PER_TICK
    val baseDesktopPxPerDp = pointerController.desktopWidth.coerceAtLeast(1280) /
      referenceTrackpadWidthDp.coerceAtLeast(160f)
    val (x, y) = if (usePhysicalPointerSensitivity) {
      pointerController.moveRelative(ex * factor * baseDesktopPxPerDp, ey * factor * baseDesktopPxPerDp)
    } else {
      pointerController.moveTouchpadRelative(ex * factor * baseDesktopPxPerDp, ey * factor * baseDesktopPxPerDp)
    }
    sink.moveCursor(x, y)
    return true
  }

  private fun centroid(points: List<TouchPoint>): Pair<Float, Float> {
    if (points.isEmpty()) return 0f to 0f
    var sx = 0f
    var sy = 0f
    points.forEach {
      sx += it.xPx
      sy += it.yPx
    }
    return (sx / points.size) to (sy / points.size)
  }

  private fun maxDisplacementDp(pointers: List<TouchPoint>): Float {
    var maxDp = 0f
    pointers.forEach { p ->
      val s = multiStartPoints[p.id] ?: return@forEach
      val dp = hypot(p.xPx - s.xPx, p.yPx - s.yPx) / density
      if (dp > maxDp) maxDp = dp
    }
    return maxDp
  }

  companion object {
    internal const val TOUCH_SLOP_DP = 8f
    internal const val MULTI_PROMOTE_WINDOW_MS = 80L
    // Fingers rarely land within 120 ms of each other; a deliberate multi-finger tap must still
    // promote as long as the first finger has not started dragging the pointer.
    internal const val LATE_MULTI_PROMOTE_WINDOW_MS = 300L
    internal const val FOUR_FINGER_PROMOTE_WINDOW_MS = 180L
    internal const val LONG_PRESS_DRAG_MS = 380L
    internal const val DOUBLE_TAP_DRAG_WINDOW_MS = 260L
    internal const val DOUBLE_TAP_HOLD_DRAG_MS = 160L
    internal const val DOUBLE_TAP_DRAG_MAX_DIST_DP = 24f
    internal const val SINGLE_TAP_MAX_MS = 260L
    internal const val MULTI_TAP_MAX_MS = 280L
    internal const val FOUR_FINGER_TAP_MAX_MS = 320L

    // Direct touch: Windows' default double-click time is 500 ms and its hit test allows a few
    // pixels of drift. Stay inside both limits with margin, and use a generous finger tolerance
    // so a shaky second tap still counts.
    internal const val DT_DRAG_SLOP_DP = 8f
    // A tap must stay a plain click: only a real swipe (12dp, plus whatever jitter the finger
    // adds before it settles) turns into scrolling.
    internal const val DT_SINGLE_SCROLL_START_DP = 12f
    internal const val DT_LONG_PRESS_MS = 450L
    internal const val DT_DOUBLE_TAP_MS = 420L
    internal const val DT_DOUBLE_TAP_SLOP_DP = 24f

    // Three fingers never land or lift on the same frame. Stay generous on both drift and
    // duration, otherwise a normal three-finger tap silently degrades into "nothing happened".
    internal const val DT_THREE_TAP_SLOP_DP = 20f
    internal const val DT_THREE_TAP_MAX_MS = 700L

    internal const val TWO_FINGER_TAP_SLOP_DP = 10f
    internal const val TWO_FINGER_SCROLL_START_DP = 11f
    internal const val THREE_FINGER_TAP_SLOP_DP = 16f
    internal const val THREE_FINGER_DRAG_START_DP = 10f
    internal const val FOUR_FINGER_TAP_SLOP_DP = 18f
    internal const val THREE_FINGER_SWIPE_DP = 40f
    internal const val THREE_FINGER_SWITCH_START_DP = 32f
    internal const val THREE_FINGER_SWITCH_STEP_DP = 40f
    internal const val FOUR_FINGER_PROMOTE_SLOP_DP = 18f
    internal const val FOUR_FINGER_SWIPE_DP = 38f

    // Fingers rarely arrive within 120 ms of each other; allow a slow, deliberate three-finger tap.
    internal const val THREE_FINGER_PROMOTE_WINDOW_MS = 320L
    internal const val MULTI_FINGER_TAP_MAX_MS = 450L

    internal const val PINCH_START_SPAN_DELTA_DP = 24f
    internal const val PINCH_START_RATIO_MAX = 1.18f
    internal const val PINCH_START_RATIO_MIN = 0.85f
    internal const val PINCH_STEP_SPAN_DP = 18f

    internal const val SCROLL_DP_PER_NOTCH = 36f
    internal const val SCROLL_AXIS_LOCK_TRAVEL_DP = 16f
    internal const val SCROLL_AXIS_LOCK_RATIO = 2.0f
    internal const val MIN_SCROLL_DISPATCH_NOTCH = 0.10f

    internal const val FLING_MIN_SPEED_DP_SEC = 240f
    internal const val FLING_STOP_SPEED_DP_SEC = 45f
    internal const val FLING_FRICTION_PER_16MS = 0.89f
    internal const val FRAME_TICK_MS = 16L

    internal const val EDGE_PAN_ZONE_DP = 18f
    internal const val EDGE_PAN_MAX_DP_PER_TICK = 5.0f
    internal const val REFERENCE_TRACKPAD_WIDTH_DP = 1400f
    internal const val UNIFORM_POINTER_GAIN = 1.0f

    /**
     * Returns pointer gain for a finger velocity in `dp/s`.
     * - When [accelerationEnabled] is `false` (default), returns constant `1.0f` linear gain.
     * - When [accelerationEnabled] is `true`, dampens micro-movements for precision clicks and
     *   boosts fast flicks so small screens can comfortably span full desktop width.
     */
    internal fun computePointerGain(
      speedDpPerSec: Float = 0f,
      accelerationEnabled: Boolean = false,
    ): Float {
      if (!accelerationEnabled) return UNIFORM_POINTER_GAIN
      val v = speedDpPerSec.coerceAtLeast(0f)
      return when {
        v <= 60f -> 0.65f + (v / 60f) * 0.20f
        v <= 280f -> 0.85f + ((v - 60f) / 220f) * 0.30f
        else -> {
          val t = ((v - 280f) / 920f).coerceIn(0f, 1f)
          1.15f + t * 1.05f
        }
      }
    }

    private fun quantizeWheelSteps(steps: Float): Float {
      val wheelUnits = (steps * 120f).roundToInt()
      return if (wheelUnits == 0) 0f else (wheelUnits / 120f)
    }
  }
}
