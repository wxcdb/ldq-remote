package com.ldq.rdp.input

import com.ldq.rdp.model.TouchInputMode
import com.ldq.rdp.rdp.RdpMouseButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks down the Android-style gesture set used by [TouchInputMode.DIRECT_TOUCH]:
 * tap / double tap / long press / drag / two-finger scroll / pinch, plus the failure paths that
 * used to make double clicks impossible (press-immediately-drags, click position derived from the
 * finger-up point, stray pointer moves between the two taps).
 */
class DirectTouchGestureTest {

  private class Sink : VirtualTouchpadController.ActionSink {
    val moves = mutableListOf<Pair<Int, Int>>()
    val buttons = mutableListOf<Triple<RdpMouseButton, Boolean, Pair<Int, Int>>>()
    val scrolls = mutableListOf<Pair<Float, Float>>()
    val shortcuts = mutableListOf<VirtualTouchpadController.RemoteShortcut>()
    var scheduledTick: Long? = null

    override fun moveCursor(x: Int, y: Int) {
      moves.add(x to y)
    }

    override fun mouseButton(button: RdpMouseButton, isDown: Boolean, x: Int, y: Int) {
      buttons.add(Triple(button, isDown, x to y))
    }

    override fun scroll(deltaX: Float, deltaY: Float, x: Int, y: Int) {
      scrolls.add(deltaX to deltaY)
    }

    override fun triggerShortcut(shortcut: VirtualTouchpadController.RemoteShortcut) {
      shortcuts.add(shortcut)
    }

    override fun haptic(cue: VirtualTouchpadController.HapticCue) = Unit

    override fun scheduleTick(delayMs: Long) {
      scheduledTick = delayMs
    }

    override fun cancelTick() {
      scheduledTick = null
    }

    fun leftClicks(): List<Pair<Int, Int>> {
      val out = mutableListOf<Pair<Int, Int>>()
      var downAt: Pair<Int, Int>? = null
      buttons.forEach { (button, isDown, pos) ->
        if (button != RdpMouseButton.LEFT) return@forEach
        if (isDown) downAt = pos else out.add(downAt ?: (0 to 0))
      }
      return out
    }
  }

  private fun controller(sink: Sink): Pair<VirtualTouchpadController, PointerCaptureController> {
    val pc = PointerCaptureController(desktopWidth = 2800, desktopHeight = 1752, sensitivity = 1f)
    val ctrl = VirtualTouchpadController(
      pointerController = pc,
      sink = sink,
      touchInputMode = TouchInputMode.DIRECT_TOUCH,
      naturalScroll = true,
      density = 2.0f,
    ).apply { updateViewportSize(2000, 1200) }
    return ctrl to pc
  }

  private fun point(id: Int, x: Float, y: Float) = VirtualTouchpadController.TouchPoint(id, x, y)

  private fun VirtualTouchpadController.down(t: Long, x: Float, y: Float) =
    onTouch(VirtualTouchpadController.TouchAction.DOWN, 0, t, listOf(point(0, x, y)))

  private fun VirtualTouchpadController.up(t: Long, x: Float, y: Float) =
    onTouch(VirtualTouchpadController.TouchAction.UP, 0, t, listOf(point(0, x, y)))

  private fun VirtualTouchpadController.move(t: Long, x: Float, y: Float) =
    onTouch(VirtualTouchpadController.TouchAction.MOVE, 0, t, listOf(point(0, x, y)))

  @Test
  fun tapClicksAtTouchDownPointAndNothingIsPressedWhileFingerRests() {
    val sink = Sink()
    val (ctrl, pc) = controller(sink)

    ctrl.down(0L, 1000f, 600f)
    assertTrue("tap must not press the left button on down", sink.buttons.isEmpty())
    assertEquals(1400 to 876, pc.cursorX to pc.cursorY)

    // Finger drifts 3dp before lifting: the click still has to happen at the touch-down pixel.
    ctrl.up(120L, 1006f, 604f)

    assertEquals(listOf(1400 to 876), sink.leftClicks())
    assertEquals(1400 to 876, pc.cursorX to pc.cursorY)
  }

  @Test
  fun doubleTapReplaysSecondClickOnTheExactSameDesktopPixel() {
    val sink = Sink()
    val (ctrl, _) = controller(sink)

    ctrl.down(0L, 1000f, 600f)
    ctrl.up(90L, 1000f, 600f)
    // Second tap 150ms later, 10dp away: still a double click, and it must not move the pointer.
    ctrl.down(240L, 1018f, 612f)
    ctrl.up(300L, 1018f, 612f)

    val clicks = sink.leftClicks()
    assertEquals(2, clicks.size)
    assertEquals(clicks[0], clicks[1])
    assertEquals(1400 to 876, clicks[1])
    assertFalse(
      "second tap must not emit a pointer move that could invalidate the double click",
      sink.moves.size > 1,
    )
  }

