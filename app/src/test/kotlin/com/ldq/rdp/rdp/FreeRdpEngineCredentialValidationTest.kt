package com.ldq.rdp.rdp

import com.ldq.rdp.model.ConnectionProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeRdpEngineCredentialValidationTest {
  @Test
  fun validateRdpCredentialsDetectsMissingFieldsClearly() {
    val base = ConnectionProfile(name = "arm", host = "127.0.0.1")

    val bothBlank = FreeRdpEngine.validateRdpCredentials(base)
    assertNotNull(bothBlank)
    assertTrue(bothBlank!!.contains("用户名和密码"))

    val onlyUser = FreeRdpEngine.validateRdpCredentials(base.copy(username = "ldq", password = ""))
    assertNotNull(onlyUser)
    assertTrue(onlyUser!!.contains("密码"))

    val onlyPass = FreeRdpEngine.validateRdpCredentials(base.copy(username = "  ", password = "secret"))
    assertNotNull(onlyPass)
    assertTrue(onlyPass!!.contains("用户名"))

    assertNull(FreeRdpEngine.validateRdpCredentials(base.copy(username = "ldq", password = "secret")))
  }

  @Test
  fun formatRdpConnectionErrorExplainsCancelledErrorsInChinese() {
    val missingCredsMsg = FreeRdpEngine.formatRdpConnectionError(
      rawError = "The connection was cancelled",
      authRejectedMissingCreds = true,
    )
    assertTrue(missingCredsMsg.contains("用户名或密码"))

    val genericCancelMsg = FreeRdpEngine.formatRdpConnectionError(
      rawError = "The connection was cancelled",
      authRejectedMissingCreds = false,
    )
    assertTrue(genericCancelMsg.contains("被取消"))
    assertTrue(genericCancelMsg.contains("The connection was cancelled"))

    assertEquals(
      "Logon failed",
      FreeRdpEngine.formatRdpConnectionError(rawError = "Logon failed", authRejectedMissingCreds = false),
    )
  }

  @Test
  fun postConnectChannelFailuresAreRecognised() {
    // FreeRDP 3.34 在动态通道插件加载失败时的三种文案
    assertTrue(
      FreeRdpEngine.isPostConnectChannelFailure(
        "The connection attempt was aborted due to post connect configuration errors.",
      ),
    )
    assertTrue(FreeRdpEngine.isPostConnectChannelFailure("ERRCONNECT_POST_CONNECT_FAILED"))
    assertTrue(FreeRdpEngine.isPostConnectChannelFailure("freerdp_post_connect failed"))

    // 普通失败不能被误判成通道问题，否则会白白关掉用户的重定向开关
    assertFalse(FreeRdpEngine.isPostConnectChannelFailure("Logon failed"))
    assertFalse(FreeRdpEngine.isPostConnectChannelFailure("The connection was cancelled"))
    assertFalse(FreeRdpEngine.isPostConnectChannelFailure(""))
  }

  @Test
  fun postConnectErrorMessagePointsAtRedirectionSwitches() {
    val msg = FreeRdpEngine.formatRdpConnectionError(
      rawError = "The connection attempt was aborted due to post connect configuration errors.",
      authRejectedMissingCreds = false,
    )
    assertTrue(msg.contains("动态通道"))
    assertTrue(msg.contains("关闭对应开关"))
  }
}
