package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.logic.HealthAlert
import com.example.domain.model.QualitativeEvaluation
import com.example.ui.components.EcoScoreBadge
import com.example.ui.components.HealthAlertsSection
import com.example.ui.components.HealthProfileIconButton
import com.example.ui.components.NovaBadge
import com.example.ui.components.NutriScoreBadge
import com.example.ui.components.NutrientTrafficRow
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.QualityScorePill
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProductDetailScreen(
  evaluation: QualitativeEvaluation,
  alerts: List<HealthAlert>,
  activeAlertCount: Int,
  isFamilyMode: Boolean,
  isInCompare: Boolean,
  onToggleCompare: () -> Unit,
  onAddToShoppingList: () -> Unit,
  onFindAlternatives: () -> Unit,
  onLogToDailyDiary: () -> Unit,
  onOpenHealthProfile: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val product = evaluation.product

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = { Text("Análisis cualitativo", style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Volver",
            )
          }
        },
        actions = {
          HealthProfileIconButton(
            activeCount = activeAlertCount,
            isFamilyMode = isFamilyMode,
            onClick = onOpenHealthProfile,
          )
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
    modifier = modifier.fillMaxSize(),
  ) { innerPadding ->
    Column(
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
      Row(verticalAlignment = Alignment.Top) {
        ProductThumbnail(
          imageUrl = product.imageUrl,
          contentDescription = product.name,
          modifier = Modifier.size(92.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = product.brand,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = product.name,
            style = MaterialTheme.typography.headlineSmall,
          )
          Spacer(Modifier.height(4.dp))
          Text(
            text =
              listOfNotNull(
                product.barcode.takeIf { it.isNotBlank() },
                product.quantity.takeIf { it.isNotBlank() },
              ).joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        QualityScorePill(score = evaluation.qualityScore, tier = evaluation.tier)
        NutriScoreBadge(grade = product.nutriscore)
        NovaBadge(nova = product.novaGroup)
        EcoScoreBadge(eco = product.ecoscore)
      }

      if (isInCompare) {
        OutlinedButton(
          onClick = onToggleCompare,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("detail_toggle_compare"),
        ) {
          Text(stringResource(R.string.remove_from_compare))
        }
      } else {
        Button(
          onClick = onToggleCompare,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("detail_toggle_compare"),
        ) {
          Text(stringResource(R.string.add_to_compare))
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        FilledTonalButton(
          onClick = onAddToShoppingList,
          modifier = Modifier.weight(1f).height(48.dp).testTag("detail_add_to_list"),
        ) {
          Icon(Icons.Outlined.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("A la lista", maxLines = 1)
        }
        FilledTonalButton(
          onClick = onLogToDailyDiary,
          modifier = Modifier.weight(1f).height(48.dp).testTag("detail_log_to_diary"),
        ) {
          Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("A mi día", maxLines = 1)
        }
      }

      OutlinedButton(
        onClick = onFindAlternatives,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("detail_find_alternatives"),
      ) {
        Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Alternativas más sanas")
      }

      HealthAlertsSection(alerts = alerts)

      // Summary card
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = evaluation.headlineVerdict,
            style = MaterialTheme.typography.titleMedium,
          )
          Spacer(Modifier.height(8.dp))
          Text(
            text = "${product.novaGroup.titleEs}: ${product.novaGroup.descriptionEs}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (evaluation.strengths.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            evaluation.strengths.forEach { s ->
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(text = s, style = MaterialTheme.typography.bodySmall)
              }
            }
          }
          if (evaluation.watchOuts.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            evaluation.watchOuts.forEach { w ->
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(text = w, style = MaterialTheme.typography.bodySmall)
              }
            }
          }
        }
      }

      // Energy & Macros snapshot per 100g
      val hasMacroSnapshot =
        listOf(
          product.energyKcal100g,
          product.proteins100g,
          product.carbs100g,
          product.fat100g,
          product.fiber100g,
        ).any { it != null }
      if (hasMacroSnapshot) {
        val esLocale = Locale.forLanguageTag("es-ES")
        Text(text = "Información nutricional por 100 g", style = MaterialTheme.typography.titleMedium)
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          product.energyKcal100g?.let {
            ProductMacroTile("Energía", "${it.roundToInt()} kcal", Modifier.weight(1f))
          }
          product.proteins100g?.let {
            ProductMacroTile("Proteínas", "${String.format(esLocale, "%.1f", it)} g", Modifier.weight(1f))
          }
          product.carbs100g?.let {
            ProductMacroTile("Hidratos", "${String.format(esLocale, "%.1f", it)} g", Modifier.weight(1f))
          }
          product.fat100g?.let {
            ProductMacroTile("Grasas", "${String.format(esLocale, "%.1f", it)} g", Modifier.weight(1f))
          }
        }
        product.fiber100g?.let { fiber ->
          Text(
            text = "Fibra alimentaria: ${String.format(esLocale, "%.1f", fiber)} g / 100 g",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      // Nutrient Traffic Lights
      Text(text = stringResource(R.string.nutrients_section), style = MaterialTheme.typography.titleMedium)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NutrientTrafficRow("Azúcares", product.sugarsLevel, product.sugars100g)
        NutrientTrafficRow("Grasas saturadas", product.saturatedFatLevel, product.saturatedFat100g)
        NutrientTrafficRow("Sal", product.saltLevel, product.salt100g)
      }

      // Additives
      Text(text = stringResource(R.string.additives_section), style = MaterialTheme.typography.titleMedium)
      if (product.additives.isEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = stringResource(R.string.additives_none),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(14.dp),
          )
        }
      } else {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          product.additives.forEach { code ->
            val flagged = evaluation.flaggedAdditives.any { it.startsWith(code, ignoreCase = true) }
            AssistChip(
              onClick = {},
              label = { Text(code) },
              border =
                BorderStroke(
                  1.dp,
                  if (flagged) MaterialTheme.colorScheme.secondary
                  else MaterialTheme.colorScheme.outlineVariant,
                ),
            )
          }
        }
      }

      // Origin & dietary profile
      Text(text = stringResource(R.string.origin_tags_section), style = MaterialTheme.typography.titleMedium)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AssistChip(onClick = {}, label = { Text(product.palmOilStatus.labelEs) })
        if (product.isOrganic) AssistChip(onClick = {}, label = { Text("Ecológico / Bio") })
        if (product.isVegan == true) AssistChip(onClick = {}, label = { Text("Vegano") })
        else if (product.isVegetarian == true) AssistChip(onClick = {}, label = { Text("Vegetariano") })
      }

      // Allergens
      if (product.allergens.isNotEmpty()) {
        Text(text = stringResource(R.string.allergens_section), style = MaterialTheme.typography.titleMedium)
        Text(
          text = product.allergens.joinToString(", "),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.secondary,
        )
      }

      // Ingredients list
      Text(text = stringResource(R.string.ingredients_section), style = MaterialTheme.typography.titleMedium)
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = product.ingredientsText.ifBlank { stringResource(R.string.ingredients_missing) },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(14.dp),
        )
      }

      Spacer(Modifier.height(24.dp))
    }
  }
}

@Composable
private fun ProductMacroTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}
