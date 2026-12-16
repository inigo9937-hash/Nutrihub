package com.example

import com.example.ai.MealAnalysisResult
import com.example.data.local.HealthAlertProfile
import com.example.domain.logic.AlertCategory
import com.example.domain.logic.AlertSeverity
import com.example.domain.logic.HealthAlertEngine
import com.example.domain.logic.QualitativeAnalyzer
import com.example.domain.model.EcoScoreGrade
import com.example.domain.model.FoodProduct
import com.example.domain.model.NovaGroup
import com.example.domain.model.NutriScoreGrade
import com.example.domain.model.NutrientLevel
import com.example.domain.model.PalmOilStatus
import com.example.domain.model.QualityTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthAlertEngineTest {

  private fun sampleProduct(
    barcode: String = "8410000000001",
    name: String = "Galletas rellenas",
    nutriscore: NutriScoreGrade = NutriScoreGrade.E,
    nova: NovaGroup = NovaGroup.NOVA_4,
    ingredients: String = "Harina de trigo, azúcar, aceite de palma, sal, E471",
    allergens: List<String> = listOf("Gluten"),
    traces: List<String> = emptyList(),
    isGlutenFree: Boolean = false,
    sugarsLevel: NutrientLevel = NutrientLevel.HIGH,
    sugars100g: Double? = 32.0,
    saltLevel: NutrientLevel = NutrientLevel.HIGH,
    salt100g: Double? = 1.6,
    additives: List<String> = listOf("E471", "E950"),
  ) =
    FoodProduct(
      barcode = barcode,
      name = name,
      brand = "Marca Test",
      quantity = "200 g",
      imageUrl = null,
      nutriscore = nutriscore,
      novaGroup = nova,
      ecoscore = EcoScoreGrade.D,
      ingredientsText = ingredients,
      additives = additives,
      allergens = allergens,
      traces = traces,
      palmOilStatus = PalmOilStatus.PRESENT,
      isVegan = null,
      isVegetarian = null,
      isOrganic = false,
      isGlutenFree = isGlutenFree,
      fatLevel = NutrientLevel.HIGH,
      saturatedFatLevel = NutrientLevel.HIGH,
      sugarsLevel = sugarsLevel,
      saltLevel = saltLevel,
      energyKcal100g = 480.0,
      sugars100g = sugars100g,
      saturatedFat100g = 11.0,
      salt100g = salt100g,
      fiber100g = 2.0,
      proteins100g = 5.0,
      scannedAt = 1L,
    )

  @Test
  fun triggersCeliacDiabetesHypertensionAndUnhealthyAlerts() {
    val eval = QualitativeAnalyzer.evaluate(sampleProduct())
    val alerts = HealthAlertEngine.evaluateAlerts(eval, HealthAlertProfile())

    val categories = alerts.map { it.category }.toSet()
    assertTrue(AlertCategory.CELIAC_GLUTEN in categories)
    assertTrue(AlertCategory.DIABETES_SUGAR in categories)
    assertTrue(AlertCategory.HYPERTENSION_SALT in categories)
    assertTrue(AlertCategory.UNHEALTHY_QUALITY in categories)
    assertTrue(alerts.all { it.severity == AlertSeverity.CRITICAL })
  }

  @Test
  fun cleanGlutenFreeProductTriggersNoAlerts() {
    val clean =
      sampleProduct(
        name = "Yogur natural ecológico",
        nutriscore = NutriScoreGrade.A,
        nova = NovaGroup.NOVA_1,
        ingredients = "Leche pasteurizada ecológica, fermentos lácticos",
        allergens = listOf("Leche"),
        isGlutenFree = true,
        sugarsLevel = NutrientLevel.LOW,
        sugars100g = 4.0,
        saltLevel = NutrientLevel.LOW,
        salt100g = 0.1,
        additives = emptyList(),
      ).copy(
        palmOilStatus = PalmOilStatus.FREE,
        saturatedFatLevel = NutrientLevel.LOW,
      )
    val eval = QualitativeAnalyzer.evaluate(clean)
    val alerts = HealthAlertEngine.evaluateAlerts(eval, HealthAlertProfile())

    assertTrue(alerts.isEmpty())
    assertTrue(eval.qualityScore >= 80)
  }

  @Test
  fun qualitativeComparisonPrefersCleanOption() {
    val bad = sampleProduct(barcode = "1", name = "Snack ultraprocesado")
    val good =
      sampleProduct(
        barcode = "2",
        name = "Copos de avena sin gluten",
        nutriscore = NutriScoreGrade.A,
        nova = NovaGroup.NOVA_1,
        ingredients = "Avena integral certificada sin gluten",
        allergens = emptyList(),
        isGlutenFree = true,
        sugarsLevel = NutrientLevel.LOW,
        sugars100g = 1.1,
        saltLevel = NutrientLevel.LOW,
        salt100g = 0.01,
        additives = emptyList(),
      ).copy(
        palmOilStatus = PalmOilStatus.FREE,
        saturatedFatLevel = NutrientLevel.LOW,
      )

    val result = QualitativeAnalyzer.compare(listOf(bad, good))
    assertEquals("2", result.winnerBarcode)
  }

  @Test
  fun mealPhotoAlertsFlagGlutenForMacaroniDish() {
    val macaroni =
      MealAnalysisResult(
        isFoodPhoto = true,
        dishName = "Macarrones con tomate y queso",
        portionEstimate = "350 g",
        caloriesMin = 470,
        caloriesMax = 590,
        caloriesMid = 530,
        proteinGrams = 18.0,
        carbsGrams = 72.0,
        fatGrams = 16.0,
        sugarsLevel = NutrientLevel.LOW,
        saltLevel = NutrientLevel.MODERATE,
        qualityScore = 62,
        qualityTier = QualityTier.GOOD,
        qualityVerdict = "Plato energético equilibrado con pasta de trigo.",
        detectedIngredients = listOf("Macarrones de trigo", "Salsa de tomate", "Queso rallado"),
        containsGlutenLikely = true,
        glutenReason = "Los macarrones tradicionales están elaborados con sémola de trigo.",
        containsLactoseLikely = true,
        containsNutsLikely = false,
        isUltraprocessedOrUnhealthy = false,
        uncertaintyNote = "Estimación visual.",
      )

    val alerts = HealthAlertEngine.evaluateMealAlerts(macaroni, HealthAlertProfile())
    assertTrue(alerts.any { it.category == AlertCategory.CELIAC_GLUTEN })
  }
}
