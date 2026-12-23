package com.ldq.rdp.ui.session

import com.ldq.rdp.model.SessionProtocol
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RDP 的音频重定向是建连参数（`/sound` + `/audio-mode`），改了必须重连才会重新协商 rdpsnd 通道；
 * 串流模式走 updateDirectStreamConfig，可以实时生效，不需要断开会话。
 */
class AudioRedirectReconnectPolicyTest {

  @Test
  fun rdpAudioToggleRequiresReconnect() {
    assertTrue(
      resolveAudioRedirectNeedsReconnect(
        sessionProtocol = SessionProtocol.RDP,
        pendingRedirectAudio = true,
        currentRedirectAudio = false,
      ),
    )
    assertTrue(
      resolveAudioRedirectNeedsReconnect(
        sessionProtocol = SessionProtocol.RDP,
        pendingRedirectAudio = false,
        currentRedirectAudio = true,
      ),
    )
  }

  @Test
  fun rdpKeepsSessionWhenAudioFlagUnchanged() {
    assertFalse(
      resolveAudioRedirectNeedsReconnect(
        sessionProtocol = SessionProtocol.RDP,
        pendingRedirectAudio = true,
        currentRedirectAudio = true,
      ),
    )
  }

  @Test
  fun directStreamAudioToggleAppliesLive() {
    assertFalse(
      resolveAudioRedirectNeedsReconnect(
        sessionProtocol = SessionProtocol.DIRECT_STREAM,
        pendingRedirectAudio = true,
        currentRedirectAudio = false,
      ),
    )
  }
}
