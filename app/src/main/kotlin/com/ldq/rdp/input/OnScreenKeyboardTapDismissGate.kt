package com.ldq.rdp.input

/**
 * Decides what a touch on the remote canvas means while an on-screen keyboard is showing.
 *
 * Both keyboards (the system IME and the docked PC keyboard) own their own pixels, so any
 * touch-down that actually reaches the remote canvas happened outside the keyboard: it should
 * dismiss the keyboard.
 *
 * That dismissal must not be undone by the very same gesture. Without this gate a three-finger
 * tap meant to hide the keyboard would first hide it on the touch-down and then toggle it back on
 * when the tap resolves, so the keyboard would flash and stay visible.
 */
internal class OnScreenKeyboardTapDismissGate {
  private var dismissedOnCurrentTouch: Boolean = false

  /**
   * Records a touch-down on the canvas.
   *
   * @return true when the keyboard is up and this touch-down should dismiss it.
   */
  fun onTouchDown(keyboardActive: Boolean): Boolean {
    dismissedOnCurrentTouch = keyboardActive
    return keyboardActive
  }

  /**
   * Called when a three-finger tap resolves.
   *
   * @return true when the tap may still toggle the keyboard, false when this gesture already
   *   dismissed it and the toggle has to be swallowed.
   */
  fun consumeThreeFingerTap(): Boolean {
    if (!dismissedOnCurrentTouch) return true
    dismissedOnCurrentTouch = false
    return false
  }
}
