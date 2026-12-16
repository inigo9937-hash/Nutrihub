package com.example.domain.model

import androidx.annotation.Keep
import com.example.ai.MealAnalysisResult
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Keep
@IgnoreExtraProperties
data class DailyMealEntry(
  @DocumentId val id: String = "",
  val userId: String = "",
  val dateKey: String = "",
  val mealType: String = "Comida",
  val title: String = "",
  val source: String = "photo",
  val caloriesKcal: Int = 0,
  val proteinGrams: Double = 0.0,
  val carbsGrams: Double = 0.0,
  val fatGrams: Double = 0.0,
  val highSugar: Boolean = false,
  val highSalt: Boolean = false,
  val ultraprocessed: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

data class NewDailyMealDraft(
  val dateKey: String,
  val mealType: String,
  val title: String,
  val source: String,
  val caloriesKcal: Int,
  val proteinGrams: Double,
  val carbsGrams: Double,
  val fatGrams: Double,
  val highSugar: Boolean,
  val highSalt: Boolean,
  val ultraprocessed: Boolean,
)

data class DailyNutritionSummary(
  val totalKcal: Int = 0,
  val totalProtein: Double = 0.0,
  val totalCarbs: Double = 0.0,
  val totalFat: Double = 0.0,
  val highSugarCount: Int = 0,
  val highSaltCount: Int = 0,
  val ultraprocessedCount: Int = 0,
  val mealCount: Int = 0,
)

val MEAL_TYPE_OPTIONS = listOf("Desayuno", "Comida", "Cena", "Snack")

fun currentLocalDateKey(nowMillis: Long = System.currentTimeMillis()): String =
  SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))

fun summarizeDailyMeals(entries: List<DailyMealEntry>): DailyNutritionSummary =
  DailyNutritionSummary(
    totalKcal = entries.sumOf { it.caloriesKcal.coerceAtLeast(0) },
    totalProtein = entries.sumOf { it.proteinGrams.coerceAtLeast(0.0) },
    totalCarbs = entries.sumOf { it.carbsGrams.coerceAtLeast(0.0) },
    totalFat = entries.sumOf { it.fatGrams.coerceAtLeast(0.0) },
    highSugarCount = entries.count { it.highSugar },
    highSaltCount = entries.count { it.highSalt },
    ultraprocessedCount = entries.count { it.ultraprocessed },
    mealCount = entries.size,
  )

fun buildDailyMealDraftFromPhoto(
  result: MealAnalysisResult,
  mealType: String,
  dateKey: String = currentLocalDateKey(),
): NewDailyMealDraft =
  NewDailyMealDraft(
    dateKey = dateKey,
    mealType = mealType.trim().ifEmpty { "Comida" }.take(30),
    title = result.dishName.trim().ifEmpty { "Plato analizado" }.take(120),
    source = "photo",
    caloriesKcal = result.caloriesMid.coerceIn(0, 15000),
    proteinGrams = result.proteinGrams.coerceIn(0.0, 1000.0),
    carbsGrams = result.carbsGrams.coerceIn(0.0, 1000.0),
    fatGrams = result.fatGrams.coerceIn(0.0, 1000.0),
    highSugar = result.sugarsLevel == NutrientLevel.HIGH,
    highSalt = result.saltLevel == NutrientLevel.HIGH,
    ultraprocessed = result.isUltraprocessedOrUnhealthy,
  )

fun buildDailyMealDraftFromProduct(
  product: FoodProduct,
  mealType: String,
  portionMultiplier100g: Double = 1.0,
  dateKey: String = currentLocalDateKey(),
): NewDailyMealDraft {
  val factor = portionMultiplier100g.coerceIn(0.25, 10.0)
  return NewDailyMealDraft(
    dateKey = dateKey,
    mealType = mealType.trim().ifEmpty { "Snack" }.take(30),
    title = product.name.trim().ifEmpty { "Producto ${product.barcode}" }.take(120),
    source = "barcode",
    caloriesKcal = ((product.energyKcal100g ?: 0.0) * factor).roundToInt().coerceIn(0, 15000),
    proteinGrams = ((product.proteins100g ?: 0.0) * factor).coerceIn(0.0, 1000.0),
    carbsGrams = (((product.carbs100g ?: product.sugars100g) ?: 0.0) * factor).coerceIn(0.0, 1000.0),
    fatGrams = (((product.fat100g ?: product.saturatedFat100g) ?: 0.0) * factor).coerceIn(0.0, 1000.0),
    highSugar = product.sugarsLevel == NutrientLevel.HIGH || (product.sugars100g ?: 0.0) >= 15.0,
    highSalt = product.saltLevel == NutrientLevel.HIGH || (product.salt100g ?: 0.0) >= 1.5,
    ultraprocessed = product.novaGroup == NovaGroup.NOVA_4,
  )
}
