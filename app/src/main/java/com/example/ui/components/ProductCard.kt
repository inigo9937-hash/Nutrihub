package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.domain.logic.AlertSeverity
import com.example.domain.logic.HealthAlert
import com.example.domain.model.FoodProduct
import com.example.domain.model.QualitativeEvaluation
import com.example.ui.theme.QualityGradeCContainer
import com.example.ui.theme.QualityGradeCInk
import com.example.ui.theme.QualityGradeE
import com.example.ui.theme.QualityGradeEContainer

@Composable
fun ProductThumbnail(
  imageUrl: String?,
  contentDescription: String,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(14.dp))
      .background(MaterialTheme.colorScheme.surfaceContainer),
    contentAlignment = Alignment.Center,
  ) {
    if (!imageUrl.isNullOrBlank()) {
      SubcomposeAsyncImage(
        model = imageUrl,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
        error = {
          Image(
            painter = painterResource(id = R.drawable.img_product_placeholder),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        },
        loading = {
          Image(
            painter = painterResource(id = R.drawable.img_product_placeholder),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        },
      )
    } else {
      Image(
        painter = painterResource(id = R.drawable.img_product_placeholder),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductEvaluationCard(
  evaluation: QualitativeEvaluation,
  isInCompare: Boolean,
  onCardClick: () -> Unit,
  onToggleCompare: () -> Unit,
  onDelete: (() -> Unit)? = null,
  alerts: List<HealthAlert> = emptyList(),
  modifier: Modifier = Modifier,
) {
  val product = evaluation.product
  Card(
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (isInCompare) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
          else MaterialTheme.colorScheme.surfaceContainerLow,
      ),
    border =
      BorderStroke(
        width = if (isInCompare) 1.5.dp else 1.dp,
        color =
          if (isInCompare) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outlineVariant,
      ),
    shape = MaterialTheme.shapes.large,
    modifier =
      modifier
        .fillMaxWidth()
        .clickable(onClick = onCardClick)
        .testTag("history_product_${product.barcode}"),
  ) {
    Row(
      verticalAlignment = Alignment.Top,
      modifier = Modifier.padding(14.dp),
    ) {
      ProductThumbnail(
        imageUrl = product.imageUrl,
        contentDescription = product.name,
        modifier = Modifier.size(72.dp),
      )

      Spacer(Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = product.brand,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = product.name,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (product.quantity.isNotBlank()) {
          Text(
            text = product.quantity,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Spacer(Modifier.height(8.dp))

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          QualityScorePill(score = evaluation.qualityScore, tier = evaluation.tier)
          NutriScoreBadge(grade = product.nutriscore)
          NovaBadge(nova = product.novaGroup)
        }

        if (alerts.isNotEmpty()) {
          Spacer(Modifier.height(6.dp))
          val hasCritical = alerts.any { it.severity == AlertSeverity.CRITICAL }
          val fg = if (hasCritical) QualityGradeE else QualityGradeCInk
          val bg = if (hasCritical) QualityGradeEContainer else QualityGradeCContainer
          Surface(
            color = bg,
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text =
                if (alerts.size == 1) "⚠ ${alerts.first().category.audienceLabel}: ${alerts.first().title}"
                else "⚠ ${alerts.size} alertas (${alerts.joinToString(", ") { it.category.audienceLabel }})",
              style = MaterialTheme.typography.labelSmall,
              color = fg,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        IconButton(
          onClick = onToggleCompare,
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .testTag("toggle_compare_${product.barcode}"),
        ) {
          Icon(
            imageVector =
              if (isInCompare) Icons.Filled.CheckCircle else Icons.Outlined.AddCircleOutline,
            contentDescription =
              if (isInCompare) stringResource(R.string.remove_from_compare)
              else stringResource(R.string.add_to_compare),
            tint =
              if (isInCompare) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (onDelete != null) {
          IconButton(
            onClick = onDelete,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = stringResource(R.string.history_delete_item),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
fun SearchProductRow(
  product: FoodProduct,
  isInCompare: Boolean,
  onSelect: () -> Unit,
  onQuickAddCompare: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().clickable(onClick = onSelect),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(12.dp),
    ) {
      ProductThumbnail(
        imageUrl = product.imageUrl,
        contentDescription = product.name,
        modifier = Modifier.size(56.dp),
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = product.name,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = listOfNotNull(
            product.brand.takeIf { it.isNotBlank() },
            product.quantity.takeIf { it.isNotBlank() },
          ).joinToString(" · "),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          NutriScoreBadge(grade = product.nutriscore)
          NovaBadge(nova = product.novaGroup)
        }
      }
      IconButton(
        onClick = onQuickAddCompare,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Icon(
          imageVector = if (isInCompare) Icons.Filled.CheckCircle else Icons.Filled.AddCircle,
          contentDescription = stringResource(R.string.add_to_compare),
          tint = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}
