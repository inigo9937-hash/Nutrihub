package com.example.ui.components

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.ShoppingCartCheckout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.HealthAlertProfile
import com.example.domain.model.NewShoppingItemDraft
import com.example.domain.model.PriceHistoryEntry
import com.example.domain.model.ShoppingItem
import com.example.domain.model.SupermarketSection
import com.example.domain.model.normalizePriceKey
import com.example.ui.viewmodel.AiListSuggestionUiState
import java.util.Locale

fun formatEur(value: Double): String =
  String.format(Locale.forLanguageTag("es-ES"), "%.2f €", value)

private fun parsePriceInput(raw: String): Double? {
  val normalized = raw.trim().replace(',', '.')
  if (normalized.isEmpty()) return 0.0
  return normalized.toDoubleOrNull()?.takeIf { it >= 0.0 && it <= 50000.0 }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddOrEditShoppingItemDialog(
  title: String,
  confirmLabel: String,
  initialName: String = "",
  initialCategory: String = SupermarketSection.PANTRY.labelEs,
  initialQuantity: Long = 1L,
  initialUnitLabel: String = "ud",
  initialPriceEur: Double = 0.0,
  initialBarcode: String = "",
  priceHistory: List<PriceHistoryEntry> = emptyList(),
  onDismiss: () -> Unit,
  onConfirm: (name: String, category: String, quantity: Long, unitLabel: String, priceEur: Double) -> Unit,
) {
  var name by remember { mutableStateOf(initialName) }
  var category by remember { mutableStateOf(initialCategory) }
  var quantity by remember { mutableLongStateOf(initialQuantity.coerceIn(1L, 99L)) }
  var unitLabel by remember { mutableStateOf(initialUnitLabel) }
  var priceText by remember {
    mutableStateOf(
      if (initialPriceEur > 0.0) String.format(Locale.US, "%.2f", initialPriceEur) else ""
    )
  }
  var validationError by remember { mutableStateOf<String?>(null) }

  val matchedPriceHint = remember(name, initialBarcode, priceHistory) {
    if (priceHistory.isEmpty() || name.trim().length < 2) null
    else {
      val cleanBarcode = initialBarcode.trim()
      val byCode =
        if (cleanBarcode.isNotEmpty()) {
          priceHistory.firstOrNull { it.barcode == cleanBarcode && it.lastPriceEur > 0.0 }
        } else null
      byCode ?: run {
        val k1 = normalizePriceKey(name, cleanBarcode)
        val k2 = normalizePriceKey(name)
        priceHistory.firstOrNull {
          it.lastPriceEur > 0.0 && (it.normalizedKey == k1 || it.normalizedKey == k2)
        }
      }
    }
  }

  val unitOptions = listOf("ud", "kg", "L", "pack", "bandeja")

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.verticalScroll(rememberScrollState()),
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it.take(120)
            validationError = null
          },
          label = { Text("Producto") },
          placeholder = { Text("Ej. Leche entera, Manzanas Fuji…") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("shopping_item_name_input"),
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Cantidad", style = MaterialTheme.typography.labelMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = { if (quantity > 1L) quantity-- },
                modifier = Modifier.size(40.dp),
              ) {
                Icon(Icons.Filled.Remove, contentDescription = "Reducir cantidad")
              }
              Text(
                text = "$quantity",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp),
              )
              IconButton(
                onClick = { if (quantity < 99L) quantity++ },
                modifier = Modifier.size(40.dp),
              ) {
                Icon(Icons.Filled.Add, contentDescription = "Aumentar cantidad")
              }
            }
          }

          OutlinedTextField(
            value = priceText,
            onValueChange = {
              priceText = it
              validationError = null
            },
            label = { Text("Precio/ud (€)") },
            placeholder = { Text("0.00") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("shopping_item_price_input"),
          )
        }

        if (matchedPriceHint != null) {
          val storeSuffix = matchedPriceHint.storeName.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
          Surface(
            onClick = {
              priceText = String.format(Locale.US, "%.2f", matchedPriceHint.lastPriceEur)
            },
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().testTag("use_remembered_price_chip"),
          ) {
            Text(
              text = "Usar último precio guardado: ${formatEur(matchedPriceHint.lastPriceEur)}$storeSuffix",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }

        Text("Unidad", style = MaterialTheme.typography.labelMedium)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          unitOptions.forEach { unit ->
            FilterChip(
              selected = unitLabel == unit,
              onClick = { unitLabel = unit },
              label = { Text(unit) },
            )
          }
        }

        Text("Sección del súper", style = MaterialTheme.typography.labelMedium)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          SupermarketSection.entries.forEach { section ->
            FilterChip(
              selected = category == section.labelEs,
              onClick = { category = section.labelEs },
              label = { Text(section.labelEs) },
            )
          }
        }

        if (validationError != null) {
          Text(
            text = validationError!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val cleanName = name.trim()
          if (cleanName.isEmpty()) {
            validationError = "Escribe el nombre del producto."
            return@Button
          }
          val parsedPrice = parsePriceInput(priceText)
          if (parsedPrice == null) {
            validationError = "Introduce un precio válido (ej. 2.45)."
            return@Button
          }
          onConfirm(cleanName, category, quantity, unitLabel, parsedPrice)
        },
        modifier = Modifier.testTag("shopping_item_save_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancelar") }
    },
  )
}

