package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "food_products")
data class FoodProductEntity(
  @PrimaryKey val barcode: String,
  val name: String,
  val brand: String,
  val quantity: String,
  val imageUrl: String?,
  val nutriscoreGrade: String,
  val novaGroup: Int?,
  val ecoscoreGrade: String,
  val ingredientsText: String,
  val additivesTags: List<String>,
  val allergensTags: List<String>,
  val tracesTags: List<String>,
  val ingredientsAnalysisTags: List<String>,
  val labelsTags: List<String>,
  val isGlutenFree: Boolean,
  val fatLevel: String,
  val saturatedFatLevel: String,
  val sugarsLevel: String,
  val saltLevel: String,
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

@Entity(tableName = "saved_comparisons")
data class SavedComparisonEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val barcodes: List<String>,
  val winnerBarcode: String?,
  val summary: String,
  val createdAt: Long = System.currentTimeMillis(),
)
