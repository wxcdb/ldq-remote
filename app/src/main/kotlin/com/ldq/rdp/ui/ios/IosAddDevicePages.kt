package com.ldq.rdp.ui.ios

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.util.Size
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.zxing.Binarizer
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.ldq.rdp.host.AndroidHostCoordinator
import com.ldq.rdp.host.AndroidHostPreferences
import com.ldq.rdp.host.AndroidHostQrGenerator
import com.ldq.rdp.model.AndroidDeviceNameResolver
import com.ldq.rdp.model.DeviceDisplayResolver
import com.ldq.rdp.model.RelayPoolEntry
import com.ldq.rdp.model.expandRelayPoolIds
import com.ldq.rdp.model.filterValidRelayPoolIds
import com.ldq.rdp.model.splitManualPeerHintIps
import com.ldq.rdp.tunnel.PairHostResult
import com.ldq.rdp.tunnel.TunnelClientManager
import com.ldq.rdp.ui.components.minimalTextFieldColors
import com.ldq.rdp.ui.theme.TextPrimary
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/* ------------------------------------------------------------------------------------------ */
/* 添加设备：从原「添加设备」整页拆散后分别落在「我的」页的独立子页                                   */
/*   - IosPairScanPage   扫码配对                                                              */
/*   - IosPairPinPage    输入配对码                                                            */
/*   - IosMyPairCodePage 本机配对码                                                            */
/* ------------------------------------------------------------------------------------------ */

private const val PAIR_HINT_TEXT = "正在进行 P2P 打洞穿透并协商双向加密配对..."

/** 发起一次配对请求（QR 与配对码两种入口共用）。 */
private suspend fun runPairRequest(
  context: Context,
  tunnelManager: TunnelClientManager,
  identityDir: String,
  qrUri: String = "",
  pin: String = "",
  relayPool: List<RelayPoolEntry> = emptyList(),
  selectedPoolIds: List<String> = emptyList(),
  peerHintIp: String = "",
  allowPeerControlMe: Boolean = false,
): Result<PairHostResult> {
  val hostSettings = AndroidHostPreferences.load(context)
  val cleanName = hostSettings.deviceName.trim().ifBlank {
    AndroidDeviceNameResolver.resolve(context)
  }
  val detectedType = if (context.resources.configuration.smallestScreenWidthDp >= 600) "tablet" else "mobile"
  val port = 34880
  val selectedRelays = expandRelayPoolIds(relayPool, selectedPoolIds)
  val combinedRelays = if (qrUri.isNotBlank()) {
    emptyList()
  } else {
    TunnelClientManager.mergeRelayServerEntries(
      existing = selectedRelays,
      discovered = emptyList(),
      defaultPort = port,
    )
  }
  val combinedServer = if (qrUri.isNotBlank()) "" else combinedRelays.joinToString(",") { it.addr }
  val hostScreen = DeviceDisplayResolver.detectRawPhysicalResolution(context)
  val hostStateDir = File(context.filesDir, "ldq-host").absolutePath
  val hostRelays = expandRelayPoolIds(relayPool, hostSettings.relayPoolIds).ifEmpty { combinedRelays }
  return withContext(Dispatchers.IO) {
    tunnelManager.pairHost(
      identityDir = identityDir,
      deviceName = cleanName,
      qrUri = qrUri,
      pinCode = pin,
      serverHost = combinedServer,
      serverPort = port,
      relayServers = combinedRelays,
      timeoutMs = 20_000,
      deviceType = detectedType,
      allowPeerControlMe = allowPeerControlMe,
      hostStateDir = hostStateDir,
      hostName = hostSettings.deviceName.ifBlank { cleanName },
      hostRelayServers = hostRelays,
      hostScreenWidth = hostScreen.first,
      hostScreenHeight = hostScreen.second,
      peerHintIps = splitManualPeerHintIps(peerHintIp),
    )
  }
}

@Composable
private fun PairStatusCard(text: String) {
  IosCard {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      CircularProgressIndicator(
        modifier = Modifier.size(16.dp),
        strokeWidth = 2.dp,
        color = Ios.tint(),
      )
      Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
        color = TextPrimary,
      )
    }
  }
}

