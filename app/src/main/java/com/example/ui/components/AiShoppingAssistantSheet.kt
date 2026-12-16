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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.HealthAlertProfile
import com.example.domain.model.NewShoppingItemDraft
import com.example.ui.viewmodel.AiListSuggestionUiState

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
            onValueChange = { prompt = it.take(300) },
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
            onClick = { if (prompt.isNotBlank()) onGenerate(prompt.trim()) },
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
