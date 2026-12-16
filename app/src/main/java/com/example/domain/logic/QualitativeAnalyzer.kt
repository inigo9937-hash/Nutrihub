package com.example.domain.logic

import com.example.domain.model.ComparisonCriterion
import com.example.domain.model.ComparisonResult
import com.example.domain.model.EcoScoreGrade
import com.example.domain.model.FoodProduct
import com.example.domain.model.NovaGroup
import com.example.domain.model.NutriScoreGrade
import com.example.domain.model.NutrientLevel
import com.example.domain.model.PalmOilStatus
import com.example.domain.model.QualitativeEvaluation
import com.example.domain.model.QualityTier
import java.util.Locale
import kotlin.math.roundToInt

object QualitativeAnalyzer {

  private val concerningAdditives =
    mapOf(
      "E102" to "E102 (Tartrazina, colorante sintético)",
      "E104" to "E104 (Amarillo de quinoleína)",
      "E110" to "E110 (Amarillo ocaso)",
      "E122" to "E122 (Azorrubina)",
      "E124" to "E124 (Rojo cochinilla A)",
      "E129" to "E129 (Rojo allura)",
      "E133" to "E133 (Azul brillante)",
      "E150C" to "E150c (Caramelo amónico)",
      "E150D" to "E150d (Caramelo de sulfito amónico)",
      "E211" to "E211 (Benzoato sódico)",
      "E249" to "E249 (Nitrito potásico)",
      "E250" to "E250 (Nitrito sódico)",
      "E251" to "E251 (Nitrato sódico)",
      "E252" to "E252 (Nitrato potásico)",
      "E320" to "E320 (BHA antioxidante sintético)",
      "E321" to "E321 (BHT antioxidante sintético)",
      "E407" to "E407 (Carragenanos)",
      "E433" to "E433 (Polisorbato 80)",
      "E466" to "E466 (Carboximetilcelulosa)",
      "E471" to "E471 (Mono y diglicéridos de ácidos grasos)",
      "E472" to "E472 (Ésteres de monoglicéridos)",
      "E621" to "E621 (Glutamato monosódico)",
      "E950" to "E950 (Acesulfamo K, edulcorante)",
      "E951" to "E951 (Aspartamo, edulcorante)",
      "E952" to "E952 (Ciclamato)",
      "E954" to "E954 (Sacarina)",
      "E955" to "E955 (Sucralosa, edulcorante)",
    )

