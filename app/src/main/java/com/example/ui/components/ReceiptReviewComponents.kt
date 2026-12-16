package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.ReceiptAnalysisResult
import com.example.ai.ReceiptLineItem
import com.example.domain.model.PriceHistoryEntry

@Composable
fun ReceiptSourceChooserDialog(
  onTakePhoto: () -> Unit,
  onPickGallery: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.ReceiptLong,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text("Escanear ticket del súper", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Saca una foto al ticket o elígela de la galería. Marcaremos los artículos comprados y guardaremos tus precios reales.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
          onClick = {
            onDismiss()
            onTakePhoto()
          },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("receipt_camera_button"),
        ) {
          Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Hacer foto al ticket")
        }
        FilledTonalButton(
          onClick = {
            onDismiss()
            onPickGallery()
          },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("receipt_gallery_button"),
        ) {
          Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Elegir de galería")
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancelar") }
    },
  )
}

@Composable
fun ReceiptLoadingDialog(onCancel: () -> Unit) {
  AlertDialog(
    onDismissRequest = onCancel,
    title = { Text("Leyendo ticket…", style = MaterialTheme.typography.titleLarge) },
    text = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.padding(vertical = 8.dp),
      ) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp))
        Text(
          text = "Extrayendo tienda, productos y precios reales en euros…",
          style = MaterialTheme.typography.bodyMedium,
        )
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onCancel) { Text("Cancelar") }
    },
  )
}

@Composable
fun ReceiptReviewDialog(
  result: ReceiptAnalysisResult,
  onApply: (List<ReceiptLineItem>) -> Unit,
  onDismiss: () -> Unit,
) {
  val selectedFlags = remember(result) {
    mutableStateListOf<Boolean>().apply {
      repeat(result.items.size) { add(true) }
    }
  }
  val selectedItems = result.items.filterIndexed { index, _ ->
    selectedFlags.getOrElse(index) { true }
  }
  val selectedSum = selectedItems.sumOf { it.lineTotalEur }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.ReceiptLong,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Column {
        Text("Revisar ticket detectado", style = MaterialTheme.typography.titleLarge)
        if (result.storeName.isNotBlank()) {
          Spacer(Modifier.height(4.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.Storefront,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = result.storeName,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Column {
              Text("Total seleccionado", style = MaterialTheme.typography.labelSmall)
              Text(
                text = formatEur(selectedSum),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            if (result.receiptTotalEur > 0.0) {
              Column(horizontalAlignment = Alignment.End) {
                Text("Total ticket", style = MaterialTheme.typography.labelSmall)
                Text(
                  text = formatEur(result.receiptTotalEur),
                  style = MaterialTheme.typography.labelLarge,
                )
              }
            }
          }
        }

        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth().heightIn(max = 310.dp),
        ) {
          itemsIndexed(result.items) { idx, line ->
            val checked = selectedFlags.getOrElse(idx) { true }
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth().clickable {
                if (idx in selectedFlags.indices) selectedFlags[idx] = !checked
              },
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
              ) {
                Checkbox(
                  checked = checked,
                  onCheckedChange = {
                    if (idx in selectedFlags.indices) selectedFlags[idx] = it
                  },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = line.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${line.quantity} ud · ${formatEur(line.unitPriceEur)}/ud · ${line.category}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                  text = formatEur(line.lineTotalEur),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onApply(selectedItems) },
        enabled = selectedItems.isNotEmpty(),
        modifier = Modifier.testTag("apply_receipt_button"),
      ) {
        Text("Aplicar (${selectedItems.size})")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Descartar") }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceHistoryBottomSheet(
  entries: List<PriceHistoryEntry>,
  onDeleteEntry: (String) -> Unit,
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
          imageVector = Icons.Outlined.History,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Column {
          Text(
            text = "Historial de precios propios",
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text = "Se rellenan automáticamente al volver a añadir estos productos.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (entries.isEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(24.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.ReceiptLong,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(36.dp),
            )
            Text(
              text = "Todavía no has guardado precios de tickets",
              style = MaterialTheme.typography.titleSmall,
              textAlign = TextAlign.Center,
            )
            Text(
              text = "Escanea un ticket de supermercado con el botón «Ticket» para recordar lo que pagaste por cada producto.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      } else {
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
        ) {
          items(entries, key = { it.id }) { entry ->
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = entry.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val subtitle =
                    listOfNotNull(
                      entry.storeName.takeIf { it.isNotBlank() },
                      entry.category.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                  if (subtitle.isNotBlank()) {
                    Text(
                      text = subtitle,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                  text = formatEur(entry.lastPriceEur),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                IconButton(
                  onClick = { onDeleteEntry(entry.id) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Eliminar precio guardado",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
      }

      HorizontalDivider()
      OutlinedButton(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Text("Cerrar")
      }
    }
  }
}
