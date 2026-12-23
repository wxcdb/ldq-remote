package com.ldq.rdp.ui.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ldq.rdp.BuildConfig
import com.ldq.rdp.model.ConnectionProfile
import com.ldq.rdp.model.RelayPoolEntry
import com.ldq.rdp.update.AndroidUpdateInfo
import com.ldq.rdp.update.DEFAULT_RELEASE_REPO_URL
import com.ldq.rdp.ui.components.MinimalGlyph
import com.ldq.rdp.ui.components.MinimalTag
import com.ldq.rdp.ui.components.MinimalVectorIcon
import com.ldq.rdp.ui.components.ReleaseNotesMarkdown
import com.ldq.rdp.ui.components.SegmentedControl
import com.ldq.rdp.ui.components.StatusDot
import com.ldq.rdp.ui.components.minimalTextFieldColors
import com.ldq.rdp.tunnel.PairHostResult
import com.ldq.rdp.ui.ios.IosCard
import com.ldq.rdp.ui.ios.IosGroupTitle
import com.ldq.rdp.ui.ios.IosNavBar
import com.ldq.rdp.ui.ios.IosRow
import com.ldq.rdp.ui.ios.IosSeparator
import com.ldq.rdp.ui.theme.AccentOnWhite
import com.ldq.rdp.ui.theme.AccentWhite
import com.ldq.rdp.ui.theme.AppBackground
import com.ldq.rdp.ui.theme.AppThemeMode
import com.ldq.rdp.ui.theme.AppThemePreferences
import com.ldq.rdp.ui.theme.BorderStrong
import com.ldq.rdp.ui.theme.HairlineBorder
import com.ldq.rdp.ui.theme.StatusDanger
import com.ldq.rdp.ui.theme.StatusSuccess
import com.ldq.rdp.ui.theme.StatusWarning
import com.ldq.rdp.ui.theme.SurfaceBase
import com.ldq.rdp.ui.theme.SurfaceElevated
import com.ldq.rdp.ui.theme.TextMuted
import com.ldq.rdp.ui.theme.TextPrimary
import com.ldq.rdp.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ldq.rdp.ui.ios.IosControlModePage
import com.ldq.rdp.ui.ios.IosHostInfoPage
import com.ldq.rdp.ui.ios.IosHostPage
import com.ldq.rdp.ui.ios.IosRelayPoolPage
import com.ldq.rdp.ui.ios.IosMyPairCodePage
import com.ldq.rdp.ui.ios.IosMySettingsPage
import com.ldq.rdp.ui.ios.IosPairPinPage
import com.ldq.rdp.ui.ios.IosPairScanPage
import com.ldq.rdp.ui.ios.IosPermissionPage
import com.ldq.rdp.ui.ios.IosRelayFormPage
import com.ldq.rdp.ui.ios.IosResolutionPage
import com.ldq.rdp.ui.ios.IosRoomKeyPage
import com.ldq.rdp.ui.ios.IosSettingsRoute
import com.ldq.rdp.ui.ios.IosTextSizePage
import com.ldq.rdp.ui.ios.IosThemePage
import com.ldq.rdp.ui.ios.IosUpdatePage
import com.ldq.rdp.ui.ios.LocalHostActions
import com.ldq.rdp.ui.ios.rememberHostActions

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelayPoolChipSelector(
  title: String,
  subtitle: String? = null,
  pool: List<RelayPoolEntry>,
  selectedIds: List<String>,
  onSelectionChange: (List<String>) -> Unit,
  onManagePool: (() -> Unit)? = null,
  emptyHint: String = "暂无全局云节点，请先到底部「云节点」添加",
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge,
          color = TextSecondary,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
          )
        }
      }
      if (onManagePool != null) {
        TextButton(
          onClick = onManagePool,
          contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
        ) {
          Text(
            text = "管理中转节点",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    }

    if (pool.isEmpty()) {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .let { base -> if (onManagePool != null) base.clickable(onClick = onManagePool) else base },
        shape = RoundedCornerShape(9.dp),
        color = SurfaceElevated,
      ) {
        Text(
          text = emptyHint,
          style = MaterialTheme.typography.bodySmall,
          color = TextMuted,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
      }
    } else {
      val enabledSet = selectedIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        pool.forEach { entry ->
          val selected = entry.id in enabledSet
          Surface(
            modifier = Modifier
              .clip(RoundedCornerShape(9.dp))
              .clickable {
                val clean = selectedIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                onSelectionChange(
                  if (selected) clean.filterNot { it == entry.id } else clean + entry.id,
                )
              },
            shape = RoundedCornerShape(9.dp),
            color = if (selected) SurfaceElevated else SurfaceBase,
            border = BorderStroke(1.dp, if (selected) AccentWhite.copy(alpha = 0.65f) else HairlineBorder),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = if (selected) "✓" else "+",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) StatusSuccess else TextMuted,
              )
              Text(
                text = entry.name.ifBlank { entry.addr },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) TextPrimary else TextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}


/**
 * "我的" tab — a thin router over iOS-style pages. Every technical control lives on its own
 * pushed page so the root stays scannable: identity card, host switch, permissions, connection,
 * appearance and about.
 */
@Composable
fun SettingsScreen(
  relayPool: List<RelayPoolEntry>,
  profiles: List<ConnectionProfile>,
  accessibilityEnabled: Boolean,
  multiControlEnabled: Boolean,
  overlayEnabled: Boolean,
  startWithAddRelayDraft: Boolean = false,
  updateInfo: AndroidUpdateInfo? = null,
  updateChecking: Boolean = false,
  updateDownloading: Boolean = false,
  updateProgressPct: Int = 0,
  updateDownloadedBytes: Long = 0L,
  updateTotalBytes: Long = 0L,
  updateError: String? = null,
  hasDownloadedApk: Boolean = false,
  canInstallPackages: Boolean = true,
  updateMirrorPrefix: String = "",
  freeP2PSyncing: Boolean = false,
  freeP2PSyncStatus: String? = null,
  freeP2PSyncIsError: Boolean = false,
  onSyncFreeP2PNodes: () -> Unit = {},
  onDismissFreeP2PSyncStatus: () -> Unit = {},
  onCheckUpdate: () -> Unit = {},
  onDownloadOrInstallUpdate: () -> Unit = {},
  onOpenInstallPermissionSettings: () -> Unit = {},
  onSaveUpdateMirror: (String) -> Result<String> = { Result.success(it) },
  onSavePoolEntry: (RelayPoolEntry) -> Result<Unit>,
  onDeletePoolEntry: (String) -> Result<Unit>,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenAppDetailsSettings: (() -> Unit)? = null,
  onOpenOverlaySettings: () -> Unit,
  onManualAddHost: () -> Unit,
  defaultPairRelayIds: List<String> = emptyList(),
  onDefaultPairRelayIdsChange: (List<String>) -> Unit = {},
  onPairingCompleted: (PairHostResult) -> Unit = {},
  onInboundPaired: () -> Unit = {},
  overlayDiscoveryEnabled: Boolean = true,
  onToggleOverlayDiscovery: (Boolean) -> Unit = {},
  meteredMode: String = "auto",
  onChangeMeteredMode: (String) -> Unit = {},
  scrollToHostOnOpen: Boolean = false,
  onConsumeScrollToHost: () -> Unit = {},
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val appDetailsState = rememberUpdatedState(onOpenAppDetailsSettings)
  val openAppDetails: () -> Unit = {
    val explicit = appDetailsState.value
    if (explicit != null) {
      explicit()
    } else {
      runCatching {
        context.startActivity(
          Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
          )
        )
      }
      Unit
    }
  }
  val hostActions = rememberHostActions(onOpenAppDetailsSettings = openAppDetails)

  val stack = remember { mutableStateListOf<IosSettingsRoute>() }
  val route = stack.lastOrNull() ?: IosSettingsRoute.HOME
  var relayEditingId by remember { mutableStateOf<String?>(null) }
  var consumedDraftStart by remember { mutableStateOf(false) }

  fun push(target: IosSettingsRoute) {
    stack.add(target)
  }

  fun pop() {
    if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
  }

  fun replaceTop(target: IosSettingsRoute) {
    if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
    stack.add(target)
  }

  BackHandler {
    if (stack.isEmpty()) onBack() else pop()
  }

  LaunchedEffect(startWithAddRelayDraft) {
    if (startWithAddRelayDraft && !consumedDraftStart) {
      consumedDraftStart = true
      relayEditingId = null
      if (route != IosSettingsRoute.RELAY_FORM) push(IosSettingsRoute.RELAY_FORM)
    }
  }

  LaunchedEffect(scrollToHostOnOpen) {
    if (scrollToHostOnOpen) onConsumeScrollToHost()
  }

  CompositionLocalProvider(LocalHostActions provides hostActions) {
    when (route) {
      IosSettingsRoute.HOME -> IosMySettingsPage(
        versionName = BuildConfig.VERSION_NAME,
        updateInfo = updateInfo,
        updateChecking = updateChecking,
        onBack = onBack,
        onNavigate = { target -> push(target) },
        onManualAddHost = onManualAddHost,
      )

      IosSettingsRoute.ADD_SCAN -> IosPairScanPage(
        relayPool = relayPool,
        selectedPoolIds = defaultPairRelayIds,
        onBack = ::pop,
        onSwitchToPin = { replaceTop(IosSettingsRoute.ADD_PIN) },
        onPaired = onPairingCompleted,
      )

      IosSettingsRoute.ADD_PIN -> IosPairPinPage(
        relayPool = relayPool,
        defaultSelectedPoolIds = defaultPairRelayIds,
        onOpenPoolSettings = {
          if (relayPool.isEmpty()) {
            relayEditingId = null
            push(IosSettingsRoute.RELAY_FORM)
          } else {
            push(IosSettingsRoute.RELAY)
          }
        },
        onBack = ::pop,
        onSwitchToScan = { replaceTop(IosSettingsRoute.ADD_SCAN) },
        onPaired = onPairingCompleted,
      )

      IosSettingsRoute.ADD_MY_CODE -> IosMyPairCodePage(
        onBack = ::pop,
        onInboundPaired = onInboundPaired,
      )

      IosSettingsRoute.HOST -> IosHostPage(
        onBack = ::pop,
        onOpenPermissions = { push(IosSettingsRoute.PERMISSIONS) },
        onOpenControlMode = { push(IosSettingsRoute.CONTROL_MODE) },
        onOpenResolution = { push(IosSettingsRoute.RESOLUTION) },
        onOpenInfo = { push(IosSettingsRoute.HOST_INFO) },
        onOpenRoomKey = { push(IosSettingsRoute.ROOM_KEY) },
        overlayDiscoveryEnabled = overlayDiscoveryEnabled,
        onToggleOverlayDiscovery = onToggleOverlayDiscovery,
        meteredMode = meteredMode,
        onChangeMeteredMode = onChangeMeteredMode,
      )

      IosSettingsRoute.PERMISSIONS -> IosPermissionPage(
        onBack = ::pop,
        onOpenOverlaySettings = onOpenOverlaySettings,
      )

      IosSettingsRoute.CONTROL_MODE -> IosControlModePage(onBack = ::pop)

      IosSettingsRoute.RESOLUTION -> IosResolutionPage(onBack = ::pop)

      IosSettingsRoute.HOST_INFO -> IosHostInfoPage(onBack = ::pop)

      IosSettingsRoute.ROOM_KEY -> IosRoomKeyPage(onBack = ::pop)

      IosSettingsRoute.RELAY -> IosRelayPoolPage(
        title = "中转服务器",
        entries = relayPool,
        enabledIds = defaultPairRelayIds,
        syncing = freeP2PSyncing,
        syncingStatus = freeP2PSyncStatus,
        syncingIsError = freeP2PSyncIsError,
        onBack = ::pop,
        onToggle = { next -> onDefaultPairRelayIdsChange(next) },
        onAdd = {
          relayEditingId = null
          push(IosSettingsRoute.RELAY_FORM)
        },
        onEdit = { entry ->
          relayEditingId = entry.id
          push(IosSettingsRoute.RELAY_FORM)
        },
        onDelete = { id -> onDeletePoolEntry(id) },
        onSyncFreeNodes = onSyncFreeP2PNodes,
        onDismissStatus = onDismissFreeP2PSyncStatus,
      )

      IosSettingsRoute.RELAY_FORM -> IosRelayFormPage(
        initial = relayPool.firstOrNull { it.id == relayEditingId },
        onBack = ::pop,
        onSave = onSavePoolEntry,
        onDelete = { id ->
          onDeletePoolEntry(id)
          Unit
        },
      )

      IosSettingsRoute.THEME -> IosThemePage(onBack = ::pop)

      IosSettingsRoute.TEXT_SIZE -> IosTextSizePage(onBack = ::pop)

      IosSettingsRoute.UPDATE -> IosUpdatePage(
        versionName = BuildConfig.VERSION_NAME,
        updateInfo = updateInfo,
        updateChecking = updateChecking,
        updateDownloading = updateDownloading,
        updateProgressPct = updateProgressPct,
        updateDownloadedBytes = updateDownloadedBytes,
        updateTotalBytes = updateTotalBytes,
        updateError = updateError,
        hasDownloadedApk = hasDownloadedApk,
        canInstallPackages = canInstallPackages,
        mirrorPrefix = updateMirrorPrefix,
        onBack = ::pop,
        onCheckUpdate = onCheckUpdate,
        onDownloadOrInstall = onDownloadOrInstallUpdate,
        onOpenInstallPermission = onOpenInstallPermissionSettings,
        onSaveMirror = onSaveUpdateMirror,
      )
    }
  }
}