  @Test
  fun tapsTooFarApartStayTwoIndependentSingleClicks() {
    val sink = Sink()
    val (ctrl, pc) = controller(sink)

    ctrl.down(0L, 1000f, 600f)
    ctrl.up(80L, 1000f, 600f)
    ctrl.down(250L, 1120f, 700f) // 60dp away
    ctrl.up(320L, 1120f, 700f)

    val clicks = sink.leftClicks()
    assertEquals(2, clicks.size)
    assertTrue(clicks[0] != clicks[1])
    assertEquals(1120f / 2000f * 2799f, pc.cursorX.toFloat(), 1.5f)
  }

  @Test
  fun tapsTooLateStayTwoIndependentSingleClicks() {
    val sink = Sink()
    val (ctrl, _) = controller(sink)

    ctrl.down(0L, 1000f, 600f)
    ctrl.up(80L, 1000f, 600f)
    ctrl.down(900L, 1000f, 600f)
    ctrl.up(960L, 1000f, 600f)

    val clicks = sink.leftClicks()
    assertEquals(2, clicks.size)
    // Not a double click: the second tap re-runs absolute positioning, so it emits a move.
    assertEquals(2, sink.moves.size)
  }

  @Test
  fun longPressRightClicksOnReleaseAndSuppressesTheLeftClick() {
    val sink = Sink()
    val (ctrl, _) = controller(sink)

    ctrl.down(0L, 500f, 300f)
    assertEquals(450L, sink.scheduledTick)
    ctrl.onTick(470L)

    // Armed, not clicked yet: moving from here still has to be able to drag.
    assertTrue("long press must not click while the finger is still down", sink.buttons.isEmpty())

    ctrl.up(560L, 500f, 300f)

    val right = sink.buttons.filter { it.first == RdpMouseButton.RIGHT }
    assertEquals(2, right.size)
    assertTrue(right.all { it.third == (700 to 438) })
    assertTrue("long press must not also fire a left click", sink.leftClicks().isEmpty())
  }

  @Test
  fun longPressThenMoveDragsWithTheLeftButtonHeld() {
    val sink = Sink()
    val (ctrl, pc) = controller(sink)

    ctrl.down(0L, 1000f, 600f)
    ctrl.onTick(470L)
    ctrl.move(500L, 1080f, 600f) // 40dp after the press was locked

    assertEquals(
      listOf(Triple(RdpMouseButton.LEFT, true, 1400 to 876)),
      sink.buttons,
    )
    assertEquals(1511 to 876, pc.cursorX to pc.cursorY)

    ctrl.move(540L, 1120f, 600f)
    assertEquals(1567 to 876, pc.cursorX to pc.cursorY)

    ctrl.up(600L, 1120f, 600f)
    assertEquals(RdpMouseButton.LEFT to false, sink.buttons.last().first to sink.buttons.last().second)
    assertTrue("a drag is not a right click", sink.buttons.none { it.first == RdpMouseButton.RIGHT })
  }

  @Test
  fun singleFingerSwipeScrollsWithInertiaAfterRelease() {
    val sink = Sink()
    val (ctrl, _) = controller(sink)

    ctrl.down(0L, 1000f, 600f)
    // 15dp: past the tap circle, but the first frame only arms the scroll (dead zone).
    ctrl.move(40L, 1000f, 570f)
    assertTrue("a swipe must never press a mouse button", sink.buttons.isEmpty())

    ctrl.move(70L, 1000f, 540f)
    assertTrue("single-finger swipe must scroll", sink.scrolls.isNotEmpty())
    val duringSwipe = sink.scrolls.size

    ctrl.up(90L, 1000f, 540f)
    assertEquals("a flick must schedule the fling tick", 16L, sink.scheduledTick)

    ctrl.onTick(106L)
    assertTrue("release must keep scrolling with inertia", sink.scrolls.size > duringSwipe)

    // A fling consumes momentum gradually instead of dumping one giant wheel event.
    val firstFling = sink.scrolls[duringSwipe].second
    assertTrue("fling step must stay small", kotlin.math.abs(firstFling) < 2f)
  }

  @Test
  fun slowSwipeStopsImmediatelyWithoutInertia() {
    val sink = Sink()
    val (ctrl, _) = controller(sink)

    ctrl.down(0L, 1000f, 600f)
    ctrl.move(400L, 1000f, 570f)
    ctrl.move(800L, 1000f, 540f)
    val duringSwipe = sink.scrolls.size
    ctrl.up(900L, 1000f, 540f) // ~200 ms for 30dp: far below the fling speed floor

    ctrl.onTick(916L)
    assertEquals("slow swipe must not start a fling", duringSwipe, sink.scrolls.size)
    assertEquals(null, sink.scheduledTick)
  }

