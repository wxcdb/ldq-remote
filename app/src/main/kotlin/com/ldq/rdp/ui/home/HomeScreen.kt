package com.ldq.rdp.ui.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import com.freerdp.freerdpcore.services.LibFreeRDP
import com.ldq.rdp.BuildConfig
import com.ldq.rdp.data.ProfileRepository
import com.ldq.rdp.host.AndroidHostCoordinator
import com.ldq.rdp.host.AndroidHostPreferences
import com.ldq.rdp.host.AndroidHostTunnelController
import com.ldq.rdp.host.AndroidHostUiState
import com.ldq.rdp.host.buildUnifiedAndroidDevices
import com.ldq.rdp.input.RdpAccessibilityService
import com.ldq.rdp.update.AndroidUpdateInfo
import com.ldq.rdp.update.AppUpdateRepository
import com.ldq.rdp.model.AndroidResolutionPolicy
import com.ldq.rdp.model.CodecMode
import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.model.DeviceDisplayResolver
import com.ldq.rdp.model.HostVideoEncoderCapabilities
import com.ldq.rdp.model.PortForwardDirection
import com.ldq.rdp.model.PortForwardRule
import com.ldq.rdp.model.PortForwardStatus
import com.ldq.rdp.model.RelayPoolEntry
import com.ldq.rdp.model.filterValidRelayPoolIds
import com.ldq.rdp.model.SessionProtocol
import com.ldq.rdp.model.TouchInputMode
import com.ldq.rdp.model.TransportMode
import com.ldq.rdp.model.bindProfileToRelayPool
import com.ldq.rdp.model.buildVideoEncoderOptions
import com.ldq.rdp.model.effectiveProfileTransportMode
import com.ldq.rdp.model.expandRelayPoolIds
import com.ldq.rdp.model.initialEditorRelayPoolIds
import com.ldq.rdp.model.mergeOverlayHintIps
import com.ldq.rdp.model.normalizeHostOs
import com.ldq.rdp.model.normalizePortForwardRules
import com.ldq.rdp.model.normalizeVideoEncoderPreference
import com.ldq.rdp.model.profileSaveBlockerMessage
import com.ldq.rdp.model.resolveVideoEncoderSubtitle
import com.ldq.rdp.model.validatePortForwardRules
import com.ldq.rdp.rdp.ConnectionStats
import com.ldq.rdp.rdp.FloatingWindowGeometry
import com.ldq.rdp.rdp.RdpSessionState
import com.ldq.rdp.rdp.RemoteSessionCoordinator
import com.ldq.rdp.rdp.StatsCalculator
import com.ldq.rdp.rdp.formatRouteAddrForDisplay
import com.ldq.rdp.rdp.formatRouteNodeDisplay
import com.ldq.rdp.tunnel.ExtendStandbyCoordinator
import com.ldq.rdp.tunnel.HostProbeStatus
import com.ldq.rdp.tunnel.HostTrustedClient
import com.ldq.rdp.tunnel.RemoteControllerInfo
import com.ldq.rdp.tunnel.StandalonePortForwardManager
import com.ldq.rdp.tunnel.StandalonePortForwardSessionUi
import com.ldq.rdp.tunnel.TunnelClientManager
import com.ldq.rdp.tunnel.TunnelStatusSnapshot
import com.ldq.rdp.ui.components.AccessibilityPermissionGuideDialog
import com.ldq.rdp.ui.ios.*
import com.ldq.rdp.ui.components.AndroidOsBadge
import com.ldq.rdp.ui.components.DeviceWallpaperThumbnail
import com.ldq.rdp.ui.components.MinimalChip
import com.ldq.rdp.ui.components.MinimalGlyph
import com.ldq.rdp.ui.components.MinimalSectionTitle
import com.ldq.rdp.ui.components.MinimalSlider
import com.ldq.rdp.ui.components.MinimalSwitchRow
import com.ldq.rdp.ui.components.MinimalTag
import com.ldq.rdp.ui.components.MinimalVectorIcon
import com.ldq.rdp.ui.components.PanelQuickTile
import com.ldq.rdp.ui.components.StatusDot
import com.ldq.rdp.ui.components.HostOsBadge
import com.ldq.rdp.ui.components.ThumbnailStatusPill
import com.ldq.rdp.ui.components.minimalTextFieldColors
import com.ldq.rdp.ui.components.mouseHorizontalScroll
import com.ldq.rdp.ui.components.shouldShowAccessibilityRestrictedSettingsGuide
import com.ldq.rdp.ui.security.DeviceConnectAuthGate
import com.ldq.rdp.ui.session.FileTransferScreen
import com.ldq.rdp.ui.session.StandaloneRemoteTerminalRoute
import com.ldq.rdp.ui.session.PortForwardRuleEditorContent
import com.ldq.rdp.ui.session.RemoteSessionActivity
import com.ldq.rdp.ui.theme.AccentOnWhite
import com.ldq.rdp.ui.theme.AccentWhite
import com.ldq.rdp.ui.theme.AppBackground
import com.ldq.rdp.ui.theme.BorderStrong
import com.ldq.rdp.ui.theme.HairlineBorder
import com.ldq.rdp.ui.theme.LocalLdqPalette
import com.ldq.rdp.ui.theme.StatusDanger
import com.ldq.rdp.ui.theme.StatusSuccess
import com.ldq.rdp.ui.theme.StatusWarning
import com.ldq.rdp.ui.theme.SurfaceBase
import com.ldq.rdp.ui.theme.SurfaceElevated
import com.ldq.rdp.ui.theme.SurfaceSubtle
import com.ldq.rdp.ui.theme.TextMuted
import com.ldq.rdp.ui.theme.TextPrimary
import com.ldq.rdp.ui.theme.TextSecondary
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private fun formatPeerUnpairedToast(names: List<String>): String {
  val clean = names.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
  return when {
    clean.isEmpty() -> "对方已解除配对，已自动移除设备"
    clean.size == 1 -> "${clean.first()} 已解除配对，已自动移除"
    else -> "${clean.take(2).joinToString("、")} 等 ${clean.size} 台设备已解除配对，已自动移除"
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
  modifier: Modifier = Modifier,
  initialOpenAndroidHost: Boolean = false,
  onConsumeOpenAndroidHost: () -> Unit = {},
) {
  val context = LocalContext.current
  val configuration = LocalConfiguration.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val repository = remember { ProfileRepository(context) }
  val nativeResolution = remember(context) { DeviceDisplayResolver.detectLandscapeResolution(context) }
  val resolutionPresets = remember(nativeResolution) {
    DeviceDisplayResolver.buildResolutionPresets(nativeResolution.first, nativeResolution.second)
  }

  var relayPoolState by remember { mutableStateOf(repository.loadRelayPoolState()) }
  var profiles by remember { mutableStateOf(repository.loadProfiles()) }
  var accessibilityEnabled by remember {
    mutableStateOf(RdpAccessibilityService.isServiceEnabled(context))
  }
  var multiControlEnabled by remember {
    mutableStateOf(RdpAccessibilityService.isSamsungMultiControlEnabled(context))
  }
  var overlayEnabled by remember {
    mutableStateOf(Settings.canDrawOverlays(context))
  }
  var overlayDiscoveryEnabled by remember {
    mutableStateOf(repository.isOverlayDiscoveryEnabled())
  }
  var meteredMode by remember {
    mutableStateOf(repository.getMeteredMode())
  }
  var editingDetailSection by rememberSaveable { mutableStateOf<ProfileSettingsSection?>(null) }
  var detailProfileId by rememberSaveable { mutableStateOf<String?>(null) }
  var portForwardProfileId by rememberSaveable { mutableStateOf<String?>(null) }
  var standaloneFileTransferProfileId by rememberSaveable { mutableStateOf<String?>(null) }
  var standaloneTerminalProfileId by rememberSaveable { mutableStateOf<String?>(null) }
  var showAddDialog by rememberSaveable { mutableStateOf(false) }
  var showSettingsScreen by rememberSaveable { mutableStateOf(false) }
  var showRelayPoolPage by rememberSaveable { mutableStateOf(false) }
  var showRelayFormOverlay by rememberSaveable { mutableStateOf(false) }
  var relayFormEntryId by rememberSaveable { mutableStateOf<String?>(null) }
  var onlineOnlyFilter by rememberSaveable { mutableStateOf(false) }
  var onlineGroupCollapsed by rememberSaveable { mutableStateOf(false) }
  var offlineGroupCollapsed by rememberSaveable { mutableStateOf(false) }
  var scrollSettingsToHostOnOpen by rememberSaveable { mutableStateOf(false) }
  var startSettingsWithAddDraft by rememberSaveable { mutableStateOf(false) }
  val detailProfile = detailProfileId?.let { id -> profiles.firstOrNull { it.id == id } }
  val portForwardProfile = portForwardProfileId?.let { id -> profiles.firstOrNull { it.id == id } }
  val standaloneFileTransferProfile =
    standaloneFileTransferProfileId?.let { id -> profiles.firstOrNull { it.id == id } }
  val standaloneTerminalProfile =
    standaloneTerminalProfileId?.let { id -> profiles.firstOrNull { it.id == id } }
  val tunnelIdentityDir = remember(context) {
    File(context.applicationContext.filesDir, "ldq-tunnel").absolutePath
  }
  var localFingerprint by remember(tunnelIdentityDir) {
    mutableStateOf(repository.readCachedClientFingerprint())
  }
  var pairingSuccessMessage by remember { mutableStateOf<String?>(null) }
  var hostStatuses by remember {
    mutableStateOf(
      repository.loadCachedHostStatuses(profiles.map { it.id }.toSet(), localFingerprint),
    )
  }
  var wallpapers by remember { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
  var wallpaperErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  val probeTracker = remember { HomeProbeRefreshTracker() }
  var probingHosts by remember { mutableStateOf(false) }
  var probingProfileCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
  var manualRefreshing by remember { mutableStateOf(false) }
  val pullRefreshState = rememberPullToRefreshState()
  val deviceListState = rememberLazyListState()
  val wallpaperAttemptAt = remember { ConcurrentHashMap<String, Long>() }
  val wallpaperAttemptHash = remember { ConcurrentHashMap<String, String>() }
  val wallpaperSem = remember { Semaphore(2) }
  val coroutineScope = rememberCoroutineScope()
  val updateRepo = remember(context) { AppUpdateRepository(context) }
  var updateInfo by remember { mutableStateOf<AndroidUpdateInfo?>(null) }
  var updateChecking by remember { mutableStateOf(false) }
  var updateDownloading by remember { mutableStateOf(false) }
  var updateProgressPct by remember { mutableStateOf(0) }
  var updateDownloadedBytes by remember { mutableStateOf(0L) }
  var updateTotalBytes by remember { mutableStateOf(0L) }
  var updateError by remember { mutableStateOf<String?>(null) }
  var downloadedApkFile by remember { mutableStateOf<File?>(null) }
  var canInstallApks by remember {
    mutableStateOf(AppUpdateRepository.canRequestPackageInstalls(context))
  }
  var updateMirrorPrefix by remember { mutableStateOf(updateRepo.loadMirrorPrefix()) }
  var freeP2PSyncing by remember { mutableStateOf(false) }
  var freeP2PSyncStatus by remember { mutableStateOf<String?>(null) }
  var freeP2PSyncIsError by remember { mutableStateOf(false) }
  var kickingSessionId by remember { mutableStateOf<String?>(null) }
  var kickFeedbackMessage by remember { mutableStateOf<String?>(null) }
  var kickFeedbackIsError by remember { mutableStateOf(false) }
  var pendingTakeoverProfile by remember { mutableStateOf<ConnectionProfile?>(null) }
  var pendingTakeoverControllers by remember { mutableStateOf<List<RemoteControllerInfo>>(emptyList()) }

  val activeSessions by RemoteSessionCoordinator.activeSessions.collectAsStateWithLifecycle()
  val liveSessionIds = remember(activeSessions) { activeSessions.map { it.sessionId }.toSet() }
  val liveSessionById = remember(activeSessions) { activeSessions.associateBy { it.sessionId } }
  val hasActiveSession = activeSessions.isNotEmpty()
  val standalonePortForwards by StandalonePortForwardManager.orderedSessions.collectAsStateWithLifecycle()
  val standalonePortForwardMap by StandalonePortForwardManager.sessions.collectAsStateWithLifecycle()
  val androidHostState by AndroidHostCoordinator.uiState.collectAsStateWithLifecycle()
  val hostSettingsState by AndroidHostCoordinator.settings.collectAsStateWithLifecycle()
  val hostProfileSyncSeq by AndroidHostCoordinator.profileSyncSeq.collectAsStateWithLifecycle()
  val prewarmReadySeq by com.ldq.rdp.tunnel.IdleTunnelPrewarmer.readySeq.collectAsStateWithLifecycle()
  val unifiedVm = remember(
    profiles,
    hostStatuses,
    liveSessionIds,
    androidHostState.trustedClients,
  ) {
    buildUnifiedAndroidDevices(
      profiles = profiles,
      hostStatuses = hostStatuses,
      activeSessionProfileId = activeSessions.firstOrNull()?.sessionId,
      hasActiveSession = hasActiveSession,
      trustedClients = androidHostState.trustedClients,
      activeSessionProfileIds = liveSessionIds,
    )
  }
  val matchedClientByProfileId = remember(unifiedVm) {
    unifiedVm.devices.mapNotNull { item -> item.matchedClient?.let { item.profile.id to it } }.toMap()
  }

  fun persistRequireAuthImmediately(targetId: String, enabled: Boolean) {
    val updated = profiles.map { if (it.id == targetId) it.copy(requireAuthBeforeConnect = enabled) else it }
    profiles = updated
    repository.saveProfiles(updated)
    RemoteSessionCoordinator.getSession(targetId)?.let { live ->
      RemoteSessionCoordinator.updateProfile(
        live.sessionId,
        live.profile.copy(requireAuthBeforeConnect = enabled),
      )
    }
  }

  fun runWithConnectAuthIfNeeded(
    target: ConnectionProfile,
    actionLabel: String,
    onAuthorized: () -> Unit,
  ) {
    val effectiveTarget = RemoteSessionCoordinator.getSession(target.id)?.profileFlow?.value ?: target
    if (!effectiveTarget.requireAuthBeforeConnect) {
      onAuthorized()
      return
    }
    val displayTarget = effectiveTarget.name.ifBlank { effectiveTarget.tunnelRoom.ifBlank { effectiveTarget.host } }
      .trim().ifBlank { "远程设备" }
    DeviceConnectAuthGate.authenticate(
      context = context,
      title = "验证身份",
      subtitle = "$actionLabel「$displayTarget」",
      onSuccess = onAuthorized,
      onUnavailable = { _, msg ->
        Toast.makeText(
          context,
          "$msg，无法$actionLabel；可在该设备的「安全与隐私」中调整",
          Toast.LENGTH_LONG,
        ).show()
      },
      onCancelledOrFailed = { msg ->
        if (!msg.isNullOrBlank()) {
          Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
      },
    )
  }

  fun launchSessionForProfile(
    target: ConnectionProfile,
    isAlreadyLive: Boolean,
    onProceed: (() -> Unit)? = null,
  ) {
    val existing = liveSessionById[target.id]
    if (isAlreadyLive || existing != null) {
      onProceed?.invoke()
      val sid = existing?.sessionId ?: target.id
      if (existing?.isFloating == true) {
        RemoteSessionCoordinator.revealFloatingPopupIfDocked(sid)
      } else {
        RemoteSessionCoordinator.launchFullscreenFromFloating(context, sid)
      }
      return
    }
    val probed = hostStatuses[target.id]
    val probedSW = if ((target.hostScreenWidth <= 0 || target.hostScreenHeight <= 0) &&
      probed != null &&
      probed.screenWidth > 0 &&
      probed.screenHeight > 0
    ) probed.screenWidth else target.hostScreenWidth
    val probedSH = if ((target.hostScreenWidth <= 0 || target.hostScreenHeight <= 0) &&
      probed != null &&
      probed.screenWidth > 0 &&
      probed.screenHeight > 0
    ) probed.screenHeight else target.hostScreenHeight
    val probedEncoders = if (probed?.videoEncoders?.detected == true && !target.hostVideoEncoders.detected) {
      probed.videoEncoders
    } else {
      target.hostVideoEncoders
    }
    val launchTarget = if (
      probedSW != target.hostScreenWidth ||
      probedSH != target.hostScreenHeight ||
      probedEncoders != target.hostVideoEncoders
    ) {
      target.copy(
        hostScreenWidth = probedSW,
        hostScreenHeight = probedSH,
        hostVideoEncoders = probedEncoders,
      )
    } else {
      target
    }
    val hasOverlay = Settings.canDrawOverlays(context)
    overlayEnabled = hasOverlay
    val defaultOpenInPopup = FloatingWindowGeometry.shouldDefaultOpenAndroidInPopup(
      isAndroidHost = launchTarget.isAndroidHost,
      smallestScreenWidthDp = configuration.smallestScreenWidthDp,
      hasOverlayPermission = hasOverlay,
    )
    runWithConnectAuthIfNeeded(launchTarget, "连接") {
      onProceed?.invoke()
      if (
        !defaultOpenInPopup &&
        RemoteSessionCoordinator.requiresOverlayForNewFullscreen(
          hasOverlayPermission = hasOverlay,
          excludeProfileId = launchTarget.id,
        )
      ) {
        Toast.makeText(
          context,
          "多开远控切换全屏需先开启悬浮窗权限，以将其余会话保持为小窗",
          Toast.LENGTH_LONG,
        ).show()
        try {
          context.startActivity(
            Intent(
              Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
              Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
          )
        } catch (_: Throwable) {}
        return@runWithConnectAuthIfNeeded
      }
      if (defaultOpenInPopup) {
        if (RemoteSessionCoordinator.startInFloatingWindow(context, launchTarget)) {
          return@runWithConnectAuthIfNeeded
        }
      } else if (
        FloatingWindowGeometry.shouldDefaultOpenAndroidInPopup(
          isAndroidHost = launchTarget.isAndroidHost,
          smallestScreenWidthDp = configuration.smallestScreenWidthDp,
          hasOverlayPermission = true,
        ) && !hasOverlay
      ) {
        Toast.makeText(
          context,
          "未授予悬浮窗权限，本次以全屏打开；开启后将默认使用小窗控制安卓设备",
          Toast.LENGTH_SHORT,
        ).show()
      }
      context.startActivity(
        RemoteSessionActivity.createIntent(context, launchTarget.id),
        RemoteSessionActivity.createSmoothTransitionBundle(context),
      )
    }
  }

  LaunchedEffect(initialOpenAndroidHost) {
    if (initialOpenAndroidHost) {
      startSettingsWithAddDraft = false
      scrollSettingsToHostOnOpen = true
      showSettingsScreen = true
      onConsumeOpenAndroidHost()
    }
  }

  fun decodeBitmapOrNull(bytes: ByteArray?): ImageBitmap? {
    if (bytes == null || bytes.isEmpty()) return null
    return runCatching {
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
  }

  suspend fun reloadCachedWallpapers(list: List<ConnectionProfile>) {
    val validIds = list.map { it.id }.toSet()
    val loaded = withContext(Dispatchers.IO) {
      buildMap {
        list.forEach { p ->
          val raw = repository.loadWallpaperBytes(p.id)
          val bmp = decodeBitmapOrNull(raw)
          if (bmp != null) put(p.id, bmp)
        }
      }
    }
    wallpapers = buildMap {
      putAll(wallpapers.filterKeys { it in validIds })
      putAll(loaded)
    }
  }

  fun syncProbeUiFlags() {
    probingHosts = probeTracker.isProbing
    manualRefreshing = probeTracker.isUserPullRefreshing
  }

  LaunchedEffect(manualRefreshing) {
    if (manualRefreshing) {
      delay(8_000L)
      if (probeTracker.isUserPullRefreshing) {
        probeTracker.resetUserPulls()
        syncProbeUiFlags()
        pullRefreshState.animateToHidden()
      }
    }
  }

  fun syncReadySharedRoomStatuses() {
    val snapshotProfiles = profiles
    if (snapshotProfiles.isEmpty()) return
    coroutineScope.launch {
      val readyRooms = withContext(Dispatchers.IO) {
        TunnelClientManager().listReadySharedRoomsDetailed()
      }
      if (readyRooms.isEmpty()) return@launch
      val validIds = profiles.map { it.id }.toSet()
      val merged = TunnelClientManager.mergeReadySharedRoomsIntoStatuses(
        statuses = hostStatuses.filterKeys { it in validIds },
        profiles = profiles,
        readyRooms = readyRooms,
      )
      if (merged != hostStatuses) {
        hostStatuses = merged
      }
    }
  }

  fun triggerProbeAndWallpaperSync(
    targetProfiles: List<ConnectionProfile>,
    forceImmediate: Boolean = false,
    userPullRefresh: Boolean = false,
  ) {
    if (targetProfiles.isEmpty()) {
      hostStatuses = emptyMap()
      coroutineScope.launch(Dispatchers.IO) {
        repository.saveCachedHostStatuses(emptyMap(), localFingerprint)
      }
      if (userPullRefresh) {
        probeTracker.resetUserPulls()
        syncProbeUiFlags()
      }
      return
    }
    if (probingHosts && !forceImmediate && !userPullRefresh) return
    val targetIds = targetProfiles.map { it.id }.distinct()
    val probeToken = probeTracker.begin(userPullRefresh)
    syncProbeUiFlags()
    probingProfileCounts = buildMap {
      putAll(probingProfileCounts)
      targetIds.forEach { id -> put(id, (this[id] ?: 0) + 1) }
    }
    coroutineScope.launch {
      val (snapshotMap, readyRooms) = try {
        withTimeoutOrNull(5_000L) {
          withContext(Dispatchers.IO) {
            val tm = TunnelClientManager()
            val probed = tm.probeHosts(
              profiles = targetProfiles,
              identityDir = tunnelIdentityDir,
              forceOverlayScan = forceImmediate || userPullRefresh,
            ).getOrElse { emptyMap() }
            val ready = tm.listReadySharedRoomsDetailed()
            probed to ready
          }
        } ?: (emptyMap<String, HostProbeStatus>() to emptyMap())
      } finally {
        withContext(NonCancellable) {
          probingProfileCounts = buildMap {
            putAll(probingProfileCounts)
            targetIds.forEach { id ->
              val next = (this[id] ?: 1) - 1
              if (next <= 0) remove(id) else put(id, next)
            }
          }
          probeTracker.finish(probeToken)
          syncProbeUiFlags()
        }
      }
      var remainingSnapshotMap = snapshotMap
      if (snapshotMap.isNotEmpty()) {
        val unpairedEntries = profiles.mapNotNull { p ->
          val st = snapshotMap[p.id]
          if (st != null && st.peerUnpaired) p to st else null
        }
        var removedIds = emptySet<String>()
        if (unpairedEntries.isNotEmpty()) {
          val removedProfiles = withContext(Dispatchers.IO) {
            unpairedEntries.flatMap { (p, st) ->
              repository.removeProfilesByPeerFingerprints(
                peerClientFp = p.peerClientFingerprint,
                peerHostFp = p.peerCertFingerprint,
                unpairedAtMs = st.peerUnpairedAtMs,
              )
            }.distinctBy { it.id }
          }
          if (removedProfiles.isNotEmpty()) {
            removedIds = removedProfiles.map { it.id }.toSet()
            for (removed in removedProfiles) {
              RemoteSessionCoordinator.disconnectAndClose(context, removed.id)
              com.ldq.rdp.tunnel.IdleTunnelPrewarmer.onRoomInvalidated(removed.tunnelRoom, removed.id)
              val cliFp = matchedClientByProfileId[removed.id]?.fingerprint?.trim().orEmpty()
                .ifBlank { removed.peerClientFingerprint.trim() }
              if (cliFp.isNotBlank()) {
                AndroidHostCoordinator.unpinTrustedClient(cliFp, passive = true, context = context)
              }
            }
            profiles = profiles.filterNot { it.id in removedIds }
            hostStatuses = hostStatuses - removedIds
            wallpapers = wallpapers - removedIds
            wallpaperErrors = wallpaperErrors - removedIds
            if (detailProfileId in removedIds) {
              editingDetailSection = null
              kickFeedbackMessage = null
              kickFeedbackIsError = false
              detailProfileId = null
            }
            if (portForwardProfileId in removedIds) {
              portForwardProfileId = null
            }
            removedIds.forEach { StandalonePortForwardManager.stop(context, it) }
            if (standaloneFileTransferProfileId in removedIds) {
              standaloneFileTransferProfileId = null
            }
            if (standaloneTerminalProfileId in removedIds) {
              standaloneTerminalProfileId = null
            }
            if (pendingTakeoverProfile?.id in removedIds) {
              pendingTakeoverProfile = null
              pendingTakeoverControllers = emptyList()
            }
            Toast.makeText(
              context,
              formatPeerUnpairedToast(removedProfiles.map { it.name.ifBlank { "已配对设备" } }),
              Toast.LENGTH_LONG,
            ).show()
          }
        }
        remainingSnapshotMap = snapshotMap - removedIds
        if (remainingSnapshotMap.isNotEmpty()) {
          val validIds = profiles.map { it.id }.toSet()
          val fpSnapshot = localFingerprint
          val mergedStatuses = TunnelClientManager.mergeReadySharedRoomsIntoStatuses(
            statuses = (hostStatuses + remainingSnapshotMap).filterKeys { it in validIds },
            profiles = profiles,
            readyRooms = readyRooms,
          )
          hostStatuses = mergedStatuses
          var updatedProfilesList: List<ConnectionProfile>? = null
          val nextProfiles = profiles.map { p ->
            val st = mergedStatuses[p.id]
            val discoveredOs = normalizeHostOs(st?.hostOs)
            val discoveredSW = st?.screenWidth?.coerceAtLeast(0) ?: 0
            val discoveredSH = st?.screenHeight?.coerceAtLeast(0) ?: 0
            val nextOs = discoveredOs.ifBlank { normalizeHostOs(p.hostOs) }
            val nextSW = if (discoveredSW > 0 && discoveredSH > 0) discoveredSW else p.hostScreenWidth
            val nextSH = if (discoveredSW > 0 && discoveredSH > 0) discoveredSH else p.hostScreenHeight
            val switchedToAndroid = nextOs == "android" && normalizeHostOs(p.hostOs) != "android"
            val nextAndroidMode = if (nextOs == "android") {
              if (switchedToAndroid) AndroidResolutionPolicy.MODE_AUTO
              else AndroidResolutionPolicy.normalizeMode(p.androidResolutionMode)
            } else {
              p.androidResolutionMode
            }
            val (nextW, nextH) = if (nextOs == "android") {
              if (nextAndroidMode == AndroidResolutionPolicy.MODE_AUTO) {
                0 to 0
              } else if (nextSW > 0 && nextSH > 0) {
                AndroidResolutionPolicy.computeTierDimensions(nextSW, nextSH, nextAndroidMode)
              } else {
                p.width to p.height
              }
            } else {
              p.width to p.height
            }
            val isStreamOnly = nextOs == "darwin" || nextOs == "android"
            val nextProto = if (isStreamOnly) SessionProtocol.DIRECT_STREAM else p.sessionProtocol
            val discoveredOverlayIps = st?.overlayIps.orEmpty()
            val nextOverlayHints = if (discoveredOverlayIps.isNotEmpty()) {
              mergeOverlayHintIps(discoveredOverlayIps, p.overlayHintIps)
            } else {
              p.overlayHintIps
            }
            val nextEncoders = if (st?.videoEncoders?.detected == true) st.videoEncoders else p.hostVideoEncoders
            if (normalizeHostOs(p.hostOs) != nextOs ||
              p.sessionProtocol != nextProto ||
              p.hostScreenWidth != nextSW ||
              p.hostScreenHeight != nextSH ||
              p.hostVideoEncoders != nextEncoders ||
              p.androidResolutionMode != nextAndroidMode ||
              p.width != nextW ||
              p.height != nextH ||
              p.overlayHintIps != nextOverlayHints
            ) {
              p.copy(
                hostOs = nextOs,
                hostScreenWidth = nextSW,
                hostScreenHeight = nextSH,
                hostVideoEncoders = nextEncoders,
                androidResolutionMode = nextAndroidMode,
                sessionProtocol = nextProto,
                width = nextW,
                height = nextH,
                useVirtualDisplay = if (switchedToAndroid) false else p.useVirtualDisplay,
                privacyScreen = if (switchedToAndroid) false else p.privacyScreen,
                autoUnlockWindows = if (switchedToAndroid) false else p.autoUnlockWindows,
                lockOnDisconnect = if (switchedToAndroid) false else p.lockOnDisconnect,
                androidKeepUnlocked = if (nextOs != "android" || switchedToAndroid) false else p.androidKeepUnlocked,
                androidDimScreen = if (nextOs != "android" || switchedToAndroid) false else p.androidDimScreen,
                overlayHintIps = nextOverlayHints,
                touchInputMode = if (switchedToAndroid) TouchInputMode.DIRECT_TOUCH else p.touchInputMode,
              )
            } else {
              p
            }
          }
          if (nextProfiles != profiles) {
            profiles = nextProfiles
            updatedProfilesList = nextProfiles
          }
          withContext(Dispatchers.IO) {
            val resolvedFp = fpSnapshot.ifBlank {
              repository.readCachedClientFingerprint().ifBlank {
                TunnelClientManager().getLocalFingerprint(tunnelIdentityDir).getOrDefault("")
              }
            }
            repository.saveCachedHostStatuses(mergedStatuses, resolvedFp)
            if (updatedProfilesList != null) {
              repository.saveProfiles(updatedProfilesList)
            }
          }
          com.ldq.rdp.tunnel.IdleTunnelPrewarmer.onHostStatusesUpdated(
            context = context,
            profiles = nextProfiles,
            statuses = mergedStatuses,
            identityDir = tunnelIdentityDir,
          )
        }
      } else if (readyRooms.isNotEmpty()) {
        val validIds = profiles.map { it.id }.toSet()
        val mergedStatuses = TunnelClientManager.mergeReadySharedRoomsIntoStatuses(
          statuses = hostStatuses.filterKeys { it in validIds },
          profiles = profiles,
          readyRooms = readyRooms,
        )
        if (mergedStatuses != hostStatuses) {
          hostStatuses = mergedStatuses
        }
      }

      // Background wallpaper sync for online paired hosts (including paired DIRECT_TCP hosts)
      // missing a valid thumbnail on disk or reporting a new wallpaper hash.
      val nowMs = System.currentTimeMillis()
      val syncTasks = targetProfiles.mapNotNull { p ->
        val st = remainingSnapshotMap[p.id] ?: return@mapNotNull null
        val activeNow = p.id in liveSessionIds
        if (!st.online || activeNow) return@mapNotNull null
        if (p.tunnelToken.isBlank() || (p.transportMode == TransportMode.RELAY_ONLY && !p.hasConfiguredRelayServer())) return@mapNotNull null
        val thumbFile = repository.wallpaperFile(p.id)
        val hasReadableThumb = thumbFile.exists() && thumbFile.length() > 0L &&
          (wallpapers[p.id] != null || decodeBitmapOrNull(repository.loadWallpaperBytes(p.id)) != null)
        val hashMismatch = st.wallpaperHash.isNotBlank() && st.wallpaperHash != p.wallpaperHash
        if (hasReadableThumb && !hashMismatch) return@mapNotNull null
        val lastTry = wallpaperAttemptAt[p.id] ?: 0L
        val lastHash = wallpaperAttemptHash[p.id].orEmpty()
        val hashChangedSinceTry = st.wallpaperHash.isNotBlank() && st.wallpaperHash != lastHash
        if (!forceImmediate && !hashChangedSinceTry && nowMs - lastTry < 90_000L) return@mapNotNull null
        wallpaperAttemptAt[p.id] = nowMs
        wallpaperAttemptHash[p.id] = st.wallpaperHash
        val knownHash = if (hasReadableThumb) p.wallpaperHash else ""
        p to knownHash
      }

      syncTasks.forEach { (p, knownHash) ->
        launch(Dispatchers.IO) {
          wallpaperSem.withPermit {
            val resAttempt = TunnelClientManager().fetchWallpaper(p, tunnelIdentityDir, knownHash)
            val res = resAttempt.getOrNull()
            if (res == null) {
              val errMsg = resAttempt.exceptionOrNull()?.message.orEmpty().ifBlank { "壁纸同步超时或鉴权失败" }
              Log.w("LdqWallpaper", "fetchWallpaper failed name=${p.name} room=${p.tunnelRoom} mode=${p.transportMode}: $errMsg")
              // Allow quicker recovery (~20s auto or immediate on manual refresh) on transient timeout/error.
              wallpaperAttemptHash.remove(p.id)
              wallpaperAttemptAt[p.id] = System.currentTimeMillis() - 70_000L
              withContext(Dispatchers.Main) {
                wallpaperErrors = wallpaperErrors + (p.id to errMsg)
              }
              return@withPermit
            }
            if (res.unchanged) {
              withContext(Dispatchers.Main) {
                wallpaperErrors = wallpaperErrors - p.id
              }
              if (res.hash.isNotBlank() && res.hash != p.wallpaperHash) {
                repository.updateWallpaperHash(p.id, res.hash)
                withContext(Dispatchers.Main) {
                  profiles = profiles.map { if (it.id == p.id) it.copy(wallpaperHash = res.hash) else it }
                }
              }
            } else if (res.jpegBytes.isNotEmpty()) {
              if (repository.saveWallpaperBytes(p.id, res.hash, res.jpegBytes)) {
                val bmp = decodeBitmapOrNull(res.jpegBytes)
                withContext(Dispatchers.Main) {
                  wallpaperErrors = wallpaperErrors - p.id
                  if (bmp != null) {
                    wallpapers = wallpapers + (p.id to bmp)
                  }
                  if (res.hash.isNotBlank()) {
                    profiles = profiles.map { if (it.id == p.id) it.copy(wallpaperHash = res.hash) else it }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  LaunchedEffect(prewarmReadySeq, standaloneFileTransferProfileId, portForwardProfileId, liveSessionIds) {
    syncReadySharedRoomStatuses()
  }

  LaunchedEffect(Unit) {
    val fp = withContext(Dispatchers.IO) {
      TunnelClientManager().getLocalFingerprint(tunnelIdentityDir).getOrDefault("")
    }
    if (fp.isNotBlank()) {
      localFingerprint = fp
      val cached = withContext(Dispatchers.IO) {
        repository.loadCachedHostStatuses(profiles.map { it.id }.toSet(), fp)
      }
      hostStatuses = buildMap {
        hostStatuses.forEach { (id, st) ->
          val isLive = id in liveSessionIds
          put(
            id,
            st.copy(
              activeControllers = visibleControllersForHost(st.activeControllers, fp, isLive),
            ),
          )
        }
        cached.forEach { (id, st) ->
          if (!containsKey(id)) {
            put(id, st)
          }
        }
      }
    }
  }

  fun performUpdateCheck(manual: Boolean) {
    if (updateChecking || updateDownloading) return
    updateChecking = true
    if (manual) updateError = null
    coroutineScope.launch {
      updateRepo.checkForUpdate().onSuccess { info ->
        updateInfo = info
        updateError = null
      }.onFailure { err ->
        if (manual) {
          updateError = err.message ?: "检查更新失败"
        }
      }
      updateChecking = false
    }
  }

  fun performSyncFreeP2PNodes() {
    if (freeP2PSyncing) return
    freeP2PSyncing = true
    freeP2PSyncStatus = null
    freeP2PSyncIsError = false
    coroutineScope.launch {
      val curHostRelayIds = AndroidHostCoordinator.settings.value.relayPoolIds
      val res = withContext(Dispatchers.IO) {
        repository.syncFreeP2PNodes(
          mirrorPrefix = updateMirrorPrefix,
          currentHostRelayIds = curHostRelayIds,
          autoMountHostIfEmpty = true,
          markAutoBootstrapDone = true,
        )
      }
      res.onSuccess { outcome ->
        relayPoolState = outcome.poolState
        profiles = outcome.profiles
        if (outcome.hostRelayPoolChanged || outcome.added > 0 || outcome.updated > 0 || outcome.removed > 0) {
          AndroidHostCoordinator.applySyncedHostRelayPoolIds(
            context = context,
            syncedHostIds = outcome.hostRelayPoolIds,
            forceReloadRelays = outcome.added > 0 || outcome.updated > 0 || outcome.removed > 0,
          )
        }
        com.ldq.rdp.update.FreeP2PAutoSyncCoordinator.markSynced()
        freeP2PSyncIsError = false
        freeP2PSyncStatus = outcome.message
        if (outcome.profilesChanged) {
          triggerProbeAndWallpaperSync(outcome.profiles, forceImmediate = true)
        }
      }.onFailure { err ->
        freeP2PSyncIsError = true
        freeP2PSyncStatus = "添加失败：${err.message ?: "请检查网络或云端节点地址"}"
      }
      freeP2PSyncing = false
    }
  }

  val hasFreeP2PNodesInPool = remember(relayPoolState.entries) {
    com.ldq.rdp.update.hasFreeP2PRelayNodes(relayPoolState.entries)
  }
  LaunchedEffect(lifecycleOwner, hasFreeP2PNodesInPool, updateMirrorPrefix) {
    if (!hasFreeP2PNodesInPool) return@LaunchedEffect
    lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
      while (true) {
        delay(com.ldq.rdp.update.nextFreeP2PAutoSyncDelayMs())
        if (freeP2PSyncing) continue
        val stillHasFree = withContext(Dispatchers.IO) { repository.hasFreeP2PRelayNodes() }
        if (!stillHasFree) break
        if (!com.ldq.rdp.update.FreeP2PAutoSyncCoordinator.shouldRunAutoSync()) continue
        val curHostRelayIds = AndroidHostCoordinator.settings.value.relayPoolIds
        val allowAutoMount = !AndroidHostPreferences.isHostRelayUserModified(context)
        val res = withContext(Dispatchers.IO) {
          repository.syncFreeP2PNodes(
            mirrorPrefix = updateMirrorPrefix,
            currentHostRelayIds = curHostRelayIds,
            autoMountHostIfEmpty = allowAutoMount,
            markAutoBootstrapDone = true,
          )
        }
        res.onSuccess { outcome ->
          com.ldq.rdp.update.FreeP2PAutoSyncCoordinator.markSynced()
          relayPoolState = outcome.poolState
          profiles = outcome.profiles
          val relaysMutated = outcome.added > 0 || outcome.updated > 0 || outcome.removed > 0
          if (outcome.hostRelayPoolChanged || relaysMutated) {
            AndroidHostCoordinator.applySyncedHostRelayPoolIds(
              context = context,
              syncedHostIds = outcome.hostRelayPoolIds,
              forceReloadRelays = relaysMutated,
            )
          }
          if (outcome.profilesChanged) {
            triggerProbeAndWallpaperSync(outcome.profiles, forceImmediate = true)
          }
        }.onFailure { err ->
          Log.i("HomeScreen", "periodic free P2P nodes sync deferred: ${err.message}")
        }
      }
    }
  }

  LaunchedEffect(freeP2PSyncStatus, freeP2PSyncIsError) {
    if (!freeP2PSyncStatus.isNullOrBlank() && !freeP2PSyncIsError) {
      delay(3500L)
      freeP2PSyncStatus = null
    }
  }

  fun performDownloadOrInstallUpdate() {
    val info = updateInfo ?: return
    val existing = downloadedApkFile
    if (existing != null && existing.exists()) {
      if (!AppUpdateRepository.canRequestPackageInstalls(context)) {
        AppUpdateRepository.launchInstallPermissionSettings(context)
        return
      }
      AppUpdateRepository.launchApkInstaller(context, existing).onFailure { err ->
        updateError = "启动安装器失败：${err.message ?: err}"
      }
      return
    }
    if (updateDownloading || !info.hasUpdate) return
    updateDownloading = true
    updateError = null
    updateProgressPct = 0
    updateDownloadedBytes = 0L
    updateTotalBytes = info.apk?.size ?: 0L
    coroutineScope.launch {
      updateRepo.downloadAndVerifyApk(info) { pct, dl, tot ->
        updateProgressPct = pct
        updateDownloadedBytes = dl
        updateTotalBytes = tot
      }.onSuccess { apkFile ->
        downloadedApkFile = apkFile
        updateDownloading = false
        canInstallApks = AppUpdateRepository.canRequestPackageInstalls(context)
        if (!canInstallApks) {
          updateError = "已下载并通过校验，请点击「授权安装应用」允许安装更新"
        } else {
          AppUpdateRepository.launchApkInstaller(context, apkFile).onFailure { err ->
            updateError = "启动安装器失败：${err.message ?: err}"
          }
        }
      }.onFailure { err ->
        updateDownloading = false
        updateError = err.message ?: "下载更新失败"
      }
    }
  }

  LaunchedEffect(prewarmReadySeq, standaloneFileTransferProfileId, portForwardProfileId, liveSessionIds) {
    syncReadySharedRoomStatuses()
  }

  LaunchedEffect(Unit) {
    AndroidHostCoordinator.initialize(context)
    if (updateRepo.shouldAutoCheck()) {
      performUpdateCheck(manual = false)
    }
    val curHostRelayIds = AndroidHostCoordinator.settings.value.relayPoolIds
    val needsAutoBootstrap = withContext(Dispatchers.IO) {
      repository.prepareAutoBootstrapFreeP2P(curHostRelayIds)
    }
    val needsPresetBackfill = !needsAutoBootstrap && withContext(Dispatchers.IO) {
      repository.needsFreeP2PPresetBackfill()
    }
    if (needsAutoBootstrap || needsPresetBackfill) {
      val res = withContext(Dispatchers.IO) {
        repository.syncFreeP2PNodes(
          mirrorPrefix = updateMirrorPrefix,
          currentHostRelayIds = curHostRelayIds,
          autoMountHostIfEmpty = needsAutoBootstrap,
          markAutoBootstrapDone = true,
        )
      }
      res.onSuccess { outcome ->
        relayPoolState = outcome.poolState
        profiles = outcome.profiles
        if (outcome.hostRelayPoolChanged) {
          AndroidHostCoordinator.applySyncedHostRelayPoolIds(context, outcome.hostRelayPoolIds)
        }
        if (outcome.profilesChanged) {
          triggerProbeAndWallpaperSync(outcome.profiles, forceImmediate = true)
        }
      }.onFailure { err ->
        Log.i("HomeScreen", "auto bootstrap/backfill free P2P nodes deferred: ${err.message}")
      }
    }
  }

  // 节点模型统一：defaultPairIds 即「已启用节点」，同时驱动新设备配对默认与本机被控挂载。
  LaunchedEffect(relayPoolState.entries, relayPoolState.defaultPairIds, hostSettingsState.relayPoolIds) {
    val entries = relayPoolState.entries
    val validEnabled = filterValidRelayPoolIds(relayPoolState.defaultPairIds, entries)
    val hostIds = hostSettingsState.relayPoolIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (validEnabled == hostIds) return@LaunchedEffect
    if (validEnabled.isEmpty() && hostIds.isNotEmpty()) {
      // 旧版本只在被控挂载里选过节点：迁移为统一的启用集合。
      val migrated = filterValidRelayPoolIds(hostIds, entries)
      relayPoolState = withContext(Dispatchers.IO) { repository.saveDefaultPairRelayIds(migrated) }
    } else {
      AndroidHostCoordinator.applySyncedHostRelayPoolIds(context, validEnabled)
    }
  }

  LaunchedEffect(profiles.map { "${it.id}:${it.wallpaperHash}" }) {
    reloadCachedWallpapers(profiles)
  }

  LaunchedEffect(
    lifecycleOwner,
    profiles.map { "${it.id}:${it.transportMode}:${it.host}:${it.port}:${it.tunnelServer}:${it.relayServers}:${it.tunnelRoom}" },
  ) {
    lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
      while (true) {
        triggerProbeAndWallpaperSync(profiles, forceImmediate = false)
        delay(15_000L)
      }
    }
  }

  LaunchedEffect(hostProfileSyncSeq) {
    if (hostProfileSyncSeq > 0L) {
      val reloaded = repository.loadProfiles()
      profiles = reloaded
      val validReloadedIds = reloaded.map { it.id }.toSet()
      if (detailProfileId != null && detailProfileId !in validReloadedIds) {
        editingDetailSection = null
        kickFeedbackMessage = null
        kickFeedbackIsError = false
        detailProfileId = null
      }
      if (standaloneFileTransferProfileId != null && standaloneFileTransferProfileId !in validReloadedIds) {
        standaloneFileTransferProfileId = null
      }
      if (standaloneTerminalProfileId != null && standaloneTerminalProfileId !in validReloadedIds) {
        standaloneTerminalProfileId = null
      }
      if (pendingTakeoverProfile != null && pendingTakeoverProfile?.id !in validReloadedIds) {
        pendingTakeoverProfile = null
        pendingTakeoverControllers = emptyList()
      }
      relayPoolState = repository.loadRelayPoolState()
      hostStatuses = repository.loadCachedHostStatuses(validReloadedIds, localFingerprint)
      coroutineScope.launch { reloadCachedWallpapers(reloaded) }
      triggerProbeAndWallpaperSync(reloaded, forceImmediate = true)
    }
  }

  LaunchedEffect(prewarmReadySeq, standaloneFileTransferProfileId, portForwardProfileId, liveSessionIds) {
    syncReadySharedRoomStatuses()
  }

  LaunchedEffect(Unit) {
    AndroidHostCoordinator.peerUnpairedEvents.collect { names ->
      Toast.makeText(context, formatPeerUnpairedToast(names), Toast.LENGTH_LONG).show()
    }
  }

  LaunchedEffect(pairingSuccessMessage) {
    if (!pairingSuccessMessage.isNullOrBlank()) {
      delay(6_000L)
      pairingSuccessMessage = null
    }
  }

  val engineWarning = remember {
    if (LibFreeRDP.isAvailable()) {
      null
    } else {
      "FreeRDP 内核未加载: ${LibFreeRDP.getLoadError() ?: "未知错误"}"
    }
  }

  fun startStandbyFor(targetProfiles: List<ConnectionProfile>) {
    ExtendStandbyCoordinator.syncForegroundStandby(context, targetProfiles) { invite ->
      ExtendStandbyCoordinator.stop()
      context.startActivity(
        RemoteSessionActivity.createExtendIntent(context, invite),
        RemoteSessionActivity.createSmoothTransitionBundle(context),
      )
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        accessibilityEnabled = RdpAccessibilityService.isServiceEnabled(context)
        multiControlEnabled = RdpAccessibilityService.isSamsungMultiControlEnabled(context)
        overlayEnabled = Settings.canDrawOverlays(context)
        canInstallApks = AppUpdateRepository.canRequestPackageInstalls(context)
        AndroidHostCoordinator.refreshCapabilities(context)
        AndroidHostCoordinator.refreshTrustedClients(context)
        AndroidHostCoordinator.syncStandbyOnForeground(context)
        relayPoolState = repository.loadRelayPoolState()
        val reloaded = repository.loadProfiles()
        profiles = reloaded
        coroutineScope.launch { reloadCachedWallpapers(reloaded) }
        triggerProbeAndWallpaperSync(reloaded, forceImmediate = true)
        startStandbyFor(reloaded)
      } else if (event == Lifecycle.Event.ON_PAUSE) {
        ExtendStandbyCoordinator.stop()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      ExtendStandbyCoordinator.stop()
    }
  }

  LaunchedEffect(profiles) {
    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
      startStandbyFor(profiles)
    }
  }

  val notificationPermLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { _ ->
    AndroidHostCoordinator.onNotificationPermissionResult(context)
  }

  LaunchedEffect(prewarmReadySeq, standaloneFileTransferProfileId, portForwardProfileId, liveSessionIds) {
    syncReadySharedRoomStatuses()
  }

  LaunchedEffect(profiles, hostStatuses, liveSessionIds, prewarmReadySeq, wallpapers.keys) {
    com.ldq.rdp.ui.session.ShareDirectShortcutManager.syncShortcutsAsync(
      context = context,
      profiles = profiles,
      hostStatuses = hostStatuses,
      liveSessionIds = liveSessionIds,
    )
  }

  LaunchedEffect(Unit) {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      AndroidHostCoordinator.needsPostNotificationsRuntimePermission(context) &&
      !AndroidHostPreferences.hasPromptedNotificationPermission(context)
    ) {
      AndroidHostPreferences.markNotificationPermissionPrompted(context, true)
      runCatching {
        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  val openAccessibilitySettings = {
    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    Unit
  }
  val openAppDetailsSettings = {
    runCatching {
      context.startActivity(
        Intent(
          Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
          Uri.parse("package:${context.packageName}"),
        )
      )
    }.onFailure { openAccessibilitySettings() }
    Unit
  }
  val openOverlaySettings = {
    runCatching {
      context.startActivity(
        Intent(
          Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
          Uri.parse("package:${context.packageName}"),
        )
      )
    }
    Unit
  }

  val applyEnabledRelayIds: (List<String>) -> Unit = { nextIds ->
    relayPoolState = repository.saveDefaultPairRelayIds(nextIds)
    AndroidHostPreferences.markHostRelayUserModified(context, true)
    AndroidHostCoordinator.applySyncedHostRelayPoolIds(context, relayPoolState.defaultPairIds)
  }
  val deleteRelayNode: (String) -> Unit = { id ->
    runCatching {
      val (nextPool, nextProfiles) = repository.deleteRelayPoolEntry(id)
      AndroidHostCoordinator.pruneDeletedHostRelayId(context, id)
      relayPoolState = nextPool
      profiles = nextProfiles
      triggerProbeAndWallpaperSync(nextProfiles, forceImmediate = true)
    }
  }

  BackHandler(enabled = showRelayFormOverlay) { showRelayFormOverlay = false }
  BackHandler(enabled = !showRelayFormOverlay && showRelayPoolPage) { showRelayPoolPage = false }

  if (showRelayFormOverlay) {
    IosRelayFormPage(
      initial = relayFormEntryId?.let { id -> relayPoolState.entries.firstOrNull { it.id == id } },
      onBack = { showRelayFormOverlay = false },
      onSave = { entry ->
        runCatching {
          val (nextPool, nextProfiles) = repository.saveRelayPoolEntry(entry)
          relayPoolState = nextPool
          profiles = nextProfiles
          triggerProbeAndWallpaperSync(nextProfiles, forceImmediate = true)
        }
      },
      onDelete = { id ->
        deleteRelayNode(id)
      },
    )
  } else if (showRelayPoolPage) {
    IosRelayPoolPage(
      title = "云节点",
      entries = relayPoolState.entries,
      enabledIds = relayPoolState.defaultPairIds,
      syncing = freeP2PSyncing,
      syncingStatus = freeP2PSyncStatus,
      syncingIsError = freeP2PSyncIsError,
      onBack = { showRelayPoolPage = false },
      onToggle = { next -> applyEnabledRelayIds(next) },
      onAdd = {
        relayFormEntryId = null
        showRelayFormOverlay = true
      },
      onEdit = { entry ->
        relayFormEntryId = entry.id
        showRelayFormOverlay = true
      },
      onDelete = { id -> deleteRelayNode(id) },
      onSyncFreeNodes = { performSyncFreeP2PNodes() },
      onDismissStatus = { freeP2PSyncStatus = null },
    )
  } else if (showSettingsScreen) {
    SettingsScreen(
      relayPool = relayPoolState.entries,
      profiles = profiles,
      accessibilityEnabled = accessibilityEnabled,
      multiControlEnabled = multiControlEnabled,
      overlayEnabled = overlayEnabled,
      startWithAddRelayDraft = startSettingsWithAddDraft,
      scrollToHostOnOpen = scrollSettingsToHostOnOpen,
      onConsumeScrollToHost = { scrollSettingsToHostOnOpen = false },
      updateInfo = updateInfo,
      updateChecking = updateChecking,
      updateDownloading = updateDownloading,
      updateProgressPct = updateProgressPct,
      updateDownloadedBytes = updateDownloadedBytes,
      updateTotalBytes = updateTotalBytes,
      updateError = updateError,
      hasDownloadedApk = downloadedApkFile?.exists() == true,
      canInstallPackages = canInstallApks,
      updateMirrorPrefix = updateMirrorPrefix,
      freeP2PSyncing = freeP2PSyncing,
      freeP2PSyncStatus = freeP2PSyncStatus,
      freeP2PSyncIsError = freeP2PSyncIsError,
      onSyncFreeP2PNodes = { performSyncFreeP2PNodes() },
      onDismissFreeP2PSyncStatus = { freeP2PSyncStatus = null },
      onCheckUpdate = { performUpdateCheck(manual = true) },
      onDownloadOrInstallUpdate = { performDownloadOrInstallUpdate() },
      onOpenInstallPermissionSettings = {
        AppUpdateRepository.launchInstallPermissionSettings(context)
      },
      onSaveUpdateMirror = { raw ->
        updateRepo.saveMirrorPrefix(raw).onSuccess { saved ->
          updateMirrorPrefix = saved
        }
      },
      onSavePoolEntry = { entry ->
        runCatching {
          val (nextPool, nextProfiles) = repository.saveRelayPoolEntry(entry)
          relayPoolState = nextPool
          profiles = nextProfiles
          startSettingsWithAddDraft = false
          triggerProbeAndWallpaperSync(nextProfiles, forceImmediate = true)
        }
      },
      onDeletePoolEntry = { id ->
        deleteRelayNode(id)
        Result.success(Unit)
      },
      onOpenAccessibilitySettings = openAccessibilitySettings,
      onOpenAppDetailsSettings = openAppDetailsSettings,
      onOpenOverlaySettings = openOverlaySettings,
      onManualAddHost = {
        showSettingsScreen = false
        startSettingsWithAddDraft = false
        scrollSettingsToHostOnOpen = false
        showAddDialog = true
      },
      defaultPairRelayIds = relayPoolState.defaultPairIds,
      onDefaultPairRelayIdsChange = { nextIds ->
        applyEnabledRelayIds(nextIds)
      },
      onPairingCompleted = { result ->
        val updated = repository.upsertPairedProfile(result)
        relayPoolState = repository.loadRelayPoolState()
        profiles = updated
        AndroidHostCoordinator.refreshTrustedClients(context)
        AndroidHostCoordinator.syncStandbyOnForeground(context)
        showSettingsScreen = false
        startSettingsWithAddDraft = false
        scrollSettingsToHostOnOpen = false
        pairingSuccessMessage = "已成功添加「${result.hostName.ifBlank { if (result.hostOs == "darwin") "Mac 主机" else if (result.hostOs == "android") "Android 设备" else "Windows 主机" }}」，点击设备卡片即可开始连接"
        coroutineScope.launch { reloadCachedWallpapers(updated) }
        triggerProbeAndWallpaperSync(updated, forceImmediate = true)
      },
      onInboundPaired = {
        val reloaded = repository.loadProfiles()
        profiles = reloaded
        relayPoolState = repository.loadRelayPoolState()
        AndroidHostCoordinator.refreshTrustedClients(context)
        showSettingsScreen = false
        startSettingsWithAddDraft = false
        scrollSettingsToHostOnOpen = false
        pairingSuccessMessage = "已完成双向配对，对方设备已自动添加到设备列表"
        coroutineScope.launch { reloadCachedWallpapers(reloaded) }
        triggerProbeAndWallpaperSync(reloaded, forceImmediate = true)
      },
      overlayDiscoveryEnabled = overlayDiscoveryEnabled,
      onToggleOverlayDiscovery = { enabled ->
        overlayDiscoveryEnabled = enabled
        repository.setOverlayDiscoveryEnabled(enabled)
        triggerProbeAndWallpaperSync(profiles, forceImmediate = true)
      },
      meteredMode = meteredMode,
      onChangeMeteredMode = { mode ->
        meteredMode = mode
        repository.setMeteredMode(mode)
      },
      onBack = {
        showSettingsScreen = false
        startSettingsWithAddDraft = false
        scrollSettingsToHostOnOpen = false
        if (!freeP2PSyncIsError) {
          freeP2PSyncStatus = null
        }
      },
    )
  } else if (standaloneFileTransferProfile != null) {
    val syncedTarget = standaloneFileTransferProfile
    StandaloneFileTransferRoute(
      profile = syncedTarget,
      identityDir = tunnelIdentityDir,
      onPinPeerFingerprint = { fp ->
        if (syncedTarget.peerCertFingerprint.isBlank() && fp.isNotBlank()) {
          val updated = syncedTarget.copy(peerCertFingerprint = fp)
          val nextList = profiles.map { if (it.id == updated.id) updated else it }
          profiles = nextList
          repository.saveProfiles(nextList)
        }
      },
      onOverlayIpsDiscovered = { ips ->
        val merged = repository.updateOverlayHintIps(syncedTarget.id, ips)
        if (merged.isNotEmpty()) {
          profiles = profiles.map { if (it.id == syncedTarget.id) it.copy(overlayHintIps = merged) else it }
        }
      },
      onPunchStrengthSynced = { strengthWire, updatedAtMs ->
        val adopted = repository.applySyncedPunchStrength(syncedTarget.id, strengthWire, updatedAtMs)
        if (adopted != null) {
          profiles = profiles.map { if (it.id == adopted.id) adopted else it }
        }
      },
      onClose = { standaloneFileTransferProfileId = null },
    )
  } else if (standaloneTerminalProfile != null) {
    val syncedTarget = standaloneTerminalProfile
    StandaloneRemoteTerminalRoute(
      profile = syncedTarget,
      identityDir = tunnelIdentityDir,
      onSaveCredentials = { user, pass, domain ->
        val updated = syncedTarget.copy(
          terminalUsername = user,
          terminalPassword = pass,
          terminalDomain = domain,
        )
        val nextList = profiles.map { if (it.id == updated.id) updated else it }
        profiles = nextList
        repository.saveProfiles(nextList)
      },
      onPinPeerFingerprint = { fp ->
        if (syncedTarget.peerCertFingerprint.isBlank() && fp.isNotBlank()) {
          val updated = syncedTarget.copy(peerCertFingerprint = fp)
          val nextList = profiles.map { if (it.id == updated.id) updated else it }
          profiles = nextList
          repository.saveProfiles(nextList)
        }
      },
      onOverlayIpsDiscovered = { ips ->
        val merged = repository.updateOverlayHintIps(syncedTarget.id, ips)
        if (merged.isNotEmpty()) {
          profiles = profiles.map { if (it.id == syncedTarget.id) it.copy(overlayHintIps = merged) else it }
        }
      },
      onClose = { standaloneTerminalProfileId = null },
    )
  } else {
  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(AppBackground)
      .windowInsetsPadding(
        WindowInsets.systemBarsIgnoringVisibility
          .union(WindowInsets.displayCutout)
          .union(WindowInsets.ime)
      ),
    contentAlignment = Alignment.TopCenter,
  ) {
    val compactLayout = maxWidth < 540.dp
    Column(modifier = Modifier.fillMaxSize()) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .padding(
          horizontal = if (compactLayout) 16.dp else 20.dp,
          vertical = if (compactLayout) 16.dp else 20.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(if (compactLayout) 14.dp else 16.dp),
    ) {
      val onlineDeviceCount = profiles.count { it.id in liveSessionIds || hostStatuses[it.id]?.online == true }
      IosLargeHeader(
        title = "可控设备",
        kicker = "LDQ · REMOTE DESK",
        subtitle = "$onlineDeviceCount 台在线 · 共 ${profiles.size} 台",
        trailing = {
          IosChip(
            text = if (onlineOnlyFilter) "仅在线" else "全部设备",
            glyph = IosGlyph.DEVICES,
            selected = onlineOnlyFilter,
            onClick = { onlineOnlyFilter = !onlineOnlyFilter },
          )
          Box(
            modifier = Modifier
              .size(32.dp)
              .clip(CircleShape)
              .iosClickable {
                startSettingsWithAddDraft = false
                scrollSettingsToHostOnOpen = false
                showSettingsScreen = true
              },
            contentAlignment = Alignment.Center,
          ) {
            IosIcon(IosGlyph.PLUS, Ios.tint(), Modifier.size(23.dp), strokeWidth = 2.2f)
          }
        },
      )

      if (!engineWarning.isNullOrBlank()) {
        IosInlineNotice(text = engineWarning!!, color = StatusWarning)
      }

      if (updateInfo?.hasUpdate == true) {
        val updVer = updateInfo?.latestVersion.orEmpty()
        IosInlineNotice(
          text = "发现新版本 v$updVer，可前往「我的」查看并更新",
          color = StatusSuccess,
          action = "更新",
          onAction = {
            startSettingsWithAddDraft = false
            showSettingsScreen = true
          },
        )
      }

      if (!pairingSuccessMessage.isNullOrBlank()) {
        IosInlineNotice(
          text = pairingSuccessMessage.orEmpty(),
          color = StatusSuccess,
          onDismiss = { pairingSuccessMessage = null },
        )
      }

      val performPullRefresh = {
        val reloaded = repository.loadProfiles()
        profiles = reloaded
        AndroidHostCoordinator.refreshTrustedClients(context)
        coroutineScope.launch { reloadCachedWallpapers(reloaded) }
        triggerProbeAndWallpaperSync(reloaded, forceImmediate = true, userPullRefresh = true)
      }

      PullToRefreshBox(
        state = pullRefreshState,
        isRefreshing = manualRefreshing,
        onRefresh = performPullRefresh,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .mousePullToRefresh(
            pullRefreshState = pullRefreshState,
            isAtTop = {
              deviceListState.firstVisibleItemIndex == 0 &&
                deviceListState.firstVisibleItemScrollOffset == 0
            },
            isRefreshing = { manualRefreshing },
            onRefresh = performPullRefresh,
          ),
      ) {
        val onlineOrPending = profiles.filter { p ->
          val live = p.id in liveSessionIds
          val st = hostStatuses[p.id]
          val probed = (st?.probed == true) || live
          val online = live || (st?.online == true)
          !probed || online
        }.sortedWith(
          compareByDescending<ConnectionProfile> { it.id in liveSessionIds }
            .thenByDescending { hostStatuses[it.id]?.online == true }
        )
        val offlineList = if (onlineOnlyFilter) {
          emptyList()
        } else {
          profiles.filter { p ->
            val live = p.id in liveSessionIds
            val st = hostStatuses[p.id]
            !live && st?.probed == true && !st.online
          }
        }

        val showControlledCard = shouldShowLocalControlledHomeCard(androidHostState)
        val showActiveRemoteCard = activeSessions.isNotEmpty()

        LazyColumn(
          state = deviceListState,
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (showControlledCard) {
            item(key = "local-controlled-card") {
              LocalControlledHomeCard(
                hostState = androidHostState,
                localFingerprint = localFingerprint,
                compactLayout = compactLayout,
                onKickController = { sessionId -> AndroidHostCoordinator.kickController(sessionId) },
                onKickAll = { AndroidHostCoordinator.kickController("*") },
                onStopHost = { AndroidHostCoordinator.stopHost(context) },
                onOpenHostSettings = {
                  startSettingsWithAddDraft = false
                  scrollSettingsToHostOnOpen = true
                  showSettingsScreen = true
                },
              )
            }
          }

          if (showActiveRemoteCard) {
            item(key = "active-remote-card") {
              ActiveRemoteSessionsCard(
                sessions = activeSessions,
                compactLayout = compactLayout,
                onSwitchToFullscreen = { sessionId ->
                  val hasOverlay = Settings.canDrawOverlays(context)
                  if (RemoteSessionCoordinator.requiresOverlayForNewFullscreen(hasOverlay, excludeProfileId = sessionId)) {
                    Toast.makeText(
                      context,
                      "多开远控切换全屏需先开启悬浮窗权限，以将其余会话保持为小窗",
                      Toast.LENGTH_LONG,
                    ).show()
                    try {
                      context.startActivity(
                        Intent(
                          Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                          Uri.parse("package:${context.packageName}"),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                      )
                    } catch (_: Throwable) {}
                  } else {
                    RemoteSessionCoordinator.launchFullscreenFromFloating(context, sessionId)
                  }
                },
                onSwitchToFloating = { sessionId ->
                  if (!Settings.canDrawOverlays(context)) {
                    Toast.makeText(
                      context,
                      "切为小窗需要开启悬浮窗权限",
                      Toast.LENGTH_SHORT,
                    ).show()
                    try {
                      context.startActivity(
                        Intent(
                          Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                          Uri.parse("package:${context.packageName}"),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                      )
                    } catch (_: Throwable) {}
                  } else {
                    RemoteSessionCoordinator.enterFloatingWindow(context, sessionId)
                  }
                },
                onRevealFloating = { sessionId ->
                  RemoteSessionCoordinator.revealFloatingPopupIfDocked(sessionId)
                },
                onToggleMute = { sessionId ->
                  RemoteSessionCoordinator.toggleMute(context, sessionId)
                },
                onDisconnect = { sessionId ->
                  RemoteSessionCoordinator.disconnectAndClose(context, sessionId)
                },
                onDisconnectAll = {
                  RemoteSessionCoordinator.disconnectAll(context)
                },
              )
            }
          }

          if (standalonePortForwards.isNotEmpty()) {
            item(key = "active-port-forward-card") {
              ActivePortForwardSessionsCard(
                sessions = standalonePortForwards,
                compactLayout = compactLayout,
                onManage = { pid -> portForwardProfileId = pid },
                onStop = { pid -> StandalonePortForwardManager.stop(context, pid) },
                onStopAll = { StandalonePortForwardManager.stopAll(context) },
              )
            }
          }

          if (profiles.isEmpty() && unifiedVm.legacyTrustedClients.isEmpty()) {
            item(key = "empty-state") {
              IosEmptyState(
                title = "还没有设备",
                message = "点击右上角 + 前往「我的」扫码或输入配对码，即可把另一台设备加入列表。",
                actionText = "添加设备",
                onAction = {
                  startSettingsWithAddDraft = false
                  scrollSettingsToHostOnOpen = false
                  showSettingsScreen = true
                },
              )
            }
          } else {
            val openDeviceDetail: (ConnectionProfile) -> Unit = { selected ->
              editingDetailSection = null
              kickFeedbackMessage = null
              kickFeedbackIsError = false
              detailProfileId = selected.id
              triggerProbeAndWallpaperSync(listOf(selected), forceImmediate = true)
            }

            if (onlineOrPending.isNotEmpty()) {
              val onlineCount = onlineOrPending.count { p ->
                (p.id in liveSessionIds) || (hostStatuses[p.id]?.online == true)
              }
              item(key = "hdr-online") {
                IosSectionHeader(
                  text = if (onlineCount > 0) "在线设备 $onlineCount" else "全部设备 ${onlineOrPending.size}",
                  modifier = Modifier.padding(top = 8.dp),
                  collapsed = onlineGroupCollapsed,
                  onClick = { onlineGroupCollapsed = !onlineGroupCollapsed },
                )
              }

              if (!onlineGroupCollapsed) items(onlineOrPending, key = { it.id }) { profile ->
                val isLive = profile.id in liveSessionIds
                IosDeviceCard(
                  profile = profile,
                  isLiveSession = isLive,
                  hasStandalonePortForward = profile.id in standalonePortForwardMap,
                  probeStatus = hostStatuses[profile.id],
                  wallpaperBitmap = wallpapers[profile.id],
                  onClick = { openDeviceDetail(profile) },
                )
              }
            }

            if (offlineList.isNotEmpty()) {
              item(key = "hdr-offline") {
                IosSectionHeader(
                  text = "离线设备 ${offlineList.size}",
                  modifier = Modifier.padding(top = if (onlineOrPending.isNotEmpty()) 12.dp else 8.dp),
                  collapsed = offlineGroupCollapsed,
                  onClick = { offlineGroupCollapsed = !offlineGroupCollapsed },
                )
              }
              if (!offlineGroupCollapsed) items(offlineList, key = { it.id }) { profile ->
                IosDeviceCard(
                  profile = profile,
                  isLiveSession = false,
                  probeStatus = hostStatuses[profile.id],
                  wallpaperBitmap = wallpapers[profile.id],
                  onClick = { openDeviceDetail(profile) },
                )
              }
            }

            if (unifiedVm.legacyTrustedClients.isNotEmpty()) {
              item(key = "hdr-legacy-clients") {
                Column(
                  modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "旧版被控列表 ${unifiedVm.legacyTrustedClients.size}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextMuted,
                  )
                  Text(
                    text = "更新版本并重新配对后将移动至上方统一设备列表",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                  )
                }
              }
              items(unifiedVm.legacyTrustedClients, key = { "legacy-${it.fingerprint}" }) { client ->
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(12.dp),
                  color = SurfaceBase,
                  border = BorderStroke(1.dp, HairlineBorder),
                ) {
                  Column(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                      ) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                          Text(
                            text = client.name.ifBlank {
                              client.shortFingerprint.ifBlank { TunnelClientManager.shortFingerprint(client.fingerprint) }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                          )
                        }
                        Text(
                          text = client.shortFingerprint.ifBlank {
                            TunnelClientManager.shortFingerprint(client.fingerprint)
                          },
                          style = MaterialTheme.typography.labelSmall,
                          fontFamily = FontFamily.Monospace,
                          color = TextMuted,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      OutlinedButton(
                        onClick = { AndroidHostCoordinator.unpinTrustedClient(client.fingerprint) },
                        modifier = Modifier.height(30.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                      ) {
                        Text(
                          text = "移除",
                          style = MaterialTheme.typography.labelSmall,
                          color = StatusDanger,
                          maxLines = 1,
                          softWrap = false,
                        )
                      }
                    }
                    HorizontalDivider(color = HairlineBorder.copy(alpha = 0.55f))
                    MinimalSwitchRow(
                      title = "允许控制本机",
                      checked = !client.controlDenied,
                      onCheckedChange = { allowed ->
                        AndroidHostCoordinator.setClientControlAllowed(context, client.fingerprint, allowed)
                      },
                    )
                    if (!client.controlDenied) {
                      HorizontalDivider(color = HairlineBorder.copy(alpha = 0.55f))
                      MinimalSwitchRow(
                        title = "允许未远控本机时查看文件或转发端口",
                        checked = !client.idleAccessDenied,
                        onCheckedChange = { allowed ->
                          AndroidHostCoordinator.setClientIdleAccessAllowed(context, client.fingerprint, allowed)
                        },
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
      }

      IosTabBar(
        tabs = listOf(
          IosTab("我的设备", IosGlyph.DEVICES),
          IosTab("云节点", IosGlyph.CLOUD),
          IosTab("我的", IosGlyph.PERSON),
        ),
        selectedIndex = 0,
        onSelect = { index ->
          when (index) {
            1 -> showRelayPoolPage = true
            2 -> {
              startSettingsWithAddDraft = false
              scrollSettingsToHostOnOpen = false
              showSettingsScreen = true
            }
          }
        },
      )
    }
  }
  }

  fun applySavedProfileEdit(
    current: ConnectionProfile,
    saved: ConnectionProfile,
  ) {
    val endpointChanged = !saved.tunnelRoom.equals(current.tunnelRoom, ignoreCase = true) ||
      (saved.peerCertFingerprint.isNotBlank() && current.peerCertFingerprint.isNotBlank() &&
        !saved.peerCertFingerprint.equals(current.peerCertFingerprint, ignoreCase = true))
    val cleanSaved = if (endpointChanged) saved.copy(wallpaperHash = "") else saved
    if (endpointChanged) {
      repository.deleteWallpaper(cleanSaved.id)
      wallpapers = wallpapers - cleanSaved.id
      wallpaperErrors = wallpaperErrors - cleanSaved.id
      wallpaperAttemptHash.remove(cleanSaved.id)
      wallpaperAttemptAt.remove(cleanSaved.id)
    }
    val updated = profiles.map { if (it.id == cleanSaved.id) cleanSaved else it }
    profiles = updated
    repository.saveProfiles(updated)
    if (cleanSaved.punchStrength != current.punchStrength || cleanSaved.punchStrengthUpdatedAtMs > current.punchStrengthUpdatedAtMs) {
      val live = RemoteSessionCoordinator.getSession(cleanSaved.id)
      if (live != null) {
        RemoteSessionCoordinator.updateProfile(live.sessionId, cleanSaved)
      } else if (cleanSaved.transportMode != TransportMode.DIRECT_TCP) {
        val room = cleanSaved.tunnelRoom
        val wire = cleanSaved.punchStrength.wireValue
        val ts = cleanSaved.punchStrengthUpdatedAtMs
        val targetProf = cleanSaved
        val idDir = tunnelIdentityDir
        Thread({
          val tm = TunnelClientManager()
          if (cleanSaved.transportMode == TransportMode.P2P_FIRST && room.isNotBlank()) {
            runCatching { tm.setRoomPunchStrength(room, wire, ts) }
          }
          runCatching {
            tm.syncPunchStrengthViaSignaling(targetProf, idDir, wire, ts).onSuccess { (peerStr, peerTs) ->
              if (peerTs > ts && peerStr.isNotBlank()) {
                val adopted = repository.applySyncedPunchStrength(targetProf.id, peerStr, peerTs)
                if (adopted != null) {
                  android.os.Handler(android.os.Looper.getMainLooper()).post {
                    profiles = profiles.map { if (it.id == adopted.id) adopted else it }
                  }
                }
              }
            }
          }
        }, "ldq-policy-sync").start()
      }
    }
    StandalonePortForwardManager.syncProfileUpdate(context, cleanSaved)
    triggerProbeAndWallpaperSync(updated, forceImmediate = true)
  }

  val closeDetailPage: () -> Unit = {
    editingDetailSection = null
    kickFeedbackMessage = null
    kickFeedbackIsError = false
    detailProfileId = null
  }
  BackHandler(enabled = detailProfile != null && editingDetailSection == null, onBack = closeDetailPage)
  detailProfile?.let { currentDetail ->
    val isLive = currentDetail.id in liveSessionIds
    val currentStatus = hostStatuses[currentDetail.id]
    val peerControlDenied = !isLive && currentStatus?.online == true && currentStatus.controlDenied
    val peerIdleAccessDenied = !isLive && currentStatus?.online == true && (currentStatus.controlDenied || currentStatus.idleAccessDenied)
    val matchedClient = matchedClientByProfileId[currentDetail.id]
    val launchDetailSession = {
      launchSessionForProfile(currentDetail, isAlreadyLive = isLive) {
        editingDetailSection = null
        detailProfileId = null
      }
    }
    IosDeviceDetailPage(
      profile = currentDetail,
      isLiveSession = isLive,
      isStandalonePortForwardActive = currentDetail.id in standalonePortForwardMap,
      isProbing = (probingProfileCounts[currentDetail.id] ?: 0) > 0,
      probeStatus = currentStatus,
      localFingerprint = localFingerprint,
      kickingSessionId = kickingSessionId,
      kickFeedbackMessage = kickFeedbackMessage,
      kickFeedbackIsError = kickFeedbackIsError,
      wallpaperBitmap = wallpapers[currentDetail.id],
      wallpaperError = wallpaperErrors[currentDetail.id],
      matchedClient = matchedClient,
      onToggleAllowControlMe = matchedClient?.let { cli ->
        { allowed ->
          AndroidHostCoordinator.setClientControlAllowed(context, cli.fingerprint, allowed)
        }
      },
      onToggleAllowIdleAccessMe = matchedClient?.let { cli ->
        { allowed ->
          AndroidHostCoordinator.setClientIdleAccessAllowed(context, cli.fingerprint, allowed)
        }
      },
      // Android does not currently support controlled-side terminal hosting.
      onToggleAllowIdleTerminalMe = null,
      onBack = closeDetailPage,

      onConnect = {
        if (peerControlDenied) {
          return@IosDeviceDetailPage
        }
        val external = if (isLive) {
          emptyList()
        } else {
          findExternalControllers(currentStatus?.activeControllers.orEmpty(), localFingerprint)
        }
        if (external.isNotEmpty()) {
          editingDetailSection = null
          detailProfileId = null
          pendingTakeoverProfile = currentDetail
          pendingTakeoverControllers = external
        } else {
          launchDetailSession()
        }
      },
      onKickController = { sessionId ->
        if (peerControlDenied) {
          kickFeedbackIsError = true
          kickFeedbackMessage = "对方未允许控制本机"
          return@IosDeviceDetailPage
        }
        if (kickingSessionId == null) {
          kickingSessionId = sessionId.ifBlank { "__ALL__" }
          kickFeedbackMessage = null
          kickFeedbackIsError = false
          coroutineScope.launch {
            val res = withContext(Dispatchers.IO) {
              TunnelClientManager().kickRemoteSession(
                profile = currentDetail,
                identityDir = tunnelIdentityDir,
                sessionId = sessionId,
              )
            }
            res.onSuccess { kickRes ->
              val prev = hostStatuses[currentDetail.id] ?: HostProbeStatus(
                profileId = currentDetail.id,
                online = true,
                probed = true,
              )
              val nextStatuses = hostStatuses + (
                currentDetail.id to prev.copy(activeControllers = kickRes.controllers)
              )
              hostStatuses = nextStatuses
              coroutineScope.launch(Dispatchers.IO) {
                repository.saveCachedHostStatuses(nextStatuses, localFingerprint)
              }
              kickFeedbackIsError = false
              kickFeedbackMessage = if (kickRes.kickedCount > 0) {
                "已断开 ${kickRes.kickedCount} 个远控会话"
              } else {
                "目标会话已结束"
              }
              triggerProbeAndWallpaperSync(listOf(currentDetail), forceImmediate = true)
            }.onFailure { err ->
              kickFeedbackIsError = true
              kickFeedbackMessage = err.message?.takeIf { it.isNotBlank() } ?: "断开远控失败，请稍后重试"
            }
            kickingSessionId = null
          }
        }
      },
      onOpenSection = { section ->
        editingDetailSection = section
      },
      onOpenAdvanced = {
        editingDetailSection = ProfileSettingsSection.MORE
      },

      onOpenTerminal = {
        val targetHostOs = normalizeHostOs(currentStatus?.hostOs).ifBlank { normalizeHostOs(currentDetail.hostOs) }
        val isTermSupportedTarget = targetHostOs.isBlank() || targetHostOs == "windows" || targetHostOs == "darwin"
        val idleTerminalAllowed = isLive || (currentStatus?.online == true && !currentStatus.controlDenied && currentStatus.idleTerminalAllowed)
        when {
          !isTermSupportedTarget -> Toast.makeText(context, "远程终端当前仅支持 Windows 和 macOS 被控端", Toast.LENGTH_SHORT).show()
          peerControlDenied -> Toast.makeText(context, "对方未允许控制，无法打开终端", Toast.LENGTH_SHORT).show()
          !idleTerminalAllowed -> Toast.makeText(context, "对方未开启“允许未远控本机时使用终端”", Toast.LENGTH_SHORT).show()
          !canOpenStandaloneFileTransfer(currentDetail) -> Toast.makeText(context, "IP 直连模式不支持远程终端", Toast.LENGTH_SHORT).show()
          else -> {
            runWithConnectAuthIfNeeded(
              target = currentDetail,
              actionLabel = "打开远程终端",
            ) {
              editingDetailSection = null
              detailProfileId = null
              standaloneTerminalProfileId = currentDetail.id
            }
          }
        }
      },
      onOpenFileTransfer = {
        if (!peerControlDenied && !peerIdleAccessDenied && canOpenStandaloneFileTransfer(currentDetail)) {
          runWithConnectAuthIfNeeded(
            target = currentDetail,
            actionLabel = "打开文件传输",
          ) {
            editingDetailSection = null
            detailProfileId = null
            standaloneFileTransferProfileId = currentDetail.id
          }
        }
      },
      onOpenPortForward = {
        editingDetailSection = null
        detailProfileId = null
        portForwardProfileId = currentDetail.id
      },
      onDelete = {
        val targetProfile = currentDetail
        val matchedCliFp = matchedClient?.fingerprint?.trim().orEmpty()
          .ifBlank { targetProfile.peerClientFingerprint.trim() }
        val matchedPairedAtMs = matchedClient?.pairedAtMs ?: 0L
        val unpairedAtMs = maxOf(
          System.currentTimeMillis(),
          if (matchedPairedAtMs > 0L) matchedPairedAtMs + 1L else 0L,
        )
        val cachedLocalHostFp = androidHostState.fingerprint.trim()

        RemoteSessionCoordinator.disconnectAndClose(context, targetProfile.id)
        StandalonePortForwardManager.stop(context, targetProfile.id)
        com.ldq.rdp.tunnel.IdleTunnelPrewarmer.onRoomInvalidated(targetProfile.tunnelRoom, targetProfile.id)

        val nextList = profiles.filterNot { it.id == targetProfile.id }
        val nextStatuses = hostStatuses - targetProfile.id
        repository.deleteWallpaper(targetProfile.id)
        coroutineScope.launch(Dispatchers.IO) {
          repository.saveCachedHostStatuses(nextStatuses, localFingerprint)
        }
        wallpapers = wallpapers - targetProfile.id
        wallpaperErrors = wallpaperErrors - targetProfile.id
        hostStatuses = nextStatuses
        profiles = nextList
        repository.saveProfiles(nextList)
        editingDetailSection = null
        kickFeedbackMessage = null
        kickFeedbackIsError = false
        detailProfileId = null

        if (targetProfile.transportMode != TransportMode.DIRECT_TCP &&
          targetProfile.peerCertFingerprint.trim().length == 64 &&
          targetProfile.tunnelToken.isNotBlank()
        ) {
          coroutineScope.launch(Dispatchers.IO) {
            val mgr = TunnelClientManager()
            val resolvedLocalHostFp = cachedLocalHostFp.ifBlank {
              val hostDir = AndroidHostTunnelController.resolveHostStateDirPath(context)
              if (hostDir.isNotBlank()) mgr.getHostConfig(hostDir, "").getOrNull()?.fingerprint.orEmpty() else ""
            }
            mgr.unpairRemotePeer(
              profile = targetProfile,
              identityDir = tunnelIdentityDir,
              localHostFingerprint = resolvedLocalHostFp,
              unpairedAtMs = unpairedAtMs,
            )
          }
        }
        if (matchedCliFp.isNotBlank()) {
          AndroidHostCoordinator.unpinTrustedClient(matchedCliFp, passive = false, context = context)
        }
      },
    )

    val effectiveDetailForEditor = if (!currentDetail.hostVideoEncoders.detected && currentStatus?.videoEncoders?.detected == true) {
      currentDetail.copy(hostVideoEncoders = currentStatus.videoEncoders)
    } else {
      currentDetail
    }
    editingDetailSection?.let { activeSection ->
      ProfileSectionEditorDialog(
        initial = effectiveDetailForEditor,
        section = activeSection,
        resolutionPresets = resolutionPresets,
        relayPool = relayPoolState.entries,
        defaultRelayIds = relayPoolState.defaultPairIds,
        accessibilityEnabled = accessibilityEnabled,
        multiControlEnabled = multiControlEnabled,
        onOpenAccessibilitySettings = openAccessibilitySettings,
        onOpenAppDetailsSettings = openAppDetailsSettings,
        onOpenPoolSettings = {
          editingDetailSection = null
          detailProfileId = null
          startSettingsWithAddDraft = false
          showRelayPoolPage = true
        },
        onRequireAuthChangedImmediately = { enabled ->
          persistRequireAuthImmediately(currentDetail.id, enabled)
        },
        onDismiss = { editingDetailSection = null },
        onSave = { saved ->
          applySavedProfileEdit(currentDetail, saved)
          editingDetailSection = null
        },
      )
    }
  }

  portForwardProfile?.let { currentPf ->
    val pfSession = standalonePortForwardMap[currentPf.id]
    val rcActive = RemoteSessionCoordinator.getSession(currentPf.id)
    val rcStatsFlow = remember(rcActive) {
      rcActive?.engine?.connectionStats ?: MutableStateFlow(ConnectionStats())
    }
    val rcStats by rcStatsFlow.collectAsStateWithLifecycle()
    val pfStatus = hostStatuses[currentPf.id]
    val pfIsLive = currentPf.id in liveSessionIds
    val pfControlDenied = !pfIsLive && pfStatus?.online == true && pfStatus.controlDenied
    val pfIdleAccessDenied = !pfIsLive && pfStatus?.online == true && (pfStatus.controlDenied || pfStatus.idleAccessDenied)
    StandalonePortForwardDialog(
      profile = currentPf,
      standaloneSession = pfSession,
      rcLiveStatuses = rcStats.portForwardStatuses,
      rcReverseUnsupported = rcStats.reverseForwardUnsupported,
      isRemoteSessionLive = pfIsLive,
      peerControlDenied = pfControlDenied,
      peerIdleAccessDenied = pfIdleAccessDenied,
      onToggleStandalone = { enable ->
        if (enable) {
          if (pfControlDenied) {
            return@StandalonePortForwardDialog
          }
          if (pfIdleAccessDenied) {
            return@StandalonePortForwardDialog
          }
          runWithConnectAuthIfNeeded(
            target = currentPf,
            actionLabel = "开启端口映射",
          ) {
            if (
              Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
              AndroidHostCoordinator.needsPostNotificationsRuntimePermission(context)
            ) {
              runCatching { notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
            StandalonePortForwardManager.start(
              context = context,
              profile = currentPf,
              onPeerFingerprintPinned = { fp ->
                val updated = profiles.map { p ->
                  if (p.id == currentPf.id && p.peerCertFingerprint.isBlank()) p.copy(peerCertFingerprint = fp) else p
                }
                profiles = updated
                repository.saveProfiles(updated)
              },
              onResult = { res ->
                res.onFailure { err ->
                  coroutineScope.launch {
                    Toast.makeText(
                      context,
                      err.message?.takeIf { it.isNotBlank() } ?: "开启独立端口映射失败",
                      Toast.LENGTH_LONG,
                    ).show()
                  }
                }
              },
            )
          }
        } else {
          StandalonePortForwardManager.stop(context, currentPf.id)
        }
      },
      onSaveRules = { nextRules ->
        val norm = normalizePortForwardRules(nextRules)
        validatePortForwardRules(norm)?.let { return@StandalonePortForwardDialog it }
        StandalonePortForwardManager.checkForwardPortConflict(currentPf.id, norm)?.let {
          return@StandalonePortForwardDialog it
        }
        val updatedProf = currentPf.copy(portForwards = norm)
        val nextList = profiles.map { if (it.id == updatedProf.id) updatedProf else it }
        profiles = nextList
        repository.saveProfiles(nextList)
        val handledByStandalone = StandalonePortForwardManager.setRulesOnActive(context, updatedProf) { res ->
          res.onFailure { err ->
            coroutineScope.launch {
              Toast.makeText(context, err.message ?: "端口映射生效失败", Toast.LENGTH_LONG).show()
            }
          }
        }
        if (!handledByStandalone && rcActive != null) {
          RemoteSessionCoordinator.applyProfileSettings(context, currentPf.id, updatedProf, reconnectNow = false)
        }
        null
      },
      onDismiss = { portForwardProfileId = null },
    )
  }

  pendingTakeoverProfile?.let { takeoverTarget ->
    IosDialogPage(
      onDismissRequest = {
        pendingTakeoverProfile = null
        pendingTakeoverControllers = emptyList()
      },
      containerColor = SurfaceBase,
      titleContentColor = TextPrimary,
      textContentColor = TextSecondary,
      title = {
        Text(
          text = "设备正在被控制",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
      },
      text = {
        Text(
          text = formatTakeoverConfirmMessage(pendingTakeoverControllers),
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      dismissButton = {
        TextButton(
          onClick = {
            pendingTakeoverProfile = null
            pendingTakeoverControllers = emptyList()
          },
        ) {
          Text("取消", color = TextSecondary)
        }
      },
      confirmButton = {
        Button(
          onClick = {
            pendingTakeoverProfile = null
            pendingTakeoverControllers = emptyList()
            launchSessionForProfile(takeoverTarget, isAlreadyLive = false)
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = AccentWhite,
            contentColor = AccentOnWhite,
          ),
        ) {
          Text("确认接管", fontWeight = FontWeight.SemiBold)
        }
      },
    )
  }

  if (showAddDialog) {
    // The draft must stay identical across recompositions: ConnectionProfile's default id is a
    // fresh UUID, so rebuilding the template on every pass would reset the form mid-typing.
    val addDraft = remember {
      ConnectionProfile(
        name = "",
        host = "",
        width = nativeResolution.first,
        height = nativeResolution.second,
      )
    }
    IosAddHostFlow(
      initial = addDraft,
      title = "添加远程主机",
      resolutionPresets = resolutionPresets,
      relayPool = relayPoolState.entries,
      defaultRelayIds = relayPoolState.defaultPairIds,
      accessibilityEnabled = accessibilityEnabled,
      multiControlEnabled = multiControlEnabled,
      onOpenAccessibilitySettings = openAccessibilitySettings,
      onOpenAppDetailsSettings = openAppDetailsSettings,
      onOpenPoolSettings = {
        showAddDialog = false
        startSettingsWithAddDraft = false
        showRelayPoolPage = true
      },
      onDismiss = { showAddDialog = false },
      onSave = { saved ->
        val updated = profiles + saved
        profiles = updated
        repository.saveProfiles(updated)
        showAddDialog = false
        triggerProbeAndWallpaperSync(updated, forceImmediate = true)
      },
    )
  }
}

@Composable
private fun RemoteControllerRow(
  ctrl: RemoteControllerInfo,
  localFingerprint: String,
  timerNowMs: Long,
  kickEnabled: Boolean,
  isKicking: Boolean,
  dangerOutline: Boolean,
  onKick: () -> Unit,
) {
  val isSelf = isControllerSelf(ctrl, localFingerprint)
  val protoLabel = formatControllerProtocolLabel(ctrl.protocol)
  val elapsed = formatControllerElapsed(ctrl.startedAtMs, timerNowMs)
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (isControllerPc(ctrl)) {
        HostOsBadge(hostOs = ctrl.hostOs, online = true, modifier = Modifier.size(26.dp))
      } else {
        AndroidOsBadge(modifier = Modifier.size(26.dp))
      }
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Text(
            text = ctrl.deviceName.ifBlank { "未知设备" },
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (isSelf) {
            MinimalTag("本机", textColor = StatusSuccess)
          }
        }
        Text(
          text = "$protoLabel · 连接时长 $elapsed",
          style = MaterialTheme.typography.labelSmall,
          color = TextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Spacer(modifier = Modifier.width(6.dp))
    OutlinedButton(
      onClick = onKick,
      enabled = kickEnabled,
      modifier = Modifier.height(29.dp),
      shape = RoundedCornerShape(50),
      colors = ButtonDefaults.outlinedButtonColors(
        containerColor = if (dangerOutline) SurfaceBase else Color.Transparent,
        contentColor = if (dangerOutline) StatusDanger else TextPrimary,
      ),
      border = BorderStroke(
        1.dp,
        if (dangerOutline) StatusDanger.copy(alpha = 0.45f) else BorderStrong,
      ),
      contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
    ) {
      Text(
        text = if (isKicking) "断开中" else "断开",
        style = MaterialTheme.typography.labelSmall,
        color = if (dangerOutline) StatusDanger else TextPrimary,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalControlledHomeCard(
  hostState: AndroidHostUiState,
  localFingerprint: String,
  compactLayout: Boolean,
  onKickController: (String) -> Unit,
  onKickAll: () -> Unit,
  onStopHost: () -> Unit,
  onOpenHostSettings: () -> Unit,
) {
  val palette = LocalLdqPalette.current
  val controllers = hostState.controllers
  var timerNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(controllers.isNotEmpty()) {
    if (controllers.isNotEmpty()) {
      while (true) {
        timerNowMs = System.currentTimeMillis()
        delay(1000L)
      }
    }
  }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = SurfaceBase,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = if (compactLayout) 12.dp else 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FlowRow(
          modifier = Modifier.weight(1f).padding(end = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(7.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          itemVerticalAlignment = Alignment.CenterVertically,
        ) {
          MinimalVectorIcon(
            glyph = MinimalGlyph.CONTROLLED,
            tint = palette.controlledAccent,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "本机正在被控",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.controlledAccent,
            maxLines = 1,
            softWrap = false,
          )
          if (controllers.isNotEmpty()) {
            MinimalTag(
              text = "${controllers.size} 台",
              textColor = palette.controlledAccent,
              tinted = true,
            )
          } else if (hostState.awaitingConsentFrom.isNotBlank()) {
            MinimalTag(text = "等待确认", textColor = StatusWarning, tinted = true)
          }
          if (hostState.autoDegradedFromControl) {
            MinimalTag(text = "仅共享", textColor = StatusWarning, tinted = true)
          }
        }
        if (controllers.size > 1) {
          OutlinedButton(
            onClick = onKickAll,
            modifier = Modifier.height(28.dp),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = SurfaceBase,
              contentColor = StatusDanger,
            ),
            border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.45f)),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
          ) {
            Text(
              text = "全部断开",
              style = MaterialTheme.typography.labelSmall,
              color = StatusDanger,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }

      if (hostState.awaitingConsentFrom.isNotBlank()) {
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpenHostSettings),
          shape = RoundedCornerShape(10.dp),
          color = SurfaceBase,
          border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f).padding(end = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              StatusDot(color = StatusWarning)
              Text(
                text = "${hostState.awaitingConsentFrom} 正在请求查看屏幕，请在系统弹窗确认",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text = "管理 →",
              style = MaterialTheme.typography.labelSmall,
              color = palette.controlledBtnText,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }

      if (controllers.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          controllers.forEach { ctrl ->
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
              color = SurfaceBase,
              border = BorderStroke(1.dp, palette.controlledPanelBorder.copy(alpha = 0.45f)),
            ) {
              Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                RemoteControllerRow(
                  ctrl = ctrl,
                  localFingerprint = localFingerprint,
                  timerNowMs = timerNowMs,
                  kickEnabled = true,
                  isKicking = false,
                  dangerOutline = true,
                  onKick = { onKickController(ctrl.sessionId) },
                )
              }
            }
          }
        }
      } else if (hostState.streaming) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(10.dp),
          color = SurfaceBase,
          border = BorderStroke(1.dp, palette.controlledPanelBorder.copy(alpha = 0.45f)),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f).padding(end = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              StatusDot(color = StatusSuccess)
              Text(
                text = "正在共享本机屏幕 · ${hostState.effectiveMode.label}",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            OutlinedButton(
              onClick = onStopHost,
              modifier = Modifier.height(29.dp),
              shape = RoundedCornerShape(50),
              colors = ButtonDefaults.outlinedButtonColors(
                containerColor = SurfaceBase,
                contentColor = StatusDanger,
              ),
              border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.45f)),
              contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
            ) {
              Text(
                text = "停止",
                style = MaterialTheme.typography.labelSmall,
                color = StatusDanger,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun activeSessionToneColor(tone: ActiveSessionTone): Color = when (tone) {
  ActiveSessionTone.SUCCESS -> StatusSuccess
  ActiveSessionTone.WARNING -> StatusWarning
  ActiveSessionTone.DANGER -> StatusDanger
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActivePortForwardSessionsCard(
  sessions: List<StandalonePortForwardSessionUi>,
  compactLayout: Boolean,
  onManage: (String) -> Unit,
  onStop: (String) -> Unit,
  onStopAll: () -> Unit,
) {
  if (sessions.isEmpty()) return
  val palette = LocalLdqPalette.current
  val accentColor = palette.portForwardAccent
  val cardBg = palette.portForwardPanelBg
  val cardBorder = palette.portForwardPanelBorder

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = SurfaceBase,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = if (compactLayout) 12.dp else 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FlowRow(
          modifier = Modifier.weight(1f).padding(end = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(7.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          itemVerticalAlignment = Alignment.CenterVertically,
        ) {
          MinimalVectorIcon(
            glyph = MinimalGlyph.NAV_PORT_FORWARD,
            tint = accentColor,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "端口映射运行中",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
            maxLines = 1,
            softWrap = false,
          )
          MinimalTag(
            text = "${sessions.size} 台",
            textColor = accentColor,
            tinted = true,
          )
        }
        if (sessions.size > 1) {
          OutlinedButton(
            onClick = onStopAll,
            modifier = Modifier.height(28.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = SurfaceBase,
              contentColor = StatusDanger,
            ),
            border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.45f)),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
          ) {
            Text(
              text = "全部断开",
              style = MaterialTheme.typography.labelSmall,
              color = StatusDanger,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sessions.forEach { item ->
          val enabledCnt = item.rules.count { it.enabled }
          val activeCnt = item.statuses.count { it.active }
          val firstRuleErr = item.statuses.firstOrNull { it.enabled && it.error.isNotBlank() }?.error
          val displayErr = item.error?.takeIf { it.isNotBlank() } ?: firstRuleErr
          val tx = StatsCalculator.formatBytesTotal(item.bytesSent)
          val rx = StatsCalculator.formatBytesTotal(item.bytesReceived)
          val statusText = when {
            !displayErr.isNullOrBlank() -> "$displayErr · $activeCnt/$enabledCnt"
            item.connecting -> "连接中 · $enabledCnt 条启用"
            item.rules.isEmpty() -> "已连接（暂无规则） · ↑$tx ↓$rx"
            else -> "运行 $activeCnt/$enabledCnt 条 · ↑$tx ↓$rx"
          }
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = SurfaceBase,
            border = BorderStroke(1.dp, cardBorder.copy(alpha = 0.45f)),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  StatusDot(
                    color = when {
                      item.connected -> StatusSuccess
                      item.connecting -> StatusWarning
                      else -> StatusDanger
                    },
                  )
                  Text(
                    text = item.profileName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                  if (item.modeLabel.isNotBlank()) {
                    MinimalTag(text = item.modeLabel, textColor = accentColor, tinted = true)
                  }
                }
                Text(
                  text = statusText,
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = FontFamily.Monospace,
                  color = if (!displayErr.isNullOrBlank()) StatusDanger else TextMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                  onClick = { onManage(item.profileId) },
                  modifier = Modifier.height(28.dp),
                  shape = RoundedCornerShape(8.dp),
                  colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SurfaceBase,
                    contentColor = TextPrimary,
                  ),
                  border = BorderStroke(1.dp, BorderStrong),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                  Text(
                    text = "管理",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
                OutlinedButton(
                  onClick = { onStop(item.profileId) },
                  modifier = Modifier.height(28.dp),
                  shape = RoundedCornerShape(8.dp),
                  colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SurfaceBase,
                    contentColor = StatusDanger,
                  ),
                  border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.45f)),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                  Text(
                    text = "断开",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusDanger,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveRemoteSessionsCard(
  sessions: List<RemoteSessionCoordinator.ActiveSessionUiSummary>,
  compactLayout: Boolean,
  onSwitchToFullscreen: (String) -> Unit,
  onSwitchToFloating: (String) -> Unit,
  onRevealFloating: (String) -> Unit,
  onToggleMute: (String) -> Unit,
  onDisconnect: (String) -> Unit,
  onDisconnectAll: () -> Unit,
) {
  if (sessions.isEmpty()) return
  val palette = LocalLdqPalette.current
  val cardBg = palette.remotePanelBg
  val cardBorder = palette.remotePanelBorder

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = cardBg,
    border = BorderStroke(1.dp, cardBorder),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = if (compactLayout) 12.dp else 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FlowRow(
          modifier = Modifier.weight(1f).padding(end = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(7.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          itemVerticalAlignment = Alignment.CenterVertically,
        ) {
          MinimalVectorIcon(
            glyph = MinimalGlyph.CONTROLLED,
            tint = StatusSuccess,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "正在进行的远控",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = StatusSuccess,
            maxLines = 1,
            softWrap = false,
          )
          MinimalTag(
            text = "${sessions.size} 台",
            textColor = StatusSuccess,
            tinted = true,
          )
        }
        if (sessions.size > 1) {
          OutlinedButton(
            onClick = onDisconnectAll,
            modifier = Modifier.height(28.dp),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = SurfaceBase,
              contentColor = StatusDanger,
            ),
            border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.45f)),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
          ) {
            Text(
              text = "全部断开",
              style = MaterialTheme.typography.labelSmall,
              color = StatusDanger,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sessions.forEach { summary ->
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = SurfaceBase,
            border = BorderStroke(1.dp, cardBorder.copy(alpha = 0.45f)),
          ) {
            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
              ActiveRemoteSessionItemRow(
                summary = summary,
                totalCount = sessions.size,
                compactLayout = compactLayout,
                onSwitchToFullscreen = { onSwitchToFullscreen(summary.sessionId) },
                onSwitchToFloating = { onSwitchToFloating(summary.sessionId) },
                onRevealFloating = { onRevealFloating(summary.sessionId) },
                onToggleMute = { onToggleMute(summary.sessionId) },
                onDisconnect = { onDisconnect(summary.sessionId) },
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveRemoteSessionItemRow(
  summary: RemoteSessionCoordinator.ActiveSessionUiSummary,
  totalCount: Int,
  compactLayout: Boolean,
  onSwitchToFullscreen: () -> Unit,
  onSwitchToFloating: () -> Unit,
  onRevealFloating: () -> Unit,
  onToggleMute: () -> Unit,
  onDisconnect: () -> Unit,
) {
  val profile = summary.profile
  val stats = summary.stats
  val sessionState = summary.sessionState
  var detailsExpanded by rememberSaveable(summary.sessionId) { mutableStateOf(false) }

  val titleName = profile.name.ifBlank { profile.fallbackDisplayName() }
  val protoTransportTag = formatActiveRemoteProtocolTransportTag(profile, stats)
  val latencyBadge = resolveActiveRemoteLatencyBadge(profile, stats, sessionState)
  val notice = resolveActiveRemoteNotice(sessionState)
  val latencyColor = activeSessionToneColor(latencyBadge.tone)

  @Composable
  fun SessionSummaryRow(modifier: Modifier = Modifier) {
    FlowRow(
      modifier = modifier.then(
        if (summary.isFloating) Modifier.clickable(onClick = onRevealFloating) else Modifier,
      ),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(5.dp),
      itemVerticalAlignment = Alignment.CenterVertically,
    ) {
      StatusDot(color = latencyColor)
      Text(
        text = titleName,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      MinimalTag(text = protoTransportTag, textColor = StatusSuccess, tinted = true)
      MinimalTag(text = latencyBadge.label, textColor = latencyColor)
      when {
        summary.isFloating -> MinimalTag(text = "小窗运行中", textColor = TextSecondary)
        summary.isFullscreen -> MinimalTag(text = "全屏运行中", textColor = StatusSuccess, tinted = true)
      }
      if (totalCount > 1 && summary.isFocused) {
        MinimalTag(text = "当前聚焦", textColor = StatusSuccess, tinted = true)
      }
      if (!summary.muteLocked) {
        when {
          summary.manualMuted -> MinimalTag(text = "已静音", textColor = TextMuted)
          summary.isMuted -> MinimalTag(text = "失焦静音", textColor = TextMuted)
        }
      }
    }
  }

  @Composable
  fun SessionActionButtons(fillWidthCompact: Boolean) {
    Row(
      modifier = if (fillWidthCompact) Modifier.fillMaxWidth() else Modifier,
      horizontalArrangement = if (fillWidthCompact) Arrangement.SpaceBetween else Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      TextButton(
        onClick = { detailsExpanded = !detailsExpanded },
        modifier = Modifier.height(30.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Text(
            text = if (detailsExpanded) "收起详情" else "网络详情",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
            softWrap = false,
          )
          MinimalVectorIcon(
            glyph = if (detailsExpanded) MinimalGlyph.CHEVRON_DOWN else MinimalGlyph.CHEVRON_RIGHT,
            tint = TextMuted,
            modifier = Modifier.size(12.dp),
          )
        }
      }
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
      ) {
        // 传统 RDP 不支持按窗口静音，此时该按钮恒为禁用态（灰色「强制播放」），点不动，
        // 只会占位并让人误以为可以操作；直接不渲染。音频开关在会话面板「声音」一行。
        if (!summary.muteLocked) {
          OutlinedButton(
            onClick = onToggleMute,
            modifier = Modifier.height(30.dp),
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = SurfaceBase,
              contentColor = if (summary.manualMuted) TextSecondary else TextPrimary,
            ),
            border = BorderStroke(1.dp, BorderStrong),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
          ) {
            Text(
              text = if (summary.manualMuted) "解除静音" else "静音",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
        OutlinedButton(
          onClick = if (summary.isFloating) onSwitchToFullscreen else onSwitchToFloating,
          modifier = Modifier.height(30.dp),
          shape = RoundedCornerShape(50),
          colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SurfaceBase,
            contentColor = TextPrimary,
          ),
          border = BorderStroke(1.dp, BorderStrong),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        ) {
          Text(
            text = if (summary.isFloating) "回到全屏" else "切为小窗",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = TextPrimary,
            maxLines = 1,
            softWrap = false,
          )
        }
        OutlinedButton(
          onClick = onDisconnect,
          modifier = Modifier.height(30.dp),
          shape = RoundedCornerShape(50),
          colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SurfaceBase,
            contentColor = StatusDanger,
          ),
          border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.45f)),
          contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
        ) {
          Text(
            text = "断开",
            style = MaterialTheme.typography.labelSmall,
            color = StatusDanger,
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    }
  }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (compactLayout) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SessionSummaryRow(modifier = Modifier.fillMaxWidth())
        SessionActionButtons(fillWidthCompact = true)
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SessionSummaryRow(modifier = Modifier.weight(1f).padding(end = 10.dp))
        SessionActionButtons(fillWidthCompact = false)
      }
    }

    if (notice != null) {
      val toneColor = activeSessionToneColor(notice.tone)
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(9.dp),
        color = toneColor.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, toneColor.copy(alpha = 0.40f)),
      ) {
        Text(
          text = notice.label,
          style = MaterialTheme.typography.bodySmall,
          color = toneColor,
          modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
        )
      }
    }

    AnimatedVisibility(
      visible = detailsExpanded,
      enter = fadeIn() + expandVertically(),
      exit = fadeOut() + shrinkVertically(),
    ) {
      ActiveRemoteNetworkDetailsPanel(
        profile = profile,
        stats = stats,
        sessionState = sessionState,
        compactLayout = compactLayout,
      )
    }
  }
}

@Composable
private fun ActiveRemoteNetworkDetailsPanel(
  profile: ConnectionProfile,
  stats: ConnectionStats?,
  sessionState: RdpSessionState?,
  compactLayout: Boolean,
) {
  val isDirectTcp = profile.transportMode == TransportMode.DIRECT_TCP
  val rawPeerAddr = stats?.activeAddr?.ifBlank { stats.tunnelRemoteAddr }.orEmpty()
  val activeCand = stats?.routeCandidates?.firstOrNull { cand ->
    (stats.activeRoute.isBlank() || cand.kind.equals(stats.activeRoute, ignoreCase = true)) &&
      (rawPeerAddr.isBlank() || cand.addr.equals(rawPeerAddr, ignoreCase = true))
  }
  val targetEndpoint = (activeCand?.let { formatRouteNodeDisplay(it) }
    ?: formatRouteAddrForDisplay(rawPeerAddr))
    .ifBlank { profile.tunnelRoom.ifBlank { profile.host } }
    .ifBlank { "--" }

  val rttStr = when {
    isDirectTcp && (stats?.rttMs ?: -1.0) < 0.0 -> "直连 TCP"
    stats != null && stats.rttMs >= 0.0 -> String.format(Locale.US, "%.1f ms", stats.rttMs)
    else -> "探测中"
  }
  val qualityStr = if (isDirectTcp) {
    "--"
  } else {
    val jitter = (stats?.jitterMs ?: 0.0).coerceAtLeast(0.0)
    val loss = (stats?.packetLossPercent ?: 0.0).coerceIn(0.0, 100.0)
    String.format(Locale.US, "%.1f ms · %.2f%%", jitter, loss)
  }
  val videoStr = when {
    sessionState is RdpSessionState.Connected && stats != null -> {
      val fpsPart = if (stats.fps > 0) "${stats.fps} fps" else ""
      val codecPart = stats.codecLabel.takeIf { it.isNotBlank() && it != "--" }.orEmpty()
      val resPart = if (sessionState.width > 0 && sessionState.height > 0) {
        "${sessionState.width}×${sessionState.height}"
      } else {
        ""
      }
      listOf(fpsPart, codecPart, resPart).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "--" }
    }
    stats != null && stats.fps > 0 -> "${stats.fps} fps"
    else -> "--"
  }
  val trafficStr = if (stats != null) {
    "↓${StatsCalculator.formatBytesTotal(stats.totalRxBytes)} / ↑${StatsCalculator.formatBytesTotal(stats.totalTxBytes)}"
  } else {
    "--"
  }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(10.dp),
    color = SurfaceBase,
    border = BorderStroke(1.dp, HairlineBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "目标节点",
          style = MaterialTheme.typography.labelSmall,
          color = TextMuted,
        )
        Text(
          text = targetEndpoint,
          style = MaterialTheme.typography.labelSmall,
          fontFamily = FontFamily.Monospace,
          color = TextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(start = 8.dp),
        )
      }

      val cells = listOf(
        "网络延迟" to rttStr,
        "抖动丢包" to qualityStr,
        "远控参数" to videoStr,
        "累计流量" to trafficStr,
      )
      val cols = if (compactLayout) 2 else 4
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cells.chunked(cols).forEach { rowCells ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            rowCells.forEach { (label, value) ->
              Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                color = SurfaceSubtle,
                border = BorderStroke(1.dp, HairlineBorder),
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                  )
                  Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }

      val candidates = stats?.routeCandidates.orEmpty()
      if (!isDirectTcp && candidates.isNotEmpty()) {
        val reachableCount = candidates.count { it.reachable }
        HorizontalDivider(color = HairlineBorder.copy(alpha = 0.7f))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "线路质量监测",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = TextSecondary,
            )
            Text(
              text = "$reachableCount 条可达",
              style = MaterialTheme.typography.labelSmall,
              color = TextMuted,
            )
          }
          candidates.forEach { cand ->
            val isCurrent = (stats?.activeRoute.orEmpty().isBlank() ||
              cand.kind.equals(stats?.activeRoute, ignoreCase = true)) &&
              (rawPeerAddr.isBlank() || cand.addr.equals(rawPeerAddr, ignoreCase = true))
            val nodeText = formatRouteNodeDisplay(cand)
            val routeTitle = listOf(cand.label.ifBlank { cand.kind }, nodeText)
              .filter { it.isNotBlank() }
              .joinToString(" · ")
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                StatusDot(color = if (cand.reachable) StatusSuccess else StatusDanger)
                Text(
                  text = routeTitle,
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (isCurrent) {
                  MinimalTag(text = "当前", textColor = StatusSuccess)
                }
              }
              Text(
                text = if (cand.reachable) {
                  String.format(Locale.US, "%.0f ms", cand.rttMs)
                } else {
                  "不可达"
                },
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = if (cand.reachable) TextSecondary else StatusDanger,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }
      }
    }
  }
}

internal fun resolveDeviceTransportLabel(
  profile: ConnectionProfile,
  isOnline: Boolean,
  probeStatus: HostProbeStatus?,
): String = when {
  isOnline && probeStatus?.probeRoute?.startsWith("lan", ignoreCase = true) == true -> "LAN"
  isOnline && probeStatus?.probeRoute?.startsWith("overlay", ignoreCase = true) == true -> "vLAN"
  profile.transportMode == TransportMode.RELAY_ONLY -> "中继"
  profile.transportMode == TransportMode.DIRECT_TCP -> "直连"
  else -> "P2P"
}

internal fun formatDeviceDetailStatusLabel(
  profile: ConnectionProfile,
  isLiveSession: Boolean,
  isOnline: Boolean,
  isOffline: Boolean,
  isPaired: Boolean,
  hasManualTunnel: Boolean,
  probeStatus: HostProbeStatus?,
): String = when {
  isLiveSession -> "连接中"
  isOnline && probeStatus?.controlDenied == true ->
    if ((probeStatus.latencyMs) > 0L) "未允许控制 · ${probeStatus.latencyMs}ms" else "未允许控制"
  isOnline && (probeStatus?.latencyMs ?: 0L) > 0L -> "在线 · ${probeStatus!!.latencyMs}ms"
  isOnline -> "在线"
  isOffline -> "离线"
  profile.transportMode == TransportMode.DIRECT_TCP -> "RDP 直连"
  isPaired -> "已配对"
  hasManualTunnel -> "手动隧道"
  else -> "待配对"
}

internal fun formatDeviceDetailResolutionAndFps(profile: ConnectionProfile): Pair<String, String> = when {
  profile.isAndroidHost -> {
    val label = AndroidResolutionPolicy.formatSummaryLabel(
      mode = profile.androidResolutionMode,
      hostScreenWidth = profile.hostScreenWidth,
      hostScreenHeight = profile.hostScreenHeight,
    )
    "显示参数" to "$label · ${profile.streamFps}fps"
  }
  profile.sessionProtocol == SessionProtocol.DIRECT_STREAM -> {
    "显示参数" to "${profile.width}×${profile.height} · ${profile.streamFps}fps"
  }
  else -> "目标分辨率" to "${profile.width}×${profile.height}"
}

internal fun formatDeviceDetailProtocolAndTransport(
  profile: ConnectionProfile,
  isOnline: Boolean,
  probeStatus: HostProbeStatus?,
): String {
  val protoPart = when (profile.sessionProtocol) {
    SessionProtocol.DIRECT_STREAM -> "串流"
    SessionProtocol.RDP -> "RDP"
  }
  val transportPart = resolveDeviceTransportLabel(
    profile = profile,
    isOnline = isOnline,
    probeStatus = probeStatus,
  )
  return "$protoPart · $transportPart"
}

internal fun formatDeviceListSummary(
  profile: ConnectionProfile,
  isOnline: Boolean,
  isOffline: Boolean,
  probeStatus: HostProbeStatus?,
): String {
  val latencyMs = probeStatus?.latencyMs ?: 0L
  val statusPart = when {
    isOnline && latencyMs > 0L -> "${latencyMs}ms"
    isOnline && profile.transportMode != TransportMode.DIRECT_TCP -> "在线"
    isOffline -> "离线"
    else -> ""
  }
  val protoAndTransport = formatDeviceDetailProtocolAndTransport(
    profile = profile,
    isOnline = isOnline,
    probeStatus = probeStatus,
  )
  return buildList {
    if (statusPart.isNotBlank()) add(statusPart)
    add(protoAndTransport)
  }.joinToString(" · ")
}

internal enum class ProfileSettingsSection(
  val tileLabel: String,
  val dialogTitle: String,
  val glyph: MinimalGlyph,
) {
  DISPLAY("显示画质", "显示与画质", MinimalGlyph.NAV_DISPLAY),
  INPUT("键鼠触控", "键鼠与触控", MinimalGlyph.NAV_INPUT),
  SECURITY("安全隐私", "安全与隐私", MinimalGlyph.NAV_SECURITY),
  NETWORK("网络线路", "网络与线路", MinimalGlyph.NAV_NETWORK),
  P2P("P2P 设置", "P2P 设置", MinimalGlyph.NAV_P2P),
  MORE("更多设置", "更多设置", MinimalGlyph.NAV_MORE),
}

internal enum class DeviceDetailTileKind {
  FILE_TRANSFER,
  PORT_FORWARD,
  TERMINAL,
  SETTING_DISPLAY,
  SETTING_INPUT,
  SETTING_SECURITY,
  SETTING_NETWORK,
  SETTING_P2P,
  SETTING_MORE,
}

internal data class DeviceDetailTileSpec(
  val kind: DeviceDetailTileKind,
  val label: String,
  val glyph: MinimalGlyph,
  val section: ProfileSettingsSection? = null,
)

internal fun buildDeviceDetailTileSpecs(): List<DeviceDetailTileSpec> = listOf(
  DeviceDetailTileSpec(
    kind = DeviceDetailTileKind.SETTING_DISPLAY,
    label = ProfileSettingsSection.DISPLAY.tileLabel,
    glyph = ProfileSettingsSection.DISPLAY.glyph,
    section = ProfileSettingsSection.DISPLAY,
  ),
  DeviceDetailTileSpec(
    kind = DeviceDetailTileKind.SETTING_INPUT,
    label = ProfileSettingsSection.INPUT.tileLabel,
    glyph = ProfileSettingsSection.INPUT.glyph,
    section = ProfileSettingsSection.INPUT,
  ),
  DeviceDetailTileSpec(
    kind = DeviceDetailTileKind.SETTING_SECURITY,
    label = ProfileSettingsSection.SECURITY.tileLabel,
    glyph = ProfileSettingsSection.SECURITY.glyph,
    section = ProfileSettingsSection.SECURITY,
  ),
  DeviceDetailTileSpec(
    kind = DeviceDetailTileKind.SETTING_NETWORK,
    label = ProfileSettingsSection.NETWORK.tileLabel,
    glyph = ProfileSettingsSection.NETWORK.glyph,
    section = ProfileSettingsSection.NETWORK,
  ),
  DeviceDetailTileSpec(
    kind = DeviceDetailTileKind.TERMINAL,
    label = "终端",
    glyph = MinimalGlyph.NAV_TERMINAL,
  ),
  DeviceDetailTileSpec(
    kind = DeviceDetailTileKind.FILE_TRANSFER,
    label = "文件传输",
    glyph = MinimalGlyph.NAV_FILES,
  ),
  DeviceDetailTileSpec(
    kind = DeviceDetailTileKind.PORT_FORWARD,
    label = "端口映射",
    glyph = MinimalGlyph.NAV_PORT_FORWARD,
  ),
  DeviceDetailTileSpec(
    kind = DeviceDetailTileKind.SETTING_P2P,
    label = ProfileSettingsSection.P2P.tileLabel,
    glyph = ProfileSettingsSection.P2P.glyph,
    section = ProfileSettingsSection.P2P,
  ),
  DeviceDetailTileSpec(
    kind = DeviceDetailTileKind.SETTING_MORE,
    label = ProfileSettingsSection.MORE.tileLabel,
    glyph = ProfileSettingsSection.MORE.glyph,
    section = ProfileSettingsSection.MORE,
  ),
)

internal fun canOpenStandaloneFileTransfer(profile: ConnectionProfile): Boolean =
  profile.transportMode != TransportMode.DIRECT_TCP

internal fun resolveStandaloneTunnelRouteLabel(snapshot: TunnelStatusSnapshot?): String {
  if (snapshot == null || !snapshot.connected) return ""
  return when {
    snapshot.activeRoute.startsWith("lan", ignoreCase = true) -> "LAN 直连"
    snapshot.activeRoute.startsWith("overlay", ignoreCase = true) -> "vLAN 直连"
    snapshot.mode.equals("relay", ignoreCase = true) ||
      TunnelClientManager.isRelayRoute(snapshot.activeRoute) -> "中继"
    else -> "P2P 直连"
  }
}

@Composable
private fun StandaloneFileTransferRoute(
  profile: ConnectionProfile,
  identityDir: String,
  onPinPeerFingerprint: (String) -> Unit,
  onOverlayIpsDiscovered: (List<String>) -> Unit = {},
  onPunchStrengthSynced: (String, Long) -> Unit = { _, _ -> },
  onClose: () -> Unit,
) {
  val tunnelManager = remember { TunnelClientManager() }
  var retrySeq by remember { mutableIntStateOf(0) }
  var tunnelHandle by remember { mutableLongStateOf(0L) }
  var ownsHandle by remember { mutableStateOf(false) }
  var connecting by remember { mutableStateOf(true) }
  var routeBadge by remember { mutableStateOf("") }
  var connectError by remember { mutableStateOf<String?>(null) }

  val activeOwnedHandleRef = remember { java.util.concurrent.atomic.AtomicLong(0L) }
  val disposedRef = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
  val latestOnPin by rememberUpdatedState(onPinPeerFingerprint)
  val latestOnOverlayIps by rememberUpdatedState(onOverlayIpsDiscovered)
  val latestOnPunchStrengthSynced by rememberUpdatedState(onPunchStrengthSynced)
  val lastPunchSyncedTsRef = remember { java.util.concurrent.atomic.AtomicLong(profile.punchStrengthUpdatedAtMs) }

  fun stopOwnedHandleAsync(handleToStop: Long) {
    if (handleToStop <= 0L) return
    Thread({
      runCatching { tunnelManager.stop(handleToStop) }
    }, "ldq-file-tunnel-stop").start()
  }

  DisposableEffect(profile.id) {
    disposedRef.set(false)
    onDispose {
      disposedRef.set(true)
      val owned = activeOwnedHandleRef.getAndSet(0L)
      stopOwnedHandleAsync(owned)
    }
  }

  LaunchedEffect(profile.id, retrySeq) {
    val prevOwned = activeOwnedHandleRef.getAndSet(0L)
    if (prevOwned > 0L) {
      tunnelHandle = 0L
      ownsHandle = false
      withContext(Dispatchers.IO) { runCatching { tunnelManager.stop(prevOwned) } }
    }

    connectError = null
    routeBadge = ""

    // Reuse an already-open session tunnel to this host if present; otherwise open a standalone
    // tunnel solely for file transfer without starting remote video or RDP.
    val liveHandle = RemoteSessionCoordinator.getSession(profile.id)
      ?.engine
      ?.activeTunnelHandle()
      ?: 0L
    if (liveHandle > 0L) {
      val snap = withContext(Dispatchers.IO) { tunnelManager.getStatus(liveHandle) }
      if (snap?.connected == true) {
        tunnelHandle = liveHandle
        ownsHandle = false
        connecting = false
        routeBadge = resolveStandaloneTunnelRouteLabel(snap)
        return@LaunchedEffect
      }
    }

    connecting = true
    val startRes = withContext(Dispatchers.IO) {
      File(identityDir).mkdirs()
      tunnelManager.start(
        profile = profile,
        identityDir = identityDir,
      )
    }

    startRes.onSuccess { started ->
      if (disposedRef.get()) {
        withContext(Dispatchers.IO) { runCatching { tunnelManager.stop(started.handle) } }
        return@onSuccess
      }
      activeOwnedHandleRef.set(started.handle)
      tunnelHandle = started.handle
      ownsHandle = true
      connecting = false
      connectError = null
      if (started.peerFingerprint.isNotBlank() &&
        !started.peerFingerprint.equals(profile.peerCertFingerprint, ignoreCase = true)
      ) {
        latestOnPin(started.peerFingerprint)
      }
      if (started.overlayIps.isNotEmpty()) {
        latestOnOverlayIps(started.overlayIps)
      }
      val initialSnap = withContext(Dispatchers.IO) { tunnelManager.getStatus(started.handle) }
      routeBadge = resolveStandaloneTunnelRouteLabel(initialSnap).ifBlank {
        when {
          started.activeRoute.startsWith("lan", ignoreCase = true) -> "LAN 直连"
          started.activeRoute.startsWith("overlay", ignoreCase = true) -> "vLAN 直连"
          started.mode.equals("relay", ignoreCase = true) ||
            TunnelClientManager.isRelayRoute(started.activeRoute) -> "中继"
          else -> "P2P 直连"
        }
      }
    }.onFailure { err ->
      if (!disposedRef.get()) {
        tunnelHandle = 0L
        ownsHandle = false
        connecting = false
        connectError = err.message?.takeIf { it.isNotBlank() } ?: "连接主机文件通道失败"
      }
    }
  }

  LaunchedEffect(tunnelHandle, ownsHandle) {
    val curHandle = tunnelHandle
    if (curHandle <= 0L) return@LaunchedEffect
    while (true) {
      delay(2000L)
      val snap = withContext(Dispatchers.IO) { tunnelManager.getStatus(curHandle) }
      if (snap == null || !snap.connected) {
        if (ownsHandle && activeOwnedHandleRef.compareAndSet(curHandle, 0L)) {
          withContext(Dispatchers.IO) { runCatching { tunnelManager.stop(curHandle) } }
        }
        tunnelHandle = 0L
        ownsHandle = false
        connectError = snap?.error?.takeIf { it.isNotBlank() } ?: "文件传输连接已断开"
        routeBadge = ""
        break
      }
      val nextLabel = resolveStandaloneTunnelRouteLabel(snap)
      if (nextLabel.isNotBlank()) {
        routeBadge = nextLabel
      }
      val peerPunchStrength = snap.punchStrength?.trim().orEmpty()
      val peerPunchTs = snap.punchStrengthUpdatedAtMs ?: 0L
      if (peerPunchTs > lastPunchSyncedTsRef.get() && peerPunchStrength.isNotBlank()) {
        lastPunchSyncedTsRef.set(peerPunchTs)
        latestOnPunchStrengthSynced(peerPunchStrength, peerPunchTs)
      }
    }
  }

  FileTransferScreen(
    hostName = profile.name.ifBlank { profile.tunnelRoom.ifBlank { profile.host } },
    tunnelHandle = tunnelHandle,
    overlayRegistry = null,
    onBeforeExternalActivity = {},
    onClose = onClose,
    closeButtonLabel = "返回",
    confirmCloseWhileActive = ownsHandle,
    tunnelConnecting = connecting,
    tunnelRouteBadge = routeBadge,
    tunnelConnectError = connectError,
    onRetryTunnelConnect = { retrySeq++ },
  )
}

internal class ProfileEditorFormState(
  val initial: ConnectionProfile,
  private val relayPool: List<RelayPoolEntry>,
  defaultRelayIds: List<String>,
) {
  var name by mutableStateOf(initial.name)
  val isMacOsHost: Boolean = initial.isMacOsHost
  val isAndroidHost: Boolean = initial.isAndroidHost
  val isStreamOnlyHost: Boolean = initial.isStreamOnlyHost
  var sessionProtocol by mutableStateOf(
    if (initial.isStreamOnlyHost) SessionProtocol.DIRECT_STREAM else initial.sessionProtocol,
  )
  var transportMode by mutableStateOf(
    if (initial.sessionProtocol == SessionProtocol.DIRECT_STREAM && initial.transportMode == TransportMode.DIRECT_TCP) {
      TransportMode.P2P_FIRST
    } else {
      initial.transportMode
    },
  )
  var autoSwitchRelay by mutableStateOf(initial.autoSwitchRelay)
  var aggressivePunch by mutableStateOf(initial.aggressivePunch)
  var idlePrewarmMode by mutableStateOf(initial.idlePrewarmMode)
  var punchStrength by mutableStateOf(initial.punchStrength)
  var requireAuthBeforeConnect by mutableStateOf(initial.requireAuthBeforeConnect)
  var selectedPoolIds by mutableStateOf(initialEditorRelayPoolIds(initial, relayPool, defaultRelayIds))
  var tunnelRoom by mutableStateOf(initial.tunnelRoom)
  var tunnelToken by mutableStateOf(initial.tunnelToken)
  var peerCertFingerprint by mutableStateOf(initial.peerCertFingerprint)
  var showAdvancedTunnel by mutableStateOf(
    initial.transportMode != TransportMode.DIRECT_TCP &&
      (initial.tunnelToken.isBlank() || initial.peerCertFingerprint.isBlank()),
  )
  var host by mutableStateOf(
    if (
      initial.transportMode != TransportMode.DIRECT_TCP &&
      ConnectionProfile.isDirectTargetMirroringTunnelServer(
        initial.host,
        initial.tunnelServer,
        initial.tunnelPort,
        initial.resolvedRelayServers(),
      )
    ) {
      ""
    } else {
      initial.host
    },
  )
  var portText by mutableStateOf(initial.port.toString())
  var username by mutableStateOf(initial.username)
  var password by mutableStateOf(initial.password)
  var unlockPassword by mutableStateOf(initial.unlockPassword)
  var domain by mutableStateOf(initial.domain)
  var width by mutableIntStateOf(initial.width)
  var height by mutableIntStateOf(initial.height)
  var hostScreenWidth by mutableIntStateOf(initial.hostScreenWidth)
  var hostScreenHeight by mutableIntStateOf(initial.hostScreenHeight)
  var androidResolutionMode by mutableStateOf(AndroidResolutionPolicy.normalizeMode(initial.androidResolutionMode))
  var streamFps by mutableIntStateOf(initial.streamFps)
  var preferHevc by mutableStateOf(initial.preferHevc)
  var unifiedScalePercent by mutableIntStateOf(initial.resolvedUnifiedScale())
  var codecMode by mutableStateOf(initial.codecMode)
  var videoEncoder by mutableStateOf(normalizeVideoEncoderPreference(initial.videoEncoder))
  var hostVideoEncoders by mutableStateOf(initial.hostVideoEncoders)
  var targetBitrateMbps by mutableIntStateOf(initial.targetBitrateMbps)
  var usePointerCapture by mutableStateOf(initial.usePointerCapture)
  var interceptSystemKeys by mutableStateOf(initial.interceptSystemKeys)
  var redirectAudio by mutableStateOf(initial.redirectAudio)
  var redirectMicrophone by mutableStateOf(initial.redirectMicrophone)
  var redirectCamera by mutableStateOf(initial.redirectCamera)
  var redirectSdCard by mutableStateOf(initial.redirectSdCard)
  var muteWhenUnfocused by mutableStateOf(initial.muteWhenUnfocused)
  var blockHostInput by mutableStateOf(initial.blockHostInput)
  var useVirtualDisplay by mutableStateOf(initial.useVirtualDisplay)
  var privacyScreen by mutableStateOf(initial.privacyScreen)
  var autoUnlockWindows by mutableStateOf(initial.autoUnlockWindows)
  var lockOnDisconnect by mutableStateOf(initial.lockOnDisconnect)
  var touchInputMode by mutableStateOf(initial.touchInputMode)
  var naturalScroll by mutableStateOf(initial.naturalScroll)
  var threeFingerDrag by mutableStateOf(initial.threeFingerDrag)
  var pointerAcceleration by mutableStateOf(initial.pointerAcceleration)
  var showTouchpadMouseButtons by mutableStateOf(initial.showTouchpadMouseButtons)
  var windowsNativeTouchGestures by mutableStateOf(initial.windowsNativeTouchGestures)
  var windowsNativeStylus by mutableStateOf(initial.windowsNativeStylus)
  var stylusSideButtonAsEraser by mutableStateOf(initial.stylusSideButtonAsEraser)
  var mouseSensitivity by mutableStateOf(initial.mouseSensitivity.coerceIn(0.2f, 2.5f))
  var physicalMouseSensitivity by mutableStateOf(initial.physicalMouseSensitivity.coerceIn(0.2f, 2.5f))
  var androidKeepUnlocked by mutableStateOf(initial.androidKeepUnlocked)
  var androidDimScreen by mutableStateOf(initial.androidDimScreen)

  val supportsWindowsNativeTouch: Boolean
    get() = !isAndroidHost && !isMacOsHost && sessionProtocol == SessionProtocol.DIRECT_STREAM

  val hasLegacyFallbackRelay: Boolean = relayPool.isEmpty() && initial.resolvedRelayServers().isNotEmpty()

  fun effectiveTransport(): TransportMode = effectiveProfileTransportMode(sessionProtocol, transportMode)

  fun selectedNodeCount(): Int = selectedPoolIds.size

  fun isLanOnlySelection(): Boolean =
    effectiveTransport() == TransportMode.P2P_FIRST &&
      selectedNodeCount() == 0 &&
      !hasLegacyFallbackRelay &&
      tunnelToken.isNotBlank()

  fun saveBlocker(): String? = profileSaveBlockerMessage(
    sessionProtocol = sessionProtocol,
    transportMode = transportMode,
    host = host,
    username = username,
    password = password,
    selectedRelayCount = selectedNodeCount(),
    hasLegacyFallbackRelay = hasLegacyFallbackRelay,
    tunnelToken = tunnelToken,
  )

  fun buildSavedProfile(): ConnectionProfile {
    val expandedPoolEntries = expandRelayPoolIds(relayPool, selectedPoolIds)
    val resolvedTunnelPort = initial.tunnelPort.coerceIn(1, 65535)
    val fallbackServerStr = if (hasLegacyFallbackRelay) {
      initial.resolvedRelayServers().joinToString(",") { it.addr }
    } else {
      ""
    }
    val resolvedServer = expandedPoolEntries.joinToString(",") { it.addr }.ifBlank { fallbackServerStr }
    val resolvedRoom = tunnelRoom.trim().ifBlank { "win-pc" }
    val effective = effectiveTransport()
    val effectiveProtocol = if (isStreamOnlyHost) SessionProtocol.DIRECT_STREAM else sessionProtocol
    val resolvedHost = if (effective == TransportMode.DIRECT_TCP) {
      host.trim()
    } else {
      host.trim().takeUnless {
        ConnectionProfile.isDirectTargetMirroringTunnelServer(
          it,
          resolvedServer,
          resolvedTunnelPort,
          expandedPoolEntries,
        )
      }.orEmpty()
    }
    val baseSaved = initial.copy(
      name = name.ifBlank {
        if (effective == TransportMode.DIRECT_TCP) {
          resolvedHost
        } else {
          resolvedServer.ifBlank { resolvedHost }.ifBlank { resolvedRoom }
        }
      },
      host = resolvedHost,
      port = portText.toIntOrNull()?.coerceIn(1, 65535) ?: 3389,
      username = username.trim(),
      password = password,
      unlockPassword = unlockPassword,
      domain = domain.trim(),
      sessionProtocol = effectiveProtocol,
      width = width,
      height = height,
      hostScreenWidth = hostScreenWidth,
      hostScreenHeight = hostScreenHeight,
      androidResolutionMode = if (isAndroidHost) AndroidResolutionPolicy.normalizeMode(androidResolutionMode) else initial.androidResolutionMode,
      streamFps = streamFps,
      preferHevc = preferHevc,
      codecMode = codecMode,
      videoEncoder = normalizeVideoEncoderPreference(videoEncoder),
      hostVideoEncoders = hostVideoEncoders,
      targetBitrateMbps = targetBitrateMbps,
      transportMode = effective,
      autoSwitchRelay = autoSwitchRelay,
      aggressivePunch = punchStrength != com.ldq.rdp.model.PunchStrength.GENTLE,
      idlePrewarmMode = idlePrewarmMode,
      punchStrength = punchStrength,
      punchStrengthUpdatedAtMs = if (punchStrength != initial.punchStrength) {
        maxOf(System.currentTimeMillis(), initial.punchStrengthUpdatedAtMs + 1L)
      } else {
        initial.punchStrengthUpdatedAtMs
      },
      requireAuthBeforeConnect = requireAuthBeforeConnect,
      tunnelPort = resolvedTunnelPort,
      tunnelRoom = resolvedRoom,
      tunnelToken = tunnelToken,
      peerCertFingerprint = peerCertFingerprint.trim(),
      usePointerCapture = usePointerCapture,
      interceptSystemKeys = interceptSystemKeys,
      redirectAudio = redirectAudio,
      redirectMicrophone = redirectMicrophone,
      redirectCamera = redirectCamera,
      redirectSdCard = redirectSdCard && sessionProtocol != SessionProtocol.DIRECT_STREAM,
      muteWhenUnfocused = muteWhenUnfocused,
      blockHostInput = blockHostInput,
      useVirtualDisplay = useVirtualDisplay,
      privacyScreen = privacyScreen && useVirtualDisplay,
      autoUnlockWindows = autoUnlockWindows,
      lockOnDisconnect = lockOnDisconnect,
      touchInputMode = touchInputMode,
      naturalScroll = naturalScroll,
      threeFingerDrag = threeFingerDrag,
      pointerAcceleration = pointerAcceleration,
      showTouchpadMouseButtons = showTouchpadMouseButtons,
      windowsNativeTouchGestures = windowsNativeTouchGestures,
      windowsNativeStylus = windowsNativeStylus,
      stylusSideButtonAsEraser = stylusSideButtonAsEraser,
      mouseSensitivity = mouseSensitivity,
      physicalMouseSensitivity = physicalMouseSensitivity,
      androidKeepUnlocked = androidKeepUnlocked && isAndroidHost,
      androidDimScreen = androidDimScreen && isAndroidHost,
    ).withUnifiedScale(unifiedScalePercent)
    return if (relayPool.isNotEmpty() || selectedPoolIds.isNotEmpty() || !hasLegacyFallbackRelay) {
      bindProfileToRelayPool(baseSaved, selectedPoolIds, relayPool)
    } else {
      baseSaved
    }
  }
}

@Composable
internal fun ProfileSectionEditorDialog(
  initial: ConnectionProfile,
  section: ProfileSettingsSection,
  resolutionPresets: List<DeviceDisplayResolver.ResolutionPreset>,
  relayPool: List<RelayPoolEntry>,
  defaultRelayIds: List<String>,
  accessibilityEnabled: Boolean = true,
  multiControlEnabled: Boolean = false,
  onOpenAccessibilitySettings: () -> Unit = {},
  onOpenAppDetailsSettings: () -> Unit = {},
  onOpenPoolSettings: () -> Unit,
  onRequireAuthChangedImmediately: ((Boolean) -> Unit)? = null,
  onDismiss: () -> Unit,
  onSave: (ConnectionProfile) -> Unit,
) {
  // Only the identity of the edited profile (and the open section) may reset the draft. Relay
  // pool refreshes must not, otherwise background node sync would wipe in-progress typing.
  val form = remember(initial.id, section) {
    ProfileEditorFormState(initial, relayPool, defaultRelayIds)
  }
  LaunchedEffect(initial.hostVideoEncoders) {
    if (initial.hostVideoEncoders.detected && form.hostVideoEncoders != initial.hostVideoEncoders) {
      form.hostVideoEncoders = initial.hostVideoEncoders
    }
  }
  var showA11yGuideInEditor by remember { mutableStateOf(false) }

  LaunchedEffect(accessibilityEnabled) {
    if (accessibilityEnabled) {
      showA11yGuideInEditor = false
    }
  }

  IosSectionEditorPage(
    title = section.dialogTitle,
    section = section,
    form = form,
    resolutionPresets = resolutionPresets,
    relayPool = relayPool,
    accessibilityEnabled = accessibilityEnabled,
    multiControlEnabled = multiControlEnabled,
    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
    onOpenPoolSettings = onOpenPoolSettings,
    onRequireAuthChangedImmediately = onRequireAuthChangedImmediately,
    onDismissForSubAction = onDismiss,
    onShowA11yGuide = { showA11yGuideInEditor = true },
    onDismiss = onDismiss,
    onSave = onSave,
  )

  if (showA11yGuideInEditor) {
    AccessibilityPermissionGuideDialog(
      onOpenAccessibilitySettings = onOpenAccessibilitySettings,
      onOpenAppDetailsSettings = onOpenAppDetailsSettings,
      onDismiss = { showA11yGuideInEditor = false },
    )
  }
}
