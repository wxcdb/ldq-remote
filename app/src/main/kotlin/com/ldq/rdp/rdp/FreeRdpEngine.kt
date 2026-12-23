package com.ldq.rdp.rdp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.Environment
import android.util.Log
import android.view.Surface
import android.widget.Toast
import androidx.core.graphics.createBitmap
import com.freerdp.freerdpcore.services.LibFreeRDP
import com.ldq.rdp.input.RdpScancode
import com.ldq.rdp.input.WindowsScancodeMap
import com.ldq.rdp.model.CodecMode
import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.model.DeviceDisplayResolver
import com.ldq.rdp.model.RelayServerEntry
import com.ldq.rdp.model.SessionProtocol
import com.ldq.rdp.model.TransportMode
import com.ldq.rdp.tunnel.TunnelClientManager
import com.ldq.rdp.tunnel.TunnelStartResult
import com.ldq.rdp.tunnel.TunnelStatusSnapshot
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Real RDP backend powered by FreeRDP 3.x via [LibFreeRDP].
 * Renders desktop frames to [Surface] while dispatching pointer sprites & positions separately
 * to [CursorOverlayView] for zero-overhead 120Hz cursor updates during window dragging.
 */
class FreeRdpEngine(
  context: Context,
  private val onPeerFingerprintPinned: ((String) -> Unit)? = null,
  private val onDirectCertFingerprintTrusted: ((String) -> Unit)? = null,
  private val onTunnelHandleReady: ((Long) -> Unit)? = null,
  private val onRemoteDesktopResized: (Int, Int) -> Unit,
) : RdpEngine, LibFreeRDP.CallbackHandler {

  private val appContext = context.applicationContext
  private val mainHandler = Handler(Looper.getMainLooper())
  private val clipboardManager =
    appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

  private val _sessionState = MutableStateFlow<RdpSessionState>(RdpSessionState.Idle)
  override val sessionState: StateFlow<RdpSessionState> = _sessionState.asStateFlow()

  private val _connectionStats = MutableStateFlow(ConnectionStats())
  override val connectionStats: StateFlow<ConnectionStats> = _connectionStats.asStateFlow()

  private val _caretState = MutableStateFlow(CaretFocusState())
  override val caretState: StateFlow<CaretFocusState> = _caretState.asStateFlow()

  private val _pendingCertPrompt = MutableStateFlow<DirectCertPrompt?>(null)
  override val pendingCertPrompt: StateFlow<DirectCertPrompt?> = _pendingCertPrompt.asStateFlow()

  @Volatile private var cursorListener: ((CursorVisualState) -> Unit)? = null
  @Volatile private var surfaceFrameRenderedListener: ((Surface) -> Unit)? = null
  @Volatile private var lastNotifiedRenderedSurface: Surface? = null

  private val bitmapLock = Any()
  private var desktopBitmap: Bitmap? = null
  private var desktopWidth: Int = 1920
  private var desktopHeight: Int = 1080

  private val cursorLock = Any()
  private var cursorBitmap: Bitmap? = null
  private var cursorHotX: Int = 0
  private var cursorHotY: Int = 0
  private var cursorVisible: Boolean = true
  private var cursorX: Int = 0
  private var cursorY: Int = 0

  @Volatile private var instancePtr: Long = 0L
  @Volatile private var activeProfile: ConnectionProfile? = null
  @Volatile private var activeTunnelHandle: Long = 0L
  @Volatile private var latestTunnelStatus: TunnelStatusSnapshot? = null
  @Volatile private var preferredTunnelRoute: String = ""
  @Volatile private var preferredTunnelAddr: String = ""
  @Volatile private var lastAutoRouteSwitchMs: Long = 0L
  @Volatile private var routeSwitchInFlight: Boolean = false
  @Volatile private var surface: Surface? = null
  @Volatile private var surfaceWidth: Int = 0
  @Volatile private var surfaceHeight: Int = 0
  private val surfaceLock = Any()
  @Volatile private var authCancelledDueToMissingCreds = false
  @Volatile private var certRejectedByUser = false
  private val certPromptLock = Any()
  private var activeCertDecision: PendingCertDecision? = null
  @Volatile private var hostFocusActive: Boolean = true
  @Volatile private var lastRemoteClipboardText: String? = null
  @Volatile private var lastSyncedLocalClipboard: String? = null

  private class PendingCertDecision(
    val latch: CountDownLatch = CountDownLatch(1),
    @Volatile var accepted: Boolean = false,
  )

  private val tunnelManager = TunnelClientManager()
  private val hostUpdateRecovery = HostUpdateRecoveryCoordinator(tunnelManager)
  private val tunnelExecutor = Executors.newSingleThreadExecutor()
  /**
   * 单独一条线程负责「创建实例 + 发起连接」。
   *
   * 旧实例的释放（disconnect/freeInstance）必须在同一个线程里先做完，再建新实例：
   * 两者抢跑时，新会话常常能连上却收不到图形更新，表现就是连上后黑屏。
   */
  private val sessionExecutor = Executors.newSingleThreadExecutor()
  /** 上一次连接留下、正在后台释放的实例清理线程，新会话开始前要等它结束。 */
  @Volatile private var staleCleanupThread: Thread? = null
  private val connectGeneration = AtomicLong(0L)
  private val tunnelDialing = AtomicBoolean(false)
  private val recoveryInFlight = AtomicBoolean(false)
  @Volatile private var manualDisconnect = false
  /** 本次连接尝试已执行到第几级「关掉麦克风/摄像头重定向后重连」的降级（0 表示还没降级）。 */
  @Volatile private var redirectionDegradeStage = 0
  @Volatile private var isFreeRdpReconnecting = false
  @Volatile private var sessionEndedReason: String = ""
  @Volatile private var sessionEndedBy: String = ""
  @Volatile private var lastConnectAttemptMs = 0L
  private val sessionLock = Any()

  private val renderPending = AtomicBoolean(false)
  private val renderExecutor = Executors.newSingleThreadExecutor()
  /**
   * 统计轮询跑在自管的守护线程上，而不是 ScheduledExecutorService 里。
   *
   * `scheduleWithFixedDelay` 的任务只要逃出一次异常就会被永久取消，而且引擎切换、隧道恢复、
   * 释放等路径都会 `cancel()` 它——用户看到的就是 HUD 安静地冻在初始值（0 fx / 0B/s / -- ms）。
   * 自管循环只有显式 stop（或线程被中断）才会退出，`statsStop` 与 JNI 互斥锁保证释放实例
   * 之前不会再有一次统计调用跨进 native。
   */
  @Volatile private var statsRunner: Thread? = null
  @Volatile private var statsStop = true
  @Volatile private var statsInstance = 0L
  private val statsJniLock = Any()
  private val statsCalculator = StatsCalculator()
  private var statsTickCount: Long = 0L
  /**
   * 直连模式下的兜底 RTT：对目标 TCP 端口做一次握手计时（握手就是一个 RTT）。
   * 只在「内核 TCP_INFO 和隧道都没给出延迟」时启动，12s 一次，连接后立刻关闭。
   */
  @Volatile private var directProbeRttMs = -1.0
  @Volatile private var directProbeAtMs = 0L
  @Volatile private var directProbeInFlight = false
  private val renderedFrameCounter = AtomicLong(0L)
  private val framePaint = Paint(Paint.FILTER_BITMAP_FLAG)

  override fun attachSurface(surface: Surface?, width: Int, height: Int) {
    synchronized(surfaceLock) {
      if (this.surface !== surface) {
        lastNotifiedRenderedSurface = null
      }
      this.surface = surface
      this.surfaceWidth = width
      this.surfaceHeight = height
    }
    if (surface != null && width > 0 && height > 0) {
      scheduleRender()
    }
  }

  override fun detachSurface(ownerSurface: Surface) {
    val shouldClear = synchronized(surfaceLock) {
      if (this.surface === ownerSurface) {
        this.surface = null
        this.surfaceWidth = 0
        this.surfaceHeight = 0
        lastNotifiedRenderedSurface = null
        true
      } else {
        false
      }
    }
    if (shouldClear) {
      renderPending.set(false)
    }
  }

  override fun setSurfaceFrameRenderedListener(listener: ((Surface) -> Unit)?) {
    surfaceFrameRenderedListener = listener
  }

  override fun setCursorListener(listener: ((CursorVisualState) -> Unit)?) {
    cursorListener = listener
    notifyCursorChanged()
  }

  override fun setForeground(foreground: Boolean) {
    val inst = instancePtr
    if (inst != 0L) {
      LibFreeRDP.setForeground(inst, foreground)
    }
    if (foreground) {
      val profile = activeProfile ?: return
      val state = _sessionState.value
      if (manualDisconnect ||
        sessionEndedReason.isNotBlank() ||
        profile.transportMode == TransportMode.DIRECT_TCP ||
        tunnelDialing.get() ||
        hostUpdateRecovery.isActive() ||
        state is RdpSessionState.HostUpdating ||
        state is RdpSessionState.Error ||
        state is RdpSessionState.Idle ||
        (state is RdpSessionState.Disconnected && state.isTakeoverOrKick)
      ) {
        return
      }
      if (System.currentTimeMillis() - lastConnectAttemptMs < 4000L) {
        return
      }
      val reconnecting = isFreeRdpReconnecting
      val handle = activeTunnelHandle
      Thread({
        if (checkSessionEndedFromTunnel()) return@Thread
        val tunnelDead = handle <= 0L || (tunnelManager.getStatus(handle)?.connected == false)
        if (!manualDisconnect && !tunnelDialing.get() && (tunnelDead || reconnecting)) {
          recoverWithFreshTunnel("屏幕唤醒，正在恢复连接")
        }
      }, "RdpWakeCheck").start()
    }
  }

  override fun connect(profile: ConnectionProfile) {
    connectInternal(profile, isAutoFailover = false)
  }

  private fun connectInternal(
    profile: ConnectionProfile,
    isAutoFailover: Boolean,
    prestartedTunnel: TunnelStartResult? = null,
    connectNotice: String? = null,
    isRedirectionDegradeRetry: Boolean = false,
  ) {
    // 每次独立的连接尝试都重新允许完整的降级阶梯（最多两级），降级重试本身不再重置，
    // 否则通道持续失败时会陷入无限重连。
    if (!isRedirectionDegradeRetry) redirectionDegradeStage = 0
    if (prestartedTunnel != null && (manualDisconnect || !hostUpdateRecovery.isActive())) {
      tunnelManager.stop(prestartedTunnel.handle)
      return
    }
    if (prestartedTunnel == null && !isAutoFailover) {
      sessionEndedReason = ""
      sessionEndedBy = ""
      hostUpdateRecovery.cancel()
    }
    val inHostUpdateRecovery = hostUpdateRecovery.isActive()
    manualDisconnect = false
    isFreeRdpReconnecting = false
    authCancelledDueToMissingCreds = false
    certRejectedByUser = false
    cancelPendingCertPrompt()
    lastConnectAttemptMs = System.currentTimeMillis()
    recoveryInFlight.set(false)
    val gen = connectGeneration.incrementAndGet()
    val staleInst = instancePtr
    instancePtr = 0L
    val staleTunnel = takeTunnelHandle()
    if (staleInst != 0L || staleTunnel > 0L) {
      startStaleCleanup(staleInst, staleTunnel, "FreeRdpPreConnectCleanup")
    }

    if (!isAutoFailover) {
      preferredTunnelRoute = ""
      preferredTunnelAddr = ""
      lastAutoRouteSwitchMs = 0L
    }
    routeSwitchInFlight = false
    activeProfile = profile
    val (initW, initH) = DeviceDisplayResolver.normalizeStreamDimensions(
      width = profile.width,
      height = profile.height,
      extendDisplay = false,
    )
    desktopWidth = initW
    desktopHeight = initH
    cursorX = desktopWidth / 2
    cursorY = desktopHeight / 2
    renderedFrameCounter.set(0L)
    statsCalculator.reset()
    latestTunnelStatus = null
    _connectionStats.value = ConnectionStats(
      codecLabel = profile.codecMode.shortLabel,
      targetBitrateMbps = profile.targetBitrateMbps,
      transportLabel = profile.transportMode.shortLabel,
      activeTunnelMode = when (profile.transportMode) {
        TransportMode.RELAY_ONLY -> "relay"
        TransportMode.DIRECT_TCP -> "tcp"
        else -> ""
      },
    )

    if (!LibFreeRDP.isAvailable()) {
      _sessionState.value = RdpSessionState.Error(
        "FreeRDP 原生库加载失败: ${LibFreeRDP.getLoadError() ?: "未找到 libfreerdp-android.so"}"
      )
      return
    }

    validateRdpCredentials(profile)?.let { credError ->
      _sessionState.value = RdpSessionState.Error(credError)
      return
    }

    val hostLabel = profile.name.ifBlank { profile.tunnelRoom.ifBlank { profile.host } }
    if (profile.transportMode == TransportMode.DIRECT_TCP) {
      _sessionState.value = RdpSessionState.Connecting(
        hostLabel = hostLabel.ifBlank { "${profile.host}:${profile.port}" },
        detail = connectNotice ?: "正在建立直连通道",
      )
      startFreeRdpSession(connectProfile = profile, generation = gen)
      return
    }

    val endpoint = TunnelClientManager.resolveEndpointConfig(profile)
    if (!inHostUpdateRecovery) {
      _sessionState.value = RdpSessionState.Connecting(
        hostLabel = hostLabel.ifBlank { endpoint.room },
        detail = connectNotice ?: "正在建立安全连接",
      )
    }

    if (tunnelExecutor.isShutdown) return
    val identityDir = File(appContext.filesDir, "ldq-tunnel").absolutePath
    tunnelDialing.set(true)
    tunnelExecutor.execute {
      try {
        if (connectGeneration.get() != gen) {
          if (prestartedTunnel != null && activeTunnelHandle != prestartedTunnel.handle) {
            tunnelManager.stop(prestartedTunnel.handle)
          }
          return@execute
        }
        val started = prestartedTunnel ?: tunnelManager.start(
          profile = profile,
          identityDir = identityDir,
          preferredRoute = preferredTunnelRoute,
          preferredAddr = preferredTunnelAddr,
          includePortForwards = !com.ldq.rdp.tunnel.StandalonePortForwardManager.isEnabled(profile.id),
        ).getOrElse { err ->
          if (connectGeneration.get() == gen) {
            if (hostUpdateRecovery.isActive() && !manualDisconnect) {
              hostUpdateRecovery.notifyAttemptFailed("")
            } else {
              _sessionState.value = RdpSessionState.Error(err.message?.takeIf { it.isNotBlank() } ?: "无法建立安全连接")
            }
          }
          return@execute
        }
        if (connectGeneration.get() != gen) {
          tunnelManager.stop(started.handle)
          return@execute
        }

        if (started.peerFingerprint.isNotBlank() && profile.peerCertFingerprint.isBlank()) {
          onPeerFingerprintPinned?.invoke(started.peerFingerprint)
        }
        onTunnelHandleReady?.invoke(started.handle)

        synchronized(sessionLock) {
          activeTunnelHandle = started.handle
          latestTunnelStatus = TunnelStatusSnapshot(
            connected = true,
            mode = started.mode,
            modeLabel = started.modeLabel,
            activeRoute = started.activeRoute,
            activeAddr = started.activeAddr.ifBlank { started.remoteAddr },
            activeFamily = started.activeFamily,
            localPort = started.localPort,
            remoteAddr = started.remoteAddr,
            observedPublic = started.observedPublic,
            peerPublic = started.peerPublic,
            localFingerprint = started.localFingerprint,
            peerFingerprint = started.peerFingerprint,
            serverAddrs = started.serverAddrs,
            relayServers = started.relayServers,
            relayDisabled = started.relayDisabled,
          )
        }
        _connectionStats.value = _connectionStats.value.copy(
          transportLabel = started.modeLabel,
          activeTunnelMode = started.mode,
          activeRoute = started.activeRoute,
          activeAddr = started.activeAddr.ifBlank { started.remoteAddr },
          activeFamily = started.activeFamily,
          tunnelRemoteAddr = started.remoteAddr,
          peerFingerprintShort = TunnelClientManager.shortFingerprint(started.peerFingerprint),
        )
        if (!hostUpdateRecovery.isActive()) {
          _sessionState.value = RdpSessionState.Connecting(
            hostLabel = hostLabel.ifBlank { endpoint.room },
            detail = "正在加载桌面画面",
          )
        }

        startFreeRdpSession(
          connectProfile = profile.copy(host = "127.0.0.1", port = started.localPort),
          generation = gen,
        )
      } finally {
        tunnelDialing.set(false)
      }
    }
  }

  private fun failFreeRdpConnectAttempt(generation: Long, errorMessage: String) {
    if (connectGeneration.get() != generation) return
    if (checkSessionEndedFromTunnel()) return
    stopTunnel()
    if (hostUpdateRecovery.isActive() && !manualDisconnect) {
      hostUpdateRecovery.notifyAttemptFailed(HostUpdateRecoveryCoordinator.DEFAULT_STAGE2_DETAIL)
    } else {
      _sessionState.value = RdpSessionState.Error(errorMessage)
    }
  }

  private fun startFreeRdpSession(connectProfile: ConnectionProfile, generation: Long) {
    if (connectGeneration.get() != generation) return
    if (sessionExecutor.isShutdown) return
    sessionExecutor.execute { startFreeRdpSessionSerialized(connectProfile, generation) }
  }

  /**
   * 建实例、发连接都收在这一条线程里串行执行。
   *
   * 上一次连接的实例释放（disconnect + freeInstance）跟新建连接抢跑时，新会话经常
   * 「连上了但画面不更新」，用户看到的就是黑屏。这里先把旧实例的清理线程等完再动手，
   * 代价只是一次连接最多多花几百毫秒。
   */
  private fun startFreeRdpSessionSerialized(connectProfile: ConnectionProfile, generation: Long) {
    staleCleanupThread?.let { cleanup ->
      staleCleanupThread = null
      runCatching { cleanup.join(3_000) }
    }
    if (connectGeneration.get() != generation) return

    val inst = LibFreeRDP.newInstance(appContext)
    if (inst == 0L) {
      failFreeRdpConnectAttempt(generation, "初始化 FreeRDP 实例失败")
      return
    }
    if (connectGeneration.get() != generation) {
      LibFreeRDP.freeInstance(inst)
      return
    }
    instancePtr = inst
    // 实例一建好就让统计线程跑起来：不依赖 post_connect 回调的时序，HUD 也不会因为回调
    // 没进来而停在初始值。
    startStatsPolling()
    LibFreeRDP.registerHandler(inst, this)
    LibFreeRDP.setForeground(inst, true)
    LibFreeRDP.setTargetBandwidthKbps(inst, connectProfile.targetBitrateMbps * 1000)

    val args = buildFreeRdpArgs(connectProfile)
    // 参数里带 /p: 明文密码，日志只保留编解码相关片段，避免把凭据写进 logcat。
    Log.i("LdqArgs", "codec=${connectProfile.codecMode} gfx=${args.firstOrNull { it.startsWith("/gfx:") } ?: "-"}")
    if (!LibFreeRDP.parseArguments(inst, args)) {
      val err = LibFreeRDP.getLastErrorString(inst).ifBlank { "参数解析失败" }
      cleanupInstance()
      failFreeRdpConnectAttempt(generation, err)
      return
    }

    if (!LibFreeRDP.connect(inst)) {
      val err = LibFreeRDP.getLastErrorString(inst).ifBlank { "无法启动连接线程" }
      cleanupInstance()
      failFreeRdpConnectAttempt(generation, err)
    }
  }

  override fun disconnect() {
    manualDisconnect = true
    hostUpdateRecovery.cancel()
    recoveryInFlight.set(false)
    cancelPendingCertPrompt()
    preferredTunnelRoute = ""
    preferredTunnelAddr = ""
    lastAutoRouteSwitchMs = 0L
    routeSwitchInFlight = false
    connectGeneration.incrementAndGet()
    stopStatsPolling()
    val inst = instancePtr
    instancePtr = 0L
    val oldHandle = takeTunnelHandle()
    if (inst != 0L || oldHandle > 0L) {
      startStaleCleanup(inst, oldHandle, "FreeRdpCleanup")
    }
    _sessionState.value = RdpSessionState.Disconnected("会话已断开")
  }

  override fun respondToDirectCertPrompt(trust: Boolean) {
    val decision = synchronized(certPromptLock) {
      val d = activeCertDecision
      activeCertDecision = null
      d
    }
    _pendingCertPrompt.value = null
    if (decision != null) {
      decision.accepted = trust
      decision.latch.countDown()
    }
  }

  private fun cancelPendingCertPrompt() {
    respondToDirectCertPrompt(false)
  }

  private fun recoverWithFreshTunnel(reason: String) {
    val profile = activeProfile ?: return
    if (manualDisconnect || tunnelExecutor.isShutdown || hostUpdateRecovery.isActive()) return
    if (checkSessionEndedFromTunnel()) return
    if (!recoveryInFlight.compareAndSet(false, true)) return

    connectGeneration.incrementAndGet()
    cancelPendingCertPrompt()
    stopStatsPolling()
    val hostLabel = profile.name.ifBlank { profile.tunnelRoom.ifBlank { profile.host } }
    _sessionState.value = RdpSessionState.Connecting(
      hostLabel = hostLabel,
      detail = reason,
      isReconnecting = true,
    )

    val oldInst = instancePtr
    instancePtr = 0L
    val oldHandle = takeTunnelHandle()

    Thread({
      try {
        if (oldInst != 0L) {
          LibFreeRDP.disconnect(oldInst)
          LibFreeRDP.freeInstance(oldInst)
        }
        if (oldHandle > 0L) {
          tunnelManager.stop(oldHandle)
        }
        if (!manualDisconnect) {
          connectInternal(profile, isAutoFailover = true)
        }
      } finally {
        recoveryInFlight.set(false)
      }
    }, "FreeRdpTunnelRecover").start()
  }

  fun release() {
    manualDisconnect = true
    connectGeneration.incrementAndGet()
    cancelPendingCertPrompt()
    stopStatsPolling()
    surface = null
    cursorListener = null
    disconnect()
    tunnelExecutor.shutdownNow()
    renderExecutor.shutdownNow()
    sessionExecutor.shutdownNow()
    synchronized(bitmapLock) {
      desktopBitmap = null
    }
    synchronized(cursorLock) {
      cursorBitmap = null
    }
  }

  /**
   * 后台释放旧实例，并把线程记下来。
   *
   * 新会话建连前必须等它结束：`disconnect/freeInstance` 跟新建实例抢跑时，新会话
   * 往往「连上了但没有画面」，也就是黑屏。
   */
  private fun startStaleCleanup(inst: Long, tunnelHandle: Long, name: String) {
    if (inst == 0L && tunnelHandle <= 0L) return
    val cleanup = Thread({
      if (inst != 0L) {
        LibFreeRDP.disconnect(inst)
        LibFreeRDP.freeInstance(inst)
      }
      if (tunnelHandle > 0L) {
        tunnelManager.stop(tunnelHandle)
      }
    }, name)
    staleCleanupThread = cleanup
    cleanup.start()
  }

  private fun takeTunnelHandle(): Long = synchronized(sessionLock) {
    val h = activeTunnelHandle
    activeTunnelHandle = 0L
    latestTunnelStatus = null
    h
  }

  private fun stopTunnel() {
    val handle = takeTunnelHandle()
    if (handle > 0L) {
      tunnelManager.closeControlStreams(handle)
      tunnelManager.stop(handle)
    }
  }

  override fun updateBitrateCap(targetBitrateMbps: Int, codecMode: CodecMode) {
    val current = activeProfile ?: return
    val updated = current.copy(
      targetBitrateMbps = targetBitrateMbps.coerceIn(0, com.ldq.rdp.model.ConnectionProfile.MAX_STREAM_BITRATE_MBPS),
      codecMode = codecMode,
    )
    activeProfile = updated
    val inst = instancePtr
    if (inst != 0L) {
      LibFreeRDP.setTargetBandwidthKbps(inst, updated.targetBitrateMbps * 1000)
    }
    _connectionStats.value = _connectionStats.value.copy(
      targetBitrateMbps = updated.targetBitrateMbps,
    )
  }

  /**
   * Resizes the active RDP desktop in place via FreeRDP DisplayControl (`/disp`).
   * Returns true if the PDU was accepted by the disp channel, false when a full reconnect is needed.
   */
  fun updateDisplayLayout(width: Int, height: Int): Boolean {
    val current = activeProfile ?: return false
    if (_sessionState.value !is RdpSessionState.Connected) return false
    val inst = instancePtr
    if (inst == 0L) return false
    val (safeW, safeH) = DeviceDisplayResolver.normalizeStreamDimensions(
      width = width,
      height = height,
      extendDisplay = false,
    )
    if (desktopWidth == safeW && desktopHeight == safeH) {
      activeProfile = current.copy(width = safeW, height = safeH)
      return true
    }
    val accepted = LibFreeRDP.sendMonitorLayout(inst, safeW, safeH)
    if (accepted) {
      activeProfile = current.copy(width = safeW, height = safeH)
    }
    return accepted
  }

  override fun sendKey(key: RdpScancode, isDown: Boolean) {
    val inst = instancePtr
    if (inst != 0L) {
      LibFreeRDP.sendKeyEvent(inst, key.vkCode, isDown)
    }
  }

  override fun sendText(text: String) {
    val inst = instancePtr
    if (inst == 0L || text.isEmpty()) return
    var i = 0
    while (i < text.length) {
      val ch = text[i]
      if (ch == '\r') {
        if (i + 1 < text.length && text[i + 1] == '\n') {
          i++
        }
        LibFreeRDP.sendKeyEvent(inst, 0x0D, true)
        LibFreeRDP.sendKeyEvent(inst, 0x0D, false)
      } else if (ch == '\n') {
        LibFreeRDP.sendKeyEvent(inst, 0x0D, true)
        LibFreeRDP.sendKeyEvent(inst, 0x0D, false)
      } else if (ch == '\t') {
        LibFreeRDP.sendKeyEvent(inst, WindowsScancodeMap.VK_TAB, true)
        LibFreeRDP.sendKeyEvent(inst, WindowsScancodeMap.VK_TAB, false)
      } else {
        val cp = text.codePointAt(i)
        if (cp in 0..0xFFFF) {
          LibFreeRDP.sendUnicodeKeyEvent(inst, cp, true)
          LibFreeRDP.sendUnicodeKeyEvent(inst, cp, false)
        }
        i += Character.charCount(cp)
        continue
      }
      i++
    }
  }

  override fun sendPointerMove(x: Int, y: Int) {
    cursorX = x.coerceIn(0, desktopWidth - 1)
    cursorY = y.coerceIn(0, desktopHeight - 1)
    notifyCursorChanged()
    val inst = instancePtr
    if (inst != 0L) {
      LibFreeRDP.sendCursorEvent(inst, cursorX, cursorY, PTRFLAGS_MOVE)
    }
  }

  override fun sendPointerButton(button: RdpMouseButton, isDown: Boolean, x: Int, y: Int) {
    cursorX = x.coerceIn(0, desktopWidth - 1)
    cursorY = y.coerceIn(0, desktopHeight - 1)
    notifyCursorChanged()
    val inst = instancePtr
    if (inst != 0L) {
      val baseFlag = when (button) {
        RdpMouseButton.LEFT -> PTRFLAGS_LBUTTON
        RdpMouseButton.RIGHT -> PTRFLAGS_RBUTTON
        RdpMouseButton.MIDDLE -> PTRFLAGS_MBUTTON
        RdpMouseButton.X1,
        RdpMouseButton.X2 -> return
      }
      val flags = baseFlag or (if (isDown) PTRFLAGS_DOWN else 0)
      LibFreeRDP.sendCursorEvent(inst, cursorX, cursorY, flags)
    }
  }

  override fun sendPointerScroll(deltaX: Float, deltaY: Float, x: Int, y: Int) {
    cursorX = x.coerceIn(0, desktopWidth - 1)
    cursorY = y.coerceIn(0, desktopHeight - 1)
    val inst = instancePtr
    if (inst == 0L) return

    val vUnits = (deltaY * WHEEL_DELTA).roundToInt().coerceIn(-WHEEL_DELTA, WHEEL_DELTA)
    if (vUnits != 0) {
      LibFreeRDP.sendCursorEvent(inst, cursorX, cursorY, wheelFlags(PTRFLAGS_WHEEL, vUnits))
    }
    val hUnits = (deltaX * WHEEL_DELTA).roundToInt().coerceIn(-WHEEL_DELTA, WHEEL_DELTA)
    if (hUnits != 0) {
      LibFreeRDP.sendCursorEvent(inst, cursorX, cursorY, wheelFlags(PTRFLAGS_HWHEEL, hUnits))
    }
  }

  override fun syncClipboardToRemote() {
    syncClipboardToRemoteInternal(force = false)
  }

  override fun forceSyncClipboardToRemote() {
    syncClipboardToRemoteInternal(force = true)
  }

  private fun syncClipboardToRemoteInternal(force: Boolean) {
    val inst = instancePtr
    if (inst == 0L) return
    val clip = clipboardManager?.primaryClip ?: return
    if (clip.itemCount <= 0) return
    val text = clip.getItemAt(0).coerceToText(appContext)?.toString() ?: return
    if (text.isEmpty()) return
    if (!force && (text == lastRemoteClipboardText || text == lastSyncedLocalClipboard)) {
      return
    }
    lastSyncedLocalClipboard = text
    LibFreeRDP.sendClipboardData(inst, text)
  }

  override fun sendCtrlAltDel() {
    val inst = instancePtr
    if (inst == 0L) return
    val vkDel = WindowsScancodeMap.VK_DELETE or WindowsScancodeMap.VK_EXT_KEY
    LibFreeRDP.sendKeyEvent(inst, WindowsScancodeMap.VK_LCONTROL, true)
    LibFreeRDP.sendKeyEvent(inst, WindowsScancodeMap.VK_LMENU, true)
    LibFreeRDP.sendKeyEvent(inst, vkDel, true)
    LibFreeRDP.sendKeyEvent(inst, vkDel, false)
    LibFreeRDP.sendKeyEvent(inst, WindowsScancodeMap.VK_LMENU, false)
    LibFreeRDP.sendKeyEvent(inst, WindowsScancodeMap.VK_LCONTROL, false)
  }

  override fun sendWinKeyTap() {
    val inst = instancePtr
    if (inst == 0L) return
    val vkWin = WindowsScancodeMap.VK_LWIN or WindowsScancodeMap.VK_EXT_KEY
    LibFreeRDP.sendKeyEvent(inst, vkWin, true)
    LibFreeRDP.sendKeyEvent(inst, vkWin, false)
  }

  override fun setAutoSwitchRelay(enabled: Boolean) {
    activeProfile = activeProfile?.copy(autoSwitchRelay = enabled)
    val h = activeTunnelHandle
    if (h > 0L) {
      tunnelManager.setAutoSwitchRelay(h, enabled)
    }
  }

  override fun setAggressivePunch(enabled: Boolean) {
    activeProfile = activeProfile?.copy(aggressivePunch = enabled)
    val h = activeTunnelHandle
    if (h > 0L) {
      val allow = enabled && (activeProfile?.transportMode ?: TransportMode.P2P_FIRST) == TransportMode.P2P_FIRST
      tunnelManager.setAggressivePunch(h, allow)
    }
  }

  override fun setPunchStrength(strength: com.ldq.rdp.model.PunchStrength, updatedAtMs: Long) {
    val agg = strength != com.ldq.rdp.model.PunchStrength.GENTLE
    activeProfile = activeProfile?.copy(
      punchStrength = strength,
      aggressivePunch = agg,
      punchStrengthUpdatedAtMs = updatedAtMs,
    )
    val h = activeTunnelHandle
    if (h > 0L) {
      if ((activeProfile?.transportMode ?: TransportMode.P2P_FIRST) == TransportMode.P2P_FIRST) {
        tunnelManager.setPunchStrength(h, strength.wireValue, updatedAtMs)
      } else {
        tunnelManager.setAggressivePunch(h, false)
      }
    }
  }

  override fun setPortForwards(
    rules: List<com.ldq.rdp.model.PortForwardRule>,
    onResult: (Result<List<com.ldq.rdp.model.PortForwardStatus>>) -> Unit,
  ) {
    val norm = com.ldq.rdp.model.normalizePortForwardRules(rules)
    val updatedProf = activeProfile?.copy(portForwards = norm)
    activeProfile = updatedProf
    if (updatedProf != null &&
      com.ldq.rdp.tunnel.StandalonePortForwardManager.setRulesOnActive(appContext, updatedProf) { res ->
        res.onSuccess { statuses ->
          val revUnsupported = com.ldq.rdp.tunnel.StandalonePortForwardManager.statusesFor(updatedProf.id)?.second
            ?: _connectionStats.value.reverseForwardUnsupported
          _connectionStats.value = _connectionStats.value.copy(
            portForwardStatuses = statuses,
            reverseForwardUnsupported = revUnsupported,
          )
        }
        onResult(res)
      }
    ) {
      return
    }
    val h = activeTunnelHandle
    if (h <= 0L) {
      onResult(Result.success(emptyList()))
      return
    }
    if (tunnelExecutor.isShutdown) {
      onResult(Result.failure(IllegalStateException("会话已关闭")))
      return
    }
    tunnelExecutor.execute {
      val res = tunnelManager.setPortForwards(h, norm)
      res.onSuccess { statuses ->
        val nextSnap = (latestTunnelStatus ?: com.ldq.rdp.tunnel.TunnelStatusSnapshot(connected = true)).copy(
          portForwardStatuses = statuses,
        )
        latestTunnelStatus = nextSnap
        _connectionStats.value = _connectionStats.value.copy(
          portForwardStatuses = statuses,
          reverseForwardUnsupported = nextSnap.reverseForwardUnsupported,
        )
      }
      onResult(res)
    }
  }

  override fun currentTunnelStatus(): TunnelStatusSnapshot? = latestTunnelStatus

  override fun activeTunnelHandle(): Long = activeTunnelHandle

  // --- LibFreeRDP.CallbackHandler ---

  override fun onPreConnect(instance: Long) = Unit

  private fun currentDisplayLabel(): String {
    val tunnelLabel = latestTunnelStatus?.modeLabel
    val prof = activeProfile
    if (!tunnelLabel.isNullOrBlank()) {
      return "$tunnelLabel · ${prof?.tunnelRoom ?: "Windows"}"
    }
    return prof?.let { "${it.host}:${it.port}" } ?: "Windows RDP"
  }

  override fun onConnectionSuccess(instance: Long) {
    if (instance != instancePtr) return
    isFreeRdpReconnecting = false
    hostUpdateRecovery.complete()
    val label = currentDisplayLabel()
    _sessionState.value = RdpSessionState.Connected(
      width = desktopWidth,
      height = desktopHeight,
      label = label,
    )
    startStatsPolling()
    syncClipboardToRemote()
    if (desktopBitmap == null) allocateBackingBitmap(desktopWidth, desktopHeight)
    scheduleRender()
  }

  private fun enterSessionEnded(reason: String, by: String) {
    val kind = DirectStreamProtocol.normalizeSessionEndedReason(reason)
    val cleanBy = by.trim()
    var oldInst = 0L
    var oldHandle = 0L
    synchronized(sessionLock) {
      sessionEndedReason = kind
      sessionEndedBy = cleanBy
      manualDisconnect = true
      isFreeRdpReconnecting = false
      recoveryInFlight.set(false)
      hostUpdateRecovery.cancel()
      connectGeneration.incrementAndGet()
      cancelPendingCertPrompt()
      stopStatsPolling()
      oldInst = instancePtr
      instancePtr = 0L
      oldHandle = activeTunnelHandle
      activeTunnelHandle = 0L
      latestTunnelStatus = null
    }
    if (oldInst != 0L || oldHandle > 0L) {
      startStaleCleanup(oldInst, oldHandle, "FreeRdpSessionEndedCleanup")
    }
    _sessionState.value = RdpSessionState.Disconnected(
      reason = DirectStreamProtocol.formatSessionEndedMessage(kind, cleanBy),
      isTakeoverOrKick = true,
      operatorName = cleanBy,
      endKind = kind,
    )
  }

  private fun checkSessionEndedFromTunnel(): Boolean {
    val curReason = sessionEndedReason
    if (curReason.isNotBlank()) {
      enterSessionEnded(curReason, sessionEndedBy)
      return true
    }
    val h = synchronized(sessionLock) { activeTunnelHandle }
    val snap = if (h > 0L) tunnelManager.getStatus(h) else latestTunnelStatus
    if (snap != null && snap.sessionEndedReason.isNotBlank()) {
      enterSessionEnded(snap.sessionEndedReason, snap.sessionEndedBy)
      return true
    }
    return false
  }

  private fun checkOrEnterHostUpdateWait(): Boolean {
    if (manualDisconnect) return false
    val alreadyRecovering = hostUpdateRecovery.isActive()
    val h = synchronized(sessionLock) { activeTunnelHandle }
    val tunnelUpdating = !alreadyRecovering && h > 0L && tunnelManager.getStatus(h)?.hostUpdating == true
    if (!alreadyRecovering && !tunnelUpdating) return false
    val prof = activeProfile ?: return false
    connectGeneration.incrementAndGet()
    cancelPendingCertPrompt()
    stopStatsPolling()
    val oldInst = instancePtr
    instancePtr = 0L
    val oldHandle = takeTunnelHandle()
    if (alreadyRecovering) {
      hostUpdateRecovery.notifyAttemptFailed(HostUpdateRecoveryCoordinator.DEFAULT_STAGE2_DETAIL)
    } else {
      val identityDir = File(appContext.filesDir, "ldq-tunnel").apply { mkdirs() }.absolutePath
      hostUpdateRecovery.startWait(
        profile = prof,
        identityDir = identityDir,
        preferredRoute = preferredTunnelRoute,
        preferredAddr = preferredTunnelAddr,
        emitState = { _sessionState.value = it },
        onRecovered = { started ->
          if (!manualDisconnect) {
            connectInternal(prof, isAutoFailover = true, prestartedTunnel = started)
          } else {
            tunnelManager.stop(started.handle)
          }
        },
      )
    }
    if (oldInst != 0L || oldHandle > 0L) {
      startStaleCleanup(oldInst, oldHandle, "FreeRdpHostUpdateCleanup")
    }
    return true
  }

  override fun onConnectionFailure(instance: Long) {
    if (instance != instancePtr) return
    if (checkSessionEndedFromTunnel()) return
    if (checkOrEnterHostUpdateWait()) return
    cancelPendingCertPrompt()
    stopStatsPolling()
    stopTunnel()
    val rawErr = LibFreeRDP.getLastErrorString(instance)
    // 动态通道初始化失败时 FreeRDP 会整个 post connect 失败（ERRCONNECT_POST_CONNECT_FAILED），
    // 而麦克风/摄像头属于可选增强，不该因为其中一个通道挂掉就完全连不上主机。
    // 这里按阶梯关掉它们重连（先摄像头、再全部），用户至少仍是可用状态。
    // 注意：判断不以错误文案为前提——插件失败的具体形态很多，文案不可靠。
    val prof = activeProfile
    val degrade = prof?.let { nextRedirectionDegradeStep(it, redirectionDegradeStage, rawErr) }
    if (degrade != null) {
      redirectionDegradeStage += 1
      // 降级时把原生侧真正的原因带出来：动态通道插件失败只会留在 WLog 里，
      // 上层拿到的 lastError 往往只有一句 "post connect configuration errors"。
      val hint = nativeChannelHint()
      val notice = if (hint != null) "${degrade.notice}｜$hint" else degrade.notice
      if (hint != null) {
        mainHandler.post {
          Toast.makeText(appContext, "通道失败原因：$hint", Toast.LENGTH_LONG).show()
        }
      }
      // 旧实例的清理在 connectInternal 里是异步线程做的，这里稍等一下再发起，
      // 避免新旧实例抢同一份 JNI 全局状态。
      Thread({
        try {
          Thread.sleep(250)
        } catch (_: InterruptedException) {
          return@Thread
        }
        connectInternal(
          profile = degrade.profile,
          isAutoFailover = false,
          connectNotice = notice,
          isRedirectionDegradeRetry = true,
        )
      }, "FreeRdpRedirectionDegrade").start()
      return
    }
    val err = formatRdpConnectionError(rawErr, authCancelledDueToMissingCreds, certRejectedByUser)
    val hint = nativeChannelHint()
    _sessionState.value = RdpSessionState.Error(if (hint != null) "$err\n$hint" else err)
  }

  /**
   * 从 WinPR 落盘的日志里捞出最近一条与动态通道相关的错误。
   *
   * rdpecam/audin 这类插件的失败原因只有原生侧知道（"Unable to load camera redirection
   * subsystem android because of error 31" 之类），不捞出来就只能靠猜。
   */
  private fun nativeChannelHint(): String? {
    val log = File(File(appContext.filesDir, "freerdp-logs"), "freerdp.log")
    if (!log.isFile || log.length() == 0L) return null
    val lines = runCatching { log.readLines() }.getOrNull() ?: return null
    if (lines.isEmpty()) return null
    val keys = listOf("rdpecam", "ecam", "camera", "audin", "drdynvc", "subsystem")
    val hit = lines.asReversed().firstOrNull { line ->
      keys.any { line.contains(it, ignoreCase = true) }
    } ?: return null
    val body = hit.substringAfter("] - ", hit).trim().ifBlank { hit.trim() }
    return body.take(140)
  }

  override fun onDisconnecting(instance: Long) = Unit

  override fun onDisconnected(instance: Long) {
    if (instance != instancePtr) return
    if (checkSessionEndedFromTunnel()) return
    if (checkOrEnterHostUpdateWait()) return
    cancelPendingCertPrompt()
    stopStatsPolling()
    stopTunnel()
    val current = _sessionState.value
    if (current !is RdpSessionState.Error && current !is RdpSessionState.HostUpdating) {
      _sessionState.value = RdpSessionState.Disconnected("会话已断开")
    }
  }

  override fun onReconnecting(instance: Long) {
    if (instance != instancePtr) return
    if (checkSessionEndedFromTunnel()) return
    if (checkOrEnterHostUpdateWait()) return
    isFreeRdpReconnecting = true
    val profile = activeProfile
    if (profile != null && profile.transportMode != TransportMode.DIRECT_TCP && !manualDisconnect) {
      val handle = activeTunnelHandle
      val tunnelDead = handle <= 0L || (tunnelManager.getStatus(handle)?.connected == false)
      if (tunnelDead) {
        recoverWithFreshTunnel("网络波动，正在尝试恢复")
        return
      }
    }
    _sessionState.value = RdpSessionState.Connecting(
      hostLabel = currentDisplayLabel(),
      detail = "网络波动，正在尝试恢复",
      isReconnecting = true,
    )
  }

  override fun onSettingsChanged(width: Int, height: Int, bpp: Int) {
    allocateBackingBitmap(width, height)
  }

  override fun onGraphicsResize(width: Int, height: Int, bpp: Int) {
    allocateBackingBitmap(width, height)
    _sessionState.value = RdpSessionState.Connected(width, height, currentDisplayLabel())
  }

  override fun onGraphicsUpdate(x: Int, y: Int, width: Int, height: Int) {
    val inst = instancePtr
    if (inst == 0L || width <= 0 || height <= 0 || x < 0 || y < 0) return
    // 桌面分辨率有时在首帧之后才最终确定（重连后尤其常见）。旧逻辑是越界就丢帧，
    // 一丢就是整屏黑；这里改成按需扩容位图，宁可重建也不要黑屏。
    val current = synchronized(bitmapLock) { desktopBitmap }
    if (current == null || x + width > current.width || y + height > current.height) {
      allocateBackingBitmap(
        maxOf(desktopWidth, x + width),
        maxOf(desktopHeight, y + height),
      )
    }
    synchronized(bitmapLock) {
      val bmp = desktopBitmap ?: return
      if (x + width > bmp.width || y + height > bmp.height) return
      LibFreeRDP.updateGraphics(inst, bmp, x, y, width, height)
    }
    renderedFrameCounter.incrementAndGet()
    scheduleRender()
  }

  override fun onAuthenticate(
    username: StringBuilder,
    domain: StringBuilder,
    password: StringBuilder,
  ): Boolean {
    val profile = activeProfile ?: return false
    username.setLength(0)
    domain.setLength(0)
    password.setLength(0)
    username.append(profile.username)
    domain.append(profile.domain)
    password.append(profile.password)
    val ok = profile.username.isNotBlank() && profile.password.isNotBlank()
    if (!ok) {
      authCancelledDueToMissingCreds = true
    }
    return ok
  }

  override fun onVerifyCertificateEx(
    host: String,
    port: Long,
    commonName: String,
    subject: String,
    issuer: String,
    fingerprint: String,
    flags: Long,
  ): Int {
    val profile = activeProfile ?: return 0
    val normalized = normalizeCertFingerprint(fingerprint)
    if (normalized.isEmpty()) {
      return if (profile.transportMode == TransportMode.DIRECT_TCP) 0 else 2
    }
    val action = evaluateDirectCertPolicy(
      transportMode = profile.transportMode,
      savedFingerprint = profile.directCertFingerprint,
      presentedFingerprint = normalized,
    )
    if (action == DirectCertAction.ALLOW_SILENT) {
      return 2
    }
    if (manualDisconnect) {
      certRejectedByUser = true
      return 0
    }

    cancelPendingCertPrompt()
    val decision = PendingCertDecision()
    synchronized(certPromptLock) {
      if (manualDisconnect) {
        certRejectedByUser = true
        return 0
      }
      activeCertDecision = decision
    }
    val displayHost = profile.host.trim().ifBlank { host.trim() }
    val prevNormalized = normalizeCertFingerprint(profile.directCertFingerprint)
    _pendingCertPrompt.value = DirectCertPrompt(
      host = displayHost,
      port = port.toInt().coerceIn(1, 65535),
      fingerprint = normalized,
      previousFingerprint = prevNormalized,
      isChanged = (action == DirectCertAction.PROMPT_CHANGED),
    )

    val signaled = runCatching { decision.latch.await(60, TimeUnit.SECONDS) }.getOrDefault(false)
    synchronized(certPromptLock) {
      if (activeCertDecision === decision) {
        activeCertDecision = null
      }
    }
    _pendingCertPrompt.value = null

    if (signaled && decision.accepted && !manualDisconnect) {
      activeProfile = profile.copy(directCertFingerprint = normalized)
      onDirectCertFingerprintTrusted?.invoke(normalized)
      return 2
    }
    certRejectedByUser = true
    return 0
  }

  override fun setHostFocusActive(focused: Boolean) {
    hostFocusActive = focused
  }

  override fun onRemoteClipboardChanged(data: String?) {
    val text = data ?: return
    if (!hostFocusActive) return
    lastRemoteClipboardText = text
    lastSyncedLocalClipboard = text
    mainHandler.post {
      clipboardManager?.setPrimaryClip(ClipData.newPlainText("RDP", text))
    }
  }

  override fun onPointerSet(pixels: IntArray, width: Int, height: Int, hotX: Int, hotY: Int) {
    if (width <= 0 || height <= 0 || pixels.size < width * height) return
    val newBmp = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    synchronized(cursorLock) {
      // Do not recycle the previous cursor Bitmap here: CursorOverlayView / RenderThread may
      // still be rasterizing a frame that references it; let NativeAllocationRegistry free it.
      cursorBitmap = newBmp
      cursorHotX = hotX
      cursorHotY = hotY
      cursorVisible = true
    }
    notifyCursorChanged()
  }

  override fun onPointerSetNull() {
    synchronized(cursorLock) {
      cursorVisible = false
    }
    notifyCursorChanged()
  }

  override fun onPointerSetDefault() {
    synchronized(cursorLock) {
      cursorBitmap = null
      cursorHotX = 0
      cursorHotY = 0
      cursorVisible = true
    }
    notifyCursorChanged()
  }

  private fun notifyCursorChanged() {
    val listener = cursorListener ?: return
    val state = synchronized(cursorLock) {
      CursorVisualState(
        x = cursorX,
        y = cursorY,
        desktopWidth = desktopWidth,
        desktopHeight = desktopHeight,
        bitmap = cursorBitmap,
        hotX = cursorHotX,
        hotY = cursorHotY,
        visible = cursorVisible,
      )
    }
    listener.invoke(state)
  }

  private fun startStatsPolling() {
    if (statsRunner?.isAlive == true) return
    statsStop = false
    statsTickCount = 0L
    statsCalculator.reset()
    val runner = Thread({ statsLoop() }, "LdqRdpStats")
    runner.isDaemon = true
    statsRunner = runner
    runner.start()
  }

  private fun statsLoop() {
    var first = true
    while (!statsStop) {
      try {
        Thread.sleep(if (first) 400L else STATS_INTERVAL_MS)
      } catch (_: InterruptedException) {
        break
      }
      first = false
      if (statsStop) break
      try {
        pollStatsOnce()
      } catch (t: Throwable) {
        // 单次采样失败不能杀死整条循环，否则 HUD 会静默冻结。
        Log.w("LdqStats", "统计采样失败", t)
      }
    }
  }

  /**
   * 采样一次并把结果推给 UI。返回前不会再碰 native（JNI 调用都在 [statsJniLock] 里）。
   */
  private fun pollStatsOnce() {
    val inst = instancePtr
    if (inst == 0L) return
    if (inst != statsInstance) {
      // 重连会换实例，累计字节从 0 重新开始，不清零就会算出负速率。
      statsInstance = inst
      statsCalculator.reset()
      statsTickCount = 0L
      directProbeRttMs = -1.0
      directProbeAtMs = 0L
    }
    var jniFailure: Throwable? = null
    val raw = synchronized(statsJniLock) {
      if (statsStop) {
        null
      } else {
        try {
          LibFreeRDP.getConnectionStats(inst)
        } catch (t: Throwable) {
          Log.w("LdqStats", "getConnectionStats failed", t)
          jniFailure = t
          null
        }
      }
    }
    if (raw == null) {
      statsTickCount += 1L
      if (statsTickCount <= 3L) {
        Log.w("LdqStats", "采样#$statsTickCount 原生返回空")
      }
      // 原生调用失败必须让用户在 HUD 上看见：以前这里直接 return，
      // 面板会永远停在「统计未启动」，等于把真正的原因藏了起来。
      val reason = jniFailure?.let { "${it.javaClass.simpleName}${it.message?.let { m -> ": " + m.take(90) } ?: ""}" }
        ?: "原生返回空"
      _connectionStats.value = _connectionStats.value.copy(
        statsDetail = "采样 #$statsTickCount · 原生统计不可用 · $reason",
      )
      return
    }
    val tHandle = activeTunnelHandle
    val tStatus = if (tHandle > 0L) tunnelManager.getStatus(tHandle) else null
    // 隧道本身就有字节计数（串流模式用的正是它）。RDP 的 native 计数万一没累加，
    // 这里兜底，HUD 至少不会一直停在 0 B/s。
    val merged = raw.copyOf()
    if (tStatus != null && merged.size >= 2) {
      if (merged[0] < tStatus.bytesReceived) merged[0] = tStatus.bytesReceived
      if (merged[1] < tStatus.bytesSent) merged[1] = tStatus.bytesSent
    }
    val targetMbps = activeProfile?.targetBitrateMbps ?: 0
    var stats = statsCalculator.update(
      nowMs = System.currentTimeMillis(),
      rawStats = merged,
      totalFrames = renderedFrameCounter.get(),
      targetBitrateMbps = targetMbps,
    )
    if (tStatus != null) {
      latestTunnelStatus = tStatus
      stats = stats.withTunnelStatus(tStatus)
      if (tStatus.sessionEndedReason.isNotBlank()) {
        enterSessionEnded(tStatus.sessionEndedReason, tStatus.sessionEndedBy)
        return
      }
      if (tStatus.hostUpdating && !manualDisconnect) {
        if (checkOrEnterHostUpdateWait()) {
          return
        }
      }
      if (!tStatus.connected && !manualDisconnect && _sessionState.value is RdpSessionState.Connected) {
        recoverWithFreshTunnel("P2P/中继隧道已中断，正在自动重连...")
        return
      }
      val nowMs = System.currentTimeMillis()
      val curProf = activeProfile
      val nextTarget = if (curProf != null && !manualDisconnect && !routeSwitchInFlight &&
        (nowMs - lastAutoRouteSwitchMs >= 20_000L)
      ) {
        TunnelClientManager.resolveAutoSwitchRouteTarget(tStatus, curProf)
      } else {
        null
      }
      if (nextTarget != null) {
        routeSwitchInFlight = true
        lastAutoRouteSwitchMs = nowMs
        preferredTunnelRoute = nextTarget.route
        preferredTunnelAddr = nextTarget.addr
        recoverWithFreshTunnel("检测到更优线路 (${tStatus.modeLabel})，正在无感切换...")
        return
      }
    } else if (tHandle > 0L) {
      val cached = latestTunnelStatus
      if (cached != null) {
        stats = stats.withTunnelStatus(cached)
      }
    } else {
      val prof = activeProfile
      stats = stats.copy(
        transportLabel = "RDP 直连",
        activeTunnelMode = "tcp",
        tunnelRemoteAddr = prof?.let { "${it.host}:${it.port}" } ?: "",
      )
    }
    statsTickCount += 1L
    // 直连模式下 native 的 TCP_INFO 可能拿不到 socket：退一步用一次 TCP 握手计时当延迟。
    val usingProbe = stats.rttMs < 0.0 && tHandle <= 0L
    if (usingProbe) {
      maybeStartDirectRttProbe()
      if (directProbeRttMs >= 0.0) {
        stats = stats.copy(rttMs = directProbeRttMs)
      }
    }
    stats = stats.copy(statsDetail = describeStatsSource(merged, tStatus, usingProbe))
    val spfOverride = activeProfile?.id?.let { com.ldq.rdp.tunnel.StandalonePortForwardManager.statusesFor(it) }
    if (spfOverride != null) {
      stats = stats.copy(
        portForwardStatuses = spfOverride.first,
        reverseForwardUnsupported = spfOverride.second,
      )
    }
    if (statsTickCount <= 3L || statsTickCount % 30L == 0L) {
      // Deliberately low frequency: enough to tell a frozen HUD from an idle desktop.
      Log.i(
        "LdqStats",
        "tick=$statsTickCount rx=${stats.totalRxBytes} tx=${stats.totalTxBytes} " +
          "rtt=${stats.rttMs} var=${stats.jitterMs} fps=${stats.fps} " +
          "rxBps=${stats.rxBytesPerSec} codec=${stats.codecLabel} flags=${merged.getOrElse(14) { -1L }} src=${stats.statsDetail}",
      )
    }
    _connectionStats.value = stats
  }

  /**
   * 面板/HUD 里的那一行小字：采样序号 + 数据来自哪里。
   *
   * 排查 HUD 不动时，这一行能直接区分「循环根本没跑」（序号不涨）和「循环在跑但原生没数据」
   * （序号在涨、来源写着未取到），不用再让用户抓 logcat。
   */
  private fun describeStatsSource(
    raw: LongArray,
    tunnel: TunnelStatusSnapshot?,
    usingProbe: Boolean,
  ): String {
    val rttSource = when {
      raw.getOrElse(4) { -1L } >= 0L -> "内核 RTT"
      raw.getOrElse(13) { 0L } > 0L -> "服务器 RTT"
      tunnel != null -> "隧道 RTT"
      usingProbe && directProbeRttMs >= 0.0 -> "探针 RTT"
      else -> "RTT 未取到"
    }
    val byteSource = when {
      raw.getOrElse(0) { 0L } > 0L || raw.getOrElse(1) { 0L } > 0L -> "内核计数"
      tunnel != null -> "隧道计数"
      else -> "无流量计数"
    }
    // fd/errno 只在延迟没拿到时才有意义：fd=-1 表示 transport 里没有 socket，
    // fd>=0 而 errno!=0 表示 getsockopt(TCP_INFO) 失败。
    val tcpHint = if (rttSource == "RTT 未取到" || rttSource == "探针 RTT") {
      " · fd=${raw.getOrElse(10) { -1L }}/e=${raw.getOrElse(11) { 0L }}"
    } else {
      ""
    }
    return "采样 #$statsTickCount · $rttSource · $byteSource$tcpHint"
  }

  /**
   * 对 `host:port` 做一次 TCP 握手计时。只在直连、且延迟完全没有来源时才会被调用，
   * 12 秒最多一次；连接成功立即关闭，不会影响正在进行的 RDP 会话。
   */
  private fun maybeStartDirectRttProbe() {
    val prof = activeProfile ?: return
    if (prof.transportMode != TransportMode.DIRECT_TCP) return
    if (prof.host.isBlank() || prof.port <= 0) return
    val now = System.currentTimeMillis()
    if (directProbeInFlight || now - directProbeAtMs < 12_000L) return
    directProbeInFlight = true
    directProbeAtMs = now
    val host = prof.host
    val port = prof.port
    runCatching {
      tunnelExecutor.execute {
        val startedNs = System.nanoTime()
        try {
          Socket().use { socket -> socket.connect(InetSocketAddress(host, port), 900) }
          directProbeRttMs = (System.nanoTime() - startedNs) / 1_000_000.0
        } catch (_: Throwable) {
          directProbeRttMs = -1.0
        } finally {
          directProbeInFlight = false
        }
      }
    }.onFailure { directProbeInFlight = false }
  }

  private fun stopStatsPolling() {
    statsStop = true
    val runner = statsRunner
    statsRunner = null
    if (runner == null) return
    runner.interrupt()
    if (Thread.currentThread() === runner) return
    // 等可能的在途 JNI 调用退出，调用方随后可以安全 free 实例。
    synchronized(statsJniLock) {}
    try {
      runner.join(400L)
    } catch (_: InterruptedException) {
      Thread.currentThread().interrupt()
    }
  }

  private fun allocateBackingBitmap(width: Int, height: Int) {
    if (width <= 0 || height <= 0) return
    desktopWidth = width
    desktopHeight = height
    cursorX = cursorX.coerceIn(0, desktopWidth - 1)
    cursorY = cursorY.coerceIn(0, desktopHeight - 1)
    synchronized(bitmapLock) {
      val existing = desktopBitmap
      if (existing == null || existing.width != width || existing.height != height) {
        desktopBitmap = createBitmap(width, height)
      }
    }
    onRemoteDesktopResized(width, height)
    notifyCursorChanged()
  }

  private fun scheduleRender() {
    if (renderExecutor.isShutdown) return
    if (renderPending.compareAndSet(false, true)) {
      runCatching {
        renderExecutor.execute {
          renderPending.set(false)
          renderFrameNow()
        }
      }.onFailure {
        renderPending.set(false)
      }
    }
  }

  private fun renderFrameNow() {
    synchronized(surfaceLock) {
      val targetSurface = surface ?: return
      if (!targetSurface.isValid || surfaceWidth <= 0 || surfaceHeight <= 0) return

      // Synchronous Surface lock guarantees Bitmap pixels copied inside bitmapLock never race with JNI AndroidBitmap_lockPixels
      val canvas: Canvas = try {
        targetSurface.lockCanvas(null)
      } catch (_: Throwable) {
        return
      }

      var drewLiveFrame = false
      try {
        val dstRect = Rect(0, 0, canvas.width, canvas.height)
        synchronized(bitmapLock) {
          val bmp = desktopBitmap
          if (bmp != null && !bmp.isRecycled) {
            canvas.drawBitmap(bmp, null, dstRect, framePaint)
            drewLiveFrame = true
          } else {
            canvas.drawColor(Color.rgb(15, 23, 42))
          }
        }
      } finally {
        try {
          targetSurface.unlockCanvasAndPost(canvas)
          if (drewLiveFrame && targetSurface !== lastNotifiedRenderedSurface) {
            lastNotifiedRenderedSurface = targetSurface
            surfaceFrameRenderedListener?.invoke(targetSurface)
          }
        } catch (_: Throwable) {
          // Surface destroyed concurrently
        }
      }
    }
  }

  private fun cleanupInstance() {
    cancelPendingCertPrompt()
    val inst = instancePtr
    instancePtr = 0L
    if (inst != 0L) {
      LibFreeRDP.freeInstance(inst)
    }
  }

  private fun buildFreeRdpArgs(profile: ConnectionProfile): Array<String> =
    Companion.buildFreeRdpArgs(
      profile,
      hasH264 = LibFreeRDP.hasH264Support(),
      sdCardDirs = if (profile.redirectSdCard) sdCardRedirectDirs() else emptyList(),
    )

  /**
   * 可重定向给 RDP 被控端的手机存储目录：主共享存储（/storage/emulated/0，即 /sdcard）
   * 以及可移除 SD 卡（/storage/XXXX-XXXX）。目录是否存在在这里判断，避免把无效路径传给 FreeRDP。
   */
  private fun sdCardRedirectDirs(): List<String> {
    val out = mutableListOf<String>()
    val primary = runCatching { Environment.getExternalStorageDirectory()?.absolutePath }.getOrNull()
    if (!primary.isNullOrBlank() && File(primary).isDirectory) out += primary
    runCatching {
      File("/storage").listFiles()?.forEach { f ->
        if (f.isDirectory && Regex("^[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}$").matches(f.name)) {
          val p = f.absolutePath
          if (p !in out) out += p
        }
      }
    }
    return out
  }

  private fun wheelFlags(wheelFlag: Int, amount: Int): Int {
    var flags = wheelFlag
    if (amount < 0) {
      flags = flags or PTRFLAGS_WHEEL_NEGATIVE
    }
    return flags or (amount and 0xFF)
  }

  companion object {
    internal enum class DirectCertAction {
      ALLOW_SILENT,
      PROMPT_FIRST_USE,
      PROMPT_CHANGED,
    }

    internal fun normalizeCertFingerprint(raw: String): String =
      raw.trim().uppercase().replace(":", "").replace(" ", "")

    internal fun evaluateDirectCertPolicy(
      transportMode: TransportMode,
      savedFingerprint: String,
      presentedFingerprint: String,
    ): DirectCertAction {
      if (transportMode != TransportMode.DIRECT_TCP) {
        return DirectCertAction.ALLOW_SILENT
      }
      val saved = normalizeCertFingerprint(savedFingerprint)
      val presented = normalizeCertFingerprint(presentedFingerprint)
      if (saved.isEmpty()) {
        return DirectCertAction.PROMPT_FIRST_USE
      }
      return if (saved == presented) {
        DirectCertAction.ALLOW_SILENT
      } else {
        DirectCertAction.PROMPT_CHANGED
      }
    }

    internal fun sanitizeDimension(value: Int, min: Int, max: Int): Int =
      (value.coerceIn(min, max) and 1.inv()).coerceIn(min, max)

    internal fun buildFreeRdpArgs(
      profile: ConnectionProfile,
      hasH264: Boolean,
      sdCardDirs: List<String> = emptyList(),
    ): Array<String> {
      // 只写 `/gfx:AVC420,...` 时，AVC444 仍保持 FreeRDP 内核默认值（settings 默认 TRUE），
      // 而且这个预编译客户端库会把 RDPGFX_CAPVERSION_10.5~10.7 无条件放进 CapsAdvertise
      // （`AVC444:off` 只清 GfxAVC444 标志，管不到能力集列表）。Windows 端会直接确认最高
      // 版本 10.7 并下发 AVC444v2 —— 这就是「面板选 AVC420、HUD 仍显示 AVC444」的根因。
      // 试过用 `mask:` 过滤能力集：只留 8/8.1 时 Windows 确认 8（不带 AVC420 标志，退回 GFX），
      // 只留 8.1 时服务端直接关掉 Graphics 通道回落 RFX。所以最终编码由服务端决定，
      // 客户端只能把「想要哪种」讲清楚，真实编码以 HUD 里的协商结果为准。
      val gfxArg = when (profile.codecMode) {
        CodecMode.AVC420 ->
          if (hasH264) {
            "/gfx:AVC420:on,AVC444:off,RFX:on,progressive:on,small-cache:off"
          } else {
            "/gfx:AVC420:off,AVC444:off,RFX:on,progressive:on,small-cache:off"
          }
        CodecMode.AVC444 ->
          if (hasH264) {
            "/gfx:AVC444:on,AVC420:on,RFX:on,progressive:on,small-cache:off"
          } else {
            "/gfx:AVC444:off,AVC420:off,RFX:on,progressive:on,small-cache:off"
          }
        CodecMode.RFX -> "/gfx:AVC444:off,AVC420:off,RFX:on,progressive:on,small-cache:off"
        CodecMode.AUTO ->
          if (hasH264) {
            "/gfx:AVC444:on,AVC420:on,RFX:on,progressive:on,small-cache:off"
          } else {
            "/gfx:AVC444:off,AVC420:off,RFX:on,small-cache:off"
          }
      }

      val networkArg = when {
        profile.targetBitrateMbps in 1..3 -> "/network:broadband-low"
        profile.targetBitrateMbps in 4..15 -> "/network:broadband-high"
        profile.targetBitrateMbps > 15 -> "/network:lan"
        else -> "/network:auto"
      }

      val lowBandwidthMode = profile.targetBitrateMbps in 1..5
      val (safeWidth, safeHeight) = DeviceDisplayResolver.normalizeStreamDimensions(
        width = profile.width,
        height = profile.height,
        extendDisplay = false,
      )
      val desktopScale = profile.resolvedRdpScalePercent()

      val args = mutableListOf(
        "LDQ-RDP",
        "/gdi:sw",
        "/v:${profile.host.trim().removeSurrounding("[", "]")}",
        "/port:${profile.port}",
        "/size:${safeWidth}x$safeHeight",
        "/bpp:32",
        // /scale only accepts 100|140|180 in FreeRDP; /scale-desktop supports 100..500 (e.g. 125/150/200)
        // paired with a valid /scale-device:100 so Windows applies exact DesktopScaleFactor.
        "/scale-desktop:$desktopScale",
        "/scale-device:100",
        networkArg,
        "/rfx",
        gfxArg,
        "+async-channels",
        if (lowBandwidthMode) "-wallpaper" else "+wallpaper",
        "+window-drag",
        "+themes",
        "+fonts",
        if (lowBandwidthMode) "-aero" else "+aero",
        "/clipboard",
        "/disp",
        if (profile.redirectAudio) "/audio-mode:0" else "/audio-mode:2",
        "/auto-reconnect",
        "/kbd:unicode:on",
      )
      if (profile.transportMode != TransportMode.DIRECT_TCP) {
        args += "/cert:ignore"
      }
      if (profile.redirectAudio) {
        // 显式指定后端 + 固定格式：裸 `/sound` 会让 FreeRDP 自己挑后端（新版优先 aaudio，
        // 失败后不回退），格式也会把 ffmpeg 能解的 AAC/Opus 一并宣告给 Windows，
        // 服务端选中非 PCM 后解码失败同样静音。两者都钉死才可复现、可排查。
        args += profile.audioBackend.soundArg(profile.audioFormat)
      }
      if (profile.redirectMicrophone) {
        // audin 通道，裸参数：不指定 sys/format/rate/channel。
        // 一旦写死 fixed_format，audin 会强制按该格式打开采集设备；44100 单声道
        // 在部分 Android 设备上打不开，采集初始化失败会连带中断整个会话
        // （表现为“开启麦克风后连不上”）。交给 audin 自己协商，与 aFreeRDP 一致。
        args += "/microphone"
      }
      if (profile.redirectCamera) {
        // rdpecam 走动态通道。显式写死 sys:android：裸 `/dvc:rdpecam` 走的是
        // 「没有参数」的分支，插件要靠 __ANDROID__ 自己猜子系统；明确指定后
        // 参数解析路径也可复现，失败原因能落到 WLog 里。
        args += "/dvc:rdpecam,sys:android"
      }
      if (profile.redirectSdCard && profile.sessionProtocol != SessionProtocol.DIRECT_STREAM) {
        // rdpdr 文件系统重定向：被控端「此电脑」里出现 SDCard (\\tsclient)，直接读写手机存储。
        // 路径必须是实际存在且不含逗号的绝对路径，否则 FreeRDP 会跳过该驱动器。
        sdCardDirs.forEachIndexed { index, dir ->
          val driveName = if (index == 0) "SDCard" else "SDCard${index + 1}"
          args += "/drive:$driveName,$dir"
        }
      }
      if (profile.username.isNotBlank()) {
        args += "/u:${profile.username}"
      }
      if (profile.domain.isNotBlank()) {
        args += "/d:${profile.domain}"
      }
      if (profile.password.isNotBlank()) {
        args += "/p:${profile.password}"
      }
      return args.toTypedArray()
    }
    internal fun validateRdpCredentials(profile: ConnectionProfile): String? {
      val noUser = profile.username.isBlank()
      val noPass = profile.password.isBlank()
      return when {
        noUser && noPass -> "使用 Windows RDP 模式前，请先在设备设置中填写 Windows 用户名和密码"
        noUser -> "使用 Windows RDP 模式前，请先在设备设置中填写 Windows 用户名"
        noPass -> "使用 Windows RDP 模式前，请先在设备设置中填写 Windows 登录密码"
        else -> null
      }
    }

    internal fun formatRdpConnectionError(
      rawError: String,
      authRejectedMissingCreds: Boolean,
      certRejectedByUser: Boolean = false,
    ): String {
      if (certRejectedByUser) {
        return "已取消连接"
      }
      if (authRejectedMissingCreds) {
        return "未填写完整的 Windows 用户名或密码，RDP 登录已被取消；请在设备设置中补全凭据后重连"
      }
      val trimmed = rawError.trim()
      if (isPostConnectChannelFailure(trimmed)) {
        return "会话已建立，但动态通道初始化失败（通常是音频、麦克风、摄像头、SD 卡或剪贴板重定向）；关闭对应开关后可正常连接（$trimmed）"
      }
      if (trimmed.contains("connection was cancelled", ignoreCase = true) ||
        trimmed.contains("CONNECT_CANCELLED", ignoreCase = true)
      ) {
        return "RDP 认证或握手被取消，请检查 Windows 用户名、密码、域名或 NLA 设置（$trimmed）"
      }
      return trimmed.ifBlank { "连接失败，请检查主机 IP / 端口 / 账号密码" }
    }

    /**
     * FreeRDP 在 post connect 阶段加载动态通道插件，任一通道入口返回失败就直接
     * 报 ERRCONNECT_POST_CONNECT_FAILED，连接被整体放弃。文案可能是
     * "post connect configuration errors" 或 "ERRCONNECT_POST_CONNECT_FAILED"。
     */
    internal fun isPostConnectChannelFailure(rawError: String): Boolean {
      val e = rawError.lowercase()
      return e.contains("post connect") || e.contains("post_connect") || e.contains("postconnect")
    }

    private const val PTRFLAGS_LBUTTON = 0x1000
    private const val PTRFLAGS_RBUTTON = 0x2000
    private const val PTRFLAGS_MBUTTON = 0x4000
    private const val PTRFLAGS_DOWN = 0x8000
    private const val PTRFLAGS_MOVE = 0x0800
    private const val PTRFLAGS_WHEEL = 0x0200
    private const val PTRFLAGS_WHEEL_NEGATIVE = 0x0100
    private const val PTRFLAGS_HWHEEL = 0x0400
    private const val WHEEL_DELTA = 120
    /** HUD 统计采样间隔：1s，够跟上变化又不会让 JNI 成为负担。 */
    private const val STATS_INTERVAL_MS = 1000L
  }
}