@Composable
private fun PairErrorCard(text: String) {
  IosCard {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.Top,
    ) {
      IosIcon(
        glyph = IosGlyph.INFO,
        tint = Ios.red(),
        modifier = Modifier
          .padding(top = 1.dp)
          .size(16.dp),
        strokeWidth = 1.9f,
      )
      Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
        color = Ios.red(),
      )
    }
  }
}

/* ------------------------------------------------------------------------------------------ */
/* 扫码配对                                                                                    */
/* ------------------------------------------------------------------------------------------ */

@Composable
fun IosPairScanPage(
  relayPool: List<RelayPoolEntry>,
  selectedPoolIds: List<String> = emptyList(),
  onBack: () -> Unit,
  onSwitchToPin: () -> Unit,
  onPaired: (PairHostResult) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val tunnelManager = remember { TunnelClientManager() }
  val identityDir = remember { File(context.filesDir, "ldq-tunnel").absolutePath }

  var isPairing by remember { mutableStateOf(false) }
  var statusHint by remember { mutableStateOf<String?>(null) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var scanCooldownKey by remember { mutableIntStateOf(0) }

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  val permissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { granted ->
    hasCameraPermission = granted
    if (!granted) {
      errorText = "未授予相机权限，您仍可切换至「输入配对码」完成配对"
    }
  }

  fun submitQr(rawUri: String) {
    if (isPairing) return
    errorText = null
    statusHint = PAIR_HINT_TEXT
    isPairing = true
    scope.launch {
      val result = runPairRequest(
        context = context,
        tunnelManager = tunnelManager,
        identityDir = identityDir,
        qrUri = rawUri,
        relayPool = relayPool,
        selectedPoolIds = selectedPoolIds,
      )
      isPairing = false
      statusHint = null
      result.onSuccess { paired ->
        AndroidHostCoordinator.refreshTrustedClients(context)
        onPaired(paired)
      }.onFailure { err ->
        errorText = err.message ?: "配对失败，请重试"
        scanCooldownKey += 1
      }
    }
  }

  BackHandler(enabled = !isPairing) { onBack() }

  IosPage(
    title = "扫码配对",
    onBack = { if (!isPairing) onBack() },
    trailing = {
      if (isPairing) {
        CircularProgressIndicator(
          modifier = Modifier.size(18.dp),
          strokeWidth = 2.dp,
          color = Ios.tint(),
        )
      }
    },
  ) {
    QrScannerSection(
      hasCameraPermission = hasCameraPermission,
      isPairing = isPairing,
      rescanKey = scanCooldownKey,
      onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
      onSwitchToPin = { if (!isPairing) onSwitchToPin() },
      onQrDetected = { rawUri ->
        if (rawUri.startsWith("ldq://pair", ignoreCase = true)) {
          submitQr(rawUri)
        } else {
          errorText = "检测到非「LDQ远程」配对二维码，请扫描被控端「LDQ远程」上的二维码"
        }
      },
    )

    if (isPairing && statusHint != null) {
      PairStatusCard(statusHint.orEmpty())
    }
    if (!errorText.isNullOrBlank()) {
      PairErrorCard(errorText.orEmpty())
    }

    IosCard {
      IosRow(
        title = "改用输入配对码",
        subtitle = "输入对方屏幕上显示的一次性配对码",
        glyph = IosGlyph.KEYBOARD,
        glyphTint = Color(0xFF5856D6),
        showChevron = true,
        onClick = { if (!isPairing) onSwitchToPin() },
      )
    }
    IosFootnote("配对成功后两端自动互加设备，配对码 2 分钟内有效。")
  }
}

/* ------------------------------------------------------------------------------------------ */
/* 输入配对码                                                                                  */
/* ------------------------------------------------------------------------------------------ */

@Composable
fun IosPairPinPage(
  relayPool: List<RelayPoolEntry>,
  defaultSelectedPoolIds: List<String>,
  onOpenPoolSettings: () -> Unit,
  onBack: () -> Unit,
  onSwitchToScan: () -> Unit,
  onPaired: (PairHostResult) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val textFieldColors = minimalTextFieldColors()
  val tunnelManager = remember { TunnelClientManager() }
  val identityDir = remember { File(context.filesDir, "ldq-tunnel").absolutePath }

  var pinCode by remember { mutableStateOf("") }
  var peerHintIp by remember { mutableStateOf("") }
  var allowPeerControlMe by remember { mutableStateOf(false) }
  val selectedPoolIds = remember(defaultSelectedPoolIds, relayPool) {
    filterValidRelayPoolIds(defaultSelectedPoolIds, relayPool)
      .ifEmpty { relayPool.map { it.id } }
  }
  val selectedRelayItemCount = selectedPoolIds.size
  var isPairing by remember { mutableStateOf(false) }
  var statusHint by remember { mutableStateOf<String?>(null) }
  var errorText by remember { mutableStateOf<String?>(null) }

  val cleanPin = pinCode.uppercase().filter { it in '0'..'9' || it in 'A'..'Z' }

  fun submitPair() {
    if (isPairing || cleanPin.length !in 8..12) return
    errorText = null
    statusHint = PAIR_HINT_TEXT
    isPairing = true
    scope.launch {
      val result = runPairRequest(
        context = context,
        tunnelManager = tunnelManager,
        identityDir = identityDir,
        pin = cleanPin,
        relayPool = relayPool,
        selectedPoolIds = selectedPoolIds,
        peerHintIp = peerHintIp,
        allowPeerControlMe = allowPeerControlMe,
      )
      isPairing = false
      statusHint = null
      result.onSuccess { paired ->
        AndroidHostCoordinator.refreshTrustedClients(context)
        onPaired(paired)
      }.onFailure { err ->
        errorText = err.message ?: "配对失败，请重试"
      }
    }
  }

  BackHandler(enabled = !isPairing) { onBack() }

  IosPage(
    title = "输入配对码",
    onBack = { if (!isPairing) onBack() },
    trailing = {
      if (isPairing) {
        CircularProgressIndicator(
          modifier = Modifier.size(18.dp),
          strokeWidth = 2.dp,
          color = Ios.tint(),
        )
      }
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      IosGroupLabel("配对码")
      IosCard {
        IosInputRow(
          label = "输入",
          value = pinCode,
          onValueChange = { input ->
            pinCode = input
              .uppercase()
              .filter { it in '0'..'9' || it in 'A'..'Z' || it == '-' || it == ' ' }
              .take(16)
            if (errorText != null) errorText = null
          },
          placeholder = "K7M3P-9WQ2R",
          monospace = true,
          fontSize = 20,
          capitalization = KeyboardCapitalization.Characters,
          enabled = !isPairing,
        )
      }
      IosFootnote("不区分大小写，空格与横杠会被忽略；同 Wi-Fi 下可自动发现。")
    }

    OutlinedTextField(
      value = peerHintIp,
      onValueChange = { peerHintIp = it },
      label = { Text("对端虚拟网或局域网 IP（可选）") },
      placeholder = { Text("例如 100.64.0.2 或 10.126.126.2") },
      singleLine = true,
      enabled = !isPairing,
      colors = textFieldColors,
      modifier = Modifier.fillMaxWidth(),
    )

    IosCard {
      IosSwitchRow(
        title = "允许对方控制本机",
        subtitle = "配对后可在设备详情中随时关闭",
        checked = allowPeerControlMe,
        enabled = !isPairing,
        onCheckedChange = { allowPeerControlMe = it },
      )
    }

    IosCard {
      IosRow(
        title = "跨网中转节点",
        subtitle = if (relayPool.isEmpty()) {
          "还没有云节点，点击添加"
        } else {
          "已启用 $selectedRelayItemCount 个 · 点击管理"
        },
        glyph = IosGlyph.CLOUD,
        glyphTint = Ios.tint(),
        showChevron = true,
        onClick = { if (!isPairing) onOpenPoolSettings() },
      )
    }

    IosPrimaryButton(
      text = if (isPairing) "配对中…" else "立即配对",
      enabled = !isPairing && cleanPin.length in 8..12,
      onClick = { submitPair() },
    )

    if (isPairing && statusHint != null) {
      PairStatusCard(statusHint.orEmpty())
    }
    if (!errorText.isNullOrBlank()) {
      PairErrorCard(errorText.orEmpty())
    }

    IosCard {
      IosRow(
        title = "改用扫码配对",
        subtitle = "扫描对方屏幕上的配对二维码",
        glyph = IosGlyph.CAMERA,
        glyphTint = Ios.tint(),
        showChevron = true,
        onClick = { if (!isPairing) onSwitchToScan() },
      )
    }
    IosFootnote("配对成功后两端自动互加设备，配对码 2 分钟内有效。")
  }
}

/* ------------------------------------------------------------------------------------------ */
/* 本机配对码                                                                                  */
/* ------------------------------------------------------------------------------------------ */

@Composable
fun IosMyPairCodePage(
  onBack: () -> Unit,
  onInboundPaired: () -> Unit,
) {
  val context = LocalContext.current
  val hostState by AndroidHostCoordinator.uiState.collectAsStateWithLifecycle()

  var copiedMyPinFeedback by remember { mutableStateOf(false) }
  var inboundPairedHandled by remember { mutableStateOf(false) }
  var myCodeAutoStarted by remember { mutableStateOf(false) }
  var sawActivePairing by remember { mutableStateOf(false) }

  DisposableEffect(Unit) {
    AndroidHostCoordinator.setUiScreenVisible(true)
    onDispose { AndroidHostCoordinator.setUiScreenVisible(false) }
  }

  LaunchedEffect(
    hostState.running,
    hostState.starting,
    hostState.pairing?.active,
    hostState.pairing?.consumed,
  ) {
    val curPairing = hostState.pairing
    if (curPairing?.active == true) {
      sawActivePairing = true
    }
    if (!hostState.running && !hostState.starting && !myCodeAutoStarted) {
      myCodeAutoStarted = true
      AndroidHostCoordinator.startStandbyForPairingIfIdle(context)
    } else if (
      hostState.running &&
      (curPairing == null || (!curPairing.active && (!curPairing.consumed || !sawActivePairing)))
    ) {
      AndroidHostCoordinator.startPairing()
    }
  }

  LaunchedEffect(hostState.pairing?.consumed, sawActivePairing) {
    if (sawActivePairing && hostState.pairing?.consumed == true && !inboundPairedHandled) {
      inboundPairedHandled = true
      onInboundPaired()
    }
  }

  LaunchedEffect(copiedMyPinFeedback) {
    if (copiedMyPinFeedback) {
      delay(2000L)
      copiedMyPinFeedback = false
    }
  }

  fun copyPin(pin: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("ldq-pair-pin", pin))
    copiedMyPinFeedback = true
  }

  IosPage(title = "本机配对码", onBack = onBack) {
    val curPairing = hostState.pairing
    when {
      curPairing != null && curPairing.consumed -> {
        IosCard {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Ios.green().copy(alpha = 0.12f)),
              contentAlignment = Alignment.Center,
            ) {
              IosIcon(IosGlyph.CHECK, Ios.green(), Modifier.size(19.dp), strokeWidth = 2.4f)
            }
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = "配对成功",
                style = MaterialTheme.typography.bodyLarge.copy(
                  fontSize = 17.sp,
                  fontWeight = FontWeight.SemiBold,
                ),
                color = TextPrimary,
              )
              Text(
                text = "已授权「${curPairing.pairedDeviceName.ifBlank { "控制设备" }}」",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = Ios.secondaryLabel(),
              )
            }
          }
        }
      }

      !hostState.running -> {
        IosCard {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = Ios.tint(),
            )
            Text(
              text = hostState.lastError.ifBlank { "正在启动本机被控待机…" },
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
              color = if (hostState.lastError.isNotBlank()) Ios.red() else TextPrimary,
            )
          }
        }
      }

      curPairing == null -> {
        IosCard {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = Ios.tint(),
            )
            Text(
              text = "正在生成配对码…",
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
              color = TextPrimary,
            )
          }
        }
      }

      else -> {
        val qrBitmap = remember(curPairing.uri) {
          AndroidHostQrGenerator.generateBitmap(curPairing.uri, 512)?.asImageBitmap()
        }
        val pinDisplay = curPairing.formattedPinCode.ifBlank { curPairing.pinCode }
        IosCard {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            if (qrBitmap != null) {
              Box(
                modifier = Modifier
                  .size(212.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(Color.White)
                  .padding(10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Image(
                  bitmap = qrBitmap,
                  contentDescription = "本机配对二维码",
                  modifier = Modifier.fillMaxSize(),
                )
              }
            }
            Text(
              text = pinDisplay,
              style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
              ),
              fontFamily = FontFamily.Monospace,
              color = TextPrimary,
            )
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Ios.tint().copy(alpha = 0.12f))
                .iosClickable { copyPin(curPairing.pinCode) }
                .padding(horizontal = 14.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              IosIcon(
                glyph = if (copiedMyPinFeedback) IosGlyph.CHECK else IosGlyph.KEYBOARD,
                tint = Ios.tint(),
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.0f,
              )
              Text(
                text = if (copiedMyPinFeedback) "已复制" else "复制配对码",
                style = MaterialTheme.typography.labelLarge.copy(
                  fontSize = 15.sp,
                  fontWeight = FontWeight.SemiBold,
                ),
                color = Ios.tint(),
              )
            }
            Text(
              text = "有效期 ${curPairing.remainingSec}s · 剩余尝试 " +
                "${(curPairing.maxAttempts - curPairing.failedAttempts).coerceAtLeast(0)}/${curPairing.maxAttempts} 次",
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
              color = Ios.tertiaryLabel(),
            )
          }
        }

        IosPrimaryButton(
          text = "换一组配对码",
          color = Ios.fill(),
          contentColor = TextPrimary,
          onClick = {
            sawActivePairing = false
            AndroidHostCoordinator.startPairing()
          },
        )
      }
    }

    IosFootnote("让对方在「我的 → 扫码配对」对准这个二维码，或手动输入配对码。")
  }
}

