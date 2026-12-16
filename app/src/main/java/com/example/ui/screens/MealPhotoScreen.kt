package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ai.MealAnalysisResult
import com.example.ui.components.DailySummaryPanel
import com.example.ui.components.HealthProfileIconButton
import com.example.ui.components.MealPhotoPreviewCard
import com.example.ui.components.MealResultContent
import com.example.ui.components.PreAnalysisQuickHintsCard
import com.example.ui.viewmodel.DailyDiaryUiState
import com.example.ui.viewmodel.MealPhotoUiState
import com.google.firebase.auth.FirebaseAuth
import java.io.File

private fun createTempMealPhotoUri(context: Context): Uri {
  val dir = File(context.cacheDir, "meal_photos").apply { mkdirs() }
  val file = File(dir, "meal_${System.currentTimeMillis()}.jpg")
  return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private tailrec fun Context.findMealActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findMealActivity()
    else -> null
  }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealPhotoScreen(
  mealPhotoState: MealPhotoUiState,
  activeAlertCount: Int,
  isFamilyMode: Boolean,
  auth: FirebaseAuth,
  diaryState: DailyDiaryUiState?,
  onAnalyzePhoto: (Uri, Map<String, String>, String) -> Unit,
  onRefineWithGuides: (Map<String, String>, String) -> Unit,
  onLogMealToDiary: (MealAnalysisResult) -> Unit,
  onDeleteDiaryMeal: (String) -> Unit,
  onAuthError: (String) -> Unit,
  onReset: () -> Unit,
  onOpenHealthProfile: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  var selectedSubTab by remember { mutableIntStateOf(0) }
  var cameraPermissionDenied by remember { mutableStateOf(false) }

  var showPreHints by remember { mutableStateOf(false) }
  var selectedPreCooking by remember { mutableStateOf<String?>(null) }
  var selectedPreWeight by remember { mutableStateOf<String?>(null) }
  var preExtraNote by remember { mutableStateOf("") }

  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        val granted =
          ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) cameraPermissionDenied = false
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  fun buildPreContextAnswers(): Map<String, String> =
    buildMap {
      selectedPreCooking?.let { put("Preparación / cocinado", it) }
      selectedPreWeight?.let { put("Peso o ración aproximada", it) }
    }

  val takePictureLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
      val uri = pendingCameraUri
      if (success && uri != null) {
        onAnalyzePhoto(uri, buildPreContextAnswers(), preExtraNote.trim())
      }
    }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        cameraPermissionDenied = false
        val uri = createTempMealPhotoUri(context)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
      } else {
        cameraPermissionDenied = true
      }
    }

  val pickPhotoLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onAnalyzePhoto(uri, buildPreContextAnswers(), preExtraNote.trim())
      }
    }

  fun launchCamera() {
    val granted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    if (granted) {
      cameraPermissionDenied = false
      val uri = createTempMealPhotoUri(context)
      pendingCameraUri = uri
      takePictureLauncher.launch(uri)
    } else {
      cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 14.dp),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text =
            if (selectedSubTab == 0) stringResource(R.string.meal_photo_title)
            else "Resumen diario de comidas",
          style = MaterialTheme.typography.headlineMedium,
          modifier = Modifier.weight(1f),
        )
        HealthProfileIconButton(
          activeCount = activeAlertCount,
          isFamilyMode = isFamilyMode,
          onClick = onOpenHealthProfile,
        )
      }

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = selectedSubTab == 0,
          onClick = { selectedSubTab = 0 },
          shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
          modifier = Modifier.testTag("meal_tab_analyze"),
        ) {
          Text("Analizar plato")
        }
        val todayCount = diaryState?.summary?.mealCount ?: 0
        SegmentedButton(
          selected = selectedSubTab == 1,
          onClick = { selectedSubTab = 1 },
          shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
          modifier = Modifier.testTag("meal_tab_diary"),
        ) {
          Text(if (todayCount > 0) "Resumen de hoy ($todayCount)" else "Resumen de hoy")
        }
      }

      if (selectedSubTab == 1) {
        DailySummaryPanel(
          auth = auth,
          diaryState = diaryState,
          onDeleteMeal = onDeleteDiaryMeal,
          onAuthError = onAuthError,
          onGoToAnalyzeTab = { selectedSubTab = 0 },
        )
      } else {
        Text(
          text = stringResource(R.string.meal_photo_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Button(
            onClick = { launchCamera() },
            modifier = Modifier.weight(1f).height(50.dp).testTag("meal_take_photo_button"),
          ) {
            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.meal_take_photo))
          }
          FilledTonalButton(
            onClick = {
              pickPhotoLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            modifier = Modifier.weight(1f).height(50.dp).testTag("meal_pick_photo_button"),
          ) {
            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.meal_pick_photo))
          }
        }

        AnimatedVisibility(visible = cameraPermissionDenied) {
          val activity = remember(context) { context.findMealActivity() }
          val isPermanentlyDenied =
            activity != null &&
              !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.CAMERA,
              )
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              Text(
                text =
                  if (isPermanentlyDenied) {
                    "Permiso de cámara bloqueado. Actívalo en Ajustes o elige una foto de la galería."
                  } else {
                    "Necesitamos permiso de cámara para hacer la foto del plato, o puedes usar la galería."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
              )
              if (isPermanentlyDenied) {
                TextButton(
                  onClick = {
                    context.startActivity(
                      Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                      )
                    )
                  },
                ) {
                  Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Ajustes")
                }
              } else {
                TextButton(onClick = { cameraPermissionDenied = false }) {
                  Text(stringResource(R.string.close))
                }
              }
            }
          }
        }

        // Optional pre-photo quick hints (cooking & portion)
        PreAnalysisQuickHintsCard(
          expanded = showPreHints,
          onToggleExpanded = { showPreHints = !showPreHints },
          selectedCooking = selectedPreCooking,
          onSelectCooking = { opt ->
            selectedPreCooking = if (selectedPreCooking == opt) null else opt
          },
          selectedWeight = selectedPreWeight,
          onSelectWeight = { opt ->
            selectedPreWeight = if (selectedPreWeight == opt) null else opt
          },
          extraNote = preExtraNote,
          onExtraNoteChange = { preExtraNote = it },
        )

      when (mealPhotoState) {
        MealPhotoUiState.Idle -> {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.padding(18.dp),
            ) {
              Image(
                painter = painterResource(id = R.drawable.img_scanner_hero),
                contentDescription = stringResource(R.string.meal_photo_title),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(170.dp)
                  .clip(MaterialTheme.shapes.large),
              )
              Spacer(Modifier.height(14.dp))
              Icon(
                imageVector = Icons.Outlined.Restaurant,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
              )
              Spacer(Modifier.height(8.dp))
              Text(
                text = "Macarrones, filetes, ensaladas, guisos o cualquier plato",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
              )
              Spacer(Modifier.height(6.dp))
              Text(
                text = "Estimaremos calorías y macros al instante y te haremos preguntas guía rápidas (cocinado, peso, salsas…) para afinar al máximo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        }

        is MealPhotoUiState.Loading -> {
          MealPhotoPreviewCard(imageUri = mealPhotoState.imageUri)
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
              modifier = Modifier.padding(18.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(26.dp))
              Text(
                text = stringResource(R.string.meal_analyzing),
                style = MaterialTheme.typography.titleSmall,
              )
            }
          }
        }

        is MealPhotoUiState.Error -> {
          mealPhotoState.imageUri?.let { MealPhotoPreviewCard(imageUri = it) }
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().testTag("meal_photo_error"),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Outlined.ErrorOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "No se pudo completar el análisis",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.error,
                )
              }
              Spacer(Modifier.height(6.dp))
              Text(
                text = mealPhotoState.message,
                style = MaterialTheme.typography.bodyMedium,
              )
              Spacer(Modifier.height(10.dp))
              Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onReset) { Text(stringResource(R.string.close)) }
                if (mealPhotoState.imageUri != null) {
                  Button(
                    onClick = {
                      onAnalyzePhoto(mealPhotoState.imageUri, buildPreContextAnswers(), preExtraNote.trim())
                    },
                  ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.meal_retry))
                  }
                }
              }
            }
          }
        }

        is MealPhotoUiState.Success -> {
          MealPhotoPreviewCard(imageUri = mealPhotoState.imageUri)
          if (!mealPhotoState.result.isFoodPhoto) {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(16.dp)) {
                Text(
                  text = "No parece un plato de comida",
                  style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                  text = "Prueba a fotografiar directamente el plato con buena luz para estimar sus calorías y nutrientes.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          } else {
            MealResultContent(
              result = mealPhotoState.result,
              alerts = mealPhotoState.alerts,
              appliedAnswers = mealPhotoState.appliedAnswers,
              appliedExtraNote = mealPhotoState.extraNote,
              isRefining = mealPhotoState.isRefining,
              onRefineWithGuides = onRefineWithGuides,
              onLogMealToDiary = { onLogMealToDiary(mealPhotoState.result) },
            )
          }
        }
      }
      }

      Spacer(Modifier.height(20.dp))
    }
  }
}
