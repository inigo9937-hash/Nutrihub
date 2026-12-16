package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.HealthierAlternative
import com.example.domain.model.FoodProduct
import com.example.ui.viewmodel.AlternativesUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HealthierAlternativesBottomSheet(
  alternativesState: AlternativesUiState,
  onCompareWithAlternative: (target: FoodProduct, alternative: FoodProduct) -> Unit,
  onOpenDetail: (FoodProduct) -> Unit,
  onAddToShoppingList: (FoodProduct) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.Verified,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Column {
          Text(
            text = "Alternativas más sanas",
            style = MaterialTheme.typography.titleLarge,
          )
          when (alternativesState) {
            is AlternativesUiState.Loading ->
              Text(
                text = "Para ${alternativesState.target.name}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            is AlternativesUiState.Ready ->
              Text(
                text = "Opciones mejor valoradas frente a ${alternativesState.target.name}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            else -> Unit
          }
        }
      }

      when (alternativesState) {
        AlternativesUiState.Idle -> Unit
        is AlternativesUiState.Loading -> {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
          ) {
            CircularProgressIndicator()
            Text(
              text = "Buscando mejores opciones en Open Food Facts…",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        is AlternativesUiState.Error -> {
          Text(
            text = alternativesState.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
          )
        }
        is AlternativesUiState.Ready -> {
          if (alternativesState.items.isEmpty()) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.SearchOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
              )
              Text(
                text = "No encontramos alternativas claramente mejores en esta categoría.",
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
              )
              Text(
                text = "Prueba buscando manualmente otro nombre o marca desde el buscador.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          } else {
            LazyColumn(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
            ) {
              items(alternativesState.items, key = { it.evaluation.product.barcode }) { alt ->
                AlternativeCard(
                  target = alternativesState.target,
                  alternative = alt,
                  onCompare = { onCompareWithAlternative(alternativesState.target, alt.evaluation.product) },
                  onOpenDetail = { onOpenDetail(alt.evaluation.product) },
                  onAddToList = { onAddToShoppingList(alt.evaluation.product) },
                )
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
private fun AlternativeCard(
  target: FoodProduct,
  alternative: HealthierAlternative,
  onCompare: () -> Unit,
  onOpenDetail: () -> Unit,
  onAddToList: () -> Unit,
) {
  val eval = alternative.evaluation
  val product = eval.product

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth().testTag("alternative_card_${product.barcode}"),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        shape = RoundedCornerShape(8.dp),
      ) {
        Text(
          text = alternative.whyBetter,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }

      Spacer(Modifier.height(10.dp))

      Row(verticalAlignment = Alignment.CenterVertically) {
        ProductThumbnail(
          imageUrl = product.imageUrl,
          contentDescription = product.name,
          modifier = Modifier.size(58.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = product.brand,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = product.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(Modifier.height(8.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        QualityScorePill(score = eval.qualityScore, tier = eval.tier)
        NutriScoreBadge(grade = product.nutriscore)
        NovaBadge(nova = product.novaGroup)
      }

      Spacer(Modifier.height(10.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        FilledTonalButton(
          onClick = onCompare,
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Comparar", maxLines = 1)
        }
        OutlinedButton(
          onClick = onAddToList,
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(Icons.Outlined.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("A lista", maxLines = 1)
        }
      }

      TextButton(
        onClick = onOpenDetail,
        modifier = Modifier.align(Alignment.End),
      ) {
        Text("Ver análisis (${target.name.take(12)} vs este)")
      }
    }
  }
}
