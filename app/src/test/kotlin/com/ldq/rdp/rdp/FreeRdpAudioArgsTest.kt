package com.ldq.rdp.rdp

import com.ldq.rdp.model.AudioBackend
import com.ldq.rdp.model.AudioFormatMode
import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.model.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 音频重定向必须真的体现在 FreeRDP 参数里，否则被控端不会协商 rdpsnd 通道。 */
class FreeRdpAudioArgsTest {

  private fun profile(
    redirectAudio: Boolean,
    backend: AudioBackend = AudioBackend.OPENSLES,
    format: AudioFormatMode = AudioFormatMode.PCM,
  ) = ConnectionProfile(
    name = "Direct",
    host = "203.0.113.10",
    transportMode = TransportMode.DIRECT_TCP,
    redirectAudio = redirectAudio,
    audioBackend = backend,
    audioFormat = format,
  )

  private fun soundArgs(profile: ConnectionProfile): List<String> =
    FreeRdpEngine.buildFreeRdpArgs(profile, hasH264 = true)
      .filter { it.startsWith("/sound") || it.startsWith("/audio-mode") }

  @Test
  fun redirectAudioOnRequestsSoundChannelAndRedirectMode() {
    val args = FreeRdpEngine.buildFreeRdpArgs(profile(redirectAudio = true), hasH264 = true).toList()
    assertTrue(args.contains("/audio-mode:0"))
    assertFalse(args.contains("/audio-mode:2"))
    assertTrue(args.any { it.startsWith("/sound") })
  }

  @Test
  fun redirectAudioOffDisablesSoundChannel() {
    val args = FreeRdpEngine.buildFreeRdpArgs(profile(redirectAudio = false), hasH264 = true).toList()
    assertFalse(args.any { it.startsWith("/sound") })
    assertTrue(args.contains("/audio-mode:2"))
  }

  @Test
  fun defaultBackendPinsOpenSlEsAndPcm() {
    assertEquals(
      listOf("/audio-mode:0", "/sound:sys:opensles,format:pcm"),
      soundArgs(profile(true)),
    )
  }

  @Test
  fun aaudioBackendPinsAaudioSubsystem() {
    assertEquals(
      listOf("/audio-mode:0", "/sound:sys:aaudio,format:pcm"),
      soundArgs(profile(true, AudioBackend.AAUDIO)),
    )
  }

  @Test
  fun defaultProfileUsesPcmFormat() {
    assertEquals(AudioFormatMode.PCM, ConnectionProfile(name = "x", host = "h").audioFormat)
  }

  @Test
  fun microphoneAndCameraOffByDefault() {
    val args = FreeRdpEngine.buildFreeRdpArgs(profile(redirectAudio = true), hasH264 = true).toList()
    assertFalse(args.any { it.startsWith("/microphone") })
    assertFalse(args.any { it.startsWith("/dvc:rdpecam") })
  }

  @Test
  fun microphoneRedirectUsesBareAudinFlag() {
    val args = FreeRdpEngine.buildFreeRdpArgs(
      profile(redirectAudio = true).copy(redirectMicrophone = true),
      hasH264 = true,
    ).toList()
    // 必须裸传：写死 format/rate/channel 会让 audin 强制按 fixed_format 打开采集设备，
    // 不支持该格式的机型会初始化失败并中断会话。
    assertTrue(args.contains("/microphone"))
    assertFalse(args.any { it.startsWith("/microphone:") })
  }

  @Test
  fun cameraRedirectUsesRdpecamDynamicChannel() {
    val args = FreeRdpEngine.buildFreeRdpArgs(
      profile(redirectAudio = true).copy(redirectCamera = true),
      hasH264 = true,
    ).toList()
    // 摄像头是 rdpecam 动态通道；子系统写死 android，走可复现的参数解析路径
    assertTrue(args.contains("/dvc:rdpecam,sys:android"))
    assertTrue(args.contains("+async-channels"))
  }
}
