package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.domain.logic.HealthAlert
import com.example.domain.model.FoodProduct
import com.example.domain.model.QualitativeEvaluation
import com.example.ui.components.EcoScoreBadge
import com.example.ui.components.HealthAlertsSection
import com.example.ui.components.HealthProfileIconButton
import com.example.ui.components.NovaBadge
import com.example.ui.components.NutriScoreBadge
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.QualityScorePill
import com.example.ui.viewmodel.ScanLookupUiState
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

@Composable
fun ScannerScreen(
  scanLookupState: ScanLookupUiState,
  compareProducts: List<FoodProduct>,
  activeAlertCount: Int,
  isFamilyMode: Boolean,
  onBarcodeDetected: (String) -> Unit,
  onDismissResult: () -> Unit,
  onOpenManualEntry: () -> Unit,
  onOpenSearch: () -> Unit,
  onOpenHealthProfile: () -> Unit,
  onAddToCompare: (FoodProduct) -> Unit,
  onAddToShoppingList: (FoodProduct) -> Unit,
  onFindAlternatives: (FoodProduct) -> Unit,
  onLogToDailyDiary: (FoodProduct) -> Unit,
  onNavigateToCompare: () -> Unit,
  onOpenProductDetail: (FoodProduct) -> Unit,
  onNotifyMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val view = LocalView.current

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
    }

  val photoNoBarcodeMsg = stringResource(R.string.scanner_photo_no_barcode)
  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        try {
          val image = InputImage.fromFilePath(context, uri)
          val options =
            BarcodeScannerOptions.Builder()
              .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_QR_CODE,
              )
              .build()
          val client = BarcodeScanning.getClient(options)
          client
            .process(image)
            .addOnSuccessListener { barcodes ->
              val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
              if (raw != null) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onBarcodeDetected(raw)
              } else {
                onNotifyMessage(photoNoBarcodeMsg)
              }
              client.close()
            }
            .addOnFailureListener {
              onNotifyMessage(photoNoBarcodeMsg)
              client.close()
            }
        } catch (_: Exception) {
          onNotifyMessage(photoNoBarcodeMsg)
        }
      }
    }

  Box(modifier = modifier.fillMaxSize()) {
    if (hasCameraPermission) {
      LiveBarcodeCameraViewport(
        isPaused = scanLookupState !is ScanLookupUiState.Idle,
        activeAlertCount = activeAlertCount,
        isFamilyMode = isFamilyMode,
        onBarcodeFound = { code ->
          view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
          onBarcodeDetected(code)
        },
        onOpenManualEntry = onOpenManualEntry,
        onOpenSearch = onOpenSearch,
        onOpenHealthProfile = onOpenHealthProfile,
        onPickPhoto = {
          photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        },
        compareCount = compareProducts.size,
        onNavigateToCompare = onNavigateToCompare,
      )
    } else {
      ScannerPermissionOnboarding(
        compareCount = compareProducts.size,
        activeAlertCount = activeAlertCount,
        isFamilyMode = isFamilyMode,
        onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
        onOpenManualEntry = onOpenManualEntry,
        onOpenSearch = onOpenSearch,
        onOpenHealthProfile = onOpenHealthProfile,
        onPickPhoto = {
          photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        },
        onNavigateToCompare = onNavigateToCompare,
      )
    }

    // Loading / Error / NotFound status overlay
    when (scanLookupState) {
      is ScanLookupUiState.Loading -> {
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
          shape = MaterialTheme.shapes.large,
          tonalElevation = 6.dp,
          modifier = Modifier.align(Alignment.Center).padding(24.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(26.dp))
            Column {
              Text(
                text = stringResource(R.string.scanner_searching_barcode),
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                text = scanLookupState.barcode,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
      is ScanLookupUiState.NotFound -> {
        LookupMessageBanner(
          title = "Código ${scanLookupState.barcode} no encontrado",
          message = stringResource(R.string.scanner_product_not_found),
          onDismiss = onDismissResult,
          onSearchInstead = {
            onDismissResult()
            onOpenSearch()
          },
          modifier = Modifier.align(Alignment.Center).padding(24.dp),
        )
      }
      is ScanLookupUiState.Error -> {
        LookupMessageBanner(
          title = "Error de consulta",
          message = scanLookupState.message,
          onDismiss = onDismissResult,
          onSearchInstead = {
            onDismissResult()
            onOpenSearch()
          },
          modifier = Modifier.align(Alignment.Center).padding(24.dp),
        )
      }
      is ScanLookupUiState.ProductFound -> {
        val eval = scanLookupState.evaluation
        val isAlreadyInCompare = compareProducts.any { it.barcode == eval.product.barcode }
        ScannedProductBottomSheet(
          evaluation = eval,
          alerts = scanLookupState.alerts,
          isInCompare = isAlreadyInCompare,
          compareCount = compareProducts.size,
          onAddToCompare = { onAddToCompare(eval.product) },
          onCompareNow = {
            if (!isAlreadyInCompare) {
              onAddToCompare(eval.product)
            }
            onDismissResult()
            onNavigateToCompare()
          },
          onViewFullDetail = {
            onDismissResult()
            onOpenProductDetail(eval.product)
          },
          onAddToShoppingList = {
            onDismissResult()
            onAddToShoppingList(eval.product)
          },
          onFindAlternatives = {
            onDismissResult()
            onFindAlternatives(eval.product)
          },
          onLogToDailyDiary = {
            onDismissResult()
            onLogToDailyDiary(eval.product)
          },
          onDismiss = onDismissResult,
        )
      }
      ScanLookupUiState.Idle -> Unit
    }
  }
}

@Composable
private fun LiveBarcodeCameraViewport(
  isPaused: Boolean,
  activeAlertCount: Int,
  isFamilyMode: Boolean,
  onBarcodeFound: (String) -> Unit,
  onOpenManualEntry: () -> Unit,
  onOpenSearch: () -> Unit,
  onOpenHealthProfile: () -> Unit,
  onPickPhoto: () -> Unit,
  compareCount: Int,
  onNavigateToCompare: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var torchEnabled by remember { mutableStateOf(false) }

  val barcodeScanner = remember {
    val options =
      BarcodeScannerOptions.Builder()
        .setBarcodeFormats(
          Barcode.FORMAT_EAN_13,
          Barcode.FORMAT_EAN_8,
          Barcode.FORMAT_UPC_A,
          Barcode.FORMAT_UPC_E,
          Barcode.FORMAT_CODE_128,
          Barcode.FORMAT_QR_CODE,
        )
        .build()
    BarcodeScanning.getClient(options)
  }

  val cameraController = remember {
    LifecycleCameraController(context).apply {
      cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
      setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
    }
  }

  DisposableEffect(lifecycleOwner, isPaused) {
    val executor = ContextCompat.getMainExecutor(context)
    cameraController.bindToLifecycle(lifecycleOwner)
    if (!isPaused) {
      cameraController.setImageAnalysisAnalyzer(
        executor,
        MlKitAnalyzer(
          listOf(barcodeScanner),
          CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
          executor,
        ) { result: MlKitAnalyzer.Result? ->
          val barcodes = result?.getValue(barcodeScanner)
          val code = barcodes?.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
          if (code != null) {
            onBarcodeFound(code)
          }
        },
      )
    } else {
      cameraController.clearImageAnalysisAnalyzer()
    }

    onDispose {
      cameraController.clearImageAnalysisAnalyzer()
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      cameraController.unbind()
      barcodeScanner.close()
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AndroidView(
      factory = { ctx ->
        PreviewView(ctx).apply {
          implementationMode = PreviewView.ImplementationMode.COMPATIBLE
          scaleType = PreviewView.ScaleType.FILL_CENTER
          controller = cameraController
        }
      },
      modifier = Modifier.fillMaxSize(),
    )

    ScannerReticleOverlay(
      isPaused = isPaused,
      modifier = Modifier.fillMaxSize(),
    )

    // Top Header Bar over camera
    Column(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          color = Color.Black.copy(alpha = 0.55f),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.weight(1f),
        ) {
          Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
            )
            Text(
              text =
                if (isPaused) stringResource(R.string.scanner_paused_hint)
                else stringResource(R.string.scanner_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.85f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Spacer(Modifier.width(8.dp))

        Surface(
          color = Color.Black.copy(alpha = 0.55f),
          shape = CircleShape,
        ) {
          HealthProfileIconButton(
            activeCount = activeAlertCount,
            isFamilyMode = isFamilyMode,
            onClick = onOpenHealthProfile,
            tint = Color.White,
          )
        }

        Spacer(Modifier.width(6.dp))

        FilledTonalIconButton(
          onClick = {
            torchEnabled = !torchEnabled
            cameraController.enableTorch(torchEnabled)
          },
          colors =
            IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = Color.Black.copy(alpha = 0.55f),
              contentColor = Color.White,
            ),
          modifier = Modifier.minimumInteractiveComponentSize().testTag("torch_toggle_button"),
        ) {
          Icon(
            imageVector =
              if (torchEnabled) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
            contentDescription = stringResource(R.string.scanner_torch_toggle),
          )
        }
      }
    }

    // Bottom Quick Actions & Compare Tray
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
      AnimatedVisibility(visible = compareCount > 0) {
        CompareTrayFloatingPill(
          count = compareCount,
          onClick = onNavigateToCompare,
        )
      }

      Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 4.dp,
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
      ) {
        Row(
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
          TextButton(
            onClick = onOpenManualEntry,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("manual_barcode_button"),
          ) {
            Icon(Icons.Outlined.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.scanner_enter_barcode))
          }
          TextButton(
            onClick = onOpenSearch,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("search_product_button"),
          ) {
            Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.scanner_search_product))
          }
          TextButton(
            onClick = onPickPhoto,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("pick_image_button"),
          ) {
            Icon(Icons.Outlined.ImageSearch, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.scanner_pick_image))
          }
        }
      }
    }
  }
}

