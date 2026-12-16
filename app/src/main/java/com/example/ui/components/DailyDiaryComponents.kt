package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.MealAnalysisResult
import com.example.domain.model.DailyMealEntry
import com.example.domain.model.FoodProduct
import com.example.domain.model.MEAL_TYPE_OPTIONS
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.auth.authStateFlow
import com.example.ui.theme.CharcoalInk
import com.example.ui.theme.QualityGradeC
import com.example.ui.theme.QualityGradeCContainer
import com.example.ui.theme.QualityGradeCInk
import com.example.ui.theme.QualityGradeE
import com.example.ui.theme.QualityGradeEContainer
import com.example.ui.viewmodel.DailyDiaryUiState
import com.google.firebase.auth.FirebaseAuth
import kotlin.math.roundToInt

sealed interface PendingDiaryTarget {
  data class PhotoMeal(val result: MealAnalysisResult) : PendingDiaryTarget
  data class BarcodeProduct(val product: FoodProduct) : PendingDiaryTarget
}

@Composable
fun DailySummaryPanel(
  auth: FirebaseAuth,
  diaryState: DailyDiaryUiState?,
  onDeleteMeal: (String) -> Unit,
  onAuthError: (String) -> Unit,
  onGoToAnalyzeTab: () -> Unit,
) {
  val currentUser by
    remember(auth) { auth.authStateFlow() }.collectAsStateWithLifecycle(initialValue = auth.currentUser)

  if (currentUser == null) {
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      shape = MaterialTheme.shapes.extraLarge,
      modifier = Modifier.fillMaxWidth().testTag("daily_summary_auth_card"),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(22.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.CalendarToday,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(40.dp),
        )
        Text(
          text = "Tu resumen nutricional de hoy",
          style = MaterialTheme.typography.titleLarge,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "Inicia sesión con Google para guardar las comidas que analices por foto o escanees por código de barras y vigilar calorías, azúcar, sal y ultraprocesados del día.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        GoogleSignInButton(
          auth = auth,
          onError = onAuthError,
        )
      }
    }
    return
  }

  val state = diaryState ?: DailyDiaryUiState()

  val heroGradient =
    Brush.linearGradient(
      colors =
        listOf(
          MaterialTheme.colorScheme.primaryContainer,
          MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        )
    )

  Card(
    shape = MaterialTheme.shapes.extraLarge,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth().testTag("daily_summary_hero_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(heroGradient)
        .padding(18.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          Text(
            text = "HOY (${state.dateKey})",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "${state.summary.totalKcal} kcal",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
          shape = RoundedCornerShape(14.dp),
        ) {
          Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          ) {
            Text(
              text = "${state.summary.mealCount}",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = if (state.summary.mealCount == 1) "registro" else "registros",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Spacer(Modifier.height(12.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        DiaryMacroBox("Proteínas", "${state.summary.totalProtein.roundToInt()} g", Modifier.weight(1f))
        DiaryMacroBox("Hidratos", "${state.summary.totalCarbs.roundToInt()} g", Modifier.weight(1f))
        DiaryMacroBox("Grasas", "${state.summary.totalFat.roundToInt()} g", Modifier.weight(1f))
      }
    }
  }

  val hasWarnings =
    state.summary.highSugarCount > 0 ||
      state.summary.highSaltCount > 0 ||
      state.summary.ultraprocessedCount > 0

  if (hasWarnings) {
    Surface(
      color = QualityGradeCContainer,
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, QualityGradeC.copy(alpha = 0.45f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(14.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = QualityGradeCInk,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = "Acumulado de avisos hoy",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = QualityGradeCInk,
          )
        }
        val notes = buildList {
          if (state.summary.highSugarCount > 0) add("${state.summary.highSugarCount} con azúcar alto")
          if (state.summary.highSaltCount > 0) add("${state.summary.highSaltCount} con sal alta")
          if (state.summary.ultraprocessedCount > 0) add("${state.summary.ultraprocessedCount} ultraprocesados")
        }
        Text(
          text = notes.joinToString(" · "),
          style = MaterialTheme.typography.bodySmall,
          color = CharcoalInk,
        )
      }
    }
  }

  if (state.errorMessage != null) {
    Surface(
      color = MaterialTheme.colorScheme.errorContainer,
      shape = MaterialTheme.shapes.medium,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = state.errorMessage,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.padding(12.dp),
      )
    }
  }

  if (state.isLoading) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
    ) {
      CircularProgressIndicator()
    }
  } else if (state.entries.isEmpty()) {
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      shape = MaterialTheme.shapes.large,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(20.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.LocalFireDepartment,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(34.dp),
        )
        Text(
          text = "Aún no has registrado comidas hoy",
          style = MaterialTheme.typography.titleSmall,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "Analiza un plato por foto o escanea un producto y pulsa «Registrar en mi día».",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Button(onClick = onGoToAnalyzeTab) {
          Text("Analizar primer plato")
        }
      }
    }
  } else {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = "Comidas registradas hoy",
        style = MaterialTheme.typography.titleMedium,
      )
      state.entries.forEach { entry ->
        DailyMealEntryCard(
          entry = entry,
          onDelete = { onDeleteMeal(entry.id) },
        )
      }
    }
  }
}

