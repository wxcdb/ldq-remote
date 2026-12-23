package com.ldq.rdp.ui.session

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ldq.rdp.model.FileConflictPolicy
import com.ldq.rdp.model.FileEntryItem
import com.ldq.rdp.model.FileListResult
import com.ldq.rdp.model.FilePermissionDeniedException
import com.ldq.rdp.model.FileRootItem
import com.ldq.rdp.model.FileRootsResult
import com.ldq.rdp.model.FileTransferTaskItem
import com.ldq.rdp.model.FileTransferUnsupportedException
import com.ldq.rdp.tunnel.TunnelClientManager
import com.ldq.rdp.ui.components.MinimalGlyph
import com.ldq.rdp.ui.components.MinimalVectorIcon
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class FilePaneSide(val label: String) {
  LOCAL("本机 (Android)"),
  REMOTE("远控主机"),
}

private data class ActiveDragPayload(
  val sourceSide: FilePaneSide,
  val paths: List<String>,
  val displayLabel: String,
  val currentRootPos: Offset,
  val totalDelta: Offset,
  val targetSide: FilePaneSide?,
  val targetDir: String,
  val targetLabel: String,
)

private sealed class FileModalDialog {
  data class Mkdir(val side: FilePaneSide, val parentPath: String) : FileModalDialog()
  data class Rename(val side: FilePaneSide, val entry: FileEntryItem) : FileModalDialog()
  data class DeleteConfirm(val side: FilePaneSide, val entries: List<FileEntryItem>) : FileModalDialog()
}

internal data class BreadcrumbSegment(
  val label: String,
  val fullPath: String,
)

private enum class PaneActionGlyph {
  SEARCH,
  PARENT_UP,
  NEW_FOLDER,
  REFRESH,
  SELECT_ALL,
  MORE_VERT,
  SLIDERS,
  CLOSE,
  RENAME,
  DELETE,
  UPLOAD,
  DOWNLOAD,
}