@Composable
private fun ScannerReticleOverlay(
  isPaused: Boolean,
  modifier: Modifier = Modifier,
) {
  val accentColor = MaterialTheme.colorScheme.primary
  val beamColor = MaterialTheme.colorScheme.secondary
  val transition = rememberInfiniteTransition(label = "scan_beam")
  val beamProgress by
    transition.animateFloat(
      initialValue = 0.1f,
      targetValue = 0.9f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1700, easing = LinearEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "beam_y",
    )

  Canvas(
    modifier = modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
  ) {
    val boxWidth = (size.width * 0.74f).coerceAtMost(320.dp.toPx())
    val boxHeight = (boxWidth * 0.56f).coerceAtMost(size.height * 0.36f)
    val left = (size.width - boxWidth) / 2f
    val top = (size.height - boxHeight) / 2f - 24.dp.toPx()

    drawRect(color = Color.Black.copy(alpha = 0.44f))

    drawRoundRect(
      color = Color.Transparent,
      topLeft = Offset(left, top),
      size = Size(boxWidth, boxHeight),
      cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
      blendMode = BlendMode.Clear,
    )

    val cornerLen = 28.dp.toPx()
    val stroke = 4.dp.toPx()
    val cornerColor = if (isPaused) Color.White.copy(alpha = 0.55f) else accentColor

    // Top-left
    drawLine(cornerColor, Offset(left, top + cornerLen), Offset(left, top), stroke, StrokeCap.Round)
    drawLine(cornerColor, Offset(left, top), Offset(left + cornerLen, top), stroke, StrokeCap.Round)
    // Top-right
    drawLine(cornerColor, Offset(left + boxWidth - cornerLen, top), Offset(left + boxWidth, top), stroke, StrokeCap.Round)
    drawLine(cornerColor, Offset(left + boxWidth, top), Offset(left + boxWidth, top + cornerLen), stroke, StrokeCap.Round)
    // Bottom-left
    drawLine(cornerColor, Offset(left, top + boxHeight - cornerLen), Offset(left, top + boxHeight), stroke, StrokeCap.Round)
    drawLine(cornerColor, Offset(left, top + boxHeight), Offset(left + cornerLen, top + boxHeight), stroke, StrokeCap.Round)
    // Bottom-right
    drawLine(cornerColor, Offset(left + boxWidth - cornerLen, top + boxHeight), Offset(left + boxWidth, top + boxHeight), stroke, StrokeCap.Round)
    drawLine(cornerColor, Offset(left + boxWidth, top + boxHeight - cornerLen), Offset(left + boxWidth, top + boxHeight), stroke, StrokeCap.Round)

    if (!isPaused) {
      val y = top + boxHeight * beamProgress
      drawLine(
        color = beamColor.copy(alpha = 0.9f),
        start = Offset(left + 14.dp.toPx(), y),
        end = Offset(left + boxWidth - 14.dp.toPx(), y),
        strokeWidth = 2.5.dp.toPx(),
        cap = StrokeCap.Round,
      )
    }

    drawRoundRect(
      color = Color.White.copy(alpha = 0.25f),
      topLeft = Offset(left, top),
      size = Size(boxWidth, boxHeight),
      cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
      style = Stroke(width = 1.dp.toPx()),
    )
  }
}

