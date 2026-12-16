package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.Normalizer

enum class SupermarketSection(val labelEs: String) {
  FRUITS_VEGETABLES("Fruta y Verdura"),
  MEAT_FISH("Carnes y Pescado"),
  DAIRY_EGGS("Lácteos y Huevos"),
  BAKERY_GRAINS("Panadería y Cereales"),
  PANTRY("Despensa y Conservas"),
  DRINKS("Bebidas"),
  FROZEN("Congelados"),
  OTHER("Otros"),
  ;

  companion object {
    fun inferFromProduct(product: FoodProduct): SupermarketSection {
      val hay = "${product.name} ${product.brand} ${product.ingredientsText}".lowercase()
      return when {
        listOf("leche", "yogur", "queso", "mantequilla", "huevo", "kéfir", "kefir", "nata").any { it in hay } ->
          DAIRY_EGGS
        listOf("agua", "zumo", "refresco", "bebida", "cerveza", "café", "cafe", "té", "te ", "vino").any { it in hay } ->
          DRINKS
        listOf("pan", "galleta", "cereal", "avena", "tostada", "boller", "harina").any { it in hay } ->
          BAKERY_GRAINS
        listOf("pollo", "pavo", "ternera", "cerdo", "salmón", "salmon", "atún", "atun", "merluza", "jamón", "jamon").any { it in hay } ->
          MEAT_FISH
        listOf("manzana", "plátano", "platano", "tomate", "lechuga", "ensalada", "fruta", "verdura", "aguacate", "patata").any { it in hay } ->
          FRUITS_VEGETABLES
        listOf("helado", "congelad", "pizza").any { it in hay } ->
          FROZEN
        else -> PANTRY
      }
    }
  }
}

@Keep
@IgnoreExtraProperties
data class ShoppingItem(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val category: String = SupermarketSection.PANTRY.labelEs,
  val quantity: Long = 1L,
  val unitLabel: String = "ud",
  val unitPriceEur: Double = 0.0,
  val purchased: Boolean = false,
  val barcode: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  @get:Exclude
  val lineTotalEur: Double
    get() = (unitPriceEur.coerceAtLeast(0.0) * quantity.coerceAtLeast(1L))
}

@Keep
@IgnoreExtraProperties
data class ShoppingConfig(
  @DocumentId val id: String = "",
  val userId: String = "",
  val budgetEur: Double = 0.0,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PriceHistoryEntry(
  @DocumentId val id: String = "",
  val userId: String = "",
  val normalizedKey: String = "",
  val displayName: String = "",
  val category: String = SupermarketSection.PANTRY.labelEs,
  val lastPriceEur: Double = 0.0,
  val storeName: String = "",
  val barcode: String = "",
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class NewShoppingItemDraft(
  val name: String,
  val category: String,
  val quantity: Long = 1L,
  val unitLabel: String = "ud",
  val estimatedUnitPriceEur: Double = 0.0,
  val barcode: String = "",
)

fun normalizePriceKey(name: String, barcode: String = ""): String {
  val cleanCode = barcode.trim().replace(Regex("[^a-zA-Z0-9_-]"), "")
  if (cleanCode.length >= 6) return "ean_${cleanCode.take(40)}"
  val ascii =
    Normalizer.normalize(name.trim().lowercase(), Normalizer.Form.NFD)
      .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
  val slug =
    ascii
      .replace(Regex("[^a-z0-9]+"), "_")
      .trim('_')
      .take(100)
  return slug.ifEmpty { "item_generic" }
}
