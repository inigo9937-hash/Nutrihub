package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.domain.model.FoodProduct
import com.example.ui.components.CompareTrayFloatingPill
import com.example.ui.components.HealthProfileIconButton
import com.example.ui.components.LookupMessageBanner
import com.example.ui.components.ScannedProductBottomSheet
import com.example.ui.components.ScannerPermissionOnboarding
import com.example.ui.components.ScannerReticleOverlay
import com.example.ui.viewmodel.ScanLookupUiState
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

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
  val lifecycleOwner = LocalLifecycleOwner.current

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var permissionDeniedOnce by remember { mutableStateOf(false) }

  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        val granted =
          ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        hasCameraPermission = granted
        if (granted) permissionDeniedOnce = false
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
      if (granted) {
        permissionDeniedOnce = false
      } else {
        permissionDeniedOnce = true
      }
    }

  val activity = remember(context) { context.findActivity() }
  val isPermanentlyDenied =
    !hasCameraPermission &&
      permissionDeniedOnce &&
      activity != null &&
      !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)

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
        isPermanentlyDenied = isPermanentlyDenied,
        onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
        onOpenAppSettings = {
          context.startActivity(
            Intent(
              Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
              Uri.fromParts("package", context.packageName, null),
            )
          )
        },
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
