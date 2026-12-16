package com.example.data.repository

import com.example.data.local.FoodDao
import com.example.data.local.FoodProductEntity
import com.example.data.local.HealthAlertProfile
import com.example.data.local.SavedComparisonEntity
import com.example.data.remote.OpenFoodFactsApi
import com.example.data.remote.ProductDto
import com.example.domain.logic.AlertSeverity
import com.example.domain.logic.HealthAlert
import com.example.domain.logic.HealthAlertEngine
import com.example.domain.logic.QualitativeAnalyzer
import com.example.domain.model.EcoScoreGrade
import com.example.domain.model.FoodProduct
import com.example.domain.model.NovaGroup
import com.example.domain.model.NutriScoreGrade
import com.example.domain.model.NutrientLevel
import com.example.domain.model.PalmOilStatus
import com.example.domain.model.QualitativeEvaluation
import com.example.domain.model.SavedComparison
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.IOException

data class HealthierAlternative(
  val evaluation: QualitativeEvaluation,
  val alerts: List<HealthAlert>,
  val scoreDelta: Int,
  val whyBetter: String,
)

sealed class LookupResult {
  data class Found(val product: FoodProduct, val fromCache: Boolean) : LookupResult()
  data class NotFound(val barcode: String) : LookupResult()
  data class Error(val message: String) : LookupResult()
}