@Composable
private fun DiaryMacroBox(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
    shape = RoundedCornerShape(12.dp),
    modifier = modifier,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
    ) {
      Text(text = value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyMealEntryCard(
  entry: DailyMealEntry,
  onDelete: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
    ) {
      Icon(
        imageVector =
          if (entry.source == "barcode") Icons.Outlined.QrCodeScanner
          else Icons.Outlined.Restaurant,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(22.dp),
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = entry.mealType.uppercase(),
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = entry.title,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${entry.caloriesKcal} kcal · P ${entry.proteinGrams.roundToInt()}g · HC ${entry.carbsGrams.roundToInt()}g · G ${entry.fatGrams.roundToInt()}g",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (entry.highSugar || entry.highSalt || entry.ultraprocessed) {
          Spacer(Modifier.height(4.dp))
          FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (entry.ultraprocessed) SmallWarningTag("Ultraprocesado", true)
            if (entry.highSugar) SmallWarningTag("Azúcar alto", false)
            if (entry.highSalt) SmallWarningTag("Sal alta", false)
          }
        }
      }
      IconButton(
        onClick = onDelete,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Icon(
          imageVector = Icons.Outlined.DeleteOutline,
          contentDescription = "Eliminar del resumen diario",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun SmallWarningTag(text: String, critical: Boolean) {
  Surface(
    color = if (critical) QualityGradeEContainer else QualityGradeCContainer,
    shape = RoundedCornerShape(6.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = if (critical) QualityGradeE else QualityGradeCInk,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogMealToDiaryDialog(
  target: PendingDiaryTarget,
  auth: FirebaseAuth,
  onAuthError: (String) -> Unit,
  onConfirmPhoto: (MealAnalysisResult, String) -> Unit,
  onConfirmProduct: (FoodProduct, String, Double) -> Unit,
  onDismiss: () -> Unit,
) {
  val currentUser by
    remember(auth) { auth.authStateFlow() }.collectAsStateWithLifecycle(initialValue = auth.currentUser)

  var selectedMealType by remember { mutableStateOf("Comida") }
  var multiplier by remember { mutableDoubleStateOf(1.0) }
  val portionOptions = listOf(0.5 to "50 g", 1.0 to "100 g", 1.5 to "150 g", 2.0 to "200 g")

  val title =
    when (target) {
      is PendingDiaryTarget.PhotoMeal -> target.result.dishName
      is PendingDiaryTarget.BarcodeProduct -> target.product.name
    }
  val estimatedKcal =
    when (target) {
      is PendingDiaryTarget.PhotoMeal -> target.result.caloriesMid
      is PendingDiaryTarget.BarcodeProduct -> ((target.product.energyKcal100g ?: 0.0) * multiplier).roundToInt()
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Registrar en mi día", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        if (currentUser == null) {
          Text(
            text = "Inicia sesión con Google para guardar tus comidas diarias y consultar tu resumen acumulado.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          GoogleSignInButton(auth = auth, onError = onAuthError)
        } else {
          Text("Momento del día", style = MaterialTheme.typography.labelMedium)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            MEAL_TYPE_OPTIONS.forEach { option ->
              FilterChip(
                selected = selectedMealType == option,
                onClick = { selectedMealType = option },
                label = { Text(option) },
              )
            }
          }

          if (target is PendingDiaryTarget.BarcodeProduct) {
            Text("Cantidad consumida (base 100 g/ml)", style = MaterialTheme.typography.labelMedium)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              portionOptions.forEach { (factor, label) ->
                FilterChip(
                  selected = multiplier == factor,
                  onClick = { multiplier = factor },
                  label = { Text(label) },
                )
              }
            }
          }

          Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Se sumarán ~$estimatedKcal kcal al resumen de hoy",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      if (currentUser != null) {
        Button(
          onClick = {
            when (target) {
              is PendingDiaryTarget.PhotoMeal -> onConfirmPhoto(target.result, selectedMealType)
              is PendingDiaryTarget.BarcodeProduct ->
                onConfirmProduct(target.product, selectedMealType, multiplier)
            }
          },
          modifier = Modifier.testTag("confirm_log_meal_button"),
        ) {
          Text("Guardar en hoy")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancelar") }
    },
  )
}
