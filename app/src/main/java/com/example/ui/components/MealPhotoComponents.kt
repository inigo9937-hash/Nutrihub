package com.example.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.MealAnalysisResult
import com.example.domain.logic.HealthAlert

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreAnalysisQuickHintsCard(
  expanded: Boolean,
  onToggleExpanded: () -> Unit,
  selectedCooking: String?,
  onSelectCooking: (String) -> Unit,
  selectedWeight: String?,
  onSelectWeight: (String) -> Unit,
  extraNote: String,
  onExtraNoteChange: (String) -> Unit,
) {
  val cookingOptions = listOf("Cocido / vapor", "A la plancha", "Al horno", "Frito / rebozado", "Con salsa")
  val weightOptions = listOf("Ración pequeña (~120 g)", "Normal (~180 g)", "Grande (~250 g+)")
  val activeCount =
    listOfNotNull(selectedCooking, selectedWeight, extraNote.trim().takeIf { it.isNotEmpty() }).size

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .clickable(onClick = onToggleExpanded)
          .padding(horizontal = 14.dp, vertical = 12.dp)
          .testTag("pre_hints_toggle"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.Tune,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text =
              if (activeCount > 0) "Pistas previas activas ($activeCount)"
              else "Añadir pistas previas (cocción, peso…)",
            style = MaterialTheme.typography.labelLarge,
            color = if (activeCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
          )
        }
        Icon(
          imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      AnimatedVisibility(visible = expanded) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
        ) {
          HorizontalDivider()
          Text("Tipo de cocinado", style = MaterialTheme.typography.labelMedium)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            cookingOptions.forEach { option ->
              FilterChip(
                selected = selectedCooking == option,
                onClick = { onSelectCooking(option) },
                label = { Text(option) },
              )
            }
          }

          Text("Peso o tamaño aproximado", style = MaterialTheme.typography.labelMedium)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            weightOptions.forEach { option ->
              FilterChip(
                selected = selectedWeight == option,
                onClick = { onSelectWeight(option) },
                label = { Text(option) },
              )
            }
          }

          OutlinedTextField(
            value = extraNote,
            onValueChange = { onExtraNoteChange(it.take(140)) },
            label = { Text("Detalle libre (opcional)") },
            placeholder = { Text("Ej. Filete de ternera de 200 g sin aceite") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("pre_hints_note_input"),
          )
        }
      }
    }
  }
}

