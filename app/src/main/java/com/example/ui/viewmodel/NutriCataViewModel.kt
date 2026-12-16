package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.MealAnalysisResult
import com.example.ai.MealPhotoAnalyzer
import com.example.data.local.HealthAlertProfile
import com.example.data.local.HealthProfilePreferences
import com.example.data.local.HealthProfilesState
import com.example.data.local.NutriCataDatabase
import com.example.data.remote.OpenFoodFactsApi
import com.example.data.repository.FoodRepository
import com.example.data.repository.HealthierAlternative
import com.example.data.repository.LookupResult
import com.example.domain.logic.HealthAlert
import com.example.domain.logic.HealthAlertEngine
import com.example.domain.logic.QualitativeAnalyzer
import com.example.domain.model.ComparisonResult
import com.example.domain.model.FoodProduct
import com.example.domain.model.NovaGroup
import com.example.domain.model.NutriScoreGrade
import com.example.domain.model.QualitativeEvaluation
import com.example.domain.model.SavedComparison
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "NutriCataViewModel"

data class AlertPopupPayload(
  val subjectName: String,
  val alerts: List<HealthAlert>,
)

sealed interface ScanLookupUiState {
  data object Idle : ScanLookupUiState
  data class Loading(val barcode: String) : ScanLookupUiState
  data class ProductFound(
    val evaluation: QualitativeEvaluation,
    val alerts: List<HealthAlert>,
  ) : ScanLookupUiState
  data class NotFound(val barcode: String) : ScanLookupUiState
  data class Error(val message: String) : ScanLookupUiState
}

sealed interface MealPhotoUiState {
  data object Idle : MealPhotoUiState
  data class Loading(val imageUri: Uri) : MealPhotoUiState
  data class Success(
    val imageUri: Uri,
    val result: MealAnalysisResult,
    val alerts: List<HealthAlert>,
    val appliedAnswers: Map<String, String> = emptyMap(),
    val extraNote: String = "",
    val isRefining: Boolean = false,
  ) : MealPhotoUiState
  data class Error(val imageUri: Uri?, val message: String) : MealPhotoUiState
}

enum class HistoryFilter(val labelEs: String) {
  ALL("Todos"),
  CLEAN_NOVA("NOVA 1–2"),
  NUTRI_AB("Nutri-Score A–B"),
  NO_ADDITIVES("Sin aditivos"),
}

sealed interface SearchProductsUiState {
  data object Idle : SearchProductsUiState
  data object Loading : SearchProductsUiState
  data class Success(val products: List<FoodProduct>) : SearchProductsUiState
  data class Error(val message: String) : SearchProductsUiState
}

sealed interface AlternativesUiState {
  data object Idle : AlternativesUiState
  data class Loading(val target: FoodProduct) : AlternativesUiState
  data class Ready(val target: FoodProduct, val items: List<HealthierAlternative>) : AlternativesUiState
  data class Error(val target: FoodProduct, val message: String) : AlternativesUiState
}

class NutriCataViewModel(application: Application) : AndroidViewModel(application) {

  private val repository: FoodRepository by lazy {
    val db = NutriCataDatabase.getInstance(application)
    FoodRepository(
      api = OpenFoodFactsApi.create(),
      dao = db.foodDao(),
    )
  }

  private val healthPrefs: HealthProfilePreferences by lazy {
    HealthProfilePreferences(application)
  }

  private val mealPhotoAnalyzer: MealPhotoAnalyzer by lazy {
    MealPhotoAnalyzer()
  }