@Composable
internal fun FileTransferScreen(
  hostName: String,
  tunnelHandle: Long,
  overlayRegistry: OverlayBoundsRegistry? = null,
  onBeforeExternalActivity: () -> Unit = {},
  onClose: () -> Unit,
  closeButtonLabel: String = "返回桌面",
  confirmCloseWhileActive: Boolean = false,
  tunnelConnecting: Boolean = false,
  tunnelRouteBadge: String = "",
  tunnelConnectError: String? = null,
  onRetryTunnelConnect: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val coroutineScope = rememberCoroutineScope()
  val tunnelManager = remember { TunnelClientManager() }

  var hasAllFilesPermission by remember {
    mutableStateOf(FileTransferLocalRepository.hasAllFilesPermission(context))
  }
  var showHidden by rememberSaveable { mutableStateOf(false) }
  var conflictPolicy by rememberSaveable { mutableStateOf(FileConflictPolicy.RENAME) }
  var phoneActiveSide by rememberSaveable { mutableStateOf(FilePaneSide.LOCAL) }
  var queueExpanded by rememberSaveable { mutableStateOf(false) }

  var localRoots by remember { mutableStateOf(FileRootsResult(os = "android", pathSep = "/")) }
  var localPath by rememberSaveable { mutableStateOf("") }
  var localList by remember { mutableStateOf(FileListResult(pathSep = "/")) }
  var localSearch by rememberSaveable { mutableStateOf("") }
  var localSelected by remember { mutableStateOf<Set<String>>(emptySet()) }
  var localLoading by remember { mutableStateOf(false) }
  var localError by remember { mutableStateOf<String?>(null) }

  var remoteRoots by remember { mutableStateOf(FileRootsResult(os = "windows", pathSep = "\\")) }
  var remotePath by rememberSaveable { mutableStateOf("") }
  var remoteList by remember { mutableStateOf(FileListResult(pathSep = "\\")) }
  var remoteSearch by remember { mutableStateOf("") }
  var remoteSelected by remember { mutableStateOf<Set<String>>(emptySet()) }
  var remoteLoading by remember { mutableStateOf(false) }
  var remoteError by remember { mutableStateOf<String?>(null) }
  var remoteUnsupportedMsg by remember { mutableStateOf<String?>(null) }

  var tasks by remember { mutableStateOf<List<FileTransferTaskItem>>(emptyList()) }
  val completedTaskIds = remember { mutableSetOf<String>() }
  var statusBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
  var modalDialog by remember { mutableStateOf<FileModalDialog?>(null) }
  var confirmCloseDialog by remember { mutableStateOf(false) }
  var refreshSeq by remember { mutableIntStateOf(0) }

  fun requestClose() {
    if (confirmCloseWhileActive && tasks.any { it.isActive }) {
      confirmCloseDialog = true
    } else {
      onClose()
    }
  }

  // Root-coordinate bounds for cross-pane drag-and-drop
  var screenRootOffset by remember { mutableStateOf(Offset.Zero) }
  var localPaneBounds by remember { mutableStateOf<Rect?>(null) }
  var remotePaneBounds by remember { mutableStateOf<Rect?>(null) }
  val localFolderTargets = remember { mutableStateMapOf<String, Pair<Rect, FileEntryItem>>() }
  val remoteFolderTargets = remember { mutableStateMapOf<String, Pair<Rect, FileEntryItem>>() }
  var activeDrag by remember { mutableStateOf<ActiveDragPayload?>(null) }

  fun showBanner(message: String, isError: Boolean = false) {
    statusBanner = message to isError
  }

  fun refreshLocal(targetPath: String? = null) {
    coroutineScope.launch {
      localLoading = true
      localError = null
      val res = withContext(Dispatchers.IO) {
        runCatching {
          val roots = FileTransferLocalRepository.loadRoots(context)
          val resolved = (targetPath ?: localPath).ifBlank {
            roots.homeDir.ifBlank { roots.roots.firstOrNull()?.path.orEmpty() }
          }
          val list = if (resolved.isNotBlank()) {
            FileTransferLocalRepository.listDir(context, resolved, showHidden)
          } else {
            FileListResult(pathSep = "/")
          }
          roots to list
        }
      }
      res.onSuccess { (roots, list) ->
        hasAllFilesPermission = !roots.permissionDenied
        localRoots = roots
        localList = list
        if (list.currentPath.isNotBlank()) {
          localPath = list.currentPath
        }
        val visibleSet = list.entries.mapTo(HashSet()) { it.path }
        localSelected = localSelected.filterTo(HashSet()) { it in visibleSet }
      }.onFailure { err ->
        localError = err.message ?: "读取本机目录失败"
      }
      localLoading = false
    }
  }

  fun refreshRemote(targetPath: String? = null) {
    if (tunnelHandle <= 0L) {
      remoteError = if (tunnelConnecting) null else (tunnelConnectError ?: "P2P/中继隧道尚未就绪")
      return
    }
    coroutineScope.launch {
      remoteLoading = true
      remoteError = null
      remoteUnsupportedMsg = null
      val res = withContext(Dispatchers.IO) {
        val rootsRes = if (remoteRoots.roots.isEmpty() || targetPath == null) {
          tunnelManager.fileRoots(tunnelHandle)
        } else {
          Result.success(remoteRoots)
        }
        rootsRes.mapCatching { roots ->
          val resolved = (targetPath ?: remotePath).ifBlank {
            roots.defaultDropDir.ifBlank { roots.homeDir.ifBlank { roots.roots.firstOrNull()?.path.orEmpty() } }
          }
          val list = if (resolved.isNotBlank()) {
            tunnelManager.fileList(tunnelHandle, resolved, showHidden).getOrThrow()
          } else {
            FileListResult(pathSep = roots.pathSep)
          }
          roots to list
        }
      }
      res.onSuccess { (roots, list) ->
        remoteRoots = roots
        remoteList = list
        if (list.currentPath.isNotBlank()) {
          remotePath = list.currentPath
        }
        val visibleSet = list.entries.mapTo(HashSet()) { it.path }
        remoteSelected = remoteSelected.filterTo(HashSet()) { it in visibleSet }
      }.onFailure { err ->
        when (err) {
          is FileTransferUnsupportedException -> {
            remoteUnsupportedMsg = err.message ?: "被控端版本较旧，不支持文件传输"
            remoteError = remoteUnsupportedMsg
          }
          is FilePermissionDeniedException -> {
            remoteError = err.message ?: err.hint
          }
          else -> {
            remoteError = err.message ?: "读取远端目录失败"
          }
        }
      }
      remoteLoading = false
    }
  }

  suspend fun syncTransfersOnce(triggerMediaScanAndRefresh: Boolean) {
    if (tunnelHandle <= 0L) return
    val result = withContext(Dispatchers.IO) { tunnelManager.fileListTransfers(tunnelHandle) }
    result.onSuccess { latest ->
      var anyCompleted = false
      var anyDownloadCompleted = false
      val completedDownloadPaths = ArrayList<String>()
      latest.forEach { task ->
        if (task.isCompleted) {
          if (completedTaskIds.add(task.id)) {
            anyCompleted = true
            if (task.direction == "download") {
              anyDownloadCompleted = true
              completedDownloadPaths.addAll(task.finishedPaths)
            }
          }
        } else {
          completedTaskIds.remove(task.id)
        }
      }
      if (completedDownloadPaths.isNotEmpty()) {
        withContext(Dispatchers.IO) {
          FileTransferLocalRepository.scanDownloadedFiles(context, completedDownloadPaths)
        }
      }
      tasks = latest
      if (triggerMediaScanAndRefresh && anyCompleted) {
        if (anyDownloadCompleted) refreshLocal() else refreshRemote()
      }
    }
  }

  fun startTransfer(
    sourceSide: FilePaneSide,
    sourcePaths: List<String>,
    destDir: String,
    destLabel: String,
  ) {
    val cleanPaths = sourcePaths.filter { it.isNotBlank() }.distinct()
    if (cleanPaths.isEmpty()) return
    val resolvedDest = destDir.ifBlank {
      if (sourceSide == FilePaneSide.LOCAL) {
        remotePath.ifBlank { remoteRoots.defaultDropDir.ifBlank { remoteRoots.homeDir } }
      } else {
        localPath.ifBlank { localRoots.defaultDropDir.ifBlank { localRoots.homeDir } }
      }
    }
    if (resolvedDest.isBlank()) {
      showBanner("请先在目标面板打开一个有效目录", isError = true)
      return
    }
    if (tunnelHandle <= 0L) {
      showBanner("隧道尚未连接，无法传输文件", isError = true)
      return
    }
    coroutineScope.launch {
      val opResult = withContext(Dispatchers.IO) {
        if (sourceSide == FilePaneSide.LOCAL) {
          tunnelManager.fileStartUpload(
            handle = tunnelHandle,
            paths = cleanPaths,
            destDir = resolvedDest,
            conflictPolicy = conflictPolicy,
            peerName = hostName,
          )
        } else {
          tunnelManager.fileStartDownload(
            handle = tunnelHandle,
            paths = cleanPaths,
            destDir = resolvedDest,
            conflictPolicy = conflictPolicy,
            peerName = hostName,
          )
        }
      }
      opResult.onSuccess { task ->
        val actionWord = if (sourceSide == FilePaneSide.LOCAL) "上传" else "下载"
        queueExpanded = true
        if (sourceSide == FilePaneSide.LOCAL) {
          localSelected = emptySet()
        } else {
          remoteSelected = emptySet()
        }
        showBanner("已开始${actionWord} ${cleanPaths.size} 项 → $destLabel")
        syncTransfersOnce(triggerMediaScanAndRefresh = true)
      }.onFailure { err ->
        val msg = err.message ?: "启动传输失败"
        showBanner(msg, isError = true)
        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
      }
    }
  }

  val legacyPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { _ ->
    hasAllFilesPermission = FileTransferLocalRepository.hasAllFilesPermission(context)
    refreshLocal()
  }

  val systemFilePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenMultipleDocuments(),
  ) { uris: List<Uri> ->
    if (uris.isEmpty()) return@rememberLauncherForActivityResult
    val targetRemoteDir = remotePath.ifBlank {
      remoteRoots.defaultDropDir.ifBlank { remoteRoots.homeDir }
    }
    if (targetRemoteDir.isBlank()) {
      showBanner("远端目标目录尚未就绪，请稍后重试", isError = true)
      return@rememberLauncherForActivityResult
    }
    coroutineScope.launch {
      showBanner("正在准备上传 ${uris.size} 个本地文件...")
      val stagedRes = withContext(Dispatchers.IO) {
        runCatching { FileTransferLocalRepository.stageContentUris(context, uris) }
      }
      stagedRes.onSuccess { stagedPaths ->
        startTransfer(
          sourceSide = FilePaneSide.LOCAL,
          sourcePaths = stagedPaths,
          destDir = targetRemoteDir,
          destLabel = targetRemoteDir,
        )
      }.onFailure { err ->
        showBanner(err.message ?: "读取所选文件失败", isError = true)
      }
    }
  }

  fun requestAllFilesAccess() {
    onBeforeExternalActivity()
    if (FileTransferLocalRepository.needsLegacyRuntimePermissions()) {
      legacyPermissionLauncher.launch(
        arrayOf(
          Manifest.permission.READ_EXTERNAL_STORAGE,
          Manifest.permission.WRITE_EXTERNAL_STORAGE,
        ),
      )
      return
    }
    val intent = FileTransferLocalRepository.buildAllFilesSettingsIntent(context).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }.onFailure { err ->
      showBanner("无法打开系统存储权限页面: ${err.message}", isError = true)
    }
  }

  fun openSystemPickerUpload() {
    onBeforeExternalActivity()
    runCatching {
      systemFilePickerLauncher.launch(arrayOf("*/*"))
    }.onFailure { err ->
      showBanner("无法打开系统文件选择器: ${err.message}", isError = true)
    }
  }

  // Refresh permission and local listing automatically when user returns from Settings
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        val latestPerm = FileTransferLocalRepository.hasAllFilesPermission(context)
        if (latestPerm != hasAllFilesPermission) {
          hasAllFilesPermission = latestPerm
          refreshLocal()
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(tunnelHandle, showHidden, refreshSeq) {
    refreshLocal()
    if (tunnelHandle > 0L) {
      refreshRemote()
      syncTransfersOnce(triggerMediaScanAndRefresh = false)
    } else {
      remoteError = if (tunnelConnecting) null else (tunnelConnectError ?: remoteError)
    }
  }

  LaunchedEffect(tunnelHandle) {
    if (tunnelHandle <= 0L) return@LaunchedEffect
    while (true) {
      val hasActive = tasks.any { it.isActive }
      delay(if (hasActive) 500L else if (queueExpanded) 1800L else 3500L)
      syncTransfersOnce(triggerMediaScanAndRefresh = true)
    }
  }

  LaunchedEffect(statusBanner) {
    if (statusBanner != null) {
      delay(4000L)
      statusBanner = null
    }
  }

  BackHandler(enabled = true) {
    when {
      confirmCloseDialog -> confirmCloseDialog = false
      modalDialog != null -> modalDialog = null
      activeDrag != null -> activeDrag = null
      localSelected.isNotEmpty() || remoteSelected.isNotEmpty() -> {
        localSelected = emptySet()
        remoteSelected = emptySet()
      }
      queueExpanded -> queueExpanded = false
      else -> requestClose()
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .let { base ->
        if (overlayRegistry != null) {
          base.registerBlockingOverlay(overlayRegistry, "file_transfer_screen")
        } else {
          base
        }
      }
      .background(AppBackground)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = {},
      )
      .safeDrawingPadding()
      .onGloballyPositioned { coords ->
        screenRootOffset = coords.boundsInRoot().topLeft
      },
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val isLandscapeLayout = maxWidth > maxHeight
      // 双栏判定不依赖单一 dp 阈值：系统"显示大小/字体大小"放大（或高 dpi 小屏机）会把横屏
      // 可用宽度压到 700dp 以下，旧阈值 700dp 会让横屏退回单栏。这里宽屏(平板/折叠屏)用
      // 600dp 兜底，横屏机只要仍有 480dp 可用宽度即双栏。
      val isDualPane = maxWidth >= 600.dp || (isLandscapeLayout && maxWidth >= 480.dp)
      val isCompactHeight = maxHeight < 500.dp
      val isCompactWidth = maxWidth < 600.dp

      LaunchedEffect(isDualPane) {
        if (!isDualPane) {
          localFolderTargets.clear()
          remoteFolderTargets.clear()
        }
      }

      Column(modifier = Modifier.fillMaxSize()) {
        val headerSubtitle: Pair<String, Color>? = when {
          tunnelHandle <= 0L && tunnelConnecting -> "通道连接中..." to StatusWarning
          tunnelHandle <= 0L && !tunnelConnectError.isNullOrBlank() -> "未连接" to StatusDanger
          tunnelHandle > 0L && tunnelRouteBadge.isNotBlank() -> "已连接 · $tunnelRouteBadge" to StatusSuccess
          else -> null
        }
        // Top header bar
        FileTransferHeaderBar(
          hostName = hostName,
          closeButtonLabel = closeButtonLabel,
          connectionStatus = headerSubtitle,
          conflictPolicy = conflictPolicy,
          showHidden = showHidden,
          compactHeight = isCompactHeight,
          compactWidth = isCompactWidth,
          onSelectConflictPolicy = { next ->
            conflictPolicy = next
            showBanner("冲突策略已切换为：${next.label}")
          },
          onSetShowHidden = { showHidden = it },
          onSystemPickerUpload = ::openSystemPickerUpload,
          onRefreshAll = {
            if (tunnelHandle <= 0L && onRetryTunnelConnect != null) {
              onRetryTunnelConnect()
            } else {
              refreshSeq++
            }
          },
          onClose = ::requestClose,
        )

        // Permission or status banners
        if (!hasAllFilesPermission || remoteList.permissionDenied || remoteRoots.permissionDenied) {
          PermissionGuidanceBanner(
            localMissing = !hasAllFilesPermission,
            localHint = localRoots.permissionHint,
            remoteHint = remoteList.permissionHint.ifBlank { remoteRoots.permissionHint },
            compact = isCompactHeight,
            onGrantLocal = ::requestAllFilesAccess,
            onSystemPickerUpload = ::openSystemPickerUpload,
          )
        }

        AnimatedVisibility(visible = statusBanner != null) {
          statusBanner?.let { (msg, isError) ->
            Surface(
              color = if (isError) StatusDanger.copy(alpha = 0.10f) else SurfaceBase,
              border = BorderStroke(0.5.dp, if (isError) StatusDanger.copy(alpha = 0.40f) else HairlineBorder),
              shadowElevation = 6.dp,
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (isCompactHeight) 3.dp else 6.dp),
              shape = RoundedCornerShape(14.dp),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(start = 14.dp, end = 8.dp, top = if (isCompactHeight) 8.dp else 10.dp, bottom = if (isCompactHeight) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isError) StatusDanger else StatusSuccess),
                )
                Text(
                  text = msg,
                  color = if (isError) StatusDanger else TextPrimary,
                  fontSize = if (isCompactHeight) 11.sp else 12.sp,
                  modifier = Modifier.weight(1f),
                )
                Box(
                  modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .clickable { statusBanner = null },
                  contentAlignment = Alignment.Center,
                ) {
                  PaneActionVectorIcon(glyph = PaneActionGlyph.CLOSE, tint = TextMuted, modifier = Modifier.size(9.dp))
                }
              }
            }
          }
        }

        // Main explorer body (dual-pane on tablet/landscape phones, segmented tabbed on portrait phones)
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        ) {
          if (isDualPane) {
            Row(
              modifier = Modifier
                .fillMaxSize()
                .padding(
                  horizontal = if (isCompactHeight) 8.dp else 12.dp,
                  vertical = if (isCompactHeight) 4.dp else 8.dp,
                ),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              FileExplorerPane(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .onGloballyPositioned { coords -> localPaneBounds = coords.boundsInRoot() },
                side = FilePaneSide.LOCAL,
                paneTitle = "本机 (Android)",
                targetHint = null,
                roots = localRoots,
                currentPath = localPath,
                listResult = localList,
                searchQuery = localSearch,
                selectedPaths = localSelected,
                loading = localLoading,
                compactHeight = isCompactHeight,
                isDragTargetHighlighted = activeDrag?.sourceSide == FilePaneSide.REMOTE && activeDrag?.targetSide == FilePaneSide.LOCAL,
                hoveredFolderPath = if (activeDrag?.sourceSide == FilePaneSide.REMOTE) activeDrag?.targetDir else null,
                dropBannerText = if (activeDrag?.sourceSide == FilePaneSide.REMOTE && activeDrag?.targetSide == FilePaneSide.LOCAL) {
                  "松手即可下载到：${activeDrag?.targetLabel}"
                } else {
                  null
                },
                errorText = localError,
                sendButtonLabel = "上传 →",
                rowTransferLabel = "上传到远端",
                onSearchChange = { localSearch = it },
                onNavigate = { target -> refreshLocal(target) },
                onRefresh = { refreshLocal() },
                onToggleSelectAll = { visibleEntries ->
                  val selectable = visibleEntries.filter { !it.isDrive }.map { it.path }.toSet()
                  localSelected = if (localSelected.containsAll(selectable) && selectable.isNotEmpty()) {
                    emptySet()
                  } else {
                    selectable
                  }
                },
                onClearSelection = { localSelected = emptySet() },
                onToggleEntrySelect = { entry ->
                  if (!entry.isDrive) {
                    localSelected = if (entry.path in localSelected) {
                      localSelected - entry.path
                    } else {
                      localSelected + entry.path
                    }
                  }
                },
                onOpenMkdir = {
                  if (localPath.isNotBlank()) {
                    modalDialog = FileModalDialog.Mkdir(FilePaneSide.LOCAL, localPath)
                  }
                },
                onOpenRename = { entry -> modalDialog = FileModalDialog.Rename(FilePaneSide.LOCAL, entry) },
                onOpenDelete = { entries -> modalDialog = FileModalDialog.DeleteConfirm(FilePaneSide.LOCAL, entries) },
                onSendPaths = { paths ->
                  startTransfer(
                    sourceSide = FilePaneSide.LOCAL,
                    sourcePaths = paths,
                    destDir = remotePath.ifBlank { remoteRoots.defaultDropDir },
                    destLabel = remotePath.ifBlank { "远端默认目录" },
                  )
                },
                onRegisterFolderBounds = { path, bounds, entry ->
                  if (bounds == null || entry == null) {
                    localFolderTargets.remove(path)
                  } else {
                    localFolderTargets[path] = bounds to entry
                  }
                },
                onStartCrossPaneDrag = { entry, startRootPos ->
                  val pathsToDrag = if (entry.path in localSelected) {
                    localSelected.toList()
                  } else {
                    listOf(entry.path)
                  }
                  val label = if (pathsToDrag.size > 1) "${entry.name} 等 ${pathsToDrag.size} 项" else entry.name
                  activeDrag = ActiveDragPayload(
                    sourceSide = FilePaneSide.LOCAL,
                    paths = pathsToDrag,
                    displayLabel = label,
                    currentRootPos = startRootPos,
                    totalDelta = Offset.Zero,
                    targetSide = null,
                    targetDir = "",
                    targetLabel = "",
                  )
                },
                onUpdateCrossPaneDrag = { delta ->
                  val cur = activeDrag ?: return@FileExplorerPane
                  val nextPos = cur.currentRootPos + delta
                  val nextTotal = cur.totalDelta + delta
                  val inRemote = remotePaneBounds?.contains(nextPos) == true
                  val hoveredFolder = if (inRemote) {
                    remoteFolderTargets.values.firstOrNull { (rect, _) -> rect.contains(nextPos) }?.second
                  } else {
                    null
                  }
                  val targetDir = when {
                    hoveredFolder != null -> hoveredFolder.path
                    inRemote -> remotePath.ifBlank { remoteRoots.defaultDropDir.ifBlank { remoteRoots.homeDir } }
                    else -> ""
                  }
                  val targetLabel = when {
                    hoveredFolder != null -> "文件夹「${hoveredFolder.name}」"
                    inRemote -> remotePath.ifBlank { "远端当前目录" }
                    else -> ""
                  }
                  activeDrag = cur.copy(
                    currentRootPos = nextPos,
                    totalDelta = nextTotal,
                    targetSide = if (inRemote && targetDir.isNotBlank()) FilePaneSide.REMOTE else null,
                    targetDir = targetDir,
                    targetLabel = targetLabel,
                  )
                },
                onFinishCrossPaneDrag = { tappedEntry ->
                  val cur = activeDrag
                  activeDrag = null
                  if (cur != null && cur.targetSide == FilePaneSide.REMOTE && cur.targetDir.isNotBlank()) {
                    startTransfer(
                      sourceSide = FilePaneSide.LOCAL,
                      sourcePaths = cur.paths,
                      destDir = cur.targetDir,
                      destLabel = cur.targetLabel,
                    )
                  } else if (cur != null && cur.totalDelta.getDistance() < 28f && !tappedEntry.isDrive) {
                    localSelected = if (tappedEntry.path in localSelected) {
                      localSelected - tappedEntry.path
                    } else {
                      localSelected + tappedEntry.path
                    }
                  }
                },
                onCancelCrossPaneDrag = { activeDrag = null },
              )

              FileExplorerPane(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .onGloballyPositioned { coords -> remotePaneBounds = coords.boundsInRoot() },
                side = FilePaneSide.REMOTE,
                paneTitle = "远控主机 ($hostName)",
                targetHint = null,
                roots = remoteRoots,
                currentPath = remotePath,
                listResult = remoteList,
                searchQuery = remoteSearch,
                selectedPaths = remoteSelected,
                loading = if (tunnelHandle <= 0L) tunnelConnecting else remoteLoading,
                compactHeight = isCompactHeight,
                loadingLabel = if (tunnelHandle <= 0L && tunnelConnecting) {
                  "正在连接 ${hostName}（P2P / 中继通道）..."
                } else {
                  "正在加载目录..."
                },
                errorText = if (tunnelHandle <= 0L) {
                  if (tunnelConnecting) null else (tunnelConnectError ?: "P2P/中继隧道尚未就绪")
                } else {
                  remoteError
                },
                isDragTargetHighlighted = activeDrag?.sourceSide == FilePaneSide.LOCAL && activeDrag?.targetSide == FilePaneSide.REMOTE,
                hoveredFolderPath = if (activeDrag?.sourceSide == FilePaneSide.LOCAL) activeDrag?.targetDir else null,
                dropBannerText = if (activeDrag?.sourceSide == FilePaneSide.LOCAL && activeDrag?.targetSide == FilePaneSide.REMOTE) {
                  "松手即可上传到：${activeDrag?.targetLabel}"
                } else {
                  null
                },
                sendButtonLabel = "← 下载",
                rowTransferLabel = "下载到本机",
                onSearchChange = { remoteSearch = it },
                onNavigate = { target -> refreshRemote(target) },
                onRefresh = {
                  if (tunnelHandle <= 0L && onRetryTunnelConnect != null) {
                    onRetryTunnelConnect()
                  } else {
                    refreshRemote()
                  }
                },
                onToggleSelectAll = { visibleEntries ->
                  val selectable = visibleEntries.filter { !it.isDrive }.map { it.path }.toSet()
                  remoteSelected = if (remoteSelected.containsAll(selectable) && selectable.isNotEmpty()) {
                    emptySet()
                  } else {
                    selectable
                  }
                },
                onClearSelection = { remoteSelected = emptySet() },
                onToggleEntrySelect = { entry ->
                  if (!entry.isDrive) {
                    remoteSelected = if (entry.path in remoteSelected) {
                      remoteSelected - entry.path
                    } else {
                      remoteSelected + entry.path
                    }
                  }
                },
                onOpenMkdir = {
                  if (remotePath.isNotBlank()) {
                    modalDialog = FileModalDialog.Mkdir(FilePaneSide.REMOTE, remotePath)
                  }
                },
                onOpenRename = { entry -> modalDialog = FileModalDialog.Rename(FilePaneSide.REMOTE, entry) },
                onOpenDelete = { entries -> modalDialog = FileModalDialog.DeleteConfirm(FilePaneSide.REMOTE, entries) },
                onSendPaths = { paths ->
                  startTransfer(
                    sourceSide = FilePaneSide.REMOTE,
                    sourcePaths = paths,
                    destDir = localPath.ifBlank { localRoots.defaultDropDir },
                    destLabel = localPath.ifBlank { "本机下载目录" },
                  )
                },
                onRegisterFolderBounds = { path, bounds, entry ->
                  if (bounds == null || entry == null) {
                    remoteFolderTargets.remove(path)
                  } else {
                    remoteFolderTargets[path] = bounds to entry
                  }
                },
                onStartCrossPaneDrag = { entry, startRootPos ->
                  val pathsToDrag = if (entry.path in remoteSelected) {
                    remoteSelected.toList()
                  } else {
                    listOf(entry.path)
                  }
                  val label = if (pathsToDrag.size > 1) "${entry.name} 等 ${pathsToDrag.size} 项" else entry.name
                  activeDrag = ActiveDragPayload(
                    sourceSide = FilePaneSide.REMOTE,
                    paths = pathsToDrag,
                    displayLabel = label,
                    currentRootPos = startRootPos,
                    totalDelta = Offset.Zero,
                    targetSide = null,
                    targetDir = "",
                    targetLabel = "",
                  )
                },
                onUpdateCrossPaneDrag = { delta ->
                  val cur = activeDrag ?: return@FileExplorerPane
                  val nextPos = cur.currentRootPos + delta
                  val nextTotal = cur.totalDelta + delta
                  val inLocal = localPaneBounds?.contains(nextPos) == true
                  val hoveredFolder = if (inLocal) {
                    localFolderTargets.values.firstOrNull { (rect, _) -> rect.contains(nextPos) }?.second
                  } else {
                    null
                  }
                  val targetDir = when {
                    hoveredFolder != null -> hoveredFolder.path
                    inLocal -> localPath.ifBlank { localRoots.defaultDropDir.ifBlank { localRoots.homeDir } }
                    else -> ""
                  }
                  val targetLabel = when {
                    hoveredFolder != null -> "文件夹「${hoveredFolder.name}」"
                    inLocal -> localPath.ifBlank { "本机当前目录" }
                    else -> ""
                  }
                  activeDrag = cur.copy(
                    currentRootPos = nextPos,
                    totalDelta = nextTotal,
                    targetSide = if (inLocal && targetDir.isNotBlank()) FilePaneSide.LOCAL else null,
                    targetDir = targetDir,
                    targetLabel = targetLabel,
                  )
                },
                onFinishCrossPaneDrag = { tappedEntry ->
                  val cur = activeDrag
                  activeDrag = null
                  if (cur != null && cur.targetSide == FilePaneSide.LOCAL && cur.targetDir.isNotBlank()) {
                    startTransfer(
                      sourceSide = FilePaneSide.REMOTE,
                      sourcePaths = cur.paths,
                      destDir = cur.targetDir,
                      destLabel = cur.targetLabel,
                    )
                  } else if (cur != null && cur.totalDelta.getDistance() < 28f && !tappedEntry.isDrive) {
                    remoteSelected = if (tappedEntry.path in remoteSelected) {
                      remoteSelected - tappedEntry.path
                    } else {
                      remoteSelected + tappedEntry.path
                    }
                  }
                },
                onCancelCrossPaneDrag = { activeDrag = null },
              )
            }
          } else {
            // Compact single-pane layout for portrait phones
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                color = SurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                  horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  CompactSideTabButton(
                    title = "本机 (Android)",
                    selected = phoneActiveSide == FilePaneSide.LOCAL,
                    badgeCount = localSelected.size,
                    modifier = Modifier.weight(1f),
                    onClick = { phoneActiveSide = FilePaneSide.LOCAL },
                  )
                  CompactSideTabButton(
                    title = "远控主机 ($hostName)",
                    selected = phoneActiveSide == FilePaneSide.REMOTE,
                    badgeCount = remoteSelected.size,
                    modifier = Modifier.weight(1f),
                    onClick = { phoneActiveSide = FilePaneSide.REMOTE },
                  )
                }
              }

              if (phoneActiveSide == FilePaneSide.LOCAL) {
                FileExplorerPane(
                  modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                  side = FilePaneSide.LOCAL,
                  paneTitle = "本机文件",
                  targetHint = "上传目标：${remotePath.ifBlank { remoteRoots.defaultDropDir.ifBlank { "未就绪" } }}",
                  roots = localRoots,
                  currentPath = localPath,
                  listResult = localList,
                  searchQuery = localSearch,
                  selectedPaths = localSelected,
                  loading = localLoading,
                  compactHeight = isCompactHeight,
                  errorText = localError,
                  isDragTargetHighlighted = false,
                  hoveredFolderPath = null,
                  dropBannerText = null,
                  sendButtonLabel = "上传 →",
                  rowTransferLabel = "上传到远端",
                  onSearchChange = { localSearch = it },
                  onNavigate = { target -> refreshLocal(target) },
                  onRefresh = { refreshLocal() },
                  onToggleSelectAll = { visibleEntries ->
                    val selectable = visibleEntries.filter { !it.isDrive }.map { it.path }.toSet()
                    localSelected = if (localSelected.containsAll(selectable) && selectable.isNotEmpty()) {
                      emptySet()
                    } else {
                      selectable
                    }
                  },
                  onClearSelection = { localSelected = emptySet() },
                  onToggleEntrySelect = { entry ->
                    if (!entry.isDrive) {
                      localSelected = if (entry.path in localSelected) {
                        localSelected - entry.path
                      } else {
                        localSelected + entry.path
                      }
                    }
                  },
                  onOpenMkdir = {
                    if (localPath.isNotBlank()) {
                      modalDialog = FileModalDialog.Mkdir(FilePaneSide.LOCAL, localPath)
                    }
                  },
                  onOpenRename = { entry -> modalDialog = FileModalDialog.Rename(FilePaneSide.LOCAL, entry) },
                  onOpenDelete = { entries -> modalDialog = FileModalDialog.DeleteConfirm(FilePaneSide.LOCAL, entries) },
                  onSendPaths = { paths ->
                    startTransfer(
                      sourceSide = FilePaneSide.LOCAL,
                      sourcePaths = paths,
                      destDir = remotePath.ifBlank { remoteRoots.defaultDropDir },
                      destLabel = remotePath.ifBlank { "远端默认目录" },
                    )
                  },
                  onRegisterFolderBounds = { _, _, _ -> },
                  onStartCrossPaneDrag = null,
                  onUpdateCrossPaneDrag = null,
                  onFinishCrossPaneDrag = null,
                  onCancelCrossPaneDrag = null,
                )
              } else {
                FileExplorerPane(
                  modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                  side = FilePaneSide.REMOTE,
                  paneTitle = "远端 ($hostName)",
                  targetHint = "下载保存：${localPath.ifBlank { localRoots.defaultDropDir.ifBlank { "本机下载目录" } }}",
                  roots = remoteRoots,
                  currentPath = remotePath,
                  listResult = remoteList,
                  searchQuery = remoteSearch,
                  selectedPaths = remoteSelected,
                  loading = if (tunnelHandle <= 0L) tunnelConnecting else remoteLoading,
                  compactHeight = isCompactHeight,
                  loadingLabel = if (tunnelHandle <= 0L && tunnelConnecting) {
                    "正在连接 ${hostName}（P2P / 中继通道）..."
                  } else {
                    "正在加载目录..."
                  },
                  errorText = if (tunnelHandle <= 0L) {
                    if (tunnelConnecting) null else (tunnelConnectError ?: "P2P/中继隧道尚未就绪")
                  } else {
                    remoteError
                  },
                  isDragTargetHighlighted = false,
                  hoveredFolderPath = null,
                  dropBannerText = null,
                  sendButtonLabel = "← 下载",
                  rowTransferLabel = "下载到本机",
                  onSearchChange = { remoteSearch = it },
                  onNavigate = { target -> refreshRemote(target) },
                  onRefresh = {
                    if (tunnelHandle <= 0L && onRetryTunnelConnect != null) {
                      onRetryTunnelConnect()
                    } else {
                      refreshRemote()
                    }
                  },
                  onToggleSelectAll = { visibleEntries ->
                    val selectable = visibleEntries.filter { !it.isDrive }.map { it.path }.toSet()
                    remoteSelected = if (remoteSelected.containsAll(selectable) && selectable.isNotEmpty()) {
                      emptySet()
                    } else {
                      selectable
                    }
                  },
                  onClearSelection = { remoteSelected = emptySet() },
                  onToggleEntrySelect = { entry ->
                    if (!entry.isDrive) {
                      remoteSelected = if (entry.path in remoteSelected) {
                        remoteSelected - entry.path
                      } else {
                        remoteSelected + entry.path
                      }
                    }
                  },
                  onOpenMkdir = {
                    if (remotePath.isNotBlank()) {
                      modalDialog = FileModalDialog.Mkdir(FilePaneSide.REMOTE, remotePath)
                    }
                  },
                  onOpenRename = { entry -> modalDialog = FileModalDialog.Rename(FilePaneSide.REMOTE, entry) },
                  onOpenDelete = { entries -> modalDialog = FileModalDialog.DeleteConfirm(FilePaneSide.REMOTE, entries) },
                  onSendPaths = { paths ->
                    startTransfer(
                      sourceSide = FilePaneSide.REMOTE,
                      sourcePaths = paths,
                      destDir = localPath.ifBlank { localRoots.defaultDropDir },
                      destLabel = localPath.ifBlank { "本机下载目录" },
                    )
                  },
                  onRegisterFolderBounds = { _, _, _ -> },
                  onStartCrossPaneDrag = null,
                  onUpdateCrossPaneDrag = null,
                  onFinishCrossPaneDrag = null,
                  onCancelCrossPaneDrag = null,
                )
              }
            }
          }
        }

        // Collapsible bottom transfer queue dock
        TransferQueueDock(
          tasks = tasks,
          expanded = queueExpanded,
          compactHeight = isCompactHeight,
          supportsDragHint = isDualPane,
          onToggleExpanded = { queueExpanded = !queueExpanded },
          onCancelTask = { taskId ->
            coroutineScope.launch {
              val res = withContext(Dispatchers.IO) { tunnelManager.fileCancelTransfer(tunnelHandle, taskId) }
              res.onFailure { showBanner(it.message ?: "取消失败", isError = true) }
              syncTransfersOnce(triggerMediaScanAndRefresh = false)
            }
          },
          onRetryTask = { taskId ->
            coroutineScope.launch {
              val res = withContext(Dispatchers.IO) { tunnelManager.fileRetryTransfer(tunnelHandle, taskId) }
              res.onFailure { showBanner(it.message ?: "重试失败", isError = true) }
              syncTransfersOnce(triggerMediaScanAndRefresh = true)
            }
          },
          onClearFinished = {
            coroutineScope.launch {
              val res = withContext(Dispatchers.IO) { tunnelManager.fileClearFinishedTransfers(tunnelHandle) }
              res.onSuccess { remaining -> tasks = remaining }
              res.onFailure { showBanner(it.message ?: "清理失败", isError = true) }
            }
          },
        )
      }
    }

    // Floating drag-and-drop ghost pill following finger/cursor
    activeDrag?.let { drag ->
      val localOffset = drag.currentRootPos - screenRootOffset
      val readyToDrop = drag.targetSide != null
      val palette = LocalLdqPalette.current
      Surface(
        color = if (readyToDrop) palette.dragGhostBgReady else palette.dragGhostBgIdle,
        border = BorderStroke(1.dp, if (readyToDrop) StatusSuccess else AccentWhite),
        shape = RoundedCornerShape(12.dp),
        shadowElevation = 12.dp,
        modifier = Modifier
          .zIndex(50f)
          .offset {
            IntOffset(
              x = (localOffset.x - 110f).roundToInt().coerceAtLeast(8),
              y = (localOffset.y - 90f).roundToInt().coerceAtLeast(8),
            )
          }
          .widthIn(min = 180.dp, max = 300.dp),
      ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
          Text(
            text = drag.displayLabel,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = if (readyToDrop) {
              "松手传输 → ${drag.targetLabel}"
            } else if (drag.sourceSide == FilePaneSide.LOCAL) {
              "拖到右侧面板或文件夹松手上传"
            } else {
              "拖到左侧面板或文件夹松手下载"
            },
            color = if (readyToDrop) StatusSuccess else TextSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    // Modals: mkdir / rename / delete confirmation
    modalDialog?.let { dlg ->
      when (dlg) {
        is FileModalDialog.Mkdir -> {
          NameInputModalDialog(
            title = "新建文件夹",
            label = "文件夹名称",
            initialValue = "",
            confirmText = "创建",
            onDismiss = { modalDialog = null },
            onConfirm = { newName ->
              modalDialog = null
              coroutineScope.launch {
                val res = withContext(Dispatchers.IO) {
                  if (dlg.side == FilePaneSide.LOCAL) {
                    runCatching { FileTransferLocalRepository.mkdir(dlg.parentPath, newName) }
                  } else {
                    tunnelManager.fileMkdir(tunnelHandle, dlg.parentPath, newName)
                  }
                }
                res.onSuccess {
                  showBanner("已创建文件夹：$newName")
                  if (dlg.side == FilePaneSide.LOCAL) refreshLocal() else refreshRemote()
                }.onFailure { err ->
                  showBanner(err.message ?: "新建文件夹失败", isError = true)
                }
              }
            },
          )
        }
        is FileModalDialog.Rename -> {
          NameInputModalDialog(
            title = "重命名",
            label = "新名称",
            initialValue = dlg.entry.name,
            confirmText = "确定",
            onDismiss = { modalDialog = null },
            onConfirm = { newName ->
              modalDialog = null
              coroutineScope.launch {
                val res = withContext(Dispatchers.IO) {
                  if (dlg.side == FilePaneSide.LOCAL) {
                    runCatching { FileTransferLocalRepository.rename(dlg.entry.path, newName) }
                  } else {
                    tunnelManager.fileRename(tunnelHandle, dlg.entry.path, newName)
                  }
                }
                res.onSuccess {
                  showBanner("已重命名为：$newName")
                  if (dlg.side == FilePaneSide.LOCAL) {
                    localSelected = emptySet()
                    refreshLocal()
                  } else {
                    remoteSelected = emptySet()
                    refreshRemote()
                  }
                }.onFailure { err ->
                  showBanner(err.message ?: "重命名失败", isError = true)
                }
              }
            },
          )
        }
        is FileModalDialog.DeleteConfirm -> {
          val namesPreview = dlg.entries.take(3).joinToString("、") { it.name } +
            if (dlg.entries.size > 3) " 等 ${dlg.entries.size} 项" else ""
          FileCompactDialog(
            title = "确认删除",
            message = "将永久删除 ${dlg.side.label} 上的「$namesPreview」，此操作不可撤销。",
            confirmText = "删除",
            confirmDanger = true,
            onDismiss = { modalDialog = null },
            onConfirm = {
              val targetPaths = dlg.entries.map { it.path }
              modalDialog = null
              coroutineScope.launch {
                val res = withContext(Dispatchers.IO) {
                  if (dlg.side == FilePaneSide.LOCAL) {
                    runCatching { FileTransferLocalRepository.delete(targetPaths) }
                  } else {
                    tunnelManager.fileDelete(tunnelHandle, targetPaths)
                  }
                }
                res.onSuccess { cnt ->
                  showBanner("已删除 $cnt 项")
                  if (dlg.side == FilePaneSide.LOCAL) {
                    localSelected = emptySet()
                    refreshLocal()
                  } else {
                    remoteSelected = emptySet()
                    refreshRemote()
                  }
                }.onFailure { err ->
                  showBanner(err.message ?: "删除失败", isError = true)
                }
              }
            },
          )
        }
      }
    }

    if (confirmCloseDialog) {
      val activeCount = tasks.count { it.isActive }
      FileCompactDialog(
        title = "仍在传输文件",
        message = "当前还有 $activeCount 个传输任务正在进行，返回将断开本次文件传输连接并中止未完成的任务。",
        confirmText = "断开并退出",
        cancelText = "继续传输",
        confirmDanger = true,
        onDismiss = { confirmCloseDialog = false },
        onConfirm = {
          confirmCloseDialog = false
          onClose()
        },
      )
    }
  }
}

@Composable
private fun FileTransferHeaderBar(
  hostName: String,
  closeButtonLabel: String,
  connectionStatus: Pair<String, Color>?,
  conflictPolicy: FileConflictPolicy,
  showHidden: Boolean,
  compactHeight: Boolean,
  compactWidth: Boolean,
  onSelectConflictPolicy: (FileConflictPolicy) -> Unit,
  onSetShowHidden: (Boolean) -> Unit,
  onSystemPickerUpload: () -> Unit,
  onRefreshAll: () -> Unit,
  onClose: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val hasNonDefaultPref = showHidden || conflictPolicy != FileConflictPolicy.RENAME
  val titleSize = if (compactHeight) 16.sp else 21.sp
  val navSize = if (compactHeight) 32.dp else 38.dp

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(
        start = if (compactWidth) 10.dp else 14.dp,
        end = if (compactWidth) 10.dp else 14.dp,
        top = if (compactHeight) 6.dp else 10.dp,
        bottom = if (compactHeight) 6.dp else 8.dp,
      ),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(if (compactHeight) 8.dp else 10.dp),
  ) {
    NavCircleButton(
      size = navSize,
      filled = false,
      contentDescription = closeButtonLabel,
      onClick = onClose,
    ) {
      MinimalVectorIcon(glyph = MinimalGlyph.CHEVRON_LEFT, tint = TextPrimary, modifier = Modifier.size(15.dp))
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = "文件传输",
        color = TextPrimary,
        fontSize = titleSize,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Text(
          text = hostName,
          color = TextSecondary,
          fontSize = if (compactHeight) 10.sp else 12.sp,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (connectionStatus != null) {
          Box(
            modifier = Modifier
              .size(5.dp)
              .clip(CircleShape)
              .background(connectionStatus.second),
          )
          Text(
            text = connectionStatus.first,
            color = connectionStatus.second,
            fontSize = if (compactHeight) 10.sp else 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
        }
      }
    }

    NavCircleButton(
      size = navSize,
      filled = true,
      contentDescription = "选择系统文件上传",
      onClick = onSystemPickerUpload,
    ) {
      PaneActionVectorIcon(
        glyph = PaneActionGlyph.UPLOAD,
        tint = AccentOnWhite,
        modifier = Modifier.size(if (compactHeight) 15.dp else 17.dp),
      )
    }

    Box {
      NavCircleButton(
        size = navSize,
        filled = false,
        contentDescription = "传输偏好",
        showDot = hasNonDefaultPref,
        onClick = { menuExpanded = true },
      ) {
        PaneActionVectorIcon(
          glyph = PaneActionGlyph.SLIDERS,
          tint = TextPrimary,
          modifier = Modifier.size(if (compactHeight) 15.dp else 17.dp),
        )
      }
      DropdownMenu(
        expanded = menuExpanded,
        onDismissRequest = { menuExpanded = false },
        containerColor = SurfaceBase,
        border = BorderStroke(1.dp, HairlineBorder),
        shape = RoundedCornerShape(14.dp),
      ) {
        Text(
          text = "同名文件",
          color = TextMuted,
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        FileConflictPolicy.entries.forEach { policy ->
          val selected = conflictPolicy == policy
          DropdownMenuItem(
            text = {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .border(1.dp, if (selected) AccentWhite else BorderStrong, CircleShape),
                  contentAlignment = Alignment.Center,
                ) {
                  if (selected) {
                    Box(
                      modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(AccentWhite),
                    )
                  }
                }
                Text(
                  text = policy.label,
                  color = if (selected) TextPrimary else TextSecondary,
                  fontSize = 13.sp,
                  fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
              }
            },
            onClick = {
              menuExpanded = false
              if (!selected) onSelectConflictPolicy(policy)
            },
          )
        }
        HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(vertical = 4.dp))
        DropdownMenuItem(
          text = {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(text = "显示隐藏文件", color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
              Surface(
                color = if (showHidden) AccentWhite else SurfaceElevated,
                shape = RoundedCornerShape(999.dp),
              ) {
                Text(
                  text = if (showHidden) "开" else "关",
                  color = if (showHidden) AccentOnWhite else TextSecondary,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
              }
            }
          },
          onClick = {
            menuExpanded = false
            onSetShowHidden(!showHidden)
          },
        )
        DropdownMenuItem(
          text = { Text(text = "刷新双端目录", color = TextPrimary, fontSize = 13.sp) },
          onClick = {
            menuExpanded = false
            onRefreshAll()
          },
        )
      }
    }
  }
}

/** Round icon button used by the transfer screen header (iOS-style). */
@Composable
private fun NavCircleButton(
  size: androidx.compose.ui.unit.Dp,
  filled: Boolean,
  contentDescription: String,
  showDot: Boolean = false,
  onClick: () -> Unit,
  content: @Composable () -> Unit,
) {
  Box {
    Surface(
      color = if (filled) AccentWhite else SurfaceBase,
      border = if (filled) null else BorderStroke(1.dp, HairlineBorder),
      shape = CircleShape,
      modifier = Modifier
        .size(size)
        .clickable(onClick = onClick),
    ) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        content()
      }
    }
    if (showDot) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .size(7.dp)
          .clip(CircleShape)
          .background(StatusWarning),
      )
    }
  }
}

