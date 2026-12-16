package com.example.domain.logic

import com.example.ai.MealAnalysisResult
import com.example.data.local.HealthAlertProfile
import com.example.domain.model.FoodProduct
import com.example.domain.model.NovaGroup
import com.example.domain.model.NutriScoreGrade
import com.example.domain.model.NutrientLevel
import com.example.domain.model.PalmOilStatus
import com.example.domain.model.QualitativeEvaluation
import java.util.Locale

enum class AlertCategory(val audienceLabel: String) {
  CELIAC_GLUTEN("Celíacos"),
  DIABETES_SUGAR("Diabéticos"),
  HYPERTENSION_SALT("Hipertensos"),
  UNHEALTHY_QUALITY("Calidad nutricional"),
  LACTOSE("Intolerancia a la lactosa"),
  NUTS_ALLERGY("Alergia frutos secos"),
}

enum class AlertSeverity {
  CRITICAL,
  WARNING,
}

data class HealthAlert(
  val category: AlertCategory,
  val severity: AlertSeverity,
  val title: String,
  val detail: String,
)

object HealthAlertEngine {

  private val glutenKeywords =
    listOf(
      "gluten",
      "trigo",
      "wheat",
      "cebada",
      "barley",
      "centeno",
      "rye",
      "espelta",
      "spelt",
      "kamut",
      "triticale",
      "malta",
      "malt",
      "sémola",
      "semola",
      "semolina",
      "seitan",
      "seitán",
      "cuscús",
      "couscous",
      "farro",
      "avena",
      "oats",
    )

  private val addedSugarKeywords =
    listOf(
      "azúcar",
      "azucar",
      "sugar",
      "jarabe de glucosa",
      "jarabe de fructosa",
      "jarabe de maíz",
      "glucose syrup",
      "fructose",
      "fructosa",
      "dextrosa",
      "dextrose",
      "sacarosa",
      "sucrose",
      "maltodextrina",
      "azúcar invertido",
      "miel",
      "honey",
      "caramelo",
    )

  private val lactoseKeywords =
    listOf(
      "leche",
      "milk",
      "lactosa",
      "lactose",
      "suero lácteo",
      "suero de leche",
      "whey",
      "caseína",
      "caseina",
      "casein",
      "nata",
      "mantequilla",
      "butter",
      "queso",
      "cheese",
      "yogur",
      "yogurt",
    )

  private val nutKeywords =
    listOf(
      "nuts",
      "frutos de cáscara",
      "frutos secos",
      "almendra",
      "almond",
      "avellana",
      "hazelnut",
      "nuez",
      "nueces",
      "walnut",
      "pistacho",
      "anacardo",
      "cashew",
      "cacahuete",
      "peanut",
      "pecan",
      "macadamia",
    )

