package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ProductResponseDto(
  val code: String? = null,
  val status: Int = 0,
  @Json(name = "status_verbose") val statusVerbose: String? = null,
  val product: ProductDto? = null,
)

@JsonClass(generateAdapter = true)
data class SearchResponseDto(
  val count: Int = 0,
  val products: List<ProductDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ProductDto(
  val code: String? = null,
  @Json(name = "product_name") val productName: String? = null,
  @Json(name = "product_name_es") val productNameEs: String? = null,
  val brands: String? = null,
  val quantity: String? = null,
  @Json(name = "image_front_url") val imageFrontUrl: String? = null,
  @Json(name = "image_front_small_url") val imageFrontSmallUrl: String? = null,
  @Json(name = "nutriscore_grade") val nutriscoreGrade: String? = null,
  @Json(name = "nova_group") val novaGroup: Int? = null,
  @Json(name = "ecoscore_grade") val ecoscoreGrade: String? = null,
  @Json(name = "ingredients_text") val ingredientsText: String? = null,
  @Json(name = "ingredients_text_es") val ingredientsTextEs: String? = null,
  @Json(name = "additives_tags") val additivesTags: List<String>? = null,
  @Json(name = "allergens_tags") val allergensTags: List<String>? = null,
  @Json(name = "traces_tags") val tracesTags: List<String>? = null,
  @Json(name = "ingredients_analysis_tags") val ingredientsAnalysisTags: List<String>? = null,
  @Json(name = "labels_tags") val labelsTags: List<String>? = null,
  @Json(name = "categories_tags") val categoriesTags: List<String>? = null,
  @Json(name = "nutrient_levels") val nutrientLevels: NutrientLevelsDto? = null,
  val nutriments: NutrimentsDto? = null,
)

@JsonClass(generateAdapter = true)
data class NutrientLevelsDto(
  val fat: String? = null,
  @Json(name = "saturated-fat") val saturatedFat: String? = null,
  val sugars: String? = null,
  val salt: String? = null,
)

@JsonClass(generateAdapter = true)
data class NutrimentsDto(
  @Json(name = "energy-kcal_100g") val energyKcal100g: Double? = null,
  @Json(name = "carbohydrates_100g") val carbohydrates100g: Double? = null,
  @Json(name = "sugars_100g") val sugars100g: Double? = null,
  @Json(name = "fat_100g") val fat100g: Double? = null,
  @Json(name = "saturated-fat_100g") val saturatedFat100g: Double? = null,
  @Json(name = "salt_100g") val salt100g: Double? = null,
  @Json(name = "fiber_100g") val fiber100g: Double? = null,
  @Json(name = "proteins_100g") val proteins100g: Double? = null,
)