@Composable
private fun ConnectionStatusPill(
  text: String,
  tint: Color,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Box(
      modifier = Modifier
        .size(5.dp)
        .clip(CircleShape)
        .background(tint),
    )
    Text(
      text = text,
      color = tint,
      fontSize = 11.sp,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun PermissionGuidanceBanner(
  localMissing: Boolean,
  localHint: String,
  remoteHint: String,
  compact: Boolean = false,
  onGrantLocal: () -> Unit,
  onSystemPickerUpload: () -> Unit,
) {
  Surface(
    color = StatusWarning.copy(alpha = 0.10f),
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = if (compact) 12.dp else 14.dp, vertical = 4.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = if (compact) 7.dp else 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (localMissing) "需要“所有文件访问权限”" else "被控端读取受限",
          color = StatusWarning,
          fontSize = if (compact) 12.sp else 13.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
        )
        Text(
          text = if (localMissing) {
            "部分目录暂时无法读取，授权后可完整访问"
          } else {
            remoteHint
          },
          color = TextSecondary,
          fontSize = if (compact) 10.sp else 11.sp,
          maxLines = if (compact) 1 else 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (localMissing) {
        Text(
          text = "授予",
          color = AccentWhite,
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onGrantLocal)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        )
      }
    }
  }
}

@Composable
private fun CompactSideTabButton(
  title: String,
  selected: Boolean,
  badgeCount: Int,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Surface(
    color = if (selected) SurfaceBase else Color.Transparent,
    shape = RoundedCornerShape(8.dp),
    shadowElevation = if (selected) 1.dp else 0.dp,
    border = if (selected) BorderStroke(0.5.dp, HairlineBorder) else null,
    modifier = modifier.clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Text(
        text = title,
        color = if (selected) TextPrimary else TextSecondary,
        fontSize = 12.5.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (badgeCount > 0) {
        Spacer(modifier = Modifier.width(5.dp))
        Surface(
          color = AccentWhite,
          shape = CircleShape,
        ) {
          Text(
            text = "$badgeCount",
            color = AccentOnWhite,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun FileExplorerPane(
  modifier: Modifier,
  side: FilePaneSide,
  paneTitle: String,
  targetHint: String?,
  roots: FileRootsResult,
  currentPath: String,
  listResult: FileListResult,
  searchQuery: String,
  selectedPaths: Set<String>,
  loading: Boolean,
  compactHeight: Boolean,
  loadingLabel: String = "正在加载目录...",
  errorText: String?,
  isDragTargetHighlighted: Boolean,
  hoveredFolderPath: String?,
  dropBannerText: String?,
  sendButtonLabel: String,
  rowTransferLabel: String,
  onSearchChange: (String) -> Unit,
  onNavigate: (String) -> Unit,
  onRefresh: () -> Unit,
  onToggleSelectAll: (List<FileEntryItem>) -> Unit,
  onClearSelection: () -> Unit,
  onToggleEntrySelect: (FileEntryItem) -> Unit,
  onOpenMkdir: () -> Unit,
  onOpenRename: (FileEntryItem) -> Unit,
  onOpenDelete: (List<FileEntryItem>) -> Unit,
  onSendPaths: (List<String>) -> Unit,
  onRegisterFolderBounds: (String, Rect?, FileEntryItem?) -> Unit,
  onStartCrossPaneDrag: ((FileEntryItem, Offset) -> Unit)?,
  onUpdateCrossPaneDrag: ((Offset) -> Unit)?,
  onFinishCrossPaneDrag: ((FileEntryItem) -> Unit)?,
  onCancelCrossPaneDrag: (() -> Unit)?,
) {
  var searchExpanded by remember(side) { mutableStateOf(false) }
  var rootMenuExpanded by remember(side) { mutableStateOf(false) }
  var actionMenuExpanded by remember(side) { mutableStateOf(false) }
  val searchFocusRequester = remember { FocusRequester() }
  val breadcrumbScrollState = rememberScrollState()

  val filteredEntries = remember(listResult.entries, searchQuery) {
    val q = searchQuery.trim()
    if (q.isEmpty()) {
      listResult.entries
    } else {
      listResult.entries.filter { it.name.contains(q, ignoreCase = true) }
    }
  }
  val selectableFiltered = remember(filteredEntries) {
    filteredEntries.filter { !it.isDrive }
  }
  val allVisibleSelected = remember(selectableFiltered, selectedPaths) {
    selectableFiltered.isNotEmpty() && selectableFiltered.all { it.path in selectedPaths }
  }
  val breadcrumbs = remember(currentPath, roots.pathSep) {
    buildBreadcrumbs(currentPath, roots.pathSep)
  }
  val activeRoot = remember(roots.roots, currentPath, roots.pathSep) {
    resolveActiveRootItem(roots.roots, currentPath, roots.pathSep)
  }
  val selectedEntries = remember(listResult.entries, selectedPaths) {
    listResult.entries.filter { it.path in selectedPaths && !it.isDrive }
  }

  LaunchedEffect(breadcrumbs) {
    breadcrumbScrollState.animateScrollTo(breadcrumbScrollState.maxValue)
  }
  LaunchedEffect(searchExpanded) {
    if (searchExpanded) {
      delay(60L)
      runCatching { searchFocusRequester.requestFocus() }
    }
  }

  Surface(
    color = SurfaceBase,
    border = if (isDragTargetHighlighted) BorderStroke(1.5.dp, StatusSuccess) else null,
    shape = RoundedCornerShape(if (compactHeight) 14.dp else 18.dp),
    modifier = modifier,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      Column(modifier = Modifier.fillMaxSize()) {
        if (selectedEntries.isNotEmpty()) {
          // Selection action bar (replaces the title row in place, no height jump)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "已选 ${selectedEntries.size} 项",
              color = TextPrimary,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
            )
            Spacer(modifier = Modifier.weight(1f))
            if (selectedEntries.size == 1) {
              Text(
                text = "重命名",
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { onOpenRename(selectedEntries.first()) }
                  .padding(horizontal = 8.dp, vertical = 6.dp),
              )
            }
            Text(
              text = "删除",
              color = StatusDanger,
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onOpenDelete(selectedEntries) }
                .padding(horizontal = 8.dp, vertical = 6.dp),
            )
            Surface(
              color = AccentWhite,
              shape = RoundedCornerShape(999.dp),
              modifier = Modifier.clickable { onSendPaths(selectedEntries.map { it.path }) },
            ) {
              Text(
                text = sendButtonLabel,
                color = AccentOnWhite,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              )
            }
            Box(
              modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClearSelection),
              contentAlignment = Alignment.Center,
            ) {
              PaneActionVectorIcon(
                glyph = PaneActionGlyph.CLOSE,
                tint = TextMuted,
                modifier = Modifier.size(12.dp),
              )
            }
          }
        } else {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 16.dp, end = 6.dp, top = if (compactHeight) 8.dp else 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
              Text(
                text = paneTitle,
                color = TextPrimary,
                fontSize = if (compactHeight) 13.sp else 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (!targetHint.isNullOrBlank()) {
                Text(
                  text = targetHint,
                  color = TextMuted,
                  fontSize = 10.5.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            PaneToolIconButton(
              glyph = PaneActionGlyph.SEARCH,
              contentDescription = "过滤当前目录",
              highlighted = searchExpanded || searchQuery.isNotEmpty(),
              compact = compactHeight,
              onClick = {
                if (searchExpanded) {
                  searchExpanded = false
                  if (searchQuery.isNotEmpty()) onSearchChange("")
                } else {
                  searchExpanded = true
                }
              },
            )
            Box {
              PaneToolIconButton(
                glyph = PaneActionGlyph.MORE_VERT,
                contentDescription = "更多操作",
                compact = compactHeight,
                onClick = { actionMenuExpanded = true },
              )
              DropdownMenu(
                expanded = actionMenuExpanded,
                onDismissRequest = { actionMenuExpanded = false },
                containerColor = SurfaceBase,
                border = BorderStroke(1.dp, HairlineBorder),
                shape = RoundedCornerShape(14.dp),
              ) {
                DropdownMenuItem(
                  text = { Text(text = "新建文件夹", color = TextPrimary, fontSize = 13.sp) },
                  onClick = {
                    actionMenuExpanded = false
                    onOpenMkdir()
                  },
                )
                DropdownMenuItem(
                  text = { Text(text = "返回上一级", color = TextPrimary, fontSize = 13.sp) },
                  enabled = listResult.parentPath.isNotBlank() && listResult.parentPath != currentPath,
                  onClick = {
                    actionMenuExpanded = false
                    onNavigate(listResult.parentPath)
                  },
                )
                DropdownMenuItem(
                  text = { Text(text = "刷新目录", color = TextPrimary, fontSize = 13.sp) },
                  enabled = !loading,
                  onClick = {
                    actionMenuExpanded = false
                    onRefresh()
                  },
                )
                DropdownMenuItem(
                  text = { Text(text = if (allVisibleSelected) "取消全选" else "全选", color = TextPrimary, fontSize = 13.sp) },
                  enabled = selectableFiltered.isNotEmpty(),
                  onClick = {
                    actionMenuExpanded = false
                    onToggleSelectAll(filteredEntries)
                  },
                )
              }
            }
          }
        }

        // Path row: root switcher pill + breadcrumb trail
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(
              start = if (compactHeight) 8.dp else 12.dp,
              end = if (compactHeight) 8.dp else 12.dp,
              top = 2.dp,
              bottom = if (compactHeight) 4.dp else 8.dp,
            ),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (roots.roots.isNotEmpty()) {
            RootDropdownChip(
              activeRoot = activeRoot,
              roots = roots.roots,
              expanded = rootMenuExpanded,
              onToggle = { rootMenuExpanded = true },
              onDismiss = { rootMenuExpanded = false },
              onSelectRoot = { root ->
                rootMenuExpanded = false
                onNavigate(root.path)
              },
            )
          }
          BreadcrumbBar(
            breadcrumbs = breadcrumbs,
            currentPath = currentPath,
            scrollState = breadcrumbScrollState,
            compact = compactHeight,
            onNavigate = onNavigate,
            modifier = Modifier.weight(1f),
          )
        }

        AnimatedVisibility(
          visible = searchExpanded || searchQuery.isNotEmpty(),
          enter = fadeIn(),
          exit = fadeOut(),
        ) {
          PaneSearchBox(
            query = searchQuery,
            onQueryChange = onSearchChange,
            focusRequester = searchFocusRequester,
            onCollapse = {
              onSearchChange("")
              searchExpanded = false
            },
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = if (compactHeight) 8.dp else 12.dp)
              .padding(bottom = 6.dp),
          )
        }

        HorizontalDivider(color = HairlineBorder.copy(alpha = 0.7f))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          when {
            loading && filteredEntries.isEmpty() -> {
              Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = AccentWhite)
                Text(loadingLabel, color = TextMuted, fontSize = 12.sp)
              }
            }
            errorText != null && filteredEntries.isEmpty() -> {
              Column(
                modifier = Modifier
                  .align(Alignment.Center)
                  .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(text = errorText, color = StatusWarning, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                SmallPaneButton(text = "重试", onClick = onRefresh)
              }
            }
            filteredEntries.isEmpty() -> {
              Column(
                modifier = Modifier.align(Alignment.Center).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = if (searchQuery.isNotBlank()) "没有匹配的文件" else "空文件夹",
                  color = TextSecondary,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Medium,
                )
                Text(
                  text = if (searchQuery.isNotBlank()) "换个关键字试试" else "可拖拽对端文件到这里",
                  color = TextMuted,
                  fontSize = 11.sp,
                )
              }
            }
            else -> {
              val lastIdx = filteredEntries.lastIndex
              LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 2.dp, bottom = 10.dp),
              ) {
                itemsIndexed(items = filteredEntries, key = { _, it -> it.path }) { idx, entry ->
                  val isSelected = entry.path in selectedPaths
                  val isDropFolderHighlighted = hoveredFolderPath == entry.path && entry.isDir
                  FileEntryRowItem(
                    side = side,
                    entry = entry,
                    selected = isSelected,
                    dropHighlighted = isDropFolderHighlighted,
                    compact = compactHeight,
                    rowTransferLabel = rowTransferLabel,
                    onClickRow = {
                      if (entry.isDir) {
                        onNavigate(entry.path)
                      } else {
                        onToggleEntrySelect(entry)
                      }
                    },
                    onToggleSelect = { onToggleEntrySelect(entry) },
                    onQuickTransfer = { onSendPaths(listOf(entry.path)) },
                    onQuickOpen = if (entry.isDir) ({ onNavigate(entry.path) }) else null,
                    onQuickRename = { onOpenRename(entry) },
                    onQuickDelete = { onOpenDelete(listOf(entry)) },
                    onRegisterFolderBounds = { bounds ->
                      if (entry.isDir) {
                        onRegisterFolderBounds(entry.path, bounds, if (bounds != null) entry else null)
                      }
                    },
                    onStartCrossPaneDrag = onStartCrossPaneDrag,
                    onUpdateCrossPaneDrag = onUpdateCrossPaneDrag,
                    onFinishCrossPaneDrag = onFinishCrossPaneDrag,
                    onCancelCrossPaneDrag = onCancelCrossPaneDrag,
                  )
                  if (idx < lastIdx) {
                    HorizontalDivider(
                      thickness = 0.5.dp,
                      color = HairlineBorder.copy(alpha = 0.6f),
                      modifier = Modifier.padding(start = 74.dp),
                    )
                  }
                }
              }
            }
          }

          if (loading && filteredEntries.isNotEmpty()) {
            LinearProgressIndicator(
              modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .align(Alignment.TopCenter),
              color = AccentWhite,
              trackColor = Color.Transparent,
            )
          }
        }
      }

      if (isDragTargetHighlighted && !dropBannerText.isNullOrBlank()) {
        Surface(
          color = LocalLdqPalette.current.dragGhostBgReady,
          shape = RoundedCornerShape(12.dp),
          shadowElevation = 6.dp,
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(12.dp),
        ) {
          Text(
            text = dropBannerText,
            color = StatusSuccess,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun RootDropdownChip(
  activeRoot: FileRootItem?,
  roots: List<FileRootItem>,
  expanded: Boolean,
  onToggle: () -> Unit,
  onDismiss: () -> Unit,
  onSelectRoot: (FileRootItem) -> Unit,
) {
  Box {
    Surface(
      color = SurfaceElevated,
      shape = RoundedCornerShape(8.dp),
      modifier = Modifier.clickable(onClick = onToggle),
    ) {
      Row(
        modifier = Modifier.padding(start = 9.dp, end = 7.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = activeRoot?.name ?: "位置",
          color = TextPrimary,
          fontSize = 11.sp,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.widthIn(max = 92.dp),
        )
        MinimalVectorIcon(glyph = MinimalGlyph.CHEVRON_DOWN, tint = TextMuted, modifier = Modifier.size(10.dp))
      }
    }

    DropdownMenu(
      expanded = expanded,
      onDismissRequest = onDismiss,
      containerColor = SurfaceBase,
      border = BorderStroke(1.dp, HairlineBorder),
      shape = RoundedCornerShape(14.dp),
    ) {
      roots.forEach { root ->
        val selected = activeRoot?.path == root.path
        DropdownMenuItem(
          text = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(16.dp)
                  .clip(CircleShape)
                  .border(1.dp, if (selected) AccentWhite else BorderStrong, CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                if (selected) {
                  Box(
                    modifier = Modifier
                      .size(9.dp)
                      .clip(CircleShape)
                      .background(AccentWhite),
                  )
                }
              }
              Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                  text = root.name,
                  color = TextPrimary,
                  fontSize = 13.sp,
                  fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
                if (root.totalBytes > 0L) {
                  Text(
                    text = "可用 ${formatByteCount(root.freeBytes)}",
                    color = TextMuted,
                    fontSize = 10.sp,
                  )
                }
              }
            }
          },
          onClick = { onSelectRoot(root) },
        )
      }
    }
  }
}