  fun evaluateAlerts(
    evaluation: QualitativeEvaluation,
    profile: HealthAlertProfile,
  ): List<HealthAlert> {
    val product = evaluation.product
    val alerts = mutableListOf<HealthAlert>()
    val allergensJoined = product.allergens.joinToString(" ").lowercase()
    val tracesJoined = product.traces.joinToString(" ").lowercase()
    val ingredientsLower = product.ingredientsText.lowercase()

    // 1. Celiac / Gluten detection
    if (profile.alertCeliacGluten) {
      val hasGlutenAllergen = containsAnyWord(allergensJoined, glutenKeywords)
      val hasGlutenIngredient =
        !product.isGlutenFree && containsAnyWord(ingredientsLower, glutenKeywords)
      val hasGlutenTraces =
        !product.isGlutenFree && containsAnyWord(tracesJoined, glutenKeywords)

      when {
        hasGlutenAllergen || hasGlutenIngredient -> {
          alerts.add(
            HealthAlert(
              category = AlertCategory.CELIAC_GLUTEN,
              severity = AlertSeverity.CRITICAL,
              title = "Contiene gluten (no apto para celíacos)",
              detail =
                if (hasGlutenAllergen) {
                  "Declarado en alérgenos (${product.allergens.joinToString(", ")})."
                } else {
                  "Detectados cereales o ingredientes con gluten en la lista de ingredientes."
                },
            )
          )
        }
        hasGlutenTraces -> {
          alerts.add(
            HealthAlert(
              category = AlertCategory.CELIAC_GLUTEN,
              severity = AlertSeverity.WARNING,
              title = "Posibles trazas de gluten",
              detail = "El fabricante indica posibles trazas (${product.traces.joinToString(", ")}).",
            )
          )
        }
      }
    }

    // 2. Diabetes / High sugar detection
    if (profile.alertDiabetesSugar) {
      val sugars = product.sugars100g
      val hasAddedSugars = containsAnyWord(ingredientsLower, addedSugarKeywords)
      val esLocale = Locale.forLanguageTag("es-ES")
      when {
        product.sugarsLevel == NutrientLevel.HIGH || (sugars != null && sugars >= 15.0) -> {
          val qty = sugars?.let { " (${String.format(esLocale, "%.1f", it)} g/100 g)" } ?: ""
          alerts.add(
            HealthAlert(
              category = AlertCategory.DIABETES_SUGAR,
              severity = AlertSeverity.CRITICAL,
              title = "Exceso de azúcares$qty",
              detail = "Nivel alto de azúcares: riesgo de pico glucémico en personas con diabetes.",
            )
          )
        }
        (product.sugarsLevel == NutrientLevel.MODERATE && hasAddedSugars) ||
          (sugars != null && sugars >= 7.5 && hasAddedSugars) -> {
          val qty = sugars?.let { " (${String.format(esLocale, "%.1f", it)} g/100 g)" } ?: ""
          alerts.add(
            HealthAlert(
              category = AlertCategory.DIABETES_SUGAR,
              severity = AlertSeverity.WARNING,
              title = "Azúcares añadidos presentes$qty",
              detail = "Contiene azúcares o jarabes añadidos en cantidad moderada; vigilar ración.",
            )
          )
        }
      }
    }

    // 3. Hypertension / High salt detection
    if (profile.alertHypertensionSalt) {
      val salt = product.salt100g
      val esLocale = Locale.forLanguageTag("es-ES")
      when {
        product.saltLevel == NutrientLevel.HIGH || (salt != null && salt >= 1.25) -> {
          val qty = salt?.let { " (${String.format(esLocale, "%.2f", it)} g/100 g)" } ?: ""
          alerts.add(
            HealthAlert(
              category = AlertCategory.HYPERTENSION_SALT,
              severity = AlertSeverity.CRITICAL,
              title = "Exceso de sal$qty",
              detail = "Contenido elevado de sodio: desaconsejado en dietas para hipertensión.",
            )
          )
        }
        product.saltLevel == NutrientLevel.MODERATE && salt != null && salt >= 0.7 -> {
          alerts.add(
            HealthAlert(
              category = AlertCategory.HYPERTENSION_SALT,
              severity = AlertSeverity.WARNING,
              title = "Aporte moderado-alto de sal (${String.format(esLocale, "%.2f", salt)} g/100 g)",
              detail = "Tenlo en cuenta dentro del límite diario de sodio si padeces hipertensión.",
            )
          )
        }
      }
    }

    // 4. Potentially unhealthy food (ultraprocessed / Nutri-Score D-E / critical additives)
    if (profile.alertUnhealthyQuality) {
      val isNova4 = product.novaGroup == NovaGroup.NOVA_4
      val isPoorNutri =
        product.nutriscore == NutriScoreGrade.D || product.nutriscore == NutriScoreGrade.E
      val hasCriticalAdditives = evaluation.flaggedAdditives.isNotEmpty()
      val hasPalmAndSatFat =
        product.palmOilStatus == PalmOilStatus.PRESENT &&
          product.saturatedFatLevel == NutrientLevel.HIGH

      when {
        (isNova4 && isPoorNutri) || evaluation.qualityScore < 38 -> {
          alerts.add(
            HealthAlert(
              category = AlertCategory.UNHEALTHY_QUALITY,
              severity = AlertSeverity.CRITICAL,
              title = "Alimento potencialmente poco saludable",
              detail =
                buildString {
                  if (isNova4) append("Ultraprocesado (NOVA 4). ")
                  if (isPoorNutri) append("${product.nutriscore.labelEs}. ")
                  if (hasCriticalAdditives) {
                    append("Incluye ${evaluation.flaggedAdditives.size} aditivos a vigilar. ")
                  }
                  if (hasPalmAndSatFat) append("Alto en grasas saturadas y aceite de palma.")
                }.trim(),
            )
          )
        }
        isNova4 || isPoorNutri || hasCriticalAdditives || hasPalmAndSatFat -> {
          val reason =
            when {
              isNova4 -> "Producto ultraprocesado (NOVA 4)"
              isPoorNutri -> "${product.nutriscore.labelEs}: baja calidad nutricional"
              hasCriticalAdditives -> "Contiene aditivos a vigilar (${evaluation.flaggedAdditives.first()})"
              else -> "Alto en grasas saturadas y contiene aceite de palma"
            }
          alerts.add(
            HealthAlert(
              category = AlertCategory.UNHEALTHY_QUALITY,
              severity = AlertSeverity.WARNING,
              title = "Calidad mejorable · Consumo ocasional",
              detail = reason,
            )
          )
        }
      }
    }

    // 5. Lactose intolerance
    if (profile.alertLactose) {
      val isLactoseFree =
        ingredientsLower.contains("sin lactosa") || ingredientsLower.contains("lactose-free")
      if (!isLactoseFree) {
        val hasMilkAllergen = containsAnyWord(allergensJoined, lactoseKeywords)
        val hasMilkIngredient = containsAnyWord(ingredientsLower, lactoseKeywords)
        val hasMilkTraces = containsAnyWord(tracesJoined, lactoseKeywords)
        if (hasMilkAllergen || hasMilkIngredient) {
          alerts.add(
            HealthAlert(
              category = AlertCategory.LACTOSE,
              severity = AlertSeverity.CRITICAL,
              title = "Contiene lácteos / lactosa",
              detail = "Detectada leche o derivados lácteos en alérgenos o ingredientes.",
            )
          )
        } else if (hasMilkTraces) {
          alerts.add(
            HealthAlert(
              category = AlertCategory.LACTOSE,
              severity = AlertSeverity.WARNING,
              title = "Posibles trazas de leche",
              detail = "Indicado en advertencias de trazas del envase.",
            )
          )
        }
      }
    }

    // 6. Nuts / Peanuts allergy
    if (profile.alertNuts) {
      val hasNutsAllergen = containsAnyWord(allergensJoined, nutKeywords)
      val hasNutsIngredient = containsAnyWord(ingredientsLower, nutKeywords)
      val hasNutsTraces = containsAnyWord(tracesJoined, nutKeywords)
      if (hasNutsAllergen || hasNutsIngredient) {
        alerts.add(
          HealthAlert(
            category = AlertCategory.NUTS_ALLERGY,
            severity = AlertSeverity.CRITICAL,
            title = "Contiene frutos secos / cacahuete",
            detail = "Presencia declarada en alérgenos o lista de ingredientes.",
          )
        )
      } else if (hasNutsTraces) {
        alerts.add(
          HealthAlert(
            category = AlertCategory.NUTS_ALLERGY,
            severity = AlertSeverity.WARNING,
            title = "Posibles trazas de frutos secos",
            detail = "El fabricante advierte de posible contaminación cruzada.",
          )
        )
      }
    }

    return alerts.sortedBy { it.severity.ordinal }
  }

