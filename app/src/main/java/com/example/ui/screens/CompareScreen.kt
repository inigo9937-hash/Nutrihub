package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.HealthAlertProfile
import com.example.domain.logic.AlertSeverity
import com.example.domain.logic.HealthAlert
import com.example.domain.logic.HealthAlertEngine
import com.example.domain.model.ComparisonCriterion
import com.example.domain.model.ComparisonResult
import com.example.domain.model.FoodProduct
import com.example.domain.model.QualitativeEvaluation
import com.example.ui.components.EcoScoreBadge
import com.example.ui.components.HealthAlertsSection
import com.example.ui.components.HealthProfileIconButton
import com.example.ui.components.NovaBadge
import com.example.ui.components.NutriScoreBadge
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.QualityScorePill
import com.example.ui.theme.QualityGradeC
import com.example.ui.theme.QualityGradeCContainer
import com.example.ui.theme.QualityGradeE
import com.example.ui.theme.QualityGradeEContainer
import com.example.ui.theme.WinningHighlightTint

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

@Composable
private fun VerdictHeroCard(result: ComparisonResult) {
  val gradient =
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
    modifier = Modifier.fillMaxWidth().testTag("compare_verdict_card"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(gradient)
        .padding(18.dp),
    ) {
      Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.EmojiEvents,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.padding(6.dp).size(18.dp),
            )
          }
          Spacer(Modifier.width(10.dp))
          Text(
            text = stringResource(R.string.compare_verdict_label),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Spacer(Modifier.height(10.dp))
        Text(
          text = result.verdictTitle,
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        Text(
          text = result.verdictSummary,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
        )
      }
    }
  }
}