@Composable
private fun QrScannerSection(
  hasCameraPermission: Boolean,
  isPairing: Boolean,
  rescanKey: Int,
  onRequestPermission: () -> Unit,
  onSwitchToPin: () -> Unit,
  onQrDetected: (String) -> Unit,
) {
  if (!hasCameraPermission) {
    IosCard {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .size(50.dp)
            .clip(CircleShape)
            .background(Ios.tint().copy(alpha = 0.10f)),
          contentAlignment = Alignment.Center,
        ) {
          IosIcon(IosGlyph.CAMERA, Ios.tint(), Modifier.size(24.dp), strokeWidth = 1.9f)
        }
        Text(
          text = "需要相机权限",
          style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
          color = TextPrimary,
        )
        Text(
          text = "扫描对方屏幕上的配对二维码需要访问相机",
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
          color = Ios.tertiaryLabel(),
          textAlign = TextAlign.Center,
        )
        IosPrimaryButton(
          text = "允许相机权限",
          height = 44.dp,
          onClick = onRequestPermission,
          modifier = Modifier.padding(top = 4.dp),
        )
        IosTextButton(text = "改用配对码", onClick = onSwitchToPin)
      }
    }
    return
  }

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
  val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
  val previewView = remember(context) {
    PreviewView(context).apply {
      layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )
      scaleType = PreviewView.ScaleType.FILL_CENTER
    }
  }
  val handled = remember { AtomicBoolean(false) }
  var boundCamera by remember { mutableStateOf<Camera?>(null) }
  var zoom2x by remember { mutableStateOf(false) }

  LaunchedEffect(rescanKey) {
    if (rescanKey > 0) {
      handled.set(false)
    }
  }

  LaunchedEffect(boundCamera, zoom2x) {
    val cam = boundCamera ?: return@LaunchedEffect
    val zoomState = cam.cameraInfo.zoomState.value
    val targetZoom = if (zoom2x) {
      2.0f.coerceAtMost(zoomState?.maxZoomRatio ?: 2.0f)
    } else {
      zoomState?.minZoomRatio?.coerceAtLeast(1.0f) ?: 1.0f
    }
    cam.cameraControl.setZoomRatio(targetZoom)
  }

  DisposableEffect(lifecycleOwner, previewView) {
    var cameraProvider: ProcessCameraProvider? = null
    val providerFuture = ProcessCameraProvider.getInstance(context)
    val qrReader = QRCodeReader()
    val qrHints = mapOf(
      DecodeHintType.TRY_HARDER to true,
      DecodeHintType.ALSO_INVERTED to true,
      DecodeHintType.CHARACTER_SET to "UTF-8",
    )
    var lastRejectedAtMs = 0L

    providerFuture.addListener(
      {
        val provider = runCatching { providerFuture.get() }.getOrNull() ?: return@addListener
        cameraProvider = provider
        val resolutionSelector = ResolutionSelector.Builder()
          .setResolutionStrategy(
            ResolutionStrategy(
              Size(1920, 1080),
              ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
            ),
          )
          .build()
        val preview = Preview.Builder()
          .setResolutionSelector(resolutionSelector)
          .build()
          .apply {
            surfaceProvider = previewView.surfaceProvider
          }
        val analysis = ImageAnalysis.Builder()
          .setResolutionSelector(resolutionSelector)
          .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
          .build()
          .apply {
            setAnalyzer(analysisExecutor) { image ->
              try {
                if (isPairing || handled.get()) return@setAnalyzer
                val text = decodeQrFromYuvImage(image, qrReader, qrHints) ?: return@setAnalyzer
                if (text.startsWith("ldq://pair", ignoreCase = true)) {
                  if (handled.compareAndSet(false, true)) {
                    mainExecutor.execute { onQrDetected(text) }
                  }
                } else {
                  val now = System.currentTimeMillis()
                  if (now - lastRejectedAtMs > 1500L) {
                    lastRejectedAtMs = now
                    mainExecutor.execute { onQrDetected(text) }
                  }
                }
              } finally {
                image.close()
              }
            }
          }

        runCatching {
          provider.unbindAll()
          boundCamera = provider.bindToLifecycle(
            lifecycleOwner,
            CameraSelector.DEFAULT_BACK_CAMERA,
            preview,
            analysis,
          )
        }
      },
      mainExecutor,
    )

    onDispose {
      boundCamera = null
      runCatching { cameraProvider?.unbindAll() }
    }
  }

  DisposableEffect(Unit) {
    onDispose { analysisExecutor.shutdown() }
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(340.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(Color.Black)
      .pointerInput(boundCamera) {
        detectTapGestures { tapOffset ->
          val cam = boundCamera ?: return@detectTapGestures
          val point = previewView.meteringPointFactory.createPoint(tapOffset.x, tapOffset.y)
          val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
          )
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
          cam.cameraControl.startFocusAndMetering(action)
        }
      },
  ) {
    AndroidView(
      factory = { previewView },
      modifier = Modifier.fillMaxSize(),
    )
    Canvas(modifier = Modifier.fillMaxSize()) {
      val boxSide = minOf(size.width, size.height) * 0.66f
      val left = (size.width - boxSide) / 2f
      val top = (size.height - boxSide) / 2f
      val right = left + boxSide
      val bottom = top + boxSide
      val arm = 22.dp.toPx()
      val stroke = 3.dp.toPx()
      val frameColor = Color.White.copy(alpha = 0.92f)
      drawRect(color = Color.Black.copy(alpha = 0.28f), topLeft = Offset.Zero, size = ComposeSize(size.width, top))
      drawRect(color = Color.Black.copy(alpha = 0.28f), topLeft = Offset(0f, bottom), size = ComposeSize(size.width, size.height - bottom))
      drawRect(color = Color.Black.copy(alpha = 0.28f), topLeft = Offset(0f, top), size = ComposeSize(left, boxSide))
      drawRect(color = Color.Black.copy(alpha = 0.28f), topLeft = Offset(right, top), size = ComposeSize(size.width - right, boxSide))
      drawLine(frameColor, Offset(left, top), Offset(left + arm, top), stroke)
      drawLine(frameColor, Offset(left, top), Offset(left, top + arm), stroke)
      drawLine(frameColor, Offset(right, top), Offset(right - arm, top), stroke)
      drawLine(frameColor, Offset(right, top), Offset(right, top + arm), stroke)
      drawLine(frameColor, Offset(left, bottom), Offset(left + arm, bottom), stroke)
      drawLine(frameColor, Offset(left, bottom), Offset(left, bottom - arm), stroke)
      drawLine(frameColor, Offset(right, bottom), Offset(right - arm, bottom), stroke)
      drawLine(frameColor, Offset(right, bottom), Offset(right, bottom - arm), stroke)
    }
    Row(
      modifier = Modifier
        .align(Alignment.TopEnd)
        .padding(12.dp)
        .clip(RoundedCornerShape(50))
        .background(Color.Black.copy(alpha = 0.42f))
        .iosClickable { zoom2x = !zoom2x }
        .padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Text(
        text = if (zoom2x) "2x" else "1x",
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        color = Color.White,
      )
      Text(
        text = "轻点放大",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
        color = Color.White.copy(alpha = 0.75f),
      )
    }
    Text(
      text = "将二维码放入框内",
      style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
      color = Color.White,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 14.dp)
        .clip(RoundedCornerShape(50))
        .background(Color.Black.copy(alpha = 0.42f))
        .padding(horizontal = 14.dp, vertical = 7.dp),
    )
  }
  IosFootnote("识别到二维码会自动开始配对，也可以点击画面对焦。")
}

