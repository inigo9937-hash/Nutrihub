package com.example

import com.example.ai.MealAnalysisResult
import com.example.data.local.HealthAlertProfile
import com.example.data.local.HealthProfilesState
import com.example.domain.model.DailyMealEntry
import com.example.domain.model.EcoScoreGrade
import com.example.domain.model.FoodProduct
import com.example.domain.model.NovaGroup
import com.example.domain.model.NutriScoreGrade
import com.example.domain.model.NutrientLevel
import com.example.domain.model.PalmOilStatus
import com.example.domain.model.QualityTier
import com.example.domain.model.buildDailyMealDraftFromPhoto
import com.example.domain.model.buildDailyMealDraftFromProduct
import com.example.domain.model.normalizePriceKey
import com.example.domain.model.summarizeDailyMeals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiProfileAndDiaryTest {

  @Test
  fun familyModeCombinesAllProfilesWithLogicalOr() {
    val profileA =
      com.example.data.local.NamedHealthProfile(
        id = "p1",
        name = "Adulto",
        profile =
          HealthAlertProfile(
            alertUnhealthyQuality = true,
            alertCeliacGluten = false,
            alertDiabetesSugar = true,
            alertHypertensionSalt = false,
            alertLactose = false,
            alertNuts = false,
          ),
      )
    val profileB =
      com.example.data.local.NamedHealthProfile(
        id = "p2",
        name = "Hijo celíaco",
        profile =
          HealthAlertProfile(
            alertUnhealthyQuality = false,
            alertCeliacGluten = true,
            alertDiabetesSugar = false,
            alertHypertensionSalt = false,
            alertLactose = true,
            alertNuts = false,
          ),
      )

    val singleState =
      HealthProfilesState(
        profiles = listOf(profileA, profileB),
        activeProfileId = "p1",
        familyModeEnabled = false,
      )
    assertFalse(singleState.effectiveProfile.alertCeliacGluten)
    assertFalse(singleState.effectiveProfile.alertLactose)
    assertTrue(singleState.effectiveProfile.alertDiabetesSugar)

    val familyState = singleState.copy(familyModeEnabled = true)
    assertTrue(familyState.effectiveProfile.alertUnhealthyQuality)
    assertTrue(familyState.effectiveProfile.alertCeliacGluten)
    assertTrue(familyState.effectiveProfile.alertDiabetesSugar)
    assertTrue(familyState.effectiveProfile.alertLactose)
    assertFalse(familyState.effectiveProfile.alertHypertensionSalt)
    assertFalse(familyState.effectiveProfile.alertNuts)
  }

  @Test
  fun normalizePriceKeyPrefersBarcodeAndStripsSpanishAccents() {
    assertEquals("ean_8410100021011", normalizePriceKey("Leche Entera", "8410100021011"))
    assertEquals("jamon_cocido_extra_sin_gluten", normalizePriceKey("Jamón Cocido Extra (Sin Gluten)"))
  }

  @Test
  fun summarizeDailyMealsAccumulatesKcalMacrosAndRiskCounts() {
    val entries =
      listOf(
        DailyMealEntry(
          id = "m1",
          dateKey = "2026-12-15",
          mealType = "Desayuno",
          title = "Bollería industrial",
          source = "barcode",
          caloriesKcal = 420,
          proteinGrams = 6.0,
          carbsGrams = 54.0,
          fatGrams = 20.0,
          highSugar = true,
          highSalt = false,
          ultraprocessed = true,
        ),
        DailyMealEntry(
          id = "m2",
          dateKey = "2026-12-15",
          mealType = "Comida",
          title = "Pollo a la plancha con ensalada",
          source = "photo",
          caloriesKcal = 510,
          proteinGrams = 42.0,
          carbsGrams = 18.0,
          fatGrams = 24.0,
          highSugar = false,
          highSalt = true,
          ultraprocessed = false,
        ),
      )

    val summary = summarizeDailyMeals(entries)
    assertEquals(930, summary.totalKcal)
    assertEquals(48.0, summary.totalProtein, 0.01)
    assertEquals(72.0, summary.totalCarbs, 0.01)
    assertEquals(44.0, summary.totalFat, 0.01)
    assertEquals(1, summary.highSugarCount)
    assertEquals(1, summary.highSaltCount)
    assertEquals(1, summary.ultraprocessedCount)
    assertEquals(2, summary.mealCount)
  }

  @Test
  fun buildDailyMealDraftsScaleProductPortionAndPreservePhotoFlags() {
    val photoMeal =
      MealAnalysisResult(
        isFoodPhoto = true,
        dishName = "Macarrones con tomate",
        portionEstimate = "320 g",
        caloriesMin = 480,
        caloriesMax = 620,
        caloriesMid = 550,
        proteinGrams = 19.0,
        carbsGrams = 82.0,
        fatGrams = 14.0,
        sugarsLevel = NutrientLevel.LOW,
        saltLevel = NutrientLevel.HIGH,
        qualityScore = 62,
        qualityTier = QualityTier.GOOD,
        qualityVerdict = "Plato equilibrado",
        detectedIngredients = listOf("Pasta", "Tomate"),
        containsGlutenLikely = true,
        glutenReason = "Pasta de trigo",
        containsLactoseLikely = false,
        containsNutsLikely = false,
        isUltraprocessedOrUnhealthy = false,
        uncertaintyNote = "",
      )
    val photoDraft = buildDailyMealDraftFromPhoto(photoMeal, "Comida", "2026-12-15")
    assertEquals("photo", photoDraft.source)
    assertEquals(550, photoDraft.caloriesKcal)
    assertTrue(photoDraft.highSalt)
    assertFalse(photoDraft.ultraprocessed)

    val snackProduct =
      FoodProduct(
        barcode = "12345678",
        name = "Galletas de chocolate",
        brand = "Test",
        quantity = "200 g",
        imageUrl = null,
        nutriscore = NutriScoreGrade.E,
        novaGroup = NovaGroup.NOVA_4,
        ecoscore = EcoScoreGrade.D,
        ingredientsText = "Harina, azúcar, aceite de palma",
        additives = listOf("E322"),
        allergens = emptyList(),
        traces = emptyList(),
        palmOilStatus = PalmOilStatus.PRESENT,
        isVegan = false,
        isVegetarian = true,
        isOrganic = false,
        isGlutenFree = false,
        fatLevel = NutrientLevel.HIGH,
        saturatedFatLevel = NutrientLevel.HIGH,
        sugarsLevel = NutrientLevel.HIGH,
        saltLevel = NutrientLevel.LOW,
        energyKcal100g = 480.0,
        sugars100g = 32.0,
        saturatedFat100g = 11.0,
        salt100g = 0.4,
        fiber100g = 2.0,
        proteins100g = 6.0,
        scannedAt = 1L,
      )
    val productDraftFallback = buildDailyMealDraftFromProduct(snackProduct, "Snack", 0.5, "2026-12-15")
    assertEquals("barcode", productDraftFallback.source)
    assertEquals(240, productDraftFallback.caloriesKcal)
    assertEquals(3.0, productDraftFallback.proteinGrams, 0.01)
    assertEquals(16.0, productDraftFallback.carbsGrams, 0.01)
    assertEquals(5.5, productDraftFallback.fatGrams, 0.01)
    assertTrue(productDraftFallback.highSugar)
    assertTrue(productDraftFallback.ultraprocessed)
    assertFalse(productDraftFallback.highSalt)

    val fullMacrosProduct = snackProduct.copy(carbs100g = 62.0, fat100g = 21.0)
    val productDraftExact = buildDailyMealDraftFromProduct(fullMacrosProduct, "Snack", 0.5, "2026-12-15")
    assertEquals(31.0, productDraftExact.carbsGrams, 0.01)
    assertEquals(10.5, productDraftExact.fatGrams, 0.01)
  }
}