@Composable
private fun BreadcrumbBar(
  breadcrumbs: List<BreadcrumbSegment>,
  currentPath: String,
  scrollState: androidx.compose.foundation.ScrollState,
  compact: Boolean,
  onNavigate: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .horizontalScroll(scrollState)
      .padding(horizontal = 4.dp, vertical = if (compact) 3.dp else 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (breadcrumbs.isEmpty()) {
      Text(
        text = currentPath.ifBlank { "/" },
        color = TextSecondary,
        fontSize = 11.sp,
        maxLines = 1,
      )
    } else {
      breadcrumbs.forEachIndexed { idx, seg ->
        if (idx > 0) {
          val sep = if (breadcrumbs[idx - 1].label == "/") " " else "/"
          Text(text = sep, color = TextMuted.copy(alpha = 0.7f), fontSize = 11.sp)
        }
        val isLast = idx == breadcrumbs.lastIndex
        Text(
          text = seg.label,
          color = if (isLast) TextPrimary else TextMuted,
          fontSize = 11.sp,
          fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
          maxLines = 1,
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = !isLast) { onNavigate(seg.fullPath) }
            .padding(horizontal = 5.dp, vertical = 2.dp),
        )
      }
    }
  }
}

@Composable
private fun PaneToolIconButton(
  glyph: PaneActionGlyph,
  contentDescription: String,
  enabled: Boolean = true,
  highlighted: Boolean = false,
  danger: Boolean = false,
  compact: Boolean = false,
  onClick: () -> Unit,
) {
  val tint = when {
    !enabled -> TextMuted.copy(alpha = 0.4f)
    highlighted -> AccentWhite
    danger -> StatusDanger
    else -> TextSecondary
  }
  val boxSize = if (compact) 30.dp else 34.dp
  Box(
    modifier = Modifier
      .size(boxSize)
      .clip(RoundedCornerShape(9.dp))
      .background(if (highlighted) AccentWhite.copy(alpha = 0.10f) else Color.Transparent)
      .clickable(enabled = enabled, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    if (glyph == PaneActionGlyph.REFRESH) {
      MinimalVectorIcon(glyph = MinimalGlyph.REFRESH, tint = tint, modifier = Modifier.size(15.dp))
    } else {
      PaneActionVectorIcon(glyph = glyph, tint = tint, modifier = Modifier.size(15.dp))
    }
  }
}

@Composable
private fun FileEntryRowItem(
  side: FilePaneSide,
  entry: FileEntryItem,
  selected: Boolean,
  dropHighlighted: Boolean,
  compact: Boolean,
  rowTransferLabel: String,
  onClickRow: () -> Unit,
  onToggleSelect: () -> Unit,
  onQuickTransfer: () -> Unit,
  onQuickOpen: (() -> Unit)?,
  onQuickRename: () -> Unit,
  onQuickDelete: () -> Unit,
  onRegisterFolderBounds: (Rect?) -> Unit,
  onStartCrossPaneDrag: ((FileEntryItem, Offset) -> Unit)?,
  onUpdateCrossPaneDrag: ((Offset) -> Unit)?,
  onFinishCrossPaneDrag: ((FileEntryItem) -> Unit)?,
  onCancelCrossPaneDrag: (() -> Unit)?,
) {
  val haptic = LocalHapticFeedback.current
  var rowMenuExpanded by remember(entry.path) { mutableStateOf(false) }
  var rowBounds by remember(entry.path) { mutableStateOf<Rect?>(null) }
  val liveRowBounds by rememberUpdatedState(rowBounds)
  val liveEntry by rememberUpdatedState(entry)
  val liveOnStartDrag by rememberUpdatedState(onStartCrossPaneDrag)
  val liveOnUpdateDrag by rememberUpdatedState(onUpdateCrossPaneDrag)
  val liveOnFinishDrag by rememberUpdatedState(onFinishCrossPaneDrag)
  val liveOnCancelDrag by rememberUpdatedState(onCancelCrossPaneDrag)
  val liveOnToggleSelect by rememberUpdatedState(onToggleSelect)

  DisposableEffect(entry.path) {
    onDispose {
      onRegisterFolderBounds(null)
    }
  }

  val dragModifier = if (!entry.isDrive) {
    Modifier.pointerInput(side, entry.path) {
      detectDragGesturesAfterLongPress(
        onDragStart = { localOffset ->
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          val startDrag = liveOnStartDrag
          if (startDrag != null) {
            val topLeft = liveRowBounds?.topLeft ?: Offset.Zero
            startDrag(liveEntry, topLeft + localOffset)
          }
        },
        onDrag = { change, dragAmount ->
          change.consume()
          liveOnUpdateDrag?.invoke(dragAmount)
        },
        onDragEnd = {
          val finish = liveOnFinishDrag
          if (finish != null) {
            finish(liveEntry)
          } else {
            liveOnToggleSelect()
          }
        },
        onDragCancel = {
          liveOnCancelDrag?.invoke()
        },
      )
    }
  } else {
    Modifier
  }

  val bgColor = when {
    dropHighlighted -> StatusSuccess.copy(alpha = 0.16f)
    selected -> AccentWhite.copy(alpha = 0.08f)
    else -> Color.Transparent
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = if (compact) 48.dp else 56.dp)
      .onGloballyPositioned { coords ->
        val r = coords.boundsInRoot()
        rowBounds = r
        onRegisterFolderBounds(r)
      }
      .then(dragModifier)
      .background(bgColor)
      .clickable(onClick = onClickRow)
      .padding(start = 8.dp, end = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    if (!entry.isDrive) {
      Box(
        modifier = Modifier
          .size(if (compact) 30.dp else 34.dp)
          .clip(CircleShape)
          .clickable(onClick = onToggleSelect),
        contentAlignment = Alignment.Center,
      ) {
        SelectionCheckBox(checked = selected)
      }
    } else {
      Spacer(modifier = Modifier.width(if (compact) 30.dp else 34.dp))
    }

    FileTypeVectorIcon(
      isDrive = entry.isDrive,
      isDir = entry.isDir,
      modifier = Modifier.size(if (compact) 20.dp else 23.dp),
    )

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(
        text = entry.name,
        color = TextPrimary,
        fontSize = if (compact) 12.5.sp else 13.5.sp,
        fontWeight = if (entry.isDir) FontWeight.Medium else FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      val meta = buildString {
        if (entry.isDrive) {
          if (entry.totalBytes > 0L) {
            append("可用 ").append(formatByteCount(entry.freeBytes))
              .append(" / ").append(formatByteCount(entry.totalBytes))
          } else {
            append("磁盘卷")
          }
        } else {
          append(if (entry.isDir) "文件夹" else formatByteCount(entry.size))
          if (entry.modTimeMs > 0L) {
            append(" · ").append(formatTimestampMs(entry.modTimeMs))
          }
          if (entry.readOnly) append(" · 只读")
        }
      }
      Text(
        text = meta,
        color = TextMuted,
        fontSize = 10.5.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (entry.isDir) {
      MinimalVectorIcon(glyph = MinimalGlyph.CHEVRON_RIGHT, tint = TextMuted.copy(alpha = 0.75f), modifier = Modifier.size(12.dp))
    }

    if (!entry.isDrive) {
      Box {
        Box(
          modifier = Modifier
            .size(if (compact) 28.dp else 32.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { rowMenuExpanded = true },
          contentAlignment = Alignment.Center,
        ) {
          PaneActionVectorIcon(glyph = PaneActionGlyph.MORE_VERT, tint = TextMuted, modifier = Modifier.size(14.dp))
        }
        DropdownMenu(
          expanded = rowMenuExpanded,
          onDismissRequest = { rowMenuExpanded = false },
          containerColor = SurfaceBase,
          border = BorderStroke(1.dp, HairlineBorder),
          shape = RoundedCornerShape(14.dp),
        ) {
          DropdownMenuItem(
            text = {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                PaneActionVectorIcon(
                  glyph = if (side == FilePaneSide.LOCAL) PaneActionGlyph.UPLOAD else PaneActionGlyph.DOWNLOAD,
                  tint = AccentWhite,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = rowTransferLabel,
                  color = TextPrimary,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Medium,
                )
              }
            },
            onClick = {
              rowMenuExpanded = false
              onQuickTransfer()
            },
          )
          if (onQuickOpen != null) {
            DropdownMenuItem(
              text = { Text(text = "打开文件夹", color = TextPrimary, fontSize = 13.sp) },
              onClick = {
                rowMenuExpanded = false
                onQuickOpen()
              },
            )
          }
          HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(vertical = 4.dp))
          DropdownMenuItem(
            text = { Text(text = "重命名", color = TextPrimary, fontSize = 13.sp) },
            onClick = {
              rowMenuExpanded = false
              onQuickRename()
            },
          )
          DropdownMenuItem(
            text = { Text(text = "删除", color = StatusDanger, fontSize = 13.sp) },
            onClick = {
              rowMenuExpanded = false
              onQuickDelete()
            },
          )
        }
      }
    }
  }
}

@Composable
private fun SelectionCheckBox(checked: Boolean) {
  Box(
    modifier = Modifier
      .size(20.dp)
      .clip(CircleShape)
      .background(if (checked) AccentWhite else Color.Transparent)
      .border(1.4.dp, if (checked) AccentWhite else BorderStrong, CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    if (checked) {
      val checkTint = AccentOnWhite
      Canvas(modifier = Modifier.size(11.dp)) {
        val p = Path().apply {
          moveTo(size.width * 0.12f, size.height * 0.52f)
          lineTo(size.width * 0.42f, size.height * 0.82f)
          lineTo(size.width * 0.88f, size.height * 0.20f)
        }
        drawPath(
          path = p,
          color = checkTint,
          style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
      }
    }
  }
}

@Composable
private fun PaneActionVectorIcon(
  glyph: PaneActionGlyph,
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val strokePx = (minOf(w, h) * 0.082f).coerceAtLeast(1.25.dp.toPx())
    val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (glyph) {
      PaneActionGlyph.SEARCH -> {
        drawCircle(
          color = tint,
          radius = w * 0.28f,
          center = Offset(w * 0.42f, h * 0.42f),
          style = stroke,
        )
        drawLine(
          color = tint,
          start = Offset(w * 0.63f, h * 0.63f),
          end = Offset(w * 0.86f, h * 0.86f),
          strokeWidth = strokePx,
          cap = StrokeCap.Round,
        )
      }
      PaneActionGlyph.PARENT_UP -> {
        drawLine(
          color = tint,
          start = Offset(w * 0.50f, h * 0.82f),
          end = Offset(w * 0.50f, h * 0.22f),
          strokeWidth = strokePx,
          cap = StrokeCap.Round,
        )
        val p = Path().apply {
          moveTo(w * 0.24f, h * 0.46f)
          lineTo(w * 0.50f, h * 0.20f)
          lineTo(w * 0.76f, h * 0.46f)
        }
        drawPath(p, color = tint, style = stroke)
      }
      PaneActionGlyph.NEW_FOLDER -> {
        drawLine(
          color = tint,
          start = Offset(w * 0.50f, h * 0.18f),
          end = Offset(w * 0.50f, h * 0.82f),
          strokeWidth = strokePx,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = tint,
          start = Offset(w * 0.18f, h * 0.50f),
          end = Offset(w * 0.82f, h * 0.50f),
          strokeWidth = strokePx,
          cap = StrokeCap.Round,
        )
      }
      PaneActionGlyph.REFRESH -> {
        drawArc(
          color = tint,
          startAngle = -55f,
          sweepAngle = 290f,
          useCenter = false,
          topLeft = Offset(w * 0.16f, h * 0.16f),
          size = Size(w * 0.68f, h * 0.68f),
          style = stroke,
        )
      }
      PaneActionGlyph.SELECT_ALL -> {
        drawRoundRect(
          color = tint,
          topLeft = Offset(w * 0.14f, h * 0.14f),
          size = Size(w * 0.72f, h * 0.72f),
          cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
          style = stroke,
        )
        val p = Path().apply {
          moveTo(w * 0.30f, h * 0.52f)
          lineTo(w * 0.44f, h * 0.67f)
          lineTo(w * 0.72f, h * 0.35f)
        }
        drawPath(p, color = tint, style = stroke)
      }
      PaneActionGlyph.MORE_VERT -> {
        val r = w * 0.085f
        drawCircle(color = tint, radius = r, center = Offset(w * 0.50f, h * 0.22f))
        drawCircle(color = tint, radius = r, center = Offset(w * 0.50f, h * 0.50f))
        drawCircle(color = tint, radius = r, center = Offset(w * 0.50f, h * 0.78f))
      }
      PaneActionGlyph.SLIDERS -> {
        drawLine(color = tint, start = Offset(w * 0.14f, h * 0.30f), end = Offset(w * 0.86f, h * 0.30f), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawCircle(color = tint, radius = w * 0.10f, center = Offset(w * 0.36f, h * 0.30f))
        drawLine(color = tint, start = Offset(w * 0.14f, h * 0.70f), end = Offset(w * 0.86f, h * 0.70f), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawCircle(color = tint, radius = w * 0.10f, center = Offset(w * 0.66f, h * 0.70f))
      }
      PaneActionGlyph.CLOSE -> {
        drawLine(color = tint, start = Offset(w * 0.24f, h * 0.24f), end = Offset(w * 0.76f, h * 0.76f), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(color = tint, start = Offset(w * 0.76f, h * 0.24f), end = Offset(w * 0.24f, h * 0.76f), strokeWidth = strokePx, cap = StrokeCap.Round)
      }
      PaneActionGlyph.RENAME -> {
        val p = Path().apply {
          moveTo(w * 0.20f, h * 0.80f)
          lineTo(w * 0.28f, h * 0.58f)
          lineTo(w * 0.68f, h * 0.18f)
          lineTo(w * 0.82f, h * 0.32f)
          lineTo(w * 0.42f, h * 0.72f)
          close()
        }
        drawPath(p, color = tint, style = stroke)
      }
      PaneActionGlyph.DELETE -> {
        drawLine(color = tint, start = Offset(w * 0.18f, h * 0.28f), end = Offset(w * 0.82f, h * 0.28f), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(color = tint, start = Offset(w * 0.38f, h * 0.16f), end = Offset(w * 0.62f, h * 0.16f), strokeWidth = strokePx, cap = StrokeCap.Round)
        val p = Path().apply {
          moveTo(w * 0.28f, h * 0.28f)
          lineTo(w * 0.32f, h * 0.82f)
          lineTo(w * 0.68f, h * 0.82f)
          lineTo(w * 0.72f, h * 0.28f)
        }
        drawPath(p, color = tint, style = stroke)
      }
      PaneActionGlyph.UPLOAD -> {
        drawLine(color = tint, start = Offset(w * 0.50f, h * 0.72f), end = Offset(w * 0.50f, h * 0.18f), strokeWidth = strokePx, cap = StrokeCap.Round)
        val p = Path().apply {
          moveTo(w * 0.26f, h * 0.42f)
          lineTo(w * 0.50f, h * 0.18f)
          lineTo(w * 0.74f, h * 0.42f)
        }
        drawPath(p, color = tint, style = stroke)
        drawLine(color = tint, start = Offset(w * 0.20f, h * 0.84f), end = Offset(w * 0.80f, h * 0.84f), strokeWidth = strokePx, cap = StrokeCap.Round)
      }
      PaneActionGlyph.DOWNLOAD -> {
        drawLine(color = tint, start = Offset(w * 0.50f, h * 0.16f), end = Offset(w * 0.50f, h * 0.70f), strokeWidth = strokePx, cap = StrokeCap.Round)
        val p = Path().apply {
          moveTo(w * 0.26f, h * 0.46f)
          lineTo(w * 0.50f, h * 0.70f)
          lineTo(w * 0.74f, h * 0.46f)
        }
        drawPath(p, color = tint, style = stroke)
        drawLine(color = tint, start = Offset(w * 0.20f, h * 0.84f), end = Offset(w * 0.80f, h * 0.84f), strokeWidth = strokePx, cap = StrokeCap.Round)
      }
    }
  }
}

@Composable
private fun FileTypeVectorIcon(
  isDrive: Boolean,
  isDir: Boolean,
  modifier: Modifier = Modifier,
) {
  val palette = LocalLdqPalette.current
  val driveTint = palette.driveAccent
  val dirFillTint = palette.dirFill
  val dirStrokeTint = palette.dirStroke
  val docStrokeTint = TextSecondary
  val docLineTint = TextMuted
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    when {
      isDrive -> {
        val stroke = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
          color = driveTint,
          topLeft = Offset(w * 0.1f, h * 0.24f),
          size = Size(w * 0.8f, h * 0.52f),
          cornerRadius = CornerRadius(3f, 3f),
          style = stroke,
        )
        drawCircle(
          color = driveTint,
          radius = w * 0.06f,
          center = Offset(w * 0.72f, h * 0.5f),
        )
      }
      isDir -> {
        val path = Path().apply {
          moveTo(w * 0.08f, h * 0.22f)
          lineTo(w * 0.42f, h * 0.22f)
          lineTo(w * 0.50f, h * 0.34f)
          lineTo(w * 0.92f, h * 0.34f)
          lineTo(w * 0.92f, h * 0.82f)
          lineTo(w * 0.08f, h * 0.82f)
          close()
        }
        drawPath(path = path, color = dirFillTint)
        drawPath(
          path = path,
          color = dirStrokeTint,
          style = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
      }
      else -> {
        val docPath = Path().apply {
          moveTo(w * 0.2f, h * 0.12f)
          lineTo(w * 0.62f, h * 0.12f)
          lineTo(w * 0.82f, h * 0.32f)
          lineTo(w * 0.82f, h * 0.88f)
          lineTo(w * 0.2f, h * 0.88f)
          close()
        }
        drawPath(
          path = docPath,
          color = docStrokeTint,
          style = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawLine(
          color = docLineTint,
          start = Offset(w * 0.33f, h * 0.50f),
          end = Offset(w * 0.68f, h * 0.50f),
          strokeWidth = 1.0.dp.toPx(),
          cap = StrokeCap.Round,
        )
        drawLine(
          color = docLineTint,
          start = Offset(w * 0.33f, h * 0.67f),
          end = Offset(w * 0.62f, h * 0.67f),
          strokeWidth = 1.0.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }
    }
  }
}

@Composable
private fun SmallPaneButton(
  text: String,
  enabled: Boolean = true,
  danger: Boolean = false,
  compact: Boolean = false,
  onClick: () -> Unit,
) {
  val fg = when {
    !enabled -> TextMuted.copy(alpha = 0.5f)
    danger -> StatusDanger
    else -> AccentWhite
  }
  Surface(
    color = SurfaceElevated,
    shape = RoundedCornerShape(999.dp),
    modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
  ) {
    Text(
      text = text,
      color = fg,
      fontSize = if (compact) 11.sp else 11.5.sp,
      fontWeight = FontWeight.Medium,
      modifier = Modifier.padding(
        horizontal = if (compact) 9.dp else 11.dp,
        vertical = if (compact) 4.dp else 5.dp,
      ),
    )
  }
}

@Composable
private fun PaneSearchBox(
  query: String,
  onQueryChange: (String) -> Unit,
  focusRequester: FocusRequester,
  onCollapse: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Surface(
      color = SurfaceElevated,
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.weight(1f),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        PaneActionVectorIcon(glyph = PaneActionGlyph.SEARCH, tint = TextMuted, modifier = Modifier.size(13.dp))
        Box(modifier = Modifier.weight(1f)) {
          if (query.isEmpty()) {
            Text("搜索当前文件夹", color = TextMuted, fontSize = 12.sp)
          }
          BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(color = TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.SansSerif),
            cursorBrush = SolidColor(AccentWhite),
            modifier = Modifier
              .fillMaxWidth()
              .focusRequester(focusRequester),
          )
        }
        if (query.isNotEmpty()) {
          Box(
            modifier = Modifier
              .size(18.dp)
              .clip(CircleShape)
              .background(TextMuted.copy(alpha = 0.18f))
              .clickable { onQueryChange("") },
            contentAlignment = Alignment.Center,
          ) {
            PaneActionVectorIcon(glyph = PaneActionGlyph.CLOSE, tint = TextSecondary, modifier = Modifier.size(8.dp))
          }
        }
      }
    }
    Text(
      text = "取消",
      color = AccentWhite,
      fontSize = 12.sp,
      fontWeight = FontWeight.Medium,
      modifier = Modifier
        .clip(RoundedCornerShape(8.dp))
        .clickable(onClick = onCollapse)
        .padding(horizontal = 4.dp, vertical = 6.dp),
    )
  }
}

@Composable
private fun TransferQueueDock(
  tasks: List<FileTransferTaskItem>,
  expanded: Boolean,
  compactHeight: Boolean,
  supportsDragHint: Boolean,
  onToggleExpanded: () -> Unit,
  onCancelTask: (String) -> Unit,
  onRetryTask: (String) -> Unit,
  onClearFinished: () -> Unit,
) {
  val activeTasks = tasks.filter { it.isActive }
  val finishedCount = tasks.count { it.isTerminal }
  val overallProgress = if (activeTasks.isNotEmpty()) {
    val sumTotal = activeTasks.sumOf { it.totalBytes }
    val sumDone = activeTasks.sumOf { it.transferredBytes }
    if (sumTotal > 0L) (sumDone.toFloat() / sumTotal.toFloat()).coerceIn(0f, 1f) else null
  } else {
    null
  }
  val headline = when {
    activeTasks.isNotEmpty() -> {
      val speed = activeTasks.sumOf { it.speedBytesPerSec }
      val curName = activeTasks.first().currentFile.ifBlank { activeTasks.first().displayName }
      "传输中 ${activeTasks.size} 项 · $curName" + if (speed > 0L) " · ${formatByteCount(speed)}/s" else ""
    }
    tasks.isNotEmpty() -> "${tasks.size} 条传输记录"
    supportsDragHint -> "长按文件可拖到对端"
    else -> "勾选文件即可上传 / 下载"
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(
        horizontal = if (compactHeight) 10.dp else 12.dp,
        vertical = if (compactHeight) 4.dp else 8.dp,
      ),
  ) {
    Surface(
      color = SurfaceBase,
      shape = RoundedCornerShape(if (compactHeight) 14.dp else 18.dp),
      shadowElevation = 8.dp,
      border = BorderStroke(0.5.dp, HairlineBorder.copy(alpha = 0.7f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        if (activeTasks.isNotEmpty() && !expanded) {
          val dockProgress: Float = overallProgress ?: 0f
          LinearProgressIndicator(
            progress = { dockProgress },
            color = AccentWhite,
            trackColor = HairlineBorder.copy(alpha = 0.6f),
            modifier = Modifier
              .fillMaxWidth()
              .height(2.5.dp),
          )
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpanded)
            .padding(
              start = 14.dp,
              end = 10.dp,
              top = if (compactHeight) 8.dp else 11.dp,
              bottom = if (compactHeight) 8.dp else 11.dp,
            ),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(22.dp)
              .clip(CircleShape)
              .background(if (activeTasks.isNotEmpty()) AccentWhite.copy(alpha = 0.12f) else SurfaceElevated),
            contentAlignment = Alignment.Center,
          ) {
            if (activeTasks.isNotEmpty()) {
              PaneActionVectorIcon(
                glyph = PaneActionGlyph.UPLOAD,
                tint = AccentWhite,
                modifier = Modifier.size(12.dp),
              )
            } else {
              MinimalVectorIcon(
                glyph = MinimalGlyph.NAV_FILES,
                tint = TextMuted,
                modifier = Modifier.size(13.dp),
              )
            }
          }
          Text(
            text = headline,
            color = if (activeTasks.isNotEmpty()) TextPrimary else TextSecondary,
            fontSize = if (compactHeight) 11.5.sp else 12.5.sp,
            fontWeight = if (activeTasks.isNotEmpty()) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          if (finishedCount > 0 && !expanded) {
            SmallPaneButton(text = "清空", compact = compactHeight, onClick = onClearFinished)
          }
          MinimalVectorIcon(
            glyph = if (expanded) MinimalGlyph.CHEVRON_DOWN else MinimalGlyph.CHEVRON_RIGHT,
            tint = TextMuted,
            modifier = Modifier.size(11.dp),
          )
        }

        AnimatedVisibility(visible = expanded) {
          Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = HairlineBorder.copy(alpha = 0.7f))
            if (tasks.isEmpty()) {
              Text(
                text = "暂无传输记录。勾选文件后点传输，或长按文件拖到对端面板。",
                color = TextMuted,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              )
            } else {
              if (finishedCount > 0) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 10.dp, top = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Spacer(modifier = Modifier.weight(1f))
                  SmallPaneButton(text = "清空已完成", compact = compactHeight, onClick = onClearFinished)
                }
              }
              LazyColumn(
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(max = if (compactHeight) 140.dp else 210.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
              ) {
                items(items = tasks, key = { it.id }) { task ->
                  TransferTaskRow(
                    task = task,
                    onCancel = { onCancelTask(task.id) },
                    onRetry = { onRetryTask(task.id) },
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

@Composable
private fun TransferTaskRow(
  task: FileTransferTaskItem,
  onCancel: () -> Unit,
  onRetry: () -> Unit,
) {
  val isUpload = task.direction == "upload"
  val progress = when {
    task.isCompleted -> 1f
    task.totalBytes > 0L -> (task.transferredBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
    task.totalFiles > 0 -> (task.doneFiles.toFloat() / task.totalFiles.toFloat()).coerceIn(0f, 1f)
    else -> 0f
  }
  val statusText = when {
    task.status == "queued" -> "等待中"
    task.status == "scanning" -> "正在扫描目录"
    task.status == "running" -> buildString {
      append("${task.doneFiles}/${task.totalFiles} 个文件 · ")
      append(formatByteCount(task.transferredBytes))
      if (task.totalBytes > 0L) append(" / ").append(formatByteCount(task.totalBytes))
      if (task.speedBytesPerSec > 0L) append(" · ").append(formatByteCount(task.speedBytesPerSec)).append("/s")
    }
    task.isCompleted -> "已完成 ${task.doneFiles} 个" + if (task.skippedFiles > 0) "，跳过 ${task.skippedFiles}" else ""
    task.isCanceled -> "已取消"
    task.isFailed -> "失败：${task.error.ifBlank { "未知错误" }}"
    else -> task.status
  }
  val statusColor = when {
    task.isCompleted -> StatusSuccess
    task.isFailed -> StatusDanger
    task.isCanceled -> TextMuted
    else -> TextSecondary
  }

  Surface(
    color = SurfaceSubtle,
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          color = if (isUpload) AccentWhite.copy(alpha = 0.12f) else StatusSuccess.copy(alpha = 0.14f),
          shape = RoundedCornerShape(999.dp),
        ) {
          Text(
            text = if (isUpload) "上传" else "下载",
            color = if (isUpload) AccentWhite else StatusSuccess,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
          )
        }
        Text(
          text = task.displayName.ifBlank { task.currentFile.ifBlank { task.id } },
          color = TextPrimary,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (task.isActive) {
          Text(
            text = "取消",
            color = StatusDanger,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onCancel)
              .padding(horizontal = 6.dp, vertical = 4.dp),
          )
        } else if (task.isFailed || task.isCanceled) {
          SmallPaneButton(text = "重试", onClick = onRetry)
        }
      }

      if (task.isActive) {
        LinearProgressIndicator(
          progress = { progress },
          color = AccentWhite,
          trackColor = HairlineBorder.copy(alpha = 0.7f),
          modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(999.dp)),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = statusText,
          color = statusColor,
          fontSize = 11.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = task.destDir,
          color = TextMuted,
          fontSize = 10.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.widthIn(max = 190.dp),
        )
      }
    }
  }
}

@Composable
private fun NameInputModalDialog(
  title: String,
  label: String,
  initialValue: String,
  confirmText: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var textValue by remember(initialValue) { mutableStateOf(initialValue) }
  val focusRequester = remember { FocusRequester() }
  val keyboard = LocalSoftwareKeyboardController.current
  val submit = {
    val v = textValue.trim()
    if (v.isNotEmpty()) {
      keyboard?.hide()
      onConfirm(v)
    }
  }
  LaunchedEffect(Unit) {
    delay(120L)
    runCatching { focusRequester.requestFocus() }
  }
  FileCompactDialog(
    title = title,
    confirmText = confirmText,
    confirmEnabled = textValue.trim().isNotEmpty(),
    onDismiss = {
      keyboard?.hide()
      onDismiss()
    },
    onConfirm = submit,
  ) {
    // 说明文字作为占位符显示在输入框内（而不是单独占一行）：横屏 + 键盘弹出时只剩约 135dp，
    // 每一行都要省。
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(SurfaceSubtle)
        .border(0.5.dp, HairlineBorder, RoundedCornerShape(10.dp))
        .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
      BasicTextField(
        value = textValue,
        onValueChange = { textValue = it },
        singleLine = true,
        textStyle = TextStyle(color = TextPrimary, fontSize = 14.sp),
        cursorBrush = SolidColor(AccentWhite),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { submit() }),
        decorationBox = { inner ->
          if (textValue.isEmpty()) {
            Text(text = label, color = TextMuted, fontSize = 13.sp, maxLines = 1)
          }
          inner()
        },
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(focusRequester),
      )
    }
  }
}

/**
 * 轻量浮动卡片弹窗：替代整页式 IosDialogPage，用于新建 / 重命名 / 删除确认 / 关闭确认这类
 * 瞬时文件操作。宽度上限 320dp，卡片内自带标题、说明、可选输入区与两枚等宽按钮。
 */
@Composable
private fun FileCompactDialog(
  title: String,
  confirmText: String,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
  message: String? = null,
  cancelText: String = "取消",
  confirmEnabled: Boolean = true,
  confirmDanger: Boolean = false,
  content: (@Composable () -> Unit)? = null,
) {
  // 以页内浮层实现而不是 Dialog：Compose Dialog 窗口不会为软键盘避让，横屏时按钮行会被键盘
  // 盖住；页内浮层跟随宿主窗口（adjustResize）收缩，键盘弹出时弹窗自动上移到键盘上方。
  BackHandler(enabled = true, onBack = onDismiss)
  Box(
    modifier = Modifier
      .fillMaxSize()
      .zIndex(60f)
      .imePadding()
      .background(Color.Black.copy(alpha = 0.38f))
      .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) },
    contentAlignment = Alignment.Center,
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      // 横屏 + 软键盘弹出时，键盘上方只剩约 150dp，竖排卡片放不下，切换为"左内容 / 右按钮"的横向布局。
      val horizontal = maxHeight < 250.dp
      val cardModifier = Modifier
        .then(if (horizontal) Modifier.padding(horizontal = 24.dp, vertical = 8.dp) else Modifier.padding(horizontal = 36.dp, vertical = 24.dp))
        .widthIn(max = if (horizontal) 460.dp else 320.dp)
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(SurfaceBase)
        .border(0.5.dp, HairlineBorder, RoundedCornerShape(20.dp))
        .then(if (horizontal) Modifier.padding(horizontal = 18.dp, vertical = 12.dp) else Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp))

      val titleText: @Composable () -> Unit = {
        Text(text = title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      val messageText: @Composable () -> Unit = {
        if (!message.isNullOrBlank()) {
          Text(
            text = message,
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(top = 6.dp),
          )
        }
      }

      // 结构固定为「头部区 / 输入区 / 说明 / 按钮行」四个槽位，横屏只改变头部区内部的排布。
      // 不能把输入框在两套布局之间搬动：键盘弹出 -> 可用高度变小 -> 切换布局 -> 输入框节点被重建
      // -> 焦点丢失 -> 键盘收起 -> 可用高度复原，会形成闪烁循环。输入框始终位于第 2 个槽位。
      val buttonsColumn: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FileCompactDialogButton(
            text = cancelText,
            filled = false,
            modifier = Modifier.width(88.dp),
            onClick = onDismiss,
          )
          FileCompactDialogButton(
            text = confirmText,
            filled = true,
            danger = confirmDanger,
            enabled = confirmEnabled,
            modifier = Modifier.width(88.dp),
            onClick = onConfirm,
          )
        }
      }
      val buttonsRow: @Composable () -> Unit = {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          FileCompactDialogButton(
            text = cancelText,
            filled = false,
            modifier = Modifier.weight(1f),
            onClick = onDismiss,
          )
          FileCompactDialogButton(
            text = confirmText,
            filled = true,
            danger = confirmDanger,
            enabled = confirmEnabled,
            modifier = Modifier.weight(1f),
            onClick = onConfirm,
          )
        }
      }

      Column(modifier = cardModifier) {
        if (horizontal) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Box { titleText() }
              Box { messageText() }
            }
            buttonsColumn()
          }
        } else {
          Box { titleText() }
        }
        content?.let { blk ->
          Box(modifier = Modifier.padding(top = if (horizontal) 10.dp else 14.dp)) { blk() }
        }
        if (!horizontal) {
          Box { messageText() }
          buttonsRow()
        }
      }
    }
  }
}