private fun decodeQrFromYuvImage(
  image: ImageProxy,
  reader: QRCodeReader,
  hints: Map<DecodeHintType, Any>,
): String? {
  val plane = image.planes.firstOrNull() ?: return null
  val width = image.width
  val height = image.height
  if (width <= 0 || height <= 0) return null

  val yBytes = extractYLuminance(plane, width, height)
  val fullSource = PlanarYUVLuminanceSource(yBytes, width, height, 0, 0, width, height, false)

  // First decode inside the center 72% square so bright LCD/OLED screen QRs aren't
  // washed out by dark surroundings, trying both Hybrid and GlobalHistogram binarizers.
  if (width >= 200 && height >= 200) {
    val cropSize = (minOf(width, height) * 0.76f).toInt().coerceAtLeast(160)
    val cropLeft = (width - cropSize) / 2
    val cropTop = (height - cropSize) / 2
    val centerSource = PlanarYUVLuminanceSource(
      yBytes,
      width,
      height,
      cropLeft,
      cropTop,
      cropSize,
      cropSize,
      false,
    )
    tryDecodeWithBinarizer(reader, hints, HybridBinarizer(centerSource))?.let { return it }
    tryDecodeWithBinarizer(reader, hints, GlobalHistogramBinarizer(centerSource))?.let { return it }
  }

  tryDecodeWithBinarizer(reader, hints, HybridBinarizer(fullSource))?.let { return it }
  return tryDecodeWithBinarizer(reader, hints, GlobalHistogramBinarizer(fullSource))
}

