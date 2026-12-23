package com.ldq.rdp.input

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 键盘外的任何触摸都要收起键盘；但同一次三指轻点不能再把键盘打开，
 * 否则「点外面收起」会变成一闪又弹回来。
 */
class OnScreenKeyboardTapDismissGateTest {

  @Test
  fun touchDownWithoutKeyboardDoesNotDismissAndKeepsTheToggle() {
    val gate = OnScreenKeyboardTapDismissGate()

    assertFalse(gate.onTouchDown(keyboardActive = false))
    assertTrue("三指轻点在键盘关闭时必须继续走 toggle", gate.consumeThreeFingerTap())
  }

  @Test
  fun touchDownWithKeyboardDismissesIt() {
    val gate = OnScreenKeyboardTapDismissGate()

    assertTrue(gate.onTouchDown(keyboardActive = true))
  }

  @Test
  fun theGestureThatDismissedTheKeyboardMustNotToggleItBackOn() {
    val gate = OnScreenKeyboardTapDismissGate()

    // 键盘开着，三指轻点的第一根手指落下：这一步已经收起键盘。
    assertTrue(gate.onTouchDown(keyboardActive = true))
    assertFalse("同一次三指轻点不能再把键盘弹回来", gate.consumeThreeFingerTap())
  }

  @Test
  fun swallowAppliesOnlyToTheDismissingGesture() {
    val gate = OnScreenKeyboardTapDismissGate()

    gate.onTouchDown(keyboardActive = true)
    assertFalse(gate.consumeThreeFingerTap())
    // 键盘已收起，下一次三指轻点应该正常打开键盘。
    assertFalse(gate.onTouchDown(keyboardActive = false))
    assertTrue(gate.consumeThreeFingerTap())
  }

  @Test
  fun aSwipeThatDismissedTheKeyboardDoesNotBlockTheNextTap() {
    val gate = OnScreenKeyboardTapDismissGate()

    // 三指滑动：只收起键盘，不产生 tap。
    gate.onTouchDown(keyboardActive = true)
    // 下一次触摸（键盘已是关闭状态）必须重新复位。
    assertFalse(gate.onTouchDown(keyboardActive = false))
    assertTrue(gate.consumeThreeFingerTap())
  }

  @Test
  fun everyTouchDownReEvaluatesTheKeyboardState() {
    val gate = OnScreenKeyboardTapDismissGate()

    gate.onTouchDown(keyboardActive = true)
    // 键盘被面板等其它入口收起后，紧接着的一次点击不应再触发隐藏。
    assertFalse(gate.onTouchDown(keyboardActive = false))
    assertTrue(gate.consumeThreeFingerTap())
  }
}