@Composable
private fun FileCompactDialogButton(
  text: String,
  filled: Boolean,
  modifier: Modifier = Modifier,
  danger: Boolean = false,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  val background = when {
    !filled -> SurfaceSubtle
    danger -> StatusDanger
    else -> AccentWhite
  }
  val contentColor = when {
    !enabled -> TextMuted
    !filled -> TextPrimary
    danger -> Color.White
    else -> AccentOnWhite
  }
  Box(
    modifier = modifier
      .height(38.dp)
      .clip(RoundedCornerShape(11.dp))
      .background(if (enabled) background else SurfaceSubtle.copy(alpha = 0.6f))
      .then(if (filled) Modifier else Modifier.border(0.5.dp, HairlineBorder, RoundedCornerShape(11.dp)))
      .clickable(enabled = enabled, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Text(text = text, color = contentColor, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
  }
}

internal fun resolveActiveRootItem(
  roots: List<FileRootItem>,
  currentPath: String,
  pathSep: String,
): FileRootItem? {
  val curTrim = currentPath.trim()
  if (roots.isEmpty() || curTrim.isEmpty()) return null
  val isWin = pathSep == "\\" || curTrim.contains('\\') || (curTrim.length >= 2 && curTrim[1] == ':')
  val sepChar = if (isWin) '\\' else '/'

  fun normalize(raw: String): String {
    val unifiedRaw = if (isWin) raw.trim().replace('/', '\\') else raw.trim()
    val unified = if (isWin && unifiedRaw.length == 2 && unifiedRaw[1] == ':') "$unifiedRaw\\" else unifiedRaw
    val noTrail = if (isWin && unified.length == 3 && unified[1] == ':' && unified[2] == '\\') {
      unified
    } else if (!isWin && unified == "/") {
      unified
    } else {
      unified.trimEnd(sepChar)
    }
    return if (isWin) noTrail.lowercase(Locale.US) else noTrail
  }

  val normCur = normalize(curTrim)
  var best: FileRootItem? = null
  var bestLen = -1
  for (root in roots) {
    if (root.path.isBlank()) continue
    val normRoot = normalize(root.path)
    val matches = when {
      normCur == normRoot -> true
      normRoot == "/" || (isWin && normRoot.length == 3 && normRoot[1] == ':' && normRoot[2] == '\\') ->
        normCur.startsWith(normRoot)
      else -> normCur.startsWith("$normRoot$sepChar")
    }
    if (matches && normRoot.length > bestLen) {
      best = root
      bestLen = normRoot.length
    }
  }
  return best
}

internal fun buildBreadcrumbs(path: String, pathSep: String): List<BreadcrumbSegment> {
  val trimmed = path.trim()
  if (trimmed.isEmpty()) return emptyList()
  if (pathSep == "\\" || (trimmed.length >= 2 && trimmed[1] == ':')) {
    // Windows path like C:\Users\Admin
    val normalized = trimmed.replace('/', '\\')
    val parts = normalized.split('\\').filter { it.isNotEmpty() }
    if (parts.isEmpty()) return emptyList()
    val result = ArrayList<BreadcrumbSegment>(parts.size)
    var acc = ""
    parts.forEachIndexed { idx, part ->
      acc = if (idx == 0 && part.endsWith(':')) {
        "$part\\"
      } else if (acc.endsWith('\\') || acc.isEmpty()) {
        "$acc$part"
      } else {
        "$acc\\$part"
      }
      val displayLabel = if (idx == 0 && parts.size == 1 && part.endsWith(':')) acc else part
      result.add(BreadcrumbSegment(label = displayLabel, fullPath = acc))
    }
    return result
  }

  // POSIX / Android path
  if (trimmed == "/") return listOf(BreadcrumbSegment("/", "/"))
  val parts = trimmed.split('/').filter { it.isNotEmpty() }
  val result = ArrayList<BreadcrumbSegment>(parts.size + 1)
  result.add(BreadcrumbSegment("/", "/"))
  var acc = ""
  parts.forEach { part ->
    acc = "$acc/$part"
    result.add(BreadcrumbSegment(label = part, fullPath = acc))
  }
  return result
}

internal fun formatByteCount(bytes: Long): String {
  if (bytes <= 0L) return "0 B"
  val units = arrayOf("B", "KB", "MB", "GB", "TB")
  var value = bytes.toDouble()
  var idx = 0
  while (value >= 1024.0 && idx < units.lastIndex) {
    value /= 1024.0
    idx++
  }
  return if (idx == 0) {
    "${value.toLong()} B"
  } else {
    String.format(Locale.US, "%.1f %s", value, units[idx])
  }
}

private fun formatTimestampMs(ms: Long): String {
  if (ms <= 0L) return ""
  return runCatching {
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
  }.getOrDefault("")
}