@Composable
fun CartCheckInPriceDialog(
  item: ShoppingItem,
  markAsPurchasedOnSave: Boolean,
  onDismiss: () -> Unit,
  onConfirm: (priceEur: Double, quantity: Long, purchased: Boolean) -> Unit,
) {
  var priceText by remember(item.id) {
    mutableStateOf(
      if (item.unitPriceEur > 0.0) String.format(Locale.US, "%.2f", item.unitPriceEur) else ""
    )
  }
  var quantity by remember(item.id) { mutableLongStateOf(item.quantity.coerceIn(1L, 99L)) }
  var errorText by remember { mutableStateOf<String?>(null) }

  val previewPrice = parsePriceInput(priceText) ?: 0.0
  val previewSubtotal = previewPrice * quantity

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Outlined.ShoppingCartCheckout, contentDescription = null) },
    title = {
      Text(
        text = if (markAsPurchasedOnSave) "Meter al carrito" else "Actualizar precio",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        OutlinedTextField(
          value = priceText,
          onValueChange = {
            priceText = it
            errorText = null
          },
          label = { Text("Precio en tienda por ${item.unitLabel} (€)") },
          placeholder = { Text("Ej. 1.95") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("checkin_price_input"),
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Cantidad (${item.unitLabel})", style = MaterialTheme.typography.bodyMedium)
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (quantity > 1L) quantity-- }) {
              Icon(Icons.Filled.Remove, contentDescription = "Reducir")
            }
            Text(
              text = "$quantity",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = { if (quantity < 99L) quantity++ }) {
              Icon(Icons.Filled.Add, contentDescription = "Aumentar")
            }
          }
        }
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            Text("Subtotal producto", style = MaterialTheme.typography.bodyMedium)
            Text(
              text = formatEur(previewSubtotal),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
        if (errorText != null) {
          Text(
            text = errorText!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val parsed = parsePriceInput(priceText)
          if (parsed == null) {
            errorText = "Introduce un precio válido o déjalo vacío para 0 €."
            return@Button
          }
          onConfirm(parsed, quantity, markAsPurchasedOnSave || item.purchased)
        },
        modifier = Modifier.testTag("checkin_confirm_button"),
      ) {
        Text(if (markAsPurchasedOnSave) "Añadir al carrito" else "Guardar precio")
      }
    },
    dismissButton = {
      if (markAsPurchasedOnSave) {
        TextButton(
          onClick = { onConfirm(item.unitPriceEur, quantity, true) },
        ) {
          Text("Marcar sin precio")
        }
      } else {
        TextButton(onClick = onDismiss) { Text("Cancelar") }
      }
    },
  )
}

