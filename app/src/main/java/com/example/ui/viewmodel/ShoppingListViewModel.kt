package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiShoppingSuggestion
import com.example.ai.MealPhotoAnalyzer
import com.example.ai.ReceiptAnalysisResult
import com.example.ai.ReceiptLineItem
import com.example.ai.ReceiptPhotoAnalyzer
import com.example.ai.ShoppingListAiAssistant
import com.example.data.local.HealthAlertProfile
import com.example.data.repository.ShoppingListRepository
import com.example.domain.model.FoodProduct
import com.example.domain.model.NewShoppingItemDraft
import com.example.domain.model.PriceHistoryEntry
import com.example.domain.model.ShoppingItem
import com.example.domain.model.SupermarketSection
import com.example.domain.model.normalizePriceKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

private const val TAG = "ShoppingListViewModel"

sealed interface AiListSuggestionUiState {
  data object Idle : AiListSuggestionUiState
  data object Loading : AiListSuggestionUiState
  data class Ready(val suggestion: AiShoppingSuggestion) : AiListSuggestionUiState
  data class Error(val message: String) : AiListSuggestionUiState
}

sealed interface ReceiptScanUiState {
  data object Idle : ReceiptScanUiState
  data class Loading(val imageUri: Uri) : ReceiptScanUiState
  data class Review(val imageUri: Uri, val result: ReceiptAnalysisResult) : ReceiptScanUiState
  data class Error(val message: String) : ReceiptScanUiState
}

enum class ShoppingStatusFilter(val labelEs: String) {
  ALL("Todo"),
  PENDING("Por coger"),
  IN_CART("En carrito"),
}

data class ShoppingListUiState(
  val items: List<ShoppingItem> = emptyList(),
  val filteredItems: List<ShoppingItem> = emptyList(),
  val priceHistory: List<PriceHistoryEntry> = emptyList(),
  val statusFilter: ShoppingStatusFilter = ShoppingStatusFilter.ALL,
  val sectionFilter: String? = null,
  val budgetEur: Double = 0.0,
  val cartTotalEur: Double = 0.0,
  val pendingEstimatedEur: Double = 0.0,
  val projectedTotalEur: Double = 0.0,
  val purchasedCount: Int = 0,
  val pendingCount: Int = 0,
  val isLoading: Boolean = true,
  val syncError: String? = null,
)