  fun evaluate(product: FoodProduct): QualitativeEvaluation {
    var earned = 0.0
    var maxPossible = 0.0

    // 1. NOVA processing (35 pts weight)
    val novaPts =
      when (product.novaGroup) {
        NovaGroup.NOVA_1 -> 35.0
        NovaGroup.NOVA_2 -> 27.0
        NovaGroup.NOVA_3 -> 17.0
        NovaGroup.NOVA_4 -> 4.0
        NovaGroup.UNKNOWN -> null
      }
    if (novaPts != null) {
      earned += novaPts
      maxPossible += 35.0
    }

    // 2. Nutri-Score (30 pts weight)
    val nutriPts =
      when (product.nutriscore) {
        NutriScoreGrade.A -> 30.0
        NutriScoreGrade.B -> 24.0
        NutriScoreGrade.C -> 16.0
        NutriScoreGrade.D -> 8.0
        NutriScoreGrade.E -> 2.0
        NutriScoreGrade.UNKNOWN -> null
      }
    if (nutriPts != null) {
      earned += nutriPts
      maxPossible += 30.0
    }

    // 3. Additives cleanliness (20 pts weight)
    val flagged =
      product.additives.mapNotNull { code ->
        val normalized = code.uppercase()
        concerningAdditives[normalized] ?: concerningAdditives.entries.firstOrNull { normalized.startsWith(it.key) }?.value
      }
    maxPossible += 20.0
    val additiveBase =
      when {
        product.additives.isEmpty() -> 20.0
        product.additives.size == 1 -> 15.0
        product.additives.size <= 3 -> 10.0
        product.additives.size <= 5 -> 5.0
        else -> 1.0
      }
    val additivePenalty = (flagged.size * 3.0).coerceAtMost(additiveBase)
    earned += (additiveBase - additivePenalty).coerceAtLeast(0.0)

    // 4. Critical nutrients & ingredients quality (15 pts weight)
    var nutrientMax = 0.0
    var nutrientEarned = 0.0
    val levels = listOf(product.sugarsLevel, product.saturatedFatLevel, product.saltLevel)
    for (lvl in levels) {
      when (lvl) {
        NutrientLevel.LOW -> {
          nutrientEarned += 4.0
          nutrientMax += 4.0
        }
        NutrientLevel.MODERATE -> {
          nutrientEarned += 2.2
          nutrientMax += 4.0
        }
        NutrientLevel.HIGH -> {
          nutrientEarned += 0.0
          nutrientMax += 4.0
        }
        NutrientLevel.UNKNOWN -> Unit
      }
    }
    if (product.palmOilStatus == PalmOilStatus.FREE) {
      nutrientEarned += 3.0
      nutrientMax += 3.0
    } else if (product.palmOilStatus == PalmOilStatus.PRESENT) {
      nutrientMax += 3.0
    }
    if (nutrientMax > 0.0) {
      earned += (nutrientEarned / nutrientMax) * 15.0
      maxPossible += 15.0
    }

    val normalizedScore =
      if (maxPossible > 0.0) ((earned / maxPossible) * 100.0).roundToInt().coerceIn(0, 100) else 50

    val tier =
      when {
        normalizedScore >= 78 -> QualityTier.EXCELLENT
        normalizedScore >= 58 -> QualityTier.GOOD
        normalizedScore >= 38 -> QualityTier.MODERATE
        else -> QualityTier.POOR
      }

    val strengths = buildList {
      when (product.novaGroup) {
        NovaGroup.NOVA_1 -> add("Alimento natural o mínimamente procesado (NOVA 1)")
        NovaGroup.NOVA_2 -> add("Ingrediente culinario simple (NOVA 2)")
        else -> Unit
      }
      if (product.nutriscore == NutriScoreGrade.A || product.nutriscore == NutriScoreGrade.B) {
        add("${product.nutriscore.labelEs}: ${product.nutriscore.qualitySummaryEs.lowercase()}")
      }
      if (product.additives.isEmpty()) {
        add("Fórmula limpia sin aditivos declarados")
      }
      if (product.sugarsLevel == NutrientLevel.LOW) add("Bajo contenido en azúcares")
      if (product.saturatedFatLevel == NutrientLevel.LOW) add("Bajo en grasas saturadas")
      if (product.saltLevel == NutrientLevel.LOW) add("Bajo aporte de sal")
      if (product.palmOilStatus == PalmOilStatus.FREE) add("Sin aceite de palma")
      if (product.isOrganic) add("Certificación ecológica / orgánica")
      if (product.fiber100g != null && product.fiber100g >= 5.0) add("Buen aporte de fibra")
      if (product.proteins100g != null && product.proteins100g >= 10.0) add("Fuente destacada de proteínas")
    }

    val watchOuts = buildList {
      if (product.novaGroup == NovaGroup.NOVA_4) {
        add("Producto ultraprocesado (NOVA 4): conviene limitar su frecuencia")
      } else if (product.novaGroup == NovaGroup.NOVA_3) {
        add("Alimento procesado (NOVA 3)")
      }
      if (product.nutriscore == NutriScoreGrade.D || product.nutriscore == NutriScoreGrade.E) {
        add("${product.nutriscore.labelEs}: ${product.nutriscore.qualitySummaryEs.lowercase()}")
      }
      if (flagged.isNotEmpty()) {
        add("Incluye aditivos a vigilar: ${flagged.take(2).joinToString(", ")}")
      } else if (product.additives.size >= 4) {
        add("Contiene ${product.additives.size} aditivos en su formulación")
      }
      if (product.sugarsLevel == NutrientLevel.HIGH) add("Nivel alto de azúcares")
      if (product.saturatedFatLevel == NutrientLevel.HIGH) add("Nivel alto de grasas saturadas")
      if (product.saltLevel == NutrientLevel.HIGH) add("Nivel alto de sal")
      if (product.palmOilStatus == PalmOilStatus.PRESENT) add("Contiene aceite de palma")
    }

    val headline =
      when {
        product.novaGroup == NovaGroup.NOVA_4 && product.additives.size >= 3 ->
          "Ultraprocesado con varios aditivos; recomendable buscar una alternativa más limpia."
        product.novaGroup == NovaGroup.NOVA_1 && product.additives.isEmpty() ->
          "Perfil limpio y mínimamente procesado, ideal para consumo habitual."
        tier == QualityTier.EXCELLENT ->
          "Destaca por su composición equilibrada y mínimo nivel de procesamiento."
        tier == QualityTier.GOOD ->
          "Buena opción general dentro de su categoría, con pocos puntos mejorables."
        tier == QualityTier.MODERATE ->
          "Calidad intermedia; conviene revisar sus azúcares, grasas saturadas o aditivos."
        else ->
          "Perfil nutricional exigente o alto grado de procesamiento; mejor para consumo ocasional."
      }

    return QualitativeEvaluation(
      product = product,
      qualityScore = normalizedScore,
      tier = tier,
      flaggedAdditives = flagged,
      strengths = strengths,
      watchOuts = watchOuts,
      headlineVerdict = headline,
    )
  }