class FoodRepository(
  private val api: OpenFoodFactsApi,
  private val dao: FoodDao,
) {
  val historyProducts: Flow<List<FoodProduct>> =
    dao.observeAllProducts().map { list -> list.map { it.toDomain() } }

  val savedComparisons: Flow<List<SavedComparison>> =
    dao.observeSavedComparisons().map { list ->
      list.map {
        SavedComparison(
          id = it.id,
          title = it.title,
          barcodes = it.barcodes,
          winnerBarcode = it.winnerBarcode,
          summary = it.summary,
          createdAt = it.createdAt,
        )
      }
    }

  suspend fun fetchProductByBarcode(rawBarcode: String, forceRefresh: Boolean = false): LookupResult {
    val barcode = rawBarcode.trim()
    if (barcode.isEmpty()) return LookupResult.NotFound(rawBarcode)

    if (!forceRefresh) {
      val cached = dao.getProductByBarcode(barcode)
      if (cached != null) {
        val updated = cached.copy(scannedAt = System.currentTimeMillis())
        dao.upsertProduct(updated)
        return LookupResult.Found(updated.toDomain(), fromCache = true)
      }
    }

    return try {
      val response = api.getProductByBarcode(barcode)
      val dto = response.product
      if (response.status == 1 && dto != null) {
        val entity = dto.toEntity(fallbackCode = barcode)
        dao.upsertProduct(entity)
        LookupResult.Found(entity.toDomain(), fromCache = false)
      } else {
        LookupResult.NotFound(barcode)
      }
    } catch (e: IOException) {
      val cached = dao.getProductByBarcode(barcode)
      if (cached != null) {
        LookupResult.Found(cached.toDomain(), fromCache = true)
      } else {
        LookupResult.Error("No se pudo conectar con Open Food Facts. Comprueba tu conexión.")
      }
    } catch (e: Exception) {
      LookupResult.Error("Error al procesar el producto (${e.localizedMessage ?: "desconocido"}).")
    }
  }

  suspend fun searchProducts(query: String): Result<List<FoodProduct>> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return Result.success(emptyList())
    return try {
      val response = api.searchProducts(query = trimmed)
      val mapped =
        response.products
          .filter { !it.code.isNullOrBlank() && (!it.productNameEs.isNullOrBlank() || !it.productName.isNullOrBlank()) }
          .map { it.toEntity(fallbackCode = it.code.orEmpty()).toDomain() }
      Result.success(mapped)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun findHealthierAlternatives(
    target: FoodProduct,
    profile: HealthAlertProfile,
  ): Result<List<HealthierAlternative>> {
    return try {
      val targetEval = QualitativeAnalyzer.evaluate(target)
      val targetAlerts = HealthAlertEngine.evaluateAlerts(targetEval, profile)
      val targetCriticalCount = targetAlerts.count { it.severity == AlertSeverity.CRITICAL }

      val candidatePool = mutableListOf<FoodProduct>()
      val bestTag =
        target.categoriesTags
          .lastOrNull { tag ->
            val clean = tag.substringAfter(":").lowercase()
            clean.length >= 4 && !clean.contains("undefined") && !clean.contains("beverages-and")
          }
      if (!bestTag.isNullOrBlank()) {
        runCatching { api.searchHealthyInCategory(categoryTag = bestTag, pageSize = 24) }
          .getOrNull()
          ?.products
          ?.filter { !it.code.isNullOrBlank() && (!it.productNameEs.isNullOrBlank() || !it.productName.isNullOrBlank()) }
          ?.map { it.toEntity(fallbackCode = it.code.orEmpty()).toDomain() }
          ?.let { candidatePool.addAll(it) }
      }

      if (candidatePool.size < 6) {
        val searchWords =
          target.name
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.length >= 3 }
            .take(2)
            .joinToString(" ")
        if (searchWords.isNotBlank()) {
          runCatching { api.searchProducts(query = searchWords, pageSize = 20) }
            .getOrNull()
            ?.products
            ?.filter { !it.code.isNullOrBlank() && (!it.productNameEs.isNullOrBlank() || !it.productName.isNullOrBlank()) }
            ?.map { it.toEntity(fallbackCode = it.code.orEmpty()).toDomain() }
            ?.let { candidatePool.addAll(it) }
        }
      }

      val ranked =
        candidatePool
          .distinctBy { it.barcode }
          .filter { it.barcode != target.barcode }
          .mapNotNull { candidate ->
            val eval = QualitativeAnalyzer.evaluate(candidate)
            val alerts = HealthAlertEngine.evaluateAlerts(eval, profile)
            val critCount = alerts.count { it.severity == AlertSeverity.CRITICAL }
            val delta = eval.qualityScore - targetEval.qualityScore

            val isBetterAlerts = critCount < targetCriticalCount || (critCount == 0 && alerts.size < targetAlerts.size)
            val isBetterQuality = delta >= 4 && critCount <= targetCriticalCount
            if (!isBetterAlerts && !isBetterQuality) return@mapNotNull null

            val reasons = buildList {
              if (critCount == 0 && targetAlerts.isNotEmpty()) add("Sin alertas para tu perfil")
              else if (critCount < targetCriticalCount) add("Menos alertas críticas")
              if (delta > 0) add("+$delta pts de calidad")
              if (candidate.additives.isEmpty() && target.additives.isNotEmpty()) add("Sin aditivos")
              if (candidate.novaGroup == NovaGroup.NOVA_1 && target.novaGroup != NovaGroup.NOVA_1) add("NOVA 1")
            }

            HealthierAlternative(
              evaluation = eval,
              alerts = alerts,
              scoreDelta = delta,
              whyBetter = reasons.ifEmpty { listOf("Mejor perfil cualitativo") }.joinToString(" · "),
            )
          }
          .sortedWith(
            compareBy<HealthierAlternative> {
              it.alerts.count { a -> a.severity == AlertSeverity.CRITICAL }
            }.thenBy { it.alerts.size }.thenByDescending { it.evaluation.qualityScore }
          )
          .take(6)

      Result.success(ranked)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun saveSelectedProduct(product: FoodProduct) {
    dao.upsertProduct(product.toEntity())
  }

  suspend fun getProductsByBarcodes(barcodes: List<String>): List<FoodProduct> {
    if (barcodes.isEmpty()) return emptyList()
    val byCode = dao.getProductsByBarcodes(barcodes).associateBy { it.barcode }
    return barcodes.mapNotNull { byCode[it]?.toDomain() }
  }

  suspend fun deleteProduct(barcode: String) {
    dao.deleteProduct(barcode)
  }

  suspend fun saveComparison(title: String, barcodes: List<String>, winnerBarcode: String?, summary: String) {
    dao.insertSavedComparison(
      SavedComparisonEntity(
        title = title,
        barcodes = barcodes,
        winnerBarcode = winnerBarcode,
        summary = summary,
      )
    )
  }

  suspend fun deleteSavedComparison(id: Long) {
    dao.deleteSavedComparison(id)
  }

  private fun ProductDto.toEntity(fallbackCode: String): FoodProductEntity {
    val cleanName =
      productNameEs?.takeIf { it.isNotBlank() }
        ?: productName?.takeIf { it.isNotBlank() }
        ?: "Producto $fallbackCode"
    val cleanBrand =
      brands?.split(",")?.firstOrNull()?.trim()?.takeIf { it.isNotBlank() } ?: "Marca no especificada"
    val cleanIngredients =
      ingredientsTextEs?.takeIf { it.isNotBlank() }
        ?: ingredientsText?.takeIf { it.isNotBlank() }
        ?: ""

    val cleanAdditives =
      (additivesTags ?: emptyList()).map { tag ->
        tag.substringAfter(":").uppercase()
      }.distinct()

    val cleanAllergens =
      (allergensTags ?: emptyList()).map { tag ->
        tag.substringAfter(":").replace("-", " ").replaceFirstChar { it.uppercase() }
      }.distinct()

    val cleanTraces =
      (tracesTags ?: emptyList()).map { tag ->
        tag.substringAfter(":").replace("-", " ").replaceFirstChar { it.uppercase() }
      }.distinct()

    val glutenFreeLabel =
      (labelsTags ?: emptyList()).any { tag ->
        val l = tag.lowercase()
        l.contains("gluten-free") || l.contains("sin-gluten") || l.contains("no-gluten")
      }

    return FoodProductEntity(
      barcode = code?.takeIf { it.isNotBlank() } ?: fallbackCode,
      name = cleanName,
      brand = cleanBrand,
      quantity = quantity?.takeIf { it.isNotBlank() } ?: "",
      imageUrl = imageFrontUrl?.takeIf { it.isNotBlank() } ?: imageFrontSmallUrl?.takeIf { it.isNotBlank() },
      nutriscoreGrade = nutriscoreGrade?.lowercase() ?: "unknown",
      novaGroup = novaGroup,
      ecoscoreGrade = ecoscoreGrade?.lowercase() ?: "unknown",
      ingredientsText = cleanIngredients,
      additivesTags = cleanAdditives,
      allergensTags = cleanAllergens,
      tracesTags = cleanTraces,
      ingredientsAnalysisTags = ingredientsAnalysisTags ?: emptyList(),
      labelsTags = labelsTags ?: emptyList(),
      isGlutenFree = glutenFreeLabel,
      fatLevel = nutrientLevels?.fat ?: "unknown",
      saturatedFatLevel = nutrientLevels?.saturatedFat ?: "unknown",
      sugarsLevel = nutrientLevels?.sugars ?: "unknown",
      saltLevel = nutrientLevels?.salt ?: "unknown",
      energyKcal100g = nutriments?.energyKcal100g,
      sugars100g = nutriments?.sugars100g,
      saturatedFat100g = nutriments?.saturatedFat100g,
      salt100g = nutriments?.salt100g,
      fiber100g = nutriments?.fiber100g,
      proteins100g = nutriments?.proteins100g,
      scannedAt = System.currentTimeMillis(),
      categoriesTags = categoriesTags ?: emptyList(),
      carbs100g = nutriments?.carbohydrates100g,
      fat100g = nutriments?.fat100g,
    )
  }

  private fun FoodProductEntity.toDomain(): FoodProduct {
    val analysis = ingredientsAnalysisTags.map { it.lowercase() }
    val palmOil =
      when {
        analysis.any { it.contains("palm-oil-free") } -> PalmOilStatus.FREE
        analysis.any { it == "en:palm-oil" } -> PalmOilStatus.PRESENT
        analysis.any { it.contains("may-contain-palm-oil") } -> PalmOilStatus.MAY_CONTAIN
        else -> PalmOilStatus.UNKNOWN
      }

    val vegan =
      when {
        analysis.any { it == "en:vegan" } -> true
        analysis.any { it == "en:non-vegan" } -> false
        else -> null
      }

    val vegetarian =
      when {
        analysis.any { it == "en:vegetarian" } -> true
        analysis.any { it == "en:non-vegetarian" } -> false
        else -> null
      }

    val organic =
      labelsTags.any { tag ->
        val l = tag.lowercase()
        l.contains("organic") || l.contains("ecologico") || l.contains("bio")
      }

    return FoodProduct(
      barcode = barcode,
      name = name,
      brand = brand,
      quantity = quantity,
      imageUrl = imageUrl,
      nutriscore = NutriScoreGrade.fromRaw(nutriscoreGrade),
      novaGroup = NovaGroup.fromRaw(novaGroup),
      ecoscore = EcoScoreGrade.fromRaw(ecoscoreGrade),
      ingredientsText = ingredientsText,
      additives = additivesTags,
      allergens = allergensTags,
      traces = tracesTags,
      palmOilStatus = palmOil,
      isVegan = vegan,
      isVegetarian = vegetarian,
      isOrganic = organic,
      isGlutenFree = isGlutenFree,
      fatLevel = NutrientLevel.fromRaw(fatLevel),
      saturatedFatLevel = NutrientLevel.fromRaw(saturatedFatLevel),
      sugarsLevel = NutrientLevel.fromRaw(sugarsLevel),
      saltLevel = NutrientLevel.fromRaw(saltLevel),
      energyKcal100g = energyKcal100g,
      sugars100g = sugars100g,
      saturatedFat100g = saturatedFat100g,
      salt100g = salt100g,
      fiber100g = fiber100g,
      proteins100g = proteins100g,
      scannedAt = scannedAt,
      categoriesTags = categoriesTags,
      carbs100g = carbs100g,
      fat100g = fat100g,
    )
  }

  private fun FoodProduct.toEntity(): FoodProductEntity {
    val analysis = buildList {
      when (palmOilStatus) {
        PalmOilStatus.FREE -> add("en:palm-oil-free")
        PalmOilStatus.PRESENT -> add("en:palm-oil")
        PalmOilStatus.MAY_CONTAIN -> add("en:may-contain-palm-oil")
        PalmOilStatus.UNKNOWN -> Unit
      }
      if (isVegan == true) add("en:vegan") else if (isVegan == false) add("en:non-vegan")
      if (isVegetarian == true) add("en:vegetarian") else if (isVegetarian == false) add("en:non-vegetarian")
    }
    val labels = if (isOrganic) listOf("en:organic") else emptyList()
    return FoodProductEntity(
      barcode = barcode,
      name = name,
      brand = brand,
      quantity = quantity,
      imageUrl = imageUrl,
      nutriscoreGrade = nutriscore.code.lowercase(),
      novaGroup = novaGroup.level,
      ecoscoreGrade = ecoscore.code.lowercase(),
      ingredientsText = ingredientsText,
      additivesTags = additives,
      allergensTags = allergens,
      tracesTags = traces,
      ingredientsAnalysisTags = analysis,
      labelsTags = labels,
      isGlutenFree = isGlutenFree,
      fatLevel = fatLevel.name.lowercase(),
      saturatedFatLevel = saturatedFatLevel.name.lowercase(),
      sugarsLevel = sugarsLevel.name.lowercase(),
      saltLevel = saltLevel.name.lowercase(),
      energyKcal100g = energyKcal100g,
      sugars100g = sugars100g,
      saturatedFat100g = saturatedFat100g,
      salt100g = salt100g,
      fiber100g = fiber100g,
      proteins100g = proteins100g,
      scannedAt = scannedAt,
      categoriesTags = categoriesTags,
      carbs100g = carbs100g,
      fat100g = fat100g,
    )
  }
}