  @Test
  fun tapToleratesTenDpDriftWithoutScrolling() {
    val sink = Sink()
    val (ctrl, _) = controller(sink)

    ctrl.down(0L, 1000f, 600f)
    ctrl.move(80L, 1010f, 610f) // 10dp of finger jitter, still inside the tap circle
    ctrl.up(130L, 1010f, 610f)

    assertEquals(listOf(1400 to 876), sink.leftClicks())
    assertTrue("a shaky tap must not scroll", sink.scrolls.isEmpty())
    assertTrue(sink.buttons.size == 2 && sink.buttons.all { it.first == RdpMouseButton.LEFT })
  }

  @Test
  fun twoFingerPanScrollsWithoutLeavingAnyButtonDown() {
    val sink = Sink()
    val (ctrl, _) = controller(sink)

    ctrl.down(0L, 500f, 700f)
    ctrl.onTouch(
      VirtualTouchpadController.TouchAction.POINTER_DOWN,
      1,
      20L,
      listOf(point(0, 500f, 700f), point(1, 700f, 700f)),
    )
    ctrl.onTouch(
      VirtualTouchpadController.TouchAction.MOVE,
      1,
      80L,
      listOf(point(0, 500f, 600f), point(1, 700f, 600f)),
    )
    ctrl.onTouch(
      VirtualTouchpadController.TouchAction.MOVE,
      1,
      140L,
      listOf(point(0, 500f, 520f), point(1, 700f, 520f)),
    )
    ctrl.onTouch(
      VirtualTouchpadController.TouchAction.POINTER_UP,
      1,
      180L,
      listOf(point(0, 500f, 520f)),
    )
    ctrl.up(200L, 500f, 520f)

    assertTrue("two-finger pan must scroll", sink.scrolls.isNotEmpty())
    assertTrue("scrolling must not press any mouse button", sink.buttons.isEmpty())

    // Two-finger pan is precise nudging: it must stop dead when the fingers lift.
    val afterLift = sink.scrolls.size
    ctrl.onTick(216L)
    assertEquals("two-finger pan must not carry inertia", afterLift, sink.scrolls.size)
    assertEquals(null, sink.scheduledTick)
  }

  @Test
  fun twoFingerPinchEmitsZoomSteps() {
    val sink = Sink()
    val (ctrl, _) = controller(sink)

    ctrl.down(0L, 700f, 600f)
    ctrl.onTouch(
      VirtualTouchpadController.TouchAction.POINTER_DOWN,
      1,
      20L,
      listOf(point(0, 700f, 600f), point(1, 900f, 600f)),
    )
    // Spread from 200px to 300px: 50dp of span change, well past the pinch threshold.
    ctrl.onTouch(
      VirtualTouchpadController.TouchAction.MOVE,
      1,
      80L,
      listOf(point(0, 650f, 600f), point(1, 950f, 600f)),
    )
    ctrl.onTouch(
      VirtualTouchpadController.TouchAction.MOVE,
      1,
      140L,
      listOf(point(0, 600f, 600f), point(1, 1000f, 600f)),
    )

    assertTrue(
      "pinch out must zoom in",
      sink.shortcuts.contains(VirtualTouchpadController.RemoteShortcut.ZOOM_STEP_IN),
    )
  }

  @Test
  fun thirdFingerDropsTheGestureAndReleasesTheDragButton() {
    val sink = Sink()
    val (ctrl, _) = controller(sink)

    ctrl.down(0L, 1000f, 600f)
    ctrl.onTick(470L)
    ctrl.move(500L, 1060f, 600f) // long press armed -> drag
    assertTrue(sink.buttons.any { it.first == RdpMouseButton.LEFT && it.second })

    ctrl.onTouch(
      VirtualTouchpadController.TouchAction.POINTER_DOWN,
      2,
      520L,
      listOf(point(0, 1060f, 600f), point(1, 1200f, 600f), point(2, 800f, 600f)),
    )

    assertEquals(
      "the drag button must be released when the gesture is dropped",
      RdpMouseButton.LEFT to false,
      sink.buttons.last().first to sink.buttons.last().second,
    )
    ctrl.up(560L, 1060f, 600f)
    // Only the drag press and the forced release: no new press may be added afterwards.
    assertEquals(2, sink.buttons.count { it.first == RdpMouseButton.LEFT })
  }

  @Test
  fun cancelReleasesEverythingAndEmitsNoClick() {
    val sink = Sink()
    val (ctrl, _) = controller(sink)

    ctrl.down(0L, 1000f, 600f)
    ctrl.onTick(470L)
    ctrl.move(500L, 1060f, 600f)
    ctrl.onTouch(VirtualTouchpadController.TouchAction.CANCEL, 0, 520L, emptyList())

    assertEquals(RdpMouseButton.LEFT to false, sink.buttons.last().first to sink.buttons.last().second)
    assertEquals(
      "cancel must not synthesise extra button events",
      2,
      sink.buttons.count { it.first == RdpMouseButton.LEFT },
    )
  }
}
