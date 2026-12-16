package com.example

import com.example.domain.model.EcoScoreGrade
import com.example.domain.model.FoodProduct
import com.example.domain.model.NovaGroup
import com.example.domain.model.NutriScoreGrade
import com.example.domain.model.NutrientLevel
import com.example.domain.model.PalmOilStatus
import com.example.domain.model.ShoppingItem
import com.example.domain.model.SupermarketSection
import org.junit.Assert.assertEquals
import org.junit.Test

class ShoppingCalculatorTest {

  private fun minimalProduct(barcode: String, name: String, brand: String) =
    FoodProduct(
      barcode = barcode,
      name = name,
      brand = brand,
      quantity = "500 g",
      imageUrl = null,
      nutriscore = NutriScoreGrade.B,
      novaGroup = NovaGroup.NOVA_1,
      ecoscore = EcoScoreGrade.B,
      ingredientsText = "",
      additives = emptyList(),
      allergens = emptyList(),
      traces = emptyList(),
      palmOilStatus = PalmOilStatus.FREE,
      isVegan = null,
      isVegetarian = null,
      isOrganic = false,
      isGlutenFree = false,
      fatLevel = NutrientLevel.LOW,
      saturatedFatLevel = NutrientLevel.LOW,
      sugarsLevel = NutrientLevel.LOW,
      saltLevel = NutrientLevel.LOW,
      energyKcal100g = 100.0,
      sugars100g = 2.0,
      saturatedFat100g = 0.5,
      salt100g = 0.1,
      fiber100g = 1.0,
      proteins100g = 3.0,
      scannedAt = 1L,
    )

  @Test
  fun lineTotalEurMultipliesPriceAndQuantity() {
    val item =
      ShoppingItem(
        id = "1",
        userId = "u1",
        name = "Leche semidesnatada",
        quantity = 3L,
        unitPriceEur = 1.15,
        purchased = true,
      )
    assertEquals(3.45, item.lineTotalEur, 0.001)
  }

  @Test
  fun cartTotalSumsPurchasedItemsWhilePendingSumsRemaining() {
    val items =
      listOf(
        ShoppingItem(id = "1", name = "Avena", quantity = 2L, unitPriceEur = 1.50, purchased = true),
        ShoppingItem(id = "2", name = "Yogur", quantity = 1L, unitPriceEur = 2.20, purchased = true),
        ShoppingItem(id = "3", name = "Salmón", quantity = 1L, unitPriceEur = 6.50, purchased = false),
      )

    val cartTotal = items.filter { it.purchased }.sumOf { it.lineTotalEur }
    val pendingTotal = items.filter { !it.purchased }.sumOf { it.lineTotalEur }

    assertEquals(5.20, cartTotal, 0.001)
    assertEquals(6.50, pendingTotal, 0.001)
  }

  @Test
  fun inferFromProductClassifiesDairyAndBakeryCleanly() {
    val dairy = minimalProduct(barcode = "1", name = "Yogur griego natural", brand = "Hacendado")
    val bakery = minimalProduct(barcode = "2", name = "Pan de molde 100% integral", brand = "Bimbo")

    assertEquals(SupermarketSection.DAIRY_EGGS, SupermarketSection.inferFromProduct(dairy))
    assertEquals(SupermarketSection.BAKERY_GRAINS, SupermarketSection.inferFromProduct(bakery))
  }
}
