package com.ldq.rdp.rdp

import com.ldq.rdp.model.ConnectionProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 重定向降级阶梯：麦克风/摄像头是动态通道，通道初始化失败会让 FreeRDP 整个 post connect 失败。
 * 这里保证「先关摄像头、再全关」，且认证/证书类错误不做降级。
 */
class RedirectionDegradePolicyTest {

  private val both = ConnectionProfile(
    name = "win",
    host = "192.168.1.10",
    redirectMicrophone = true,
    redirectCamera = true,
  )

  @Test
  fun firstStageDropsCameraAndKeepsMicrophone() {
    val step = nextRedirectionDegradeStep(both, stage = 0, rawError = "ERRCONNECT_POST_CONNECT_FAILED")
    assertNotNull(step)
    val prof = step!!.profile
    assertFalse(prof.redirectCamera)
    assertTrue(prof.redirectMicrophone)
    assertTrue(step.notice.contains("摄像头"))
  }

  @Test
  fun firstStageDropsMicrophoneWhenOnlyMicrophoneEnabled() {
    val micOnly = both.copy(redirectCamera = false)
    val step = nextRedirectionDegradeStep(micOnly, stage = 0, rawError = "post connect configuration errors")
    assertNotNull(step)
    assertFalse(step!!.profile.redirectMicrophone)
    assertTrue(step.notice.contains("麦克风"))
  }

  @Test
  fun secondStageDropsBoth() {
    val step = nextRedirectionDegradeStep(both, stage = 1, rawError = "")
    assertNotNull(step)
    assertFalse(step!!.profile.redirectMicrophone)
    assertFalse(step.profile.redirectCamera)
  }

  @Test
  fun noFurtherDegradeAfterLastStage() {
    assertNull(nextRedirectionDegradeStep(both, stage = 2, rawError = "boom"))
  }

  @Test
  fun nothingToDegradeWhenBothDisabled() {
    val none = both.copy(redirectMicrophone = false, redirectCamera = false)
    assertNull(nextRedirectionDegradeStep(none, stage = 0, rawError = "boom"))
  }

  @Test
  fun authAndTransportErrorsAreNotTreatedAsChannelFailures() {
    assertNull(nextRedirectionDegradeStep(both, stage = 0, rawError = "The connection was cancelled"))
    assertNull(nextRedirectionDegradeStep(both, stage = 0, rawError = "ERRCONNECT_AUTHENTICATION_FAILED"))
    assertNull(nextRedirectionDegradeStep(both, stage = 0, rawError = "connect to 10.0.0.1:3389 failed: Connection refused"))
    assertTrue(isNonChannelConnectionError("Logon failed"))
    assertFalse(isNonChannelConnectionError("ERRCONNECT_POST_CONNECT_FAILED"))
  }
}