  fun compare(products: List<FoodProduct>): ComparisonResult {
    val evaluations = products.map { evaluate(it) }
    if (evaluations.size < 2) {
      val single = evaluations.firstOrNull()
      return ComparisonResult(
        evaluations = evaluations,
        winnerBarcode = single?.product?.barcode,
        isTie = false,
        verdictTitle = single?.product?.name ?: "Sin productos",
        verdictSummary = "Añade al menos otro producto para generar el veredicto cualitativo comparativo.",
        criteria = emptyList(),
      )
    }

    val sorted = evaluations.sortedByDescending { it.qualityScore }
    val best = sorted.first()
    val second = sorted[1]
    val isTie = (best.qualityScore - second.qualityScore) <= 4
    val winnerBarcode = if (isTie) null else best.product.barcode

    val verdictTitle =
      if (isTie) {
        "Empate cualitativo muy ajustado"
      } else {
        "Mejor opción: ${best.product.name}"
      }

    val verdictSummary = buildVerdictNarrative(best, second, isTie)
    val criteria = buildComparisonMatrix(evaluations)

    return ComparisonResult(
      evaluations = evaluations,
      winnerBarcode = winnerBarcode,
      isTie = isTie,
      verdictTitle = verdictTitle,
      verdictSummary = verdictSummary,
      criteria = criteria,
    )
  }