@Composable
private fun ScannerPermissionOnboarding(
  compareCount: Int,
  activeAlertCount: Int,
  isFamilyMode: Boolean,
  onRequestPermission: () -> Unit,
  onOpenManualEntry: () -> Unit,
  onOpenSearch: () -> Unit,
  onOpenHealthProfile: () -> Unit,
  onPickPhoto: () -> Unit,
  onNavigateToCompare: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 16.dp),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.displaySmall,
          color = MaterialTheme.colorScheme.primary,
        )
        HealthProfileIconButton(
          activeCount = activeAlertCount,
          isFamilyMode = isFamilyMode,
          onClick = onOpenHealthProfile,
        )
      }
      Text(
        text = stringResource(R.string.scanner_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
      )

      Spacer(Modifier.height(18.dp))

      Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(18.dp),
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_scanner_hero),
            contentDescription = stringResource(R.string.scanner_camera_permission_title),
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxWidth()
              .height(180.dp)
              .clip(MaterialTheme.shapes.large),
          )
          Spacer(Modifier.height(16.dp))
          Text(
            text = stringResource(R.string.scanner_camera_permission_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.scanner_camera_permission_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.height(18.dp))
          Button(
            onClick = onRequestPermission,
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("request_camera_button"),
          ) {
            Icon(Icons.Outlined.CameraAlt, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.scanner_grant_camera))
          }
        }
      }

      Spacer(Modifier.height(16.dp))

      Text(
        text = "Otras formas de añadir productos",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
      )

      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        FilledTonalButton(
          onClick = onOpenManualEntry,
          modifier = Modifier.weight(1f).height(50.dp).testTag("manual_barcode_button"),
          contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
          Icon(Icons.Outlined.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.scanner_enter_barcode),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        FilledTonalButton(
          onClick = onOpenSearch,
          modifier = Modifier.weight(1f).height(50.dp).testTag("search_product_button"),
          contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
          Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.scanner_search_product),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(Modifier.height(10.dp))

      OutlinedButton(
        onClick = onPickPhoto,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_image_button"),
      ) {
        Icon(Icons.Outlined.ImageSearch, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Leer código desde una foto de la galería")
      }

      if (compareCount > 0) {
        Spacer(Modifier.height(16.dp))
        CompareTrayFloatingPill(
          count = compareCount,
          onClick = onNavigateToCompare,
        )
      }
    }
  }
}

