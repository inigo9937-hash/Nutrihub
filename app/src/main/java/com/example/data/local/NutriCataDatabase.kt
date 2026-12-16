package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.Flow

class StringListConverters {
  private val separator = "|||"

  @TypeConverter
  fun fromList(list: List<String>): String =
    list.joinToString(separator) { it.replace(separator, " ") }

  @TypeConverter
  fun toList(value: String): List<String> =
    if (value.isBlank()) emptyList() else value.split(separator).filter { it.isNotBlank() }
}

@Dao
interface FoodDao {
  @Query("SELECT * FROM food_products ORDER BY scannedAt DESC")
  fun observeAllProducts(): Flow<List<FoodProductEntity>>

  @Query("SELECT * FROM food_products WHERE barcode = :barcode LIMIT 1")
  suspend fun getProductByBarcode(barcode: String): FoodProductEntity?

  @Query("SELECT * FROM food_products WHERE barcode IN (:barcodes)")
  suspend fun getProductsByBarcodes(barcodes: List<String>): List<FoodProductEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProduct(product: FoodProductEntity)

  @Query("DELETE FROM food_products WHERE barcode = :barcode")
  suspend fun deleteProduct(barcode: String)

  @Query("SELECT * FROM saved_comparisons ORDER BY createdAt DESC")
  fun observeSavedComparisons(): Flow<List<SavedComparisonEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSavedComparison(comparison: SavedComparisonEntity)

  @Query("DELETE FROM saved_comparisons WHERE id = :id")
  suspend fun deleteSavedComparison(id: Long)
}

@Database(
  entities = [FoodProductEntity::class, SavedComparisonEntity::class],
  version = 4,
  exportSchema = false,
)
@TypeConverters(StringListConverters::class)
abstract class NutriCataDatabase : RoomDatabase() {
  abstract fun foodDao(): FoodDao

  companion object {
    @Volatile private var instance: NutriCataDatabase? = null

    fun getInstance(context: Context): NutriCataDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                NutriCataDatabase::class.java,
                "nutricata.db",
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { instance = it }
        }
  }
}