@Composable
private fun CompareColumnHeaderCard(
  evaluation: QualitativeEvaluation,
  alerts: List<HealthAlert>,
  isWinner: Boolean,
  onRemove: () -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val product = evaluation.product
  Card(
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (isWinner) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
          else MaterialTheme.colorScheme.surfaceContainerLow,
      ),
    border =
      BorderStroke(
        width = if (isWinner) 1.5.dp else 1.dp,
        color =
          if (isWinner) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outlineVariant,
      ),
    shape = MaterialTheme.shapes.large,
    modifier = modifier.clickable(onClick = onClick),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(10.dp),
    ) {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (isWinner) {
          Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(6.dp),
          ) {
            Text(
              text = "MEJOR",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        } else {
          Spacer(Modifier.width(1.dp))
        }
        IconButton(
          onClick = onRemove,
          modifier = Modifier.size(32.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.remove_from_compare),
            modifier = Modifier.size(16.dp),
          )
        }
      }

      ProductThumbnail(
        imageUrl = product.imageUrl,
        contentDescription = product.name,
        modifier = Modifier.size(64.dp),
      )

      Spacer(Modifier.height(8.dp))
      Text(
        text = product.brand,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
      Text(
        text = product.name,
        style = MaterialTheme.typography.titleSmall,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.height(40.dp),
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = "${evaluation.qualityScore}/100",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
      Spacer(Modifier.height(4.dp))
      NutriScoreBadge(grade = product.nutriscore)
      if (alerts.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        val hasCritical = alerts.any { it.severity == AlertSeverity.CRITICAL }
        Surface(
          color = if (hasCritical) QualityGradeEContainer else QualityGradeCContainer,
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = "⚠ ${alerts.size} ${if (alerts.size == 1) "alerta" else "alertas"}",
            style = MaterialTheme.typography.labelSmall,
            color = if (hasCritical) QualityGradeE else QualityGradeC,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun QualitativeMatrixRowCard(
  criterion: ComparisonCriterion,
  evaluations: List<QualitativeEvaluation>,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Text(
        text = criterion.title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(8.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        evaluations.forEach { eval ->
          val barcode = eval.product.barcode
          val value = criterion.valuesByBarcode[barcode] ?: "Sin dato"
          val isWinner = barcode in criterion.winningBarcodes
          Surface(
            color =
              if (isWinner) WinningHighlightTint
              else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp),
            border =
              BorderStroke(
                1.dp,
                if (isWinner) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outlineVariant,
              ),
            modifier = Modifier.weight(1f),
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Text(
                text = eval.product.name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(3.dp))
              Row(verticalAlignment = Alignment.CenterVertically) {
                if (isWinner) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                  )
                  Spacer(Modifier.width(4.dp))
                }
                Text(
                  text = value,
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Medium,
                  color =
                    if (isWinner) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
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
private fun ProductQualitativeBreakdownCard(
  evaluation: QualitativeEvaluation,
  alerts: List<HealthAlert>,
  isWinner: Boolean,
  onOpenDetail: () -> Unit,
  onAddToShoppingList: () -> Unit,
  onFindAlternatives: () -> Unit,
) {
  val product = evaluation.product
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = product.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = product.brand,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(Modifier.width(8.dp))
        if (isWinner) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(10.dp),
          ) {
            Text(
              text = "Recomendado",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }

      Spacer(Modifier.height(10.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        QualityScorePill(score = evaluation.qualityScore, tier = evaluation.tier)
        NutriScoreBadge(grade = product.nutriscore)
        NovaBadge(nova = product.novaGroup)
        EcoScoreBadge(eco = product.ecoscore)
      }

      if (alerts.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        HealthAlertsSection(alerts = alerts)
      }

      if (evaluation.strengths.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        Text(
          text = stringResource(R.string.compare_strengths),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(4.dp))
        evaluation.strengths.forEach { s ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 2.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(text = s, style = MaterialTheme.typography.bodySmall)
          }
        }
      }

      if (evaluation.watchOuts.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        Text(
          text = stringResource(R.string.compare_watchouts),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.height(4.dp))
        evaluation.watchOuts.forEach { w ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 2.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.WarningAmber,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(text = w, style = MaterialTheme.typography.bodySmall)
          }
        }
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        TextButton(onClick = onAddToShoppingList) {
          Icon(Icons.Outlined.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("A lista")
        }
        TextButton(onClick = onFindAlternatives) {
          Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Alternativas")
        }
        TextButton(onClick = onOpenDetail) {
          Text("Ver ficha")
        }
      }
    }
  }
}

@Composable
private fun SingleProductPromptCard(
  evaluation: QualitativeEvaluation,
  onRemove: () -> Unit,
  onOpenDetail: () -> Unit,
  onOpenScanner: () -> Unit,
  onOpenSearch: () -> Unit,
) {
  val product = evaluation.product
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.extraLarge,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        ProductThumbnail(
          imageUrl = product.imageUrl,
          contentDescription = product.name,
          modifier = Modifier.size(72.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(text = product.brand, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
          Text(text = product.name, style = MaterialTheme.typography.titleMedium)
          Spacer(Modifier.height(6.dp))
          QualityScorePill(score = evaluation.qualityScore, tier = evaluation.tier)
        }
        IconButton(onClick = onRemove) {
          Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_from_compare))
        }
      }
      Spacer(Modifier.height(14.dp))
      Text(
        text = stringResource(R.string.compare_need_one_more),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(14.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Button(onClick = onOpenScanner, modifier = Modifier.weight(1f).height(48.dp)) {
          Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Escanear 2º")
        }
        FilledTonalButton(onClick = onOpenSearch, modifier = Modifier.weight(1f).height(48.dp)) {
          Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.scanner_search_product))
        }
      }
      TextButton(onClick = onOpenDetail, modifier = Modifier.align(Alignment.End).padding(top = 6.dp)) {
        Text(stringResource(R.string.view_detail))
      }
    }
  }
}

@Composable
private fun CompareEmptyState(
  onOpenScanner: () -> Unit,
  onOpenSearch: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier.fillMaxSize().padding(24.dp),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.widthIn(max = 480.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_compare_empty),
        contentDescription = stringResource(R.string.compare_empty_title),
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxWidth()
          .height(210.dp)
          .clip(MaterialTheme.shapes.extraLarge),
      )
      Spacer(Modifier.height(20.dp))
      Text(
        text = stringResource(R.string.compare_empty_title),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(8.dp))
      Text(
        text = stringResource(R.string.compare_empty_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(20.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
          onClick = onOpenScanner,
          modifier = Modifier.weight(1f).height(50.dp).testTag("empty_compare_scan_button"),
        ) {
          Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.nav_scan))
        }
        FilledTonalButton(
          onClick = onOpenSearch,
          modifier = Modifier.weight(1f).height(50.dp).testTag("empty_compare_search_button"),
        ) {
          Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.scanner_search_product))
        }
      }
    }
  }
}
