package com.ldq.rdp.ui.session

import com.ldq.rdp.model.SessionProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「重置缩放」以前只改档案、不重连，所以点了画面没有任何变化。这里锁定两点：
 * 1. 标签必须显示当前缩放值，已经是默认时必须置灰（此时重置本来就是空操作）；
 * 2. RDP 的 DesktopScaleFactor 只在建连时协商，重置必须重连；串流模式可以实时生效。
 */
class ScaleResetPolicyTest {

  @Test
  fun tileLabelShowsTheCurrentDesktopScale() {
    assertEquals("缩放 默认", scaleResetTileLabel(0))
    assertEquals("缩放 125%", scaleResetTileLabel(125))
    assertEquals("缩放 200%", scaleResetTileLabel(200))
    // Negative/legacy values normalize to "default" rather than printing a bogus percentage.
    assertEquals("缩放 默认", scaleResetTileLabel(-1))
  }

  @Test
  fun tileIsDisabledWhenAlreadyAtDefault() {
    assertFalse(scaleResetTileEnabled(0))
    assertTrue(scaleResetTileEnabled(100))
    assertTrue(scaleResetTileEnabled(150))
  }

  @Test
  fun rdpResetRequiresReconnectButDirectStreamAppliesLive() {
    assertTrue(scaleResetNeedsReconnect(SessionProtocol.RDP))
    assertFalse(scaleResetNeedsReconnect(SessionProtocol.DIRECT_STREAM))
  }
}
