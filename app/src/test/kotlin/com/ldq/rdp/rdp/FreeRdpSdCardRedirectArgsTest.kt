package com.ldq.rdp.rdp

import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.model.SessionProtocol
import com.ldq.rdp.model.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** SD 卡重定向必须真的体现在 FreeRDP 参数里（rdpdr drive 通道），且串流模式不生成。 */
class FreeRdpSdCardRedirectArgsTest {

  private fun profile(
    redirectSdCard: Boolean,
    protocol: SessionProtocol = SessionProtocol.RDP,
  ) = ConnectionProfile(
    name = "Direct",
    host = "203.0.113.10",
    transportMode = TransportMode.DIRECT_TCP,
    sessionProtocol = protocol,
    redirectSdCard = redirectSdCard,
  )

  private fun driveArgs(profile: ConnectionProfile, dirs: List<String>): List<String> =
    FreeRdpEngine.buildFreeRdpArgs(profile, hasH264 = true, sdCardDirs = dirs)
      .filter { it.startsWith("/drive:") }

  @Test
  fun rdpWithSdCardRedirectAddsDriveChannelArgument() {
    val dirs = listOf("/storage/emulated/0", "/storage/1A2B-3C4D")
    val args = driveArgs(profile(redirectSdCard = true), dirs)
    assertEquals(listOf("/drive:SDCard,/storage/emulated/0", "/drive:SDCard2,/storage/1A2B-3C4D"), args)
  }

  @Test
  fun disabledOrNoDirsOrStreamModeAddsNoDriveArgument() {
    assertTrue(driveArgs(profile(redirectSdCard = false), listOf("/storage/emulated/0")).isEmpty())
    assertTrue(driveArgs(profile(redirectSdCard = true), emptyList()).isEmpty())
    assertTrue(
      driveArgs(
        profile(redirectSdCard = true, protocol = SessionProtocol.DIRECT_STREAM),
        listOf("/storage/emulated/0"),
      ).isEmpty(),
    )
  }

  @Test
  fun driveArgumentDoesNotDisturbOtherRdpArguments() {
    val args = FreeRdpEngine.buildFreeRdpArgs(
      profile(redirectSdCard = true),
      hasH264 = true,
      sdCardDirs = listOf("/storage/emulated/0"),
    ).toList()
    assertFalse(args.any { it.startsWith("/sound") && it == "/drive:" })
    assertTrue(args.contains("/clipboard"))
    assertTrue(args.contains("/drive:SDCard,/storage/emulated/0"))
  }
}