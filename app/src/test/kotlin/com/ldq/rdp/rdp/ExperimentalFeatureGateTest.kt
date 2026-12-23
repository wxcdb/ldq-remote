package com.ldq.rdp.rdp

import com.freerdp.freerdpcore.services.LibFreeRDP
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 原生 `android_post_connect` 在建连收尾阶段（gdi_init 之前）会回问 Java 侧：
 * 「设置里有 rdpecam 通道，允许实验性摄像头重定向吗？」返回 false 就直接让
 * post connect 失败，整个会话被放弃 —— 现象就是「一开摄像头就连不上」。
 *
 * 这个开关必须放行，否则摄像头永远不可用，所以用测试锁住。
 */
class ExperimentalFeatureGateTest {

  @Test
  fun `camera redirection is allowed`() {
    assertTrue(LibFreeRDP.isExperimentalFeatureEnabled(LibFreeRDP.EXPERIMENTAL_CAMERA))
  }

  @Test
  fun `remote app mode stays disabled`() {
    assertFalse(LibFreeRDP.isExperimentalFeatureEnabled(LibFreeRDP.EXPERIMENTAL_REMOTEAPP))
  }

  @Test
  fun `unknown feature stays disabled`() {
    assertFalse(LibFreeRDP.isExperimentalFeatureEnabled(99))
  }
}