@Composable
fun MealPhotoPreviewCard(imageUri: Uri) {
  Card(
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    AsyncImage(
      model = imageUri,
      contentDescription = "Foto del plato",
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxWidth()
        .height(210.dp),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MealResultContent(
  result: MealAnalysisResult,
  alerts: List<HealthAlert>,
  appliedAnswers: Map<String, String>,
  appliedExtraNote: String,
  isRefining: Boolean,
  onRefineWithGuides: (Map<String, String>, String) -> Unit,
  onLogMealToDiary: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    shape = MaterialTheme.shapes.extraLarge,
    modifier = Modifier.fillMaxWidth().testTag("meal_result_card"),
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = result.dishName,
          style = MaterialTheme.typography.headlineSmall,
          modifier = Modifier.weight(1f),
        )
        if (result.refinedWithUserAnswers) {
          Spacer(Modifier.width(8.dp))
          Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(14.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(
                text = stringResource(R.string.meal_refined_badge),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            }
          }
        }
      }

      Text(
        text = "Ración estimada: ${result.portionEstimate}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(12.dp))
      Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "~${result.caloriesMid} kcal",
          style = MaterialTheme.typography.displaySmall,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "(rango ${result.caloriesMin}–${result.caloriesMax} kcal)",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(bottom = 5.dp),
        )
      }
      Spacer(Modifier.height(12.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        MacroChip("Proteínas", "${result.proteinGrams.toInt()} g", Modifier.weight(1f))
        MacroChip("Hidratos", "${result.carbsGrams.toInt()} g", Modifier.weight(1f))
        MacroChip("Grasas", "${result.fatGrams.toInt()} g", Modifier.weight(1f))
      }
      Spacer(Modifier.height(12.dp))
      QualityScorePill(score = result.qualityScore, tier = result.qualityTier)
      if (result.qualityVerdict.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        Text(
          text = result.qualityVerdict,
          style = MaterialTheme.typography.bodyMedium,
        )
      }
      if (appliedAnswers.isNotEmpty() || appliedExtraNote.isNotBlank()) {
        Spacer(Modifier.height(10.dp))
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          val summaryParts =
            appliedAnswers.entries.map { it.value } +
              listOfNotNull(appliedExtraNote.takeIf { it.isNotBlank() })
          Text(
            text = "Ajustado con: ${summaryParts.joinToString(" · ")}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
          )
        }
      }
      Spacer(Modifier.height(12.dp))
      FilledTonalButton(
        onClick = onLogMealToDiary,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("meal_log_to_diary_button"),
      ) {
        Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Registrar en mi día")
      }
    }
  }

  MealClarifyingQuestionsCard(
    result = result,
    initialAppliedAnswers = appliedAnswers,
    initialExtraNote = appliedExtraNote,
    isRefining = isRefining,
    onRecalculate = onRefineWithGuides,
  )

  HealthAlertsSection(alerts = alerts)

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    NutrientTrafficRow("Azúcares estimados", result.sugarsLevel, null)
    NutrientTrafficRow("Sal estimada", result.saltLevel, null)
  }

  if (result.detectedIngredients.isNotEmpty()) {
    Text(
      text = stringResource(R.string.meal_ingredients_detected),
      style = MaterialTheme.typography.titleMedium,
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      result.detectedIngredients.forEach { ing ->
        AssistChip(onClick = {}, label = { Text(ing) })
      }
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.Top,
      modifier = Modifier.padding(12.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.Info,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp).padding(top = 2.dp),
      )
      Spacer(Modifier.width(8.dp))
      Text(
        text = result.uncertaintyNote,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealClarifyingQuestionsCard(
  result: MealAnalysisResult,
  initialAppliedAnswers: Map<String, String>,
  initialExtraNote: String,
  isRefining: Boolean,
  onRecalculate: (Map<String, String>, String) -> Unit,
) {
  val selectedByQuestion = remember(result) { mutableStateMapOf<String, String>() }
  var extraNote by remember(result) { mutableStateOf(initialExtraNote) }

  LaunchedEffect(result) {
    selectedByQuestion.clear()
    selectedByQuestion.putAll(initialAppliedAnswers)
  }

  val hasAnyInput = selectedByQuestion.isNotEmpty() || extraNote.isNotBlank()

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
    shape = MaterialTheme.shapes.extraLarge,
    modifier = Modifier.fillMaxWidth().testTag("meal_guide_questions_card"),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.padding(16.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.AutoAwesome,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.meal_guide_title),
          style = MaterialTheme.typography.titleMedium,
        )
      }

      Text(
        text = stringResource(R.string.meal_guide_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      result.clarifyingQuestions.forEach { q ->
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = q.question,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            q.quickOptions.forEach { option ->
              val isSelected = selectedByQuestion[q.question] == option
              FilterChip(
                selected = isSelected,
                onClick = {
                  if (isSelected) {
                    selectedByQuestion.remove(q.question)
                  } else {
                    selectedByQuestion[q.question] = option
                  }
                },
                label = { Text(option) },
              )
            }
          }
        }
      }

      OutlinedTextField(
        value = extraNote,
        onValueChange = { extraNote = it.take(150) },
        label = { Text("Otro dato (peso exacto, sin gluten, etc.)") },
        placeholder = { Text("Ej. 180 g de filete, cocido sin aceite…") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("meal_guide_extra_input"),
      )

      Button(
        onClick = { onRecalculate(selectedByQuestion.toMap(), extraNote) },
        enabled = hasAnyInput && !isRefining,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("meal_guide_recalculate_button"),
      ) {
        if (isRefining) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.meal_refining))
        } else {
          Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.meal_guide_recalculate))
        }
      }
    }
  }
}

@Composable
private fun MacroChip(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