  val healthProfilesState: StateFlow<HealthProfilesState> =
    healthPrefs.profilesStateFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = HealthProfilesState(),
    )

  val healthProfile: StateFlow<HealthAlertProfile> =
    healthPrefs.profileFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = HealthAlertProfile(),
    )

  private val _scanLookupState = MutableStateFlow<ScanLookupUiState>(ScanLookupUiState.Idle)
  val scanLookupState: StateFlow<ScanLookupUiState> = _scanLookupState.asStateFlow()

  private val _mealPhotoState = MutableStateFlow<MealPhotoUiState>(MealPhotoUiState.Idle)
  val mealPhotoState: StateFlow<MealPhotoUiState> = _mealPhotoState.asStateFlow()

  private val _pendingAlertPopup = MutableStateFlow<AlertPopupPayload?>(null)
  val pendingAlertPopup: StateFlow<AlertPopupPayload?> = _pendingAlertPopup.asStateFlow()

  private val _compareProducts = MutableStateFlow<List<FoodProduct>>(emptyList())
  val compareProducts: StateFlow<List<FoodProduct>> = _compareProducts.asStateFlow()

  private val _comparisonResult = MutableStateFlow<ComparisonResult?>(null)
  val comparisonResult: StateFlow<ComparisonResult?> = _comparisonResult.asStateFlow()

  private val _selectedDetailProduct = MutableStateFlow<QualitativeEvaluation?>(null)
  val selectedDetailProduct: StateFlow<QualitativeEvaluation?> = _selectedDetailProduct.asStateFlow()

  private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
  val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

  private val _searchState = MutableStateFlow<SearchProductsUiState>(SearchProductsUiState.Idle)
  val searchState: StateFlow<SearchProductsUiState> = _searchState.asStateFlow()

  private val _alternativesState = MutableStateFlow<AlternativesUiState>(AlternativesUiState.Idle)
  val alternativesState: StateFlow<AlternativesUiState> = _alternativesState.asStateFlow()

  private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val toastEvents = _toastEvents.asSharedFlow()

  val historyItems: StateFlow<List<QualitativeEvaluation>> =
    combine(repository.historyProducts, _historyFilter) { products, filter ->
      val filtered =
        when (filter) {
          HistoryFilter.ALL -> products
          HistoryFilter.CLEAN_NOVA ->
            products.filter { it.novaGroup == NovaGroup.NOVA_1 || it.novaGroup == NovaGroup.NOVA_2 }
          HistoryFilter.NUTRI_AB ->
            products.filter { it.nutriscore == NutriScoreGrade.A || it.nutriscore == NutriScoreGrade.B }
          HistoryFilter.NO_ADDITIVES -> products.filter { it.additives.isEmpty() }
        }
      filtered.map { QualitativeAnalyzer.evaluate(it) }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val savedComparisons: StateFlow<List<SavedComparison>> =
    repository.savedComparisons.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  private var lastScannedCode: String? = null
  private var lastScannedTimestamp: Long = 0L
  private var searchJob: Job? = null

  fun onBarcodeDetected(rawCode: String) {
    val cleanCode = rawCode.trim()
    if (cleanCode.isEmpty()) return

    val currentState = _scanLookupState.value
    if (currentState is ScanLookupUiState.Loading) return
    if (currentState is ScanLookupUiState.ProductFound) return

    val now = System.currentTimeMillis()
    if (cleanCode == lastScannedCode && (now - lastScannedTimestamp) < 2500L) return

    lastScannedCode = cleanCode
    lastScannedTimestamp = now
    lookupBarcode(cleanCode)
  }

  fun lookupBarcode(rawCode: String) {
    val barcode = rawCode.trim()
    if (barcode.isEmpty()) return

    viewModelScope.launch {
      _scanLookupState.value = ScanLookupUiState.Loading(barcode)
      when (val result = repository.fetchProductByBarcode(barcode)) {
        is LookupResult.Found -> {
          val evaluation = QualitativeAnalyzer.evaluate(result.product)
          val alerts = HealthAlertEngine.evaluateAlerts(evaluation, healthProfile.value)
          _scanLookupState.value = ScanLookupUiState.ProductFound(evaluation, alerts)
          if (alerts.isNotEmpty()) {
            _pendingAlertPopup.value = AlertPopupPayload(result.product.name, alerts)
          }
        }
        is LookupResult.NotFound -> {
          _scanLookupState.value = ScanLookupUiState.NotFound(barcode)
        }
        is LookupResult.Error -> {
          _scanLookupState.value = ScanLookupUiState.Error(result.message)
        }
      }
    }
  }

  fun analyzeMealPhoto(
    uri: Uri,
    initialAnswers: Map<String, String> = emptyMap(),
    extraNote: String = "",
  ) {
    viewModelScope.launch {
      _mealPhotoState.value = MealPhotoUiState.Loading(uri)
      try {
        val bitmap = MealPhotoAnalyzer.decodeAndResizeBitmap(getApplication(), uri)
        if (bitmap == null) {
          _mealPhotoState.value =
            MealPhotoUiState.Error(uri, "No se pudo leer la imagen seleccionada.")
          return@launch
        }
        val result =
          try {
            mealPhotoAnalyzer.analyzeMeal(
              bitmap = bitmap,
              userClarifications = initialAnswers,
              extraNote = extraNote,
            )
          } finally {
            bitmap.recycle()
          }
        val alerts = HealthAlertEngine.evaluateMealAlerts(result, healthProfile.value)
        _mealPhotoState.value =
          MealPhotoUiState.Success(
            imageUri = uri,
            result = result,
            alerts = alerts,
            appliedAnswers = initialAnswers,
            extraNote = extraNote,
            isRefining = false,
          )
        if (result.isFoodPhoto && alerts.isNotEmpty()) {
          _pendingAlertPopup.value = AlertPopupPayload(result.dishName, alerts)
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Meal photo analysis timed out", e)
        _mealPhotoState.value =
          MealPhotoUiState.Error(
            uri,
            "El análisis tardó demasiado. Inténtalo de nuevo con buena conexión.",
          )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Meal photo analysis failed", e)
        _mealPhotoState.value =
          MealPhotoUiState.Error(
            uri,
            e.localizedMessage ?: "No se pudo analizar el plato en este momento.",
          )
      }
    }
  }

  fun refineMealPhoto(
    answersByQuestion: Map<String, String>,
    extraNote: String,
  ) {
    val current = _mealPhotoState.value as? MealPhotoUiState.Success ?: return
    if (current.isRefining) return
    val cleanAnswers = answersByQuestion.filterValues { it.isNotBlank() }
    val cleanNote = extraNote.trim()
    if (cleanAnswers.isEmpty() && cleanNote.isEmpty()) return

    viewModelScope.launch {
      _mealPhotoState.value = current.copy(isRefining = true)
      try {
        val bitmap = MealPhotoAnalyzer.decodeAndResizeBitmap(getApplication(), current.imageUri)
        if (bitmap == null) {
          _mealPhotoState.value = current.copy(isRefining = false)
          _toastEvents.tryEmit("No se pudo volver a leer la foto del plato.")
          return@launch
        }
        val refined =
          try {
            mealPhotoAnalyzer.analyzeMeal(
              bitmap = bitmap,
              userClarifications = cleanAnswers,
              extraNote = cleanNote,
            )
          } finally {
            bitmap.recycle()
          }
        val alerts = HealthAlertEngine.evaluateMealAlerts(refined, healthProfile.value)
        _mealPhotoState.value =
          MealPhotoUiState.Success(
            imageUri = current.imageUri,
            result = refined,
            alerts = alerts,
            appliedAnswers = cleanAnswers,
            extraNote = cleanNote,
            isRefining = false,
          )
        _toastEvents.tryEmit("Cálculo actualizado: ~${refined.caloriesMid} kcal")
      } catch (e: TimeoutCancellationException) {
        _mealPhotoState.value = current.copy(isRefining = false)
        _toastEvents.tryEmit("El recálculo tardó demasiado. Inténtalo de nuevo.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Meal photo refinement failed", e)
        _mealPhotoState.value = current.copy(isRefining = false)
        _toastEvents.tryEmit(e.localizedMessage ?: "No se pudo recalcular en este momento.")
      }
    }
  }

  fun resetMealPhoto() {
    _mealPhotoState.value = MealPhotoUiState.Idle
  }

  fun dismissAlertPopup() {
    _pendingAlertPopup.value = null
  }

  fun dismissScanResult() {
    _scanLookupState.value = ScanLookupUiState.Idle
    _pendingAlertPopup.value = null
    lastScannedTimestamp = System.currentTimeMillis()
  }

  private fun refreshActiveAlerts(profile: HealthAlertProfile) {
    val currentScan = _scanLookupState.value
    if (currentScan is ScanLookupUiState.ProductFound) {
      val newAlerts = HealthAlertEngine.evaluateAlerts(currentScan.evaluation, profile)
      _scanLookupState.value = currentScan.copy(alerts = newAlerts)
    }
    val currentMeal = _mealPhotoState.value
    if (currentMeal is MealPhotoUiState.Success) {
      val newAlerts = HealthAlertEngine.evaluateMealAlerts(currentMeal.result, profile)
      _mealPhotoState.value = currentMeal.copy(alerts = newAlerts)
    }
  }

  fun updateHealthProfile(transform: (HealthAlertProfile) -> HealthAlertProfile) {
    viewModelScope.launch {
      healthPrefs.updateProfile(transform)
      val state = healthProfilesState.value
      val selectedUpdated = transform(state.selectedProfile.profile)
      val effective =
        if (state.familyModeEnabled) {
          val updatedList = state.profiles.map {
            if (it.id == state.selectedProfile.id) it.copy(profile = selectedUpdated) else it
          }
          state.copy(profiles = updatedList).effectiveProfile
        } else {
          selectedUpdated
        }
      refreshActiveAlerts(effective)
    }
  }

  fun selectHealthProfile(profileId: String) {
    viewModelScope.launch {
      healthPrefs.selectProfile(profileId)
      val state = healthProfilesState.value
      val next = state.copy(activeProfileId = profileId).effectiveProfile
      refreshActiveAlerts(next)
    }
  }

  fun setFamilyMode(enabled: Boolean) {
    viewModelScope.launch {
      healthPrefs.setFamilyMode(enabled)
      val next = healthProfilesState.value.copy(familyModeEnabled = enabled).effectiveProfile
      refreshActiveAlerts(next)
    }
  }

  fun addHealthProfile(name: String) {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return
    viewModelScope.launch {
      healthPrefs.addProfile(cleanName)
      _toastEvents.tryEmit("Perfil \"$cleanName\" creado")
    }
  }

  fun deleteHealthProfile(profileId: String) {
    viewModelScope.launch {
      healthPrefs.deleteProfile(profileId)
    }
  }

  fun findHealthierAlternatives(target: FoodProduct) {
    viewModelScope.launch {
      _alternativesState.value = AlternativesUiState.Loading(target)
      val result = repository.findHealthierAlternatives(target, healthProfile.value)
      _alternativesState.value =
        result.fold(
          onSuccess = { AlternativesUiState.Ready(target, it) },
          onFailure = {
            AlternativesUiState.Error(
              target,
              "No pudimos consultar alternativas en Open Food Facts. Revisa tu conexión.",
            )
          },
        )
    }
  }

  fun dismissAlternatives() {
    _alternativesState.value = AlternativesUiState.Idle
  }

  fun compareTargetWithAlternative(target: FoodProduct, alternative: FoodProduct) {
    viewModelScope.launch {
      repository.saveSelectedProduct(target)
      repository.saveSelectedProduct(alternative)
    }
    val updated = listOf(target, alternative).distinctBy { it.barcode }
    _compareProducts.value = updated
    _comparisonResult.value = QualitativeAnalyzer.compare(updated)
    _alternativesState.value = AlternativesUiState.Idle
    _selectedDetailProduct.value = null
  }

  fun addProductToCompare(product: FoodProduct, openCompareIfReady: Boolean = false): Boolean {
    val current = _compareProducts.value
    if (current.any { it.barcode == product.barcode }) {
      _toastEvents.tryEmit("${product.name} ya está en la comparativa")
      return true
    }
    if (current.size >= 3) {
      _toastEvents.tryEmit("Máximo 3 productos en comparativa. Quita uno antes.")
      return false
    }
    viewModelScope.launch {
      repository.saveSelectedProduct(product)
    }
    val updated = current + product
    _compareProducts.value = updated
    _comparisonResult.value = QualitativeAnalyzer.compare(updated)
    if (!openCompareIfReady) {
      _toastEvents.tryEmit("Añadido a la comparativa (${updated.size}/3)")
    }
    return true
  }

  fun removeFromCompare(barcode: String) {
    val updated = _compareProducts.value.filterNot { it.barcode == barcode }
    _compareProducts.value = updated
    _comparisonResult.value = if (updated.isEmpty()) null else QualitativeAnalyzer.compare(updated)
  }

  fun toggleProductInCompare(product: FoodProduct) {
    val exists = _compareProducts.value.any { it.barcode == product.barcode }
    if (exists) {
      removeFromCompare(product.barcode)
    } else {
      addProductToCompare(product)
    }
  }

  fun clearComparison() {
    _compareProducts.value = emptyList()
    _comparisonResult.value = null
  }

  fun saveCurrentComparison() {
    val result = _comparisonResult.value ?: return
    if (result.evaluations.size < 2) return
    val title = result.evaluations.joinToString(" vs ") { it.product.name.take(22) }
    val barcodes = result.evaluations.map { it.product.barcode }
    viewModelScope.launch {
      repository.saveComparison(
        title = title,
        barcodes = barcodes,
        winnerBarcode = result.winnerBarcode,
        summary = result.verdictSummary,
      )
      _toastEvents.tryEmit("Comparativa guardada en el historial")
    }
  }

  fun loadSavedComparison(saved: SavedComparison, onLoaded: () -> Unit) {
    viewModelScope.launch {
      val products = repository.getProductsByBarcodes(saved.barcodes)
      if (products.size >= 2) {
        _compareProducts.value = products
        _comparisonResult.value = QualitativeAnalyzer.compare(products)
        onLoaded()
      } else {
        _toastEvents.tryEmit("Algunos productos ya no están en el historial local")
      }
    }
  }

  fun deleteSavedComparison(id: Long) {
    viewModelScope.launch {
      repository.deleteSavedComparison(id)
    }
  }

  fun deleteHistoryProduct(barcode: String) {
    viewModelScope.launch {
      repository.deleteProduct(barcode)
      removeFromCompare(barcode)
    }
  }

  fun openProductDetail(product: FoodProduct) {
    val eval = QualitativeAnalyzer.evaluate(product)
    _selectedDetailProduct.value = eval
    val alerts = HealthAlertEngine.evaluateAlerts(eval, healthProfile.value)
    if (alerts.isNotEmpty()) {
      _pendingAlertPopup.value = AlertPopupPayload(product.name, alerts)
    }
  }

  fun closeProductDetail() {
    _selectedDetailProduct.value = null
  }

  fun setHistoryFilter(filter: HistoryFilter) {
    _historyFilter.value = filter
  }

  fun onSearchQueryChanged(query: String) {
    searchJob?.cancel()
    if (query.trim().length < 2) {
      _searchState.value = SearchProductsUiState.Idle
      return
    }
    searchJob =
      viewModelScope.launch {
        delay(350)
        _searchState.value = SearchProductsUiState.Loading
        val result = repository.searchProducts(query)
        _searchState.value =
          result.fold(
            onSuccess = { SearchProductsUiState.Success(it) },
            onFailure = {
              SearchProductsUiState.Error(
                "No se pudo buscar en Open Food Facts. Comprueba tu conexión."
              )
            },
          )
      }
  }

  fun clearSearch() {
    searchJob?.cancel()
    _searchState.value = SearchProductsUiState.Idle
  }

  fun notifyMessage(message: String) {
    _toastEvents.tryEmit(message)
  }
}
