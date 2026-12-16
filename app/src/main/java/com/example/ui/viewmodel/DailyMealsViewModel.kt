package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.MealAnalysisResult
import com.example.data.repository.DailyMealsRepository
import com.example.domain.model.DailyMealEntry
import com.example.domain.model.DailyNutritionSummary
import com.example.domain.model.FoodProduct
import com.example.domain.model.buildDailyMealDraftFromPhoto
import com.example.domain.model.buildDailyMealDraftFromProduct
import com.example.domain.model.currentLocalDateKey
import com.example.domain.model.summarizeDailyMeals
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DailyDiaryUiState(
  val dateKey: String = currentLocalDateKey(),
  val entries: List<DailyMealEntry> = emptyList(),
  val summary: DailyNutritionSummary = DailyNutritionSummary(),
  val isLoading: Boolean = true,
  val errorMessage: String? = null,
)

class DailyMealsViewModel(
  private val repository: DailyMealsRepository,
  private val currentUserId: String,
) : ViewModel() {

  private val _dateKey = MutableStateFlow(currentLocalDateKey())

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val messages = _messages.asSharedFlow()

  @Suppress("OPT_IN_USAGE")
  val uiState: StateFlow<DailyDiaryUiState> =
    _dateKey
      .flatMapLatest { dateKey ->
        repository.observeMealsForDate(currentUserId, dateKey).map { result ->
          val entries = result.getOrElse { emptyList() }
          DailyDiaryUiState(
            dateKey = dateKey,
            entries = entries,
            summary = summarizeDailyMeals(entries),
            isLoading = false,
            errorMessage = result.exceptionOrNull()?.localizedMessage,
          )
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DailyDiaryUiState(),
      )

  fun refreshToday() {
    _dateKey.value = currentLocalDateKey()
  }

  fun logFromMealAnalysis(result: MealAnalysisResult, mealType: String) {
    val today = currentLocalDateKey()
    _dateKey.value = today
    val draft = buildDailyMealDraftFromPhoto(result, mealType, today)
    viewModelScope.launch {
      repository
        .addMealEntry(draft)
        .onSuccess {
          _messages.tryEmit("Registrado \"${draft.title}\" en $mealType (~${draft.caloriesKcal} kcal)")
        }
        .onFailure { err ->
          _messages.tryEmit(err.localizedMessage ?: "No se pudo guardar en tu resumen diario")
        }
    }
  }

  fun logFromProduct(
    product: FoodProduct,
    mealType: String,
    portionMultiplier100g: Double,
  ) {
    val today = currentLocalDateKey()
    _dateKey.value = today
    val draft = buildDailyMealDraftFromProduct(product, mealType, portionMultiplier100g, today)
    viewModelScope.launch {
      repository
        .addMealEntry(draft)
        .onSuccess {
          _messages.tryEmit("Registrado \"${draft.title}\" en $mealType (~${draft.caloriesKcal} kcal)")
        }
        .onFailure { err ->
          _messages.tryEmit(err.localizedMessage ?: "No se pudo guardar en tu resumen diario")
        }
    }
  }

  fun deleteMeal(mealId: String) {
    viewModelScope.launch {
      repository.deleteMealEntry(mealId).onFailure { err ->
        _messages.tryEmit(err.localizedMessage ?: "No se pudo eliminar el registro")
      }
    }
  }
}
