package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.FoodProduct
import com.example.ui.viewmodel.SearchProductsUiState

@Composable
fun ManualBarcodeDialog(
  onDismiss: () -> Unit,
  onSubmitBarcode: (String) -> Unit,
) {
  var code by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Outlined.QrCode2,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = stringResource(R.string.manual_barcode_title),
        style = MaterialTheme.typography.headlineSmall,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = code,
          onValueChange = { input ->
            code = input.filter { it.isDigit() }.take(14)
          },
          label = { Text(stringResource(R.string.manual_barcode_hint)) },
          singleLine = true,
          keyboardOptions =
            KeyboardOptions(
              keyboardType = KeyboardType.Number,
              imeAction = ImeAction.Search,
            ),
          keyboardActions =
            KeyboardActions(
              onSearch = {
                if (code.length >= 6) {
                  onSubmitBarcode(code)
                }
              },
            ),
          modifier = Modifier.fillMaxWidth().testTag("manual_barcode_input"),
        )
        Text(
          text = "Consulta en tiempo real la ficha de Open Food Facts.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmitBarcode(code) },
        enabled = code.length >= 6,
        modifier = Modifier.testTag("manual_barcode_confirm"),
      ) {
        Text(stringResource(R.string.manual_barcode_submit))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchProductBottomSheet(
  searchState: SearchProductsUiState,
  compareBarcodes: Set<String>,
  onQueryChange: (String) -> Unit,
  onSelectProduct: (FoodProduct) -> Unit,
  onAddToCompare: (FoodProduct) -> Unit,
  onDismiss: () -> Unit,
) {
  var query by remember { mutableStateOf("") }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
    ) {
      Text(
        text = stringResource(R.string.search_dialog_title),
        style = MaterialTheme.typography.headlineSmall,
      )
      Spacer(Modifier.height(12.dp))
      OutlinedTextField(
        value = query,
        onValueChange = {
          query = it
          onQueryChange(it)
        },
        placeholder = { Text(stringResource(R.string.search_dialog_hint)) },
        leadingIcon = {
          Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
        },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(
              onClick = {
                query = ""
                onQueryChange("")
              },
            ) {
              Icon(imageVector = Icons.Outlined.Clear, contentDescription = stringResource(R.string.close))
            }
          }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("search_product_input"),
      )

      Spacer(Modifier.height(16.dp))

      Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 420.dp),
      ) {
        when (searchState) {
          SearchProductsUiState.Idle -> {
            Text(
              text = stringResource(R.string.search_dialog_empty),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
          }
          SearchProductsUiState.Loading -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.align(Alignment.Center),
            ) {
              CircularProgressIndicator(modifier = Modifier.height(24.dp))
              Text(
                text = stringResource(R.string.scanner_searching_barcode),
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
          is SearchProductsUiState.Error -> {
            Text(
              text = searchState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier.align(Alignment.Center).padding(16.dp),
            )
          }
          is SearchProductsUiState.Success -> {
            if (searchState.products.isEmpty()) {
              Text(
                text = stringResource(R.string.search_dialog_no_results),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center),
              )
            } else {
              LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
              ) {
                items(searchState.products, key = { it.barcode }) { item ->
                  SearchProductRow(
                    product = item,
                    isInCompare = item.barcode in compareBarcodes,
                    onSelect = { onSelectProduct(item) },
                    onQuickAddCompare = { onAddToCompare(item) },
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
