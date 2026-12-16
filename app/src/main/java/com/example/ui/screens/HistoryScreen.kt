package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.HealthAlertProfile
import com.example.domain.logic.HealthAlertEngine
import com.example.domain.model.FoodProduct
import com.example.domain.model.QualitativeEvaluation
import com.example.domain.model.SavedComparison
import com.example.ui.components.HealthProfileIconButton
import com.example.ui.components.ProductEvaluationCard
import com.example.ui.viewmodel.HistoryFilter

@Composable
fun HistoryScreen(
  historyItems: List<QualitativeEvaluation>,
  savedComparisons: List<SavedComparison>,
  selectedFilter: HistoryFilter,
  compareBarcodes: Set<String>,
  healthProfile: HealthAlertProfile,
  isFamilyMode: Boolean,
  onSelectFilter: (HistoryFilter) -> Unit,
  onToggleCompare: (FoodProduct) -> Unit,
  onOpenProductDetail: (FoodProduct) -> Unit,
  onDeleteProduct: (String) -> Unit,
  onLoadSavedComparison: (SavedComparison) -> Unit,
  onDeleteSavedComparison: (Long) -> Unit,
  onNavigateToCompare: () -> Unit,
  onOpenScanner: () -> Unit,
  onOpenHealthProfile: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = stringResource(R.string.history_title),
            style = MaterialTheme.typography.headlineMedium,
          )
          HealthProfileIconButton(
            activeCount = healthProfile.activeCount,
            isFamilyMode = isFamilyMode,
            onClick = onOpenHealthProfile,
          )
        }
      }

      if (savedComparisons.isNotEmpty()) {
        item {
          Text(
            text = stringResource(R.string.history_saved_comparisons),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
        item {
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(savedComparisons, key = { it.id }) { saved ->
              SavedComparisonCard(
                saved = saved,
                onClick = { onLoadSavedComparison(saved) },
                onDelete = { onDeleteSavedComparison(saved.id) },
              )
            }
          }
        }
      }

      item {
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(top = 4.dp),
        ) {
          items(HistoryFilter.entries) { filter ->
            FilterChip(
              selected = selectedFilter == filter,
              onClick = { onSelectFilter(filter) },
              label = { Text(filter.labelEs) },
              modifier = Modifier.testTag("history_filter_${filter.name.lowercase()}"),
            )
          }
        }
      }

      if (historyItems.isEmpty()) {
        item {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 16.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.History,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
              text = stringResource(R.string.history_empty_title),
              style = MaterialTheme.typography.titleLarge,
              textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
              text = stringResource(R.string.history_empty_body),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onOpenScanner) {
              Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text(stringResource(R.string.nav_scan))
            }
          }
        }
      } else {
        item {
          Text(
            text = stringResource(R.string.history_recent_scans),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        items(historyItems, key = { it.product.barcode }) { eval ->
          val alerts = HealthAlertEngine.evaluateAlerts(eval, healthProfile)
          ProductEvaluationCard(
            evaluation = eval,
            isInCompare = eval.product.barcode in compareBarcodes,
            onCardClick = { onOpenProductDetail(eval.product) },
            onToggleCompare = { onToggleCompare(eval.product) },
            onDelete = { onDeleteProduct(eval.product.barcode) },
            alerts = alerts,
          )
        }
        item { Spacer(Modifier.height(72.dp)) }
      }
    }

    if (compareBarcodes.size >= 2) {
      ExtendedFloatingActionButton(
        onClick = onNavigateToCompare,
        icon = {
          Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null)
        },
        text = { Text("Comparar (${compareBarcodes.size})") },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(16.dp)
          .testTag("history_compare_fab"),
      )
    }
  }
}

@Composable
private fun SavedComparisonCard(
  saved: SavedComparison,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.width(260.dp).clickable(onClick = onClick),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(
            imageVector = Icons.Outlined.BookmarkAdded,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = saved.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = onDelete,
          modifier = Modifier.minimumInteractiveComponentSize().size(32.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.DeleteOutline,
            contentDescription = stringResource(R.string.history_delete_item),
            modifier = Modifier.size(18.dp),
          )
        }
      }
      Spacer(Modifier.height(6.dp))
      Text(
        text = saved.summary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