@Composable
fun BudgetEditDialog(
  currentBudgetEur: Double,
  onDismiss: () -> Unit,
  onSaveBudget: (Double) -> Unit,
) {
  var budgetText by remember {
    mutableStateOf(
      if (currentBudgetEur > 0.0) String.format(Locale.US, "%.2f", currentBudgetEur) else ""
    )
  }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Presupuesto de la compra", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Marca un límite orientativo para vigilar en tiempo real cuánto llevas en el carrito.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = budgetText,
          onValueChange = {
            budgetText = it
            errorText = null
          },
          label = { Text("Presupuesto objetivo (€)") },
          placeholder = { Text("Ej. 60.00 (0 para quitar)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("budget_input"),
        )
        if (errorText != null) {
          Text(
            text = errorText!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val parsed = parsePriceInput(budgetText)
          if (parsed == null) {
            errorText = "Introduce un importe válido."
            return@Button
          }
          onSaveBudget(parsed)
        },
        modifier = Modifier.testTag("budget_save_button"),
      ) {
        Text("Guardar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancelar") }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiShoppingAssistantBottomSheet(
  aiState: AiListSuggestionUiState,
  healthProfile: HealthAlertProfile,
  onGenerate: (String) -> Unit,
  onApplySelected: (List<NewShoppingItemDraft>) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var prompt by remember { mutableStateOf("") }

  val quickIdeas = listOf(
    "Compra semanal saludable para 2 personas",
    "Cenas rápidas y equilibradas para 4 días",
    "Desayunos y meriendas sin ultraprocesados",
  )

  val activeDietTags = buildList {
    if (healthProfile.alertCeliacGluten) add("Sin gluten")
    if (healthProfile.alertDiabetesSugar) add("Bajo azúcar")
    if (healthProfile.alertHypertensionSalt) add("Baja sal")
    if (healthProfile.alertLactose) add("Sin lactosa")
    if (healthProfile.alertNuts) add("Sin frutos secos")
  }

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
          imageVector = Icons.Filled.AutoAwesome,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = "Asistente inteligente de compra",
          style = MaterialTheme.typography.titleLarge,
        )
      }

      if (activeDietTags.isNotEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Adaptado a tu perfil: ${activeDietTags.joinToString(" · ")}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }

      when (aiState) {
        is AiListSuggestionUiState.Idle,
        is AiListSuggestionUiState.Error, -> {
          OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("¿Qué quieres preparar o comprar?") },
            placeholder = { Text("Ej. Menú saludable de lunes a viernes para 2…") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("ai_shopping_prompt_input"),
          )

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            quickIdeas.forEach { idea ->
              FilterChip(
                selected = prompt == idea,
                onClick = { prompt = idea },
                label = { Text(idea, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              )
            }
          }

          if (aiState is AiListSuggestionUiState.Error) {
            Text(
              text = aiState.message,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }

          Button(
            onClick = { if (prompt.isNotBlank()) onGenerate(prompt) },
            enabled = prompt.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_generate_list_button"),
          ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Generar lista orientativa")
          }
        }

        AiListSuggestionUiState.Loading -> {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
          ) {
            CircularProgressIndicator()
            Text(
              text = "Preparando tu lista y precios orientativos…",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        is AiListSuggestionUiState.Ready -> {
          val suggestion = aiState.suggestion
          val selectedFlags = remember(suggestion) {
            mutableStateListOf<Boolean>().apply {
              repeat(suggestion.items.size) { add(true) }
            }
          }
          val selectedItems = suggestion.items.filterIndexed { index, _ ->
            selectedFlags.getOrElse(index) { true }
          }
          val selectedEstTotal = selectedItems.sumOf { it.estimatedUnitPriceEur * it.quantity }

          Text(
            text = suggestion.summary,
            style = MaterialTheme.typography.bodyMedium,
          )
          Text(
            text = "Precios estimados orientativos (puedes confirmarlos luego en tienda). Total aprox.: ${formatEur(selectedEstTotal)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )

          LazyColumn(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
          ) {
            itemsIndexed(suggestion.items) { idx, draft ->
              val checked = selectedFlags.getOrElse(idx) { true }
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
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
                      text = draft.name,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Medium,
                    )
                    Text(
                      text = "${draft.quantity} ${draft.unitLabel} · ${draft.category}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    text = "~${formatEur(draft.estimatedUnitPriceEur * draft.quantity)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }

          HorizontalDivider()
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedButton(
              onClick = onDismiss,
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Text("Descartar")
            }
            Button(
              onClick = { onApplySelected(selectedItems) },
              enabled = selectedItems.isNotEmpty(),
              modifier = Modifier.weight(1f).height(48.dp).testTag("ai_apply_list_button"),
            ) {
              Text("Añadir (${selectedItems.size})")
            }
          }
        }
      }
    }
  }
}