private fun extractYLuminance(plane: ImageProxy.PlaneProxy, width: Int, height: Int): ByteArray {
  val buffer = plane.buffer
  val rowStride = plane.rowStride
  val pixelStride = plane.pixelStride
  if (pixelStride == 1 && rowStride == width) {
    val out = ByteArray(width * height)
    buffer.get(out, 0, minOf(out.size, buffer.remaining()))
    return out
  }
  val dense = ByteArray(width * height)
  val rowBuffer = ByteArray(rowStride)
  for (row in 0 until height) {
    val toRead = minOf(rowStride, buffer.remaining())
    if (toRead <= 0) break
    buffer.get(rowBuffer, 0, toRead)
    if (pixelStride == 1) {
      System.arraycopy(rowBuffer, 0, dense, row * width, minOf(width, toRead))
    } else {
      val dstOffset = row * width
      var srcIdx = 0
      for (col in 0 until width) {
        if (srcIdx >= toRead) break
        dense[dstOffset + col] = rowBuffer[srcIdx]
        srcIdx += pixelStride
      }
    }
  }
  return dense
}

private fun tryDecodeWithBinarizer(
  reader: QRCodeReader,
  hints: Map<DecodeHintType, Any>,
  binarizer: Binarizer,
): String? {
  return try {
    reader.decode(BinaryBitmap(binarizer), hints).text?.trim()
  } catch (_: Throwable) {
    null
  } finally {
    reader.reset()
  }
}