  fun evaluateMealAlerts(
    meal: MealAnalysisResult,
    profile: HealthAlertProfile,
  ): List<HealthAlert> {
    if (!meal.isFoodPhoto) return emptyList()
    val alerts = mutableListOf<HealthAlert>()

    if (profile.alertCeliacGluten && meal.containsGlutenLikely) {
      alerts.add(
        HealthAlert(
          category = AlertCategory.CELIAC_GLUTEN,
          severity = AlertSeverity.CRITICAL,
          title = "Probable presencia de gluten (Celíacos)",
          detail =
            meal.glutenReason.ifBlank {
              "El plato parece incluir pasta, pan u otros ingredientes elaborados con cereales con gluten."
            },
        )
      )
    }

    if (profile.alertDiabetesSugar && meal.sugarsLevel == NutrientLevel.HIGH) {
      alerts.add(
        HealthAlert(
          category = AlertCategory.DIABETES_SUGAR,
          severity = AlertSeverity.CRITICAL,
          title = "Contenido elevado de azúcares / glucémico",
          detail = "Carga alta de azúcares simples estimada (~${meal.carbsGrams.toInt()} g carbohidratos totales).",
        )
      )
    } else if (profile.alertDiabetesSugar && meal.sugarsLevel == NutrientLevel.MODERATE && meal.carbsGrams >= 45.0) {
      alerts.add(
        HealthAlert(
          category = AlertCategory.DIABETES_SUGAR,
          severity = AlertSeverity.WARNING,
          title = "Carga glucémica relevante (~${meal.carbsGrams.toInt()} g HC)",
          detail = "Ración rica en carbohidratos; tenlo en cuenta en tu control glucémico.",
        )
      )
    }

    if (profile.alertHypertensionSalt && meal.saltLevel == NutrientLevel.HIGH) {
      alerts.add(
        HealthAlert(
          category = AlertCategory.HYPERTENSION_SALT,
          severity = AlertSeverity.CRITICAL,
          title = "Plato probablemente alto en sal",
          detail = "Por las salsas, embutidos o preparación, puede aportar sodio elevado para hipertensos.",
        )
      )
    }

    if (profile.alertUnhealthyQuality && (meal.isUltraprocessedOrUnhealthy || meal.qualityScore < 42)) {
      alerts.add(
        HealthAlert(
          category = AlertCategory.UNHEALTHY_QUALITY,
          severity = if (meal.qualityScore < 38) AlertSeverity.CRITICAL else AlertSeverity.WARNING,
          title = "Plato potencialmente poco saludable",
          detail = meal.qualityVerdict.ifBlank { "Alta densidad calórica o ingredientes ultraprocesados." },
        )
      )
    }

    if (profile.alertLactose && meal.containsLactoseLikely) {
      alerts.add(
        HealthAlert(
          category = AlertCategory.LACTOSE,
          severity = AlertSeverity.CRITICAL,
          title = "Posible presencia de lácteos / lactosa",
          detail = "Se aprecian queso, nata, mantequilla o derivados lácteos en el plato.",
        )
      )
    }

    if (profile.alertNuts && meal.containsNutsLikely) {
      alerts.add(
        HealthAlert(
          category = AlertCategory.NUTS_ALLERGY,
          severity = AlertSeverity.CRITICAL,
          title = "Posibles frutos secos en el plato",
          detail = "Se identifican o suelen emplearse frutos secos en esta preparación.",
        )
      )
    }

    return alerts.sortedBy { it.severity.ordinal }
  }

  private fun containsAnyWord(text: String, keywords: List<String>): Boolean {
    if (text.isBlank()) return false
    return keywords.any { kw ->
      val regex = Regex("(^|[^\\p{L}])${Regex.escape(kw)}([^\\p{L}]|$)")
      regex.containsMatchIn(text)
    }
  }
}
