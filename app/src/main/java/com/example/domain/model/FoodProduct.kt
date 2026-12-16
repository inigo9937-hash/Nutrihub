package com.example.domain.model

enum class NutriScoreGrade(val code: String, val labelEs: String, val qualitySummaryEs: String) {
  A("A", "Nutri-Score A", "Calidad nutricional óptima"),
  B("B", "Nutri-Score B", "Buena calidad nutricional"),
  C("C", "Nutri-Score C", "Calidad nutricional media"),
  D("D", "Nutri-Score D", "Calidad nutricional baja"),
  E("E", "Nutri-Score E", "Calidad nutricional muy baja"),
  UNKNOWN("?", "Sin Nutri-Score", "Perfil nutricional no clasificado");

  companion object {
    fun fromRaw(raw: String?): NutriScoreGrade =
      when (raw?.trim()?.lowercase()) {
        "a" -> A
        "b" -> B
        "c" -> C
        "d" -> D
        "e" -> E
        else -> UNKNOWN
      }
  }
}

enum class NovaGroup(
  val level: Int?,
  val badgeLabel: String,
  val titleEs: String,
  val descriptionEs: String,
) {
  NOVA_1(1, "NOVA 1", "Mínimamente procesado", "Alimento natural o con procesamiento mínimo sin añadidos industriales."),
  NOVA_2(2, "NOVA 2", "Ingrediente culinario", "Aceite, sal, azúcar o harina extraídos de alimentos naturales."),
  NOVA_3(3, "NOVA 3", "Alimento procesado", "Producto elaborado con pocos ingredientes y conservación tradicional."),
  NOVA_4(4, "NOVA 4", "Ultraprocesado", "Formulación industrial con aditivos cosméticos o ingredientes refinados."),
  UNKNOWN(null, "NOVA ?", "Sin grupo NOVA", "Grado de procesamiento no determinado.");

  companion object {
    fun fromRaw(raw: Int?): NovaGroup =
      when (raw) {
        1 -> NOVA_1
        2 -> NOVA_2
        3 -> NOVA_3
        4 -> NOVA_4
        else -> UNKNOWN
      }
  }
}

enum class EcoScoreGrade(val code: String, val labelEs: String) {
  A("A", "Impacto muy bajo"),
  B("B", "Impacto bajo"),
  C("C", "Impacto moderado"),
  D("D", "Impacto alto"),
  E("E", "Impacto muy alto"),
  UNKNOWN("?", "Sin Eco-Score");

  companion object {
    fun fromRaw(raw: String?): EcoScoreGrade =
      when (raw?.trim()?.lowercase()) {
        "a", "a-plus" -> A
        "b" -> B
        "c" -> C
        "d" -> D
        "e" -> E
        else -> UNKNOWN
      }
  }
}

enum class NutrientLevel(val labelEs: String) {
  LOW("Bajo"),
  MODERATE("Moderado"),
  HIGH("Alto"),
  UNKNOWN("Sin dato");

  companion object {
    fun fromRaw(raw: String?): NutrientLevel =
      when (raw?.trim()?.lowercase()) {
        "low" -> LOW
        "moderate" -> MODERATE
        "high" -> HIGH
        else -> UNKNOWN
      }
  }
}

enum class PalmOilStatus(val labelEs: String) {
  FREE("Sin aceite de palma"),
  PRESENT("Contiene aceite de palma"),
  MAY_CONTAIN("Puede contener palma"),
  UNKNOWN("Sin confirmar");
}

data class FoodProduct(
  val barcode: String,
  val name: String,
  val brand: String,
  val quantity: String,
  val imageUrl: String?,
  val nutriscore: NutriScoreGrade,
  val novaGroup: NovaGroup,
  val ecoscore: EcoScoreGrade,
  val ingredientsText: String,
  val additives: List<String>,
  val allergens: List<String>,
  val traces: List<String>,
  val palmOilStatus: PalmOilStatus,
  val isVegan: Boolean?,
  val isVegetarian: Boolean?,
  val isOrganic: Boolean,
  val isGlutenFree: Boolean,
  val fatLevel: NutrientLevel,
  val saturatedFatLevel: NutrientLevel,
  val sugarsLevel: NutrientLevel,
  val saltLevel: NutrientLevel,
  val energyKcal100g: Double?,
  val sugars100g: Double?,
  val saturatedFat100g: Double?,
  val salt100g: Double?,
  val fiber100g: Double?,
  val proteins100g: Double?,
  val scannedAt: Long,
  val categoriesTags: List<String> = emptyList(),
  val carbs100g: Double? = null,
  val fat100g: Double? = null,
)

enum class QualityTier(val labelEs: String) {
  EXCELLENT("Excelente elección"),
  GOOD("Buena calidad"),
  MODERATE("Consumo moderado"),
  POOR("Mejor ocasional"),
}

data class QualitativeEvaluation(
  val product: FoodProduct,
  val qualityScore: Int,
  val tier: QualityTier,
  val flaggedAdditives: List<String>,
  val strengths: List<String>,
  val watchOuts: List<String>,
  val headlineVerdict: String,
)

data class ComparisonCriterion(
  val title: String,
  val valuesByBarcode: Map<String, String>,
  val winningBarcodes: Set<String>,
  val note: String? = null,
)

data class ComparisonResult(
  val evaluations: List<QualitativeEvaluation>,
  val winnerBarcode: String?,
  val isTie: Boolean,
  val verdictTitle: String,
  val verdictSummary: String,
  val criteria: List<ComparisonCriterion>,
)

data class SavedComparison(
  val id: Long,
  val title: String,
  val barcodes: List<String>,
  val winnerBarcode: String?,
  val summary: String,
  val createdAt: Long,
)