  private fun buildVerdictNarrative(
    best: QualitativeEvaluation,
    runnerUp: QualitativeEvaluation,
    isTie: Boolean,
  ): String {
    if (isTie) {
      return "${best.product.name} (${best.qualityScore}/100) y ${runnerUp.product.name} (${runnerUp.qualityScore}/100) " +
        "ofrecen una calidad global similar. Revisa en la matriz inferior cuál se adapta mejor a tus prioridades " +
        "(azúcares, aditivos o grado NOVA)."
    }

    val reasons = mutableListOf<String>()
    val bestNova = best.product.novaGroup.level
    val otherNova = runnerUp.product.novaGroup.level
    if (bestNova != null && otherNova != null && bestNova < otherNova) {
      reasons.add("presenta menor procesamiento (${best.product.novaGroup.badgeLabel} frente a ${runnerUp.product.novaGroup.badgeLabel})")
    }
    if (best.product.additives.size < runnerUp.product.additives.size) {
      val diffDesc =
        if (best.product.additives.isEmpty()) "no declara aditivos (frente a ${runnerUp.product.additives.size})"
        else "emplea menos aditivos (${best.product.additives.size} frente a ${runnerUp.product.additives.size})"
      reasons.add(diffDesc)
    }
    if (best.product.nutriscore != NutriScoreGrade.UNKNOWN &&
      runnerUp.product.nutriscore != NutriScoreGrade.UNKNOWN &&
      best.product.nutriscore.ordinal < runnerUp.product.nutriscore.ordinal
    ) {
      reasons.add("logra mejor ${best.product.nutriscore.labelEs} frente a ${runnerUp.product.nutriscore.labelEs}")
    }
    if (best.product.sugarsLevel == NutrientLevel.LOW && runnerUp.product.sugarsLevel == NutrientLevel.HIGH) {
      reasons.add("mantiene un nivel bajo de azúcares")
    }
    if (best.product.palmOilStatus == PalmOilStatus.FREE && runnerUp.product.palmOilStatus == PalmOilStatus.PRESENT) {
      reasons.add("evita el aceite de palma")
    }

    val reasonSentence =
      if (reasons.isNotEmpty()) {
        "Destaca frente a ${runnerUp.product.name} porque " + reasons.take(3).joinToString(", ") + "."
      } else {
        "Obtiene una valoración cualitativa global de ${best.qualityScore}/100 frente a ${runnerUp.qualityScore}/100 de ${runnerUp.product.name}."
      }

    return "${best.product.name} es la opción más recomendable. $reasonSentence"
  }

