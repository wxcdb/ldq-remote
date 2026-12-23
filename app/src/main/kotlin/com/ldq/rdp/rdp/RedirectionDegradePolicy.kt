package com.ldq.rdp.rdp

import com.ldq.rdp.model.ConnectionProfile

/**
 * 麦克风 / 摄像头重定向是「建连参数」（`/microphone`、`/dvc:rdpecam`），必须重连才能生效。
 *
 * 这两个功能在 FreeRDP 里是**动态通道**，而 3.x 的 drdynvc 在 post connect 阶段只要有一个
 * 通道插件返回失败，就会让整个会话以 ERRCONNECT_POST_CONNECT_FAILED 结束——从用户视角看
 * 就是「开了麦克风/摄像头就连不上主机」。
 *
 * 插件失败的形态很多（子系统的 HAL 打不开、采集设备被占用、服务端不接受该通道……），
 * 而且客户端拿到的错误文案并不可靠：包装层可能被截断、被本地化，或者直接是空串。
 * 因此这里**不按错误文案判断**，而是按「逐个关掉可选增强，直到能连上」的阶梯降级：
 *
 * 阶段 0 → 去掉摄像头（保留麦克风）→ 阶段 1 → 两个都去掉 → 阶段 2 结束。
 *
 * 只有明确与通道无关的错误（认证失败、证书、端口拒绝等）才不降级，避免把「密码错了」
 * 变成「重连三次 + 关掉功能」。
 */
internal data class RedirectionDegradeStep(
  val profile: ConnectionProfile,
  val notice: String,
)

/** 与动态通道无关、重连也不会变好的错误：不触发降级。 */
private val nonChannelErrorMarkers = listOf(
  "was cancelled",
  "connect_cancelled",
  "authentication",
  "logon_failure",
  "logon failed",
  "credssp",
  "certificate",
  "tls alert",
  "ssl",
  "connection refused",
  // 注意不能用 "connect_failed"：ERRCONNECT_POST_CONNECT_FAILED 也含这个片段
  "errconnect_connect_failed",
  "connect_transport_failed",
  "name resolution",
)

internal fun isNonChannelConnectionError(rawError: String): Boolean {
  val text = rawError.lowercase()
  return nonChannelErrorMarkers.any { text.contains(it) }
}

/**
 * 计算下一次降级尝试；返回 null 表示不再重试（没有可关的开关，或错误与通道无关，
 * 或已经降到最低）。
 */
internal fun nextRedirectionDegradeStep(
  profile: ConnectionProfile,
  stage: Int,
  rawError: String,
): RedirectionDegradeStep? {
  val mic = profile.redirectMicrophone
  val cam = profile.redirectCamera
  if (!mic && !cam) return null
  if (isNonChannelConnectionError(rawError)) return null

  return when (stage) {
    // 先只关摄像头：麦克风是语音场景的主诉求，能留就留
    0 -> when {
      cam -> RedirectionDegradeStep(
        profile = profile.copy(redirectCamera = false),
        notice = "摄像头重定向不可用，已自动关闭并重连",
      )
      else -> RedirectionDegradeStep(
        profile = profile.copy(redirectMicrophone = false),
        notice = "麦克风重定向不可用，已自动关闭并重连",
      )
    }
    // 再全关：到这一步只求能连上主机
    1 -> RedirectionDegradeStep(
      profile = profile.copy(redirectMicrophone = false, redirectCamera = false),
      notice = "麦克风与摄像头重定向不可用，已自动关闭并重连",
    )
    else -> null
  }
}