@Composable
fun CompareTrayFloatingPill(
  count: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    color = MaterialTheme.colorScheme.primary,
    contentColor = MaterialTheme.colorScheme.onPrimary,
    shape = RoundedCornerShape(999.dp),
    shadowElevation = 6.dp,
    modifier = modifier.minimumInteractiveComponentSize().testTag("compare_tray_pill"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.CompareArrows,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text =
          if (count == 1) "1/3 en comparativa · Escanea otro"
          else "Comparar $count productos ahora",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
private fun LookupMessageBanner(
  title: String,
  message: String,
  onDismiss: () -> Unit,
  onSearchInstead: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    modifier = modifier.widthIn(max = 420.dp).fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(20.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Outlined.ErrorOutline,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.width(10.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium)
      }
      Spacer(Modifier.height(8.dp))
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(14.dp))
      Row(
        horizontalArrangement = Arrangement.End,
        modifier = Modifier.fillMaxWidth(),
      ) {
        TextButton(onClick = onDismiss) {
          Text(stringResource(R.string.close))
        }
        Spacer(Modifier.width(8.dp))
        Button(onClick = onSearchInstead) {
          Text(stringResource(R.string.scanner_search_product))
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ScannedProductBottomSheet(
  evaluation: QualitativeEvaluation,
  alerts: List<HealthAlert>,
  isInCompare: Boolean,
  compareCount: Int,
  onAddToCompare: () -> Unit,
  onCompareNow: () -> Unit,
  onViewFullDetail: () -> Unit,
  onAddToShoppingList: () -> Unit,
  onFindAlternatives: () -> Unit,
  onLogToDailyDiary: () -> Unit,
  onDismiss: () -> Unit,
) {
  val product = evaluation.product
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp),
    ) {
      Row(verticalAlignment = Alignment.Top) {
        ProductThumbnail(
          imageUrl = product.imageUrl,
          contentDescription = product.name,
          modifier = Modifier.size(84.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = product.brand,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = product.name,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = product.barcode,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (product.quantity.isNotBlank()) {
              Text(
                text = "· ${product.quantity}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      Spacer(Modifier.height(14.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        QualityScorePill(score = evaluation.qualityScore, tier = evaluation.tier)
        NutriScoreBadge(grade = product.nutriscore)
        NovaBadge(nova = product.novaGroup)
        EcoScoreBadge(eco = product.ecoscore)
      }

      if (alerts.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        HealthAlertsSection(alerts = alerts)
      }

      Spacer(Modifier.height(14.dp))

      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = evaluation.headlineVerdict,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(14.dp),
        )
      }

      if (evaluation.strengths.isNotEmpty() || evaluation.watchOuts.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          evaluation.strengths.take(3).forEach { strength ->
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(text = strength, style = MaterialTheme.typography.bodySmall)
            }
          }
          evaluation.watchOuts.take(3).forEach { watchOut ->
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(text = watchOut, style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      }

      Spacer(Modifier.height(18.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (!isInCompare) {
          OutlinedButton(
            onClick = {
              onAddToCompare()
              onDismiss()
            },
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("add_to_compare_button"),
          ) {
            Text(
              text = stringResource(R.string.add_to_compare),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Button(
          onClick = onCompareNow,
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("compare_now_button"),
        ) {
          Text(
            text =
              if (compareCount >= 1 || isInCompare) stringResource(R.string.compare_now)
              else "Añadir y comparar",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(Modifier.height(8.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        FilledTonalButton(
          onClick = onAddToShoppingList,
          modifier = Modifier.weight(1f).height(48.dp).testTag("scan_add_to_list_button"),
        ) {
          Icon(Icons.Outlined.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("A lista", maxLines = 1)
        }
        FilledTonalButton(
          onClick = onLogToDailyDiary,
          modifier = Modifier.weight(1f).height(48.dp).testTag("scan_log_to_diary_button"),
        ) {
          Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("A mi día", maxLines = 1)
        }
      }

      Spacer(Modifier.height(8.dp))

      OutlinedButton(
        onClick = onFindAlternatives,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("scan_find_alternatives_button"),
      ) {
        Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Alternativas más sanas")
      }

      Spacer(Modifier.height(6.dp))

      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        TextButton(onClick = onViewFullDetail, modifier = Modifier.testTag("view_detail_button")) {
          Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.view_detail))
        }
        TextButton(onClick = onDismiss) {
          Text(stringResource(R.string.scan_another))
        }
      }
    }
  }
}