class ShoppingListViewModel(
  private val repository: ShoppingListRepository,
  private val currentUserId: String,
  private val aiAssistant: ShoppingListAiAssistant = ShoppingListAiAssistant(),
  private val receiptAnalyzer: ReceiptPhotoAnalyzer = ReceiptPhotoAnalyzer(),
) : ViewModel() {

  private val _statusFilter = MutableStateFlow(ShoppingStatusFilter.ALL)
  private val _sectionFilter = MutableStateFlow<String?>(null)
  private val _aiState = MutableStateFlow<AiListSuggestionUiState>(AiListSuggestionUiState.Idle)
  val aiState: StateFlow<AiListSuggestionUiState> = _aiState.asStateFlow()

  private val _receiptState = MutableStateFlow<ReceiptScanUiState>(ReceiptScanUiState.Idle)
  val receiptState: StateFlow<ReceiptScanUiState> = _receiptState.asStateFlow()

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val messages = _messages.asSharedFlow()

  val uiState: StateFlow<ShoppingListUiState> =
    combine(
      repository.observeItems(currentUserId),
      repository.observeBudgetConfig(currentUserId),
      repository.observePriceHistory(currentUserId),
      _statusFilter,
      _sectionFilter,
    ) { itemsResult, configResult, pricesResult, statusFilter, sectionFilter ->
      val items = itemsResult.getOrElse { emptyList() }
      val budget = configResult.getOrNull()?.budgetEur ?: 0.0
      val prices = pricesResult.getOrElse { emptyList() }
      val errorMsg =
        itemsResult.exceptionOrNull()?.localizedMessage
          ?: configResult.exceptionOrNull()?.localizedMessage
          ?: pricesResult.exceptionOrNull()?.localizedMessage

      val purchasedItems = items.filter { it.purchased }
      val pendingItems = items.filter { !it.purchased }
      val cartTotal = purchasedItems.sumOf { it.lineTotalEur }
      val pendingEstimated = pendingItems.sumOf { it.lineTotalEur }

      val filtered =
        items
          .filter { item ->
            when (statusFilter) {
              ShoppingStatusFilter.ALL -> true
              ShoppingStatusFilter.PENDING -> !item.purchased
              ShoppingStatusFilter.IN_CART -> item.purchased
            }
          }
          .filter { item -> sectionFilter == null || item.category == sectionFilter }
          .sortedWith(compareBy<ShoppingItem> { it.purchased }.thenBy { it.category })

      ShoppingListUiState(
        items = items,
        filteredItems = filtered,
        priceHistory = prices,
        statusFilter = statusFilter,
        sectionFilter = sectionFilter,
        budgetEur = budget,
        cartTotalEur = cartTotal,
        pendingEstimatedEur = pendingEstimated,
        projectedTotalEur = cartTotal + pendingEstimated,
        purchasedCount = purchasedItems.size,
        pendingCount = pendingItems.size,
        isLoading = false,
        syncError = errorMsg,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = ShoppingListUiState(),
    )

  fun setStatusFilter(filter: ShoppingStatusFilter) {
    _statusFilter.value = filter
  }

  fun setSectionFilter(section: String?) {
    _sectionFilter.value = if (_sectionFilter.value == section) null else section
  }

  fun findRememberedPrice(name: String, barcode: String = ""): PriceHistoryEntry? {
    val history = uiState.value.priceHistory
    if (history.isEmpty()) return null
    val cleanBarcode = barcode.trim()
    if (cleanBarcode.isNotEmpty()) {
      history.firstOrNull { it.barcode == cleanBarcode && it.lastPriceEur > 0.0 }?.let { return it }
    }
    val keyByNameAndCode = normalizePriceKey(name, cleanBarcode)
    val keyByNameOnly = normalizePriceKey(name)
    return history.firstOrNull {
      it.lastPriceEur > 0.0 && (it.normalizedKey == keyByNameAndCode || it.normalizedKey == keyByNameOnly)
    }
  }

  fun addItem(
    name: String,
    category: String,
    quantity: Long,
    unitLabel: String,
    unitPriceEur: Double,
    barcode: String = "",
  ) {
    val remembered = if (unitPriceEur <= 0.0) findRememberedPrice(name, barcode) else null
    val effectivePrice = if (unitPriceEur > 0.0) unitPriceEur else (remembered?.lastPriceEur ?: 0.0)
    viewModelScope.launch {
      val result =
        repository.addItem(
          NewShoppingItemDraft(
            name = name,
            category = category,
            quantity = quantity,
            unitLabel = unitLabel,
            estimatedUnitPriceEur = effectivePrice,
            barcode = barcode,
          )
        )
      result.onSuccess {
        if (remembered != null && unitPriceEur <= 0.0) {
          val priceStr = String.format(Locale.forLanguageTag("es-ES"), "%.2f €", remembered.lastPriceEur)
          _messages.tryEmit("Añadido \"$name\" ($priceStr de tu historial)")
        } else {
          _messages.tryEmit("Añadido \"$name\" a la lista")
        }
      }.onFailure { err ->
        _messages.tryEmit(err.localizedMessage ?: "No se pudo añadir el producto")
      }
    }
  }

  fun addScannedProduct(
    product: FoodProduct,
    quantity: Long,
    unitPriceEur: Double,
  ) {
    val section = SupermarketSection.inferFromProduct(product).labelEs
    val displayName =
      if (product.brand.isNotBlank() && !product.name.contains(product.brand, ignoreCase = true)) {
        "${product.name} (${product.brand})"
      } else {
        product.name
      }
    addItem(
      name = displayName,
      category = section,
      quantity = quantity,
      unitLabel = "ud",
      unitPriceEur = unitPriceEur,
      barcode = product.barcode,
    )
  }

  fun togglePurchased(
    item: ShoppingItem,
    newPurchasedState: Boolean,
    unitPriceEur: Double = item.unitPriceEur,
    quantity: Long = item.quantity,
  ) {
    viewModelScope.launch {
      repository
        .togglePurchasedAndPrice(
          itemId = item.id,
          purchased = newPurchasedState,
          unitPriceEur = unitPriceEur,
          quantity = quantity,
        )
        .onFailure { err ->
          _messages.tryEmit(err.localizedMessage ?: "No se pudo actualizar el artículo")
        }
    }
  }

  fun updateItem(
    itemId: String,
    name: String,
    category: String,
    quantity: Long,
    unitLabel: String,
    unitPriceEur: Double,
  ) {
    viewModelScope.launch {
      repository
        .updateItemDetails(
          itemId = itemId,
          name = name,
          category = category,
          quantity = quantity,
          unitLabel = unitLabel,
          unitPriceEur = unitPriceEur,
        )
        .onFailure { err ->
          _messages.tryEmit(err.localizedMessage ?: "No se pudo guardar el cambio")
        }
    }
  }

  fun deleteItem(itemId: String) {
    viewModelScope.launch {
      repository.deleteItem(itemId).onFailure { err ->
        _messages.tryEmit(err.localizedMessage ?: "No se pudo eliminar el artículo")
      }
    }
  }

  fun clearPurchasedItems() {
    val purchased = uiState.value.items.filter { it.purchased }
    if (purchased.isEmpty()) return
    viewModelScope.launch {
      repository
        .clearPurchased(purchased)
        .onSuccess {
          _messages.tryEmit("Carrito vaciado (${purchased.size} productos retirados)")
        }
        .onFailure { err ->
          _messages.tryEmit(err.localizedMessage ?: "No se pudieron retirar los artículos")
        }
    }
  }

  fun updateBudget(budgetEur: Double) {
    viewModelScope.launch {
      repository
        .updateBudget(budgetEur)
        .onSuccess {
          _messages.tryEmit(
            if (budgetEur <= 0.0) "Presupuesto desactivado"
            else "Presupuesto guardado: ${String.format(Locale.forLanguageTag("es-ES"), "%.2f", budgetEur)} €"
          )
        }
        .onFailure { err ->
          _messages.tryEmit(err.localizedMessage ?: "No se pudo guardar el presupuesto")
        }
    }
  }

  fun generateAiShoppingList(prompt: String, profile: HealthAlertProfile) {
    viewModelScope.launch {
      _aiState.value = AiListSuggestionUiState.Loading
      try {
        val suggestion = aiAssistant.suggestShoppingList(prompt, profile)
        _aiState.value = AiListSuggestionUiState.Ready(suggestion)
      } catch (e: TimeoutCancellationException) {
        _aiState.value =
          AiListSuggestionUiState.Error(
            "La sugerencia tardó demasiado. Inténtalo de nuevo."
          )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _aiState.value =
          AiListSuggestionUiState.Error(
            e.localizedMessage ?: "No se pudo generar la lista sugerida."
          )
      }
    }
  }

  fun applyAiSuggestions(selectedDrafts: List<NewShoppingItemDraft>) {
    if (selectedDrafts.isEmpty()) return
    val enriched =
      selectedDrafts.map { draft ->
        val remembered = findRememberedPrice(draft.name, draft.barcode)
        if (remembered != null && remembered.lastPriceEur > 0.0) {
          draft.copy(estimatedUnitPriceEur = remembered.lastPriceEur)
        } else {
          draft
        }
      }
    viewModelScope.launch {
      repository
        .addItemsBatch(enriched)
        .onSuccess {
          _aiState.value = AiListSuggestionUiState.Idle
          _messages.tryEmit("Añadidos ${enriched.size} artículos a tu lista")
        }
        .onFailure { err ->
          _messages.tryEmit(err.localizedMessage ?: "Error al guardar la lista sugerida")
        }
    }
  }

  fun resetAiSuggestion() {
    _aiState.value = AiListSuggestionUiState.Idle
  }

  fun analyzeReceiptPhoto(context: Context, uri: Uri) {
    viewModelScope.launch {
      _receiptState.value = ReceiptScanUiState.Loading(uri)
      try {
        val bitmap = MealPhotoAnalyzer.decodeAndResizeBitmap(context.applicationContext, uri, maxDim = 1280)
        if (bitmap == null) {
          _receiptState.value =
            ReceiptScanUiState.Error("No se pudo abrir la imagen del ticket.")
          return@launch
        }
        val analysis =
          try {
            receiptAnalyzer.analyzeReceipt(bitmap)
          } finally {
            bitmap.recycle()
          }
        if (!analysis.isReceiptPhoto || analysis.items.isEmpty()) {
          _receiptState.value =
            ReceiptScanUiState.Error(
              "No detectamos artículos de un ticket de compra. Haz una foto más cercana y nítida."
            )
        } else {
          _receiptState.value = ReceiptScanUiState.Review(uri, analysis)
        }
      } catch (e: TimeoutCancellationException) {
        _receiptState.value =
          ReceiptScanUiState.Error("La lectura del ticket tardó demasiado. Inténtalo de nuevo.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Receipt analysis failed", e)
        _receiptState.value =
          ReceiptScanUiState.Error(
            e.localizedMessage ?: "No se pudo leer el ticket en este momento."
          )
      }
    }
  }

  fun applyReceiptItems(selectedItems: List<ReceiptLineItem>) {
    val review = _receiptState.value as? ReceiptScanUiState.Review ?: return
    if (selectedItems.isEmpty()) return
    viewModelScope.launch {
      repository
        .applyReceiptToCart(
          receipt = review.result,
          selectedItems = selectedItems,
          existingItems = uiState.value.items,
        )
        .onSuccess { count ->
          _receiptState.value = ReceiptScanUiState.Idle
          _messages.tryEmit("Ticket aplicado: $count artículos al carrito y precios guardados")
        }
        .onFailure { err ->
          _messages.tryEmit(err.localizedMessage ?: "No se pudieron guardar los precios del ticket")
        }
    }
  }

  fun dismissReceiptReview() {
    _receiptState.value = ReceiptScanUiState.Idle
  }

  fun deletePriceHistoryEntry(priceId: String) {
    viewModelScope.launch {
      repository.deletePriceHistoryEntry(priceId).onFailure { err ->
        _messages.tryEmit(err.localizedMessage ?: "No se pudo borrar el precio guardado")
      }
    }
  }
}
