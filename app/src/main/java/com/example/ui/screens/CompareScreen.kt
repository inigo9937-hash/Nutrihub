package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.HealthAlertProfile
import com.example.domain.logic.HealthAlertEngine
import com.example.domain.model.ComparisonResult
import com.example.domain.model.FoodProduct
import com.example.ui.components.CompareColumnHeaderCard
import com.example.ui.components.CompareEmptyState
import com.example.ui.components.HealthProfileIconButton
import com.example.ui.components.ProductQualitativeBreakdownCard
import com.example.ui.components.QualitativeMatrixRowCard
import com.example.ui.components.SingleProductPromptCard
import com.example.ui.components.VerdictHeroCard

@Composable
fun CompareScreen(
  compareProducts: List<FoodProduct>,
  comparisonResult: ComparisonResult?,
  healthProfile: HealthAlertProfile,
  isFamilyMode: Boolean,
  onRemoveProduct: (String) -> Unit,
  onClearComparison: () -> Unit,
  onSaveComparison: () -> Unit,
  onOpenScanner: () -> Unit,
  onOpenSearch: () -> Unit,
  onOpenHealthProfile: () -> Unit,
  onOpenProductDetail: (FoodProduct) -> Unit,
  onAddToShoppingList: (FoodProduct) -> Unit,
  onFindAlternatives: (FoodProduct) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (compareProducts.isEmpty() || comparisonResult == null) {
    CompareEmptyState(
      onOpenScanner = onOpenScanner,
      onOpenSearch = onOpenSearch,
      modifier = modifier,
    )
    return
  }

  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = modifier.fillMaxSize(),
  ) {
    item {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = stringResource(R.string.compare_title),
          style = MaterialTheme.typography.headlineMedium,
          modifier = Modifier.weight(1f),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          HealthProfileIconButton(
            activeCount = healthProfile.activeCount,
            isFamilyMode = isFamilyMode,
            onClick = onOpenHealthProfile,
          )
          if (compareProducts.size >= 2) {
            IconButton(
              onClick = onSaveComparison,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("save_compare_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.BookmarkBorder,
                contentDescription = stringResource(R.string.compare_save),
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
          IconButton(
            onClick = onClearComparison,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("clear_compare_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteSweep,
              contentDescription = stringResource(R.string.compare_clear),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    if (compareProducts.size == 1) {
      val single = comparisonResult.evaluations.first()
      item {
        SingleProductPromptCard(
          evaluation = single,
          onRemove = { onRemoveProduct(single.product.barcode) },
          onOpenDetail = { onOpenProductDetail(single.product) },
          onOpenScanner = onOpenScanner,
          onOpenSearch = onOpenSearch,
        )
      }
      return@LazyColumn
    }

    // Verdict Hero Card
    item {
      VerdictHeroCard(result = comparisonResult)
    }

    // Product Header Strip (side-by-side columns)
    item {
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        comparisonResult.evaluations.forEach { eval ->
          val isWinner = comparisonResult.winnerBarcode == eval.product.barcode
          val alerts = HealthAlertEngine.evaluateAlerts(eval, healthProfile)
          CompareColumnHeaderCard(
            evaluation = eval,
            alerts = alerts,
            isWinner = isWinner,
            onRemove = { onRemoveProduct(eval.product.barcode) },
            onClick = { onOpenProductDetail(eval.product) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    if (compareProducts.size < 3) {
      item {
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedButton(
            onClick = onOpenScanner,
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Escanear 3º producto", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          FilledTonalButton(
            onClick = onOpenSearch,
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.scanner_search_product), maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }

    // Qualitative Matrix Section Title
    item {
      Text(
        text = stringResource(R.string.compare_matrix_title),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(top = 4.dp),
      )
    }

    items(comparisonResult.criteria, key = { it.title }) { criterion ->
      QualitativeMatrixRowCard(
        criterion = criterion,
        evaluations = comparisonResult.evaluations,
      )
    }

    // Per-product Strengths & Watch-outs breakdown
    item {
      Text(
        text = "Claves cualitativas por producto",
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(top = 6.dp),
      )
    }

    items(comparisonResult.evaluations, key = { "detail_${it.product.barcode}" }) { eval ->
      val alerts = HealthAlertEngine.evaluateAlerts(eval, healthProfile)
      ProductQualitativeBreakdownCard(
        evaluation = eval,
        alerts = alerts,
        isWinner = comparisonResult.winnerBarcode == eval.product.barcode,
        onOpenDetail = { onOpenProductDetail(eval.product) },
        onAddToShoppingList = { onAddToShoppingList(eval.product) },
        onFindAlternatives = { onFindAlternatives(eval.product) },
      )
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}
