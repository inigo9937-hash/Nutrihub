package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ShoppingItem
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.theme.QualityGradeC
import com.example.ui.theme.QualityGradeCContainer
import com.example.ui.theme.QualityGradeCInk
import com.example.ui.theme.QualityGradeE
import com.example.ui.theme.QualityGradeEContainer
import com.example.ui.viewmodel.ShoppingListUiState
import com.google.firebase.auth.FirebaseAuth

@Composable
fun ShoppingAuthGateScreen(
  auth: FirebaseAuth,
  hasPendingProduct: Boolean,
  onAuthError: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(24.dp),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.size(72.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.ShoppingCart,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp),
          )
        }
      }

      Text(
        text = stringResource(R.string.shopping_auth_title),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
      )

      Text(
        text = stringResource(R.string.shopping_auth_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      if (hasPendingProduct) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Tienes un producto pendiente de añadir. Inicia sesión para guardarlo en tu lista.",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(14.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = stringResource(R.string.shopping_price_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      GoogleSignInButton(
        auth = auth,
        onError = onAuthError,
      )
    }
  }
}

@Composable
fun LiveCartSummaryCard(
  uiState: ShoppingListUiState,
  onEditBudget: () -> Unit,
) {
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
    modifier = Modifier.fillMaxWidth().testTag("live_cart_summary_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(gradient)
        .padding(18.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          Text(
            text = stringResource(R.string.shopping_cart_total_label).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = formatEur(uiState.cartTotalEur),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
          shape = RoundedCornerShape(14.dp),
        ) {
          Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          ) {
            Text(
              text = "${uiState.purchasedCount}/${uiState.items.size}",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "en carrito",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Spacer(Modifier.height(12.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Text(
              text = stringResource(R.string.shopping_pending_label),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = formatEur(uiState.pendingEstimatedEur),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
        Surface(
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Text(
              text = stringResource(R.string.shopping_projected_label),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = formatEur(uiState.projectedTotalEur),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      if (uiState.budgetEur > 0.0) {
        Spacer(Modifier.height(10.dp))
        val ratio = (uiState.cartTotalEur / uiState.budgetEur).toFloat().coerceIn(0f, 1f)
        val remaining = uiState.budgetEur - uiState.cartTotalEur
        val isOver = remaining < 0.0
        val isNear = !isOver && ratio >= 0.85f
        val barColor =
          when {
            isOver -> QualityGradeE
            isNear -> QualityGradeC
            else -> MaterialTheme.colorScheme.primary
          }

        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onEditBudget)
            .padding(vertical = 4.dp),
        ) {
          Text(
            text = "Presupuesto: ${formatEur(uiState.budgetEur)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Surface(
            color =
              when {
                isOver -> QualityGradeEContainer
                isNear -> QualityGradeCContainer
                else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
              },
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text =
                if (isOver) "Excedido ${formatEur(-remaining)}"
                else "Restan ${formatEur(remaining)}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color =
                when {
                  isOver -> QualityGradeE
                  isNear -> QualityGradeCInk
                  else -> MaterialTheme.colorScheme.primary
                },
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
          progress = { ratio },
          color = barColor,
          trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
          modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
        )
      } else {
        Spacer(Modifier.height(4.dp))
        Box(
          contentAlignment = Alignment.CenterStart,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onEditBudget),
        ) {
          Text(
            text = "Pulsa aquí para fijar un presupuesto orientativo →",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}

@Composable
fun ShoppingItemCard(
  item: ShoppingItem,
  onToggleCheck: () -> Unit,
  onEditPrice: () -> Unit,
  onEditItem: () -> Unit,
  onDeleteItem: () -> Unit,
) {
  Card(
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (item.purchased) MaterialTheme.colorScheme.surfaceContainerLowest
          else MaterialTheme.colorScheme.surfaceContainerLow,
      ),
    border =
      BorderStroke(
        1.dp,
        if (item.purchased) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        else MaterialTheme.colorScheme.outlineVariant,
      ),
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
    ) {
      Checkbox(
        checked = item.purchased,
        onCheckedChange = { onToggleCheck() },
        modifier = Modifier.minimumInteractiveComponentSize().testTag("item_checkbox_${item.id}"),
      )

      Column(
        modifier = Modifier
          .weight(1f)
          .clickable(onClick = onEditItem)
          .padding(vertical = 4.dp),
      ) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleSmall,
          textDecoration = if (item.purchased) TextDecoration.LineThrough else TextDecoration.None,
          color =
            if (item.purchased) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "${item.quantity} ${item.unitLabel}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "· ${item.category}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(Modifier.width(4.dp))

      Surface(
        onClick = onEditPrice,
        color =
          if (item.unitPriceEur > 0.0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
          else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("item_price_${item.id}"),
      ) {
        Column(
          horizontalAlignment = Alignment.End,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          if (item.unitPriceEur > 0.0) {
            Text(
              text = formatEur(item.lineTotalEur),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            if (item.quantity > 1L) {
              Text(
                text = "${formatEur(item.unitPriceEur)}/${item.unitLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            Text(
              text = "Poner €",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      IconButton(
        onClick = onEditItem,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Icon(
          imageVector = Icons.Outlined.Edit,
          contentDescription = "Editar artículo",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }

      IconButton(
        onClick = onDeleteItem,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Icon(
          imageVector = Icons.Outlined.DeleteOutline,
          contentDescription = "Eliminar artículo",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
fun ShoppingEmptyCard(
  hasAnyItems: Boolean,
  onAddManual: () -> Unit,
  onOpenAi: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.extraLarge,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(24.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.ShoppingBag,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(44.dp),
      )
      Text(
        text =
          if (hasAnyItems) "No hay artículos con este filtro"
          else "Tu lista de la compra está vacía",
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
      )
      Text(
        text =
          if (hasAnyItems) "Prueba a cambiar el filtro o añadir otro producto."
          else "Añade productos manualmente, desde el escáner o pídele al asistente IA que prepare tu compra según tu perfil de salud.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (!hasAnyItems) {
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedButton(
            onClick = onAddManual,
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Text("Añadir manual")
          }
          Button(
            onClick = onOpenAi,
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Text("Pedir a la IA")
          }
        }
      }
    }
  }
}