  private fun buildComparisonMatrix(evaluations: List<QualitativeEvaluation>): List<ComparisonCriterion> {
    val products = evaluations.map { it.product }

    // 1. NOVA
    val novaRanks = products.associate { p ->
      p.barcode to (p.novaGroup.level ?: Int.MAX_VALUE)
    }
    val bestNova = novaRanks.values.minOrNull()?.takeIf { it != Int.MAX_VALUE }
    val novaWinners = if (bestNova != null) novaRanks.filterValues { it == bestNova }.keys else emptySet()

    // 2. Nutri-Score
    val nutriRanks = products.associate { p ->
      p.barcode to if (p.nutriscore == NutriScoreGrade.UNKNOWN) Int.MAX_VALUE else p.nutriscore.ordinal
    }
    val bestNutri = nutriRanks.values.minOrNull()?.takeIf { it != Int.MAX_VALUE }
    val nutriWinners = if (bestNutri != null) nutriRanks.filterValues { it == bestNutri }.keys else emptySet()

    // 3. Additives
    val minAdditives = products.minOf { it.additives.size }
    val additiveWinners = products.filter { it.additives.size == minAdditives }.map { it.barcode }.toSet()

    // 4. Sugars, Sat Fat, Salt
    fun levelWinners(selector: (FoodProduct) -> NutrientLevel): Set<String> {
      val ranks = products.associate { p ->
        p.barcode to when (selector(p)) {
          NutrientLevel.LOW -> 1
          NutrientLevel.MODERATE -> 2
          NutrientLevel.HIGH -> 3
          NutrientLevel.UNKNOWN -> 99
        }
      }
      val min = ranks.values.minOrNull()?.takeIf { it < 99 } ?: return emptySet()
      return ranks.filterValues { it == min }.keys
    }

    // 5. Palm Oil
    val palmWinners =
      products.filter { it.palmOilStatus == PalmOilStatus.FREE }.map { it.barcode }.toSet()
        .takeIf { it.size < products.size } ?: emptySet()

    // 6. Eco-Score
    val ecoRanks = products.associate { p ->
      p.barcode to if (p.ecoscore == EcoScoreGrade.UNKNOWN) Int.MAX_VALUE else p.ecoscore.ordinal
    }
    val bestEco = ecoRanks.values.minOrNull()?.takeIf { it != Int.MAX_VALUE }
    val ecoWinners = if (bestEco != null) ecoRanks.filterValues { it == bestEco }.keys else emptySet()

    return listOf(
      ComparisonCriterion(
        title = "Índice cualitativo",
        valuesByBarcode = evaluations.associate { it.product.barcode to "${it.qualityScore}/100 · ${it.tier.labelEs}" },
        winningBarcodes = evaluations.maxByOrNull { it.qualityScore }?.let { maxEval ->
          evaluations.filter { it.qualityScore == maxEval.qualityScore }.map { it.product.barcode }.toSet()
        } ?: emptySet(),
      ),
      ComparisonCriterion(
        title = "Procesamiento (NOVA)",
        valuesByBarcode = products.associate {
          it.barcode to if (it.novaGroup == NovaGroup.UNKNOWN) "Sin dato" else "${it.novaGroup.badgeLabel} · ${it.novaGroup.titleEs}"
        },
        winningBarcodes = novaWinners,
      ),
      ComparisonCriterion(
        title = "Nutri-Score",
        valuesByBarcode = products.associate {
          it.barcode to if (it.nutriscore == NutriScoreGrade.UNKNOWN) "Sin dato" else "Grado ${it.nutriscore.code}"
        },
        winningBarcodes = nutriWinners,
      ),
      ComparisonCriterion(
        title = "Aditivos",
        valuesByBarcode = products.associate { p ->
          val count = p.additives.size
          val text =
            if (count == 0) "0 (Limpio)"
            else "$count (${p.additives.take(3).joinToString(", ")}${if (count > 3) "…" else ""})"
          p.barcode to text
        },
        winningBarcodes = additiveWinners,
      ),
      ComparisonCriterion(
        title = "Azúcares",
        valuesByBarcode = products.associate { p ->
          val grams = p.sugars100g?.let { " (${String.format(Locale.forLanguageTag("es-ES"), "%.1f", it)}g/100g)" } ?: ""
          p.barcode to "${p.sugarsLevel.labelEs}$grams"
        },
        winningBarcodes = levelWinners { it.sugarsLevel },
      ),
      ComparisonCriterion(
        title = "Grasas saturadas",
        valuesByBarcode = products.associate { p ->
          val grams = p.saturatedFat100g?.let { " (${String.format(Locale.forLanguageTag("es-ES"), "%.1f", it)}g/100g)" } ?: ""
          p.barcode to "${p.saturatedFatLevel.labelEs}$grams"
        },
        winningBarcodes = levelWinners { it.saturatedFatLevel },
      ),
      ComparisonCriterion(
        title = "Sal",
        valuesByBarcode = products.associate { p ->
          val grams = p.salt100g?.let { " (${String.format(Locale.forLanguageTag("es-ES"), "%.2f", it)}g/100g)" } ?: ""
          p.barcode to "${p.saltLevel.labelEs}$grams"
        },
        winningBarcodes = levelWinners { it.saltLevel },
      ),
      ComparisonCriterion(
        title = "Aceite de palma",
        valuesByBarcode = products.associate { it.barcode to it.palmOilStatus.labelEs },
        winningBarcodes = palmWinners,
      ),
      ComparisonCriterion(
        title = "Impacto Eco-Score",
        valuesByBarcode = products.associate {
          it.barcode to if (it.ecoscore == EcoScoreGrade.UNKNOWN) "Sin dato" else "Eco ${it.ecoscore.code} · ${it.ecoscore.labelEs}"
        },
        winningBarcodes = ecoWinners,
      ),
      ComparisonCriterion(
        title = "Dieta y origen",
        valuesByBarcode = products.associate { p ->
          val flags = buildList {
            if (p.isOrganic) add("Ecológico")
            if (p.isVegan == true) add("Vegano")
            else if (p.isVegetarian == true) add("Vegetariano")
          }
          p.barcode to if (flags.isEmpty()) "Estándar" else flags.joinToString(" · ")
        },
        winningBarcodes = emptySet(),
      ),
    )
  }
}
