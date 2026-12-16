package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.ai.ReceiptAnalysisResult
import com.example.ai.ReceiptLineItem
import com.example.domain.model.NewShoppingItemDraft
import com.example.domain.model.PriceHistoryEntry
import com.example.domain.model.ShoppingConfig
import com.example.domain.model.ShoppingItem
import com.example.domain.model.normalizePriceKey
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ShoppingListRepository(
  context: Context,
  private val auth: FirebaseAuth = Firebase.auth,
) {

  private val db: FirebaseFirestore =
    FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))

  private fun itemsCollection(userId: String) =
    db.collection("users").document(userId).collection("shopping_items")

  private fun configDocument(userId: String) =
    db.collection("users").document(userId).collection("shopping_config").document("trip")

  private fun priceHistoryCollection(userId: String) =
    db.collection("users").document(userId).collection("price_history")

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Inicia sesión con Google para guardar y sincronizar tu lista.")

  fun observeItems(userId: String): Flow<Result<List<ShoppingItem>>> {
    val path = "users/$userId/shopping_items"
    return itemsCollection(userId)
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .snapshots(MetadataChanges.EXCLUDE)
      .map { snapshot ->
        val list =
          snapshot.documents.mapNotNull { doc ->
            doc.toObject(
              ShoppingItem::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          }
        Result.success(list)
      }
      .catch { e ->
        val firestoreError =
          generateSequence(e) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && e is CancellationException) throw e
        val loggedError = firestoreError ?: e
        if (auth.currentUser?.uid == userId) {
          handleFirestoreError(loggedError, OperationType.LIST, path, auth)
        }
        emit(Result.failure(loggedError))
      }
  }

  fun observeBudgetConfig(userId: String): Flow<Result<ShoppingConfig?>> {
    val path = "users/$userId/shopping_config/trip"
    return configDocument(userId)
      .snapshots(MetadataChanges.EXCLUDE)
      .map { doc ->
        val config =
          if (doc.exists()) {
            doc.toObject(
              ShoppingConfig::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          } else {
            null
          }
        Result.success(config)
      }
      .catch { e ->
        val firestoreError =
          generateSequence(e) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && e is CancellationException) throw e
        val loggedError = firestoreError ?: e
        if (auth.currentUser?.uid == userId) {
          handleFirestoreError(loggedError, OperationType.GET, path, auth)
        }
        emit(Result.failure(loggedError))
      }
  }

  fun observePriceHistory(userId: String): Flow<Result<List<PriceHistoryEntry>>> {
    val path = "users/$userId/price_history"
    return priceHistoryCollection(userId)
      .orderBy("updatedAt", Query.Direction.DESCENDING)
      .snapshots(MetadataChanges.EXCLUDE)
      .map { snapshot ->
        val entries =
          snapshot.documents.mapNotNull { doc ->
            doc.toObject(
              PriceHistoryEntry::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          }
        Result.success(entries)
      }
      .catch { e ->
        val firestoreError =
          generateSequence(e) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && e is CancellationException) throw e
        val loggedError = firestoreError ?: e
        if (auth.currentUser?.uid == userId) {
          handleFirestoreError(loggedError, OperationType.LIST, path, auth)
        }
        emit(Result.failure(loggedError))
      }
  }

  suspend fun addItem(draft: NewShoppingItemDraft): Result<Unit> {
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val cleanName = draft.name.trim().take(120)
    if (cleanName.isEmpty()) {
      return Result.failure(IllegalArgumentException("Escribe el nombre del producto."))
    }
    val docRef = itemsCollection(uid).document()
    val payload =
      hashMapOf<String, Any>(
        "userId" to uid,
        "name" to cleanName,
        "category" to draft.category.trim().ifEmpty { "Despensa y Conservas" }.take(50),
        "quantity" to draft.quantity.coerceIn(1L, 999L),
        "unitLabel" to draft.unitLabel.trim().ifEmpty { "ud" }.take(30),
        "unitPriceEur" to draft.estimatedUnitPriceEur.coerceIn(0.0, 10000.0),
        "purchased" to false,
        "barcode" to draft.barcode.trim().take(40),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    return try {
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "users/$uid/shopping_items/${docRef.id}", auth)
      Result.failure(e)
    }
  }

  suspend fun addItemsBatch(drafts: List<NewShoppingItemDraft>): Result<Unit> {
    if (drafts.isEmpty()) return Result.success(Unit)
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    return try {
      val chunks = drafts.chunked(400)
      for (chunk in chunks) {
        val batch = db.batch()
        for (draft in chunk) {
          val cleanName = draft.name.trim().take(120)
          if (cleanName.isEmpty()) continue
          val docRef = itemsCollection(uid).document()
          val payload =
            hashMapOf<String, Any>(
              "userId" to uid,
              "name" to cleanName,
              "category" to draft.category.trim().ifEmpty { "Despensa y Conservas" }.take(50),
              "quantity" to draft.quantity.coerceIn(1L, 999L),
              "unitLabel" to draft.unitLabel.trim().ifEmpty { "ud" }.take(30),
              "unitPriceEur" to draft.estimatedUnitPriceEur.coerceIn(0.0, 10000.0),
              "purchased" to false,
              "barcode" to draft.barcode.trim().take(40),
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          batch.set(docRef, payload)
        }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "users/$uid/shopping_items", auth)
      Result.failure(e)
    }
  }

  suspend fun togglePurchasedAndPrice(
    itemId: String,
    purchased: Boolean,
    unitPriceEur: Double,
    quantity: Long,
  ): Result<Unit> {
    val cleanId = itemId.trim()
    if (cleanId.isEmpty()) return Result.failure(IllegalArgumentException("ID de producto inválido."))
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val path = "users/$uid/shopping_items/$cleanId"
    return try {
      itemsCollection(uid)
        .document(cleanId)
        .update(
          mapOf(
            "purchased" to purchased,
            "unitPriceEur" to unitPriceEur.coerceIn(0.0, 10000.0),
            "quantity" to quantity.coerceIn(1L, 999L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path, auth)
      Result.failure(e)
    }
  }

  suspend fun updateItemDetails(
    itemId: String,
    name: String,
    category: String,
    quantity: Long,
    unitLabel: String,
    unitPriceEur: Double,
  ): Result<Unit> {
    val cleanId = itemId.trim()
    if (cleanId.isEmpty()) return Result.failure(IllegalArgumentException("ID de producto inválido."))
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val cleanName = name.trim().take(120)
    if (cleanName.isEmpty()) {
      return Result.failure(IllegalArgumentException("El nombre no puede quedar vacío."))
    }
    val path = "users/$uid/shopping_items/$cleanId"
    return try {
      itemsCollection(uid)
        .document(cleanId)
        .update(
          mapOf(
            "name" to cleanName,
            "category" to category.trim().ifEmpty { "Despensa y Conservas" }.take(50),
            "quantity" to quantity.coerceIn(1L, 999L),
            "unitLabel" to unitLabel.trim().ifEmpty { "ud" }.take(30),
            "unitPriceEur" to unitPriceEur.coerceIn(0.0, 10000.0),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path, auth)
      Result.failure(e)
    }
  }

  suspend fun deleteItem(itemId: String): Result<Unit> {
    val cleanId = itemId.trim()
    if (cleanId.isEmpty()) return Result.failure(IllegalArgumentException("ID de producto inválido."))
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val path = "users/$uid/shopping_items/$cleanId"
    return try {
      itemsCollection(uid).document(cleanId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path, auth)
      Result.failure(e)
    }
  }

  suspend fun clearPurchased(purchasedItems: List<ShoppingItem>): Result<Unit> {
    val validItems = purchasedItems.filter { it.id.isNotBlank() }
    if (validItems.isEmpty()) return Result.success(Unit)
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    return try {
      for (chunk in validItems.chunked(400)) {
        val batch = db.batch()
        for (item in chunk) {
          batch.delete(itemsCollection(uid).document(item.id))
        }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "users/$uid/shopping_items", auth)
      Result.failure(e)
    }
  }

  suspend fun updateBudget(budgetEur: Double): Result<Unit> {
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val path = "users/$uid/shopping_config/trip"
    val cleanBudget = budgetEur.coerceIn(0.0, 50000.0)
    return try {
      val docRef = configDocument(uid)
      val snap = docRef.get().await()
      if (snap.exists()) {
        docRef.update(
          mapOf(
            "budgetEur" to cleanBudget,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.set(
          hashMapOf<String, Any>(
            "userId" to uid,
            "budgetEur" to cleanBudget,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path, auth)
      Result.failure(e)
    }
  }

  suspend fun applyReceiptToCart(
    receipt: ReceiptAnalysisResult,
    selectedItems: List<ReceiptLineItem>,
    existingItems: List<ShoppingItem>,
  ): Result<Int> {
    if (selectedItems.isEmpty()) return Result.success(0)
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val store = receipt.storeName.trim().take(80)

    return try {
      val usedExistingIds = mutableSetOf<String>()
      var opsCount = 0

      for (chunk in selectedItems.chunked(200)) {
        val batch = db.batch()
        var chunkWrites = 0

        for (line in chunk) {
          val cleanName = line.name.trim().take(120)
          if (cleanName.isEmpty()) continue
          val priceKey = normalizePriceKey(cleanName)

          // Try matching an existing item in the user's shopping list by normalized tokens
          val lineTokens = priceKey.split('_').filter { it.length >= 3 }.toSet()
          val matchedItem =
            existingItems.firstOrNull { candidate ->
              if (candidate.id.isBlank() || candidate.id in usedExistingIds) return@firstOrNull false
              val candKey = normalizePriceKey(candidate.name, candidate.barcode)
              val candTokens = candKey.split('_').filter { it.length >= 3 }.toSet()
              candKey == priceKey ||
                (lineTokens.isNotEmpty() && candTokens.isNotEmpty() && lineTokens.intersect(candTokens).isNotEmpty())
            }

          if (matchedItem != null) {
            usedExistingIds += matchedItem.id
            batch.update(
              itemsCollection(uid).document(matchedItem.id),
              mapOf(
                "purchased" to true,
                "unitPriceEur" to line.unitPriceEur.coerceIn(0.0, 10000.0),
                "quantity" to line.quantity.coerceIn(1L, 999L),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          } else {
            val newDoc = itemsCollection(uid).document()
            batch.set(
              newDoc,
              hashMapOf<String, Any>(
                "userId" to uid,
                "name" to cleanName,
                "category" to line.category.trim().ifEmpty { "Despensa y Conservas" }.take(50),
                "quantity" to line.quantity.coerceIn(1L, 999L),
                "unitLabel" to "ud",
                "unitPriceEur" to line.unitPriceEur.coerceIn(0.0, 10000.0),
                "purchased" to true,
                "barcode" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
          opsCount++
          chunkWrites++

          // Upsert last paid price into personal price_history (using normalizedKey as documentId)
          if (line.unitPriceEur > 0.0) {
            batch.set(
              priceHistoryCollection(uid).document(priceKey),
              hashMapOf<String, Any>(
                "userId" to uid,
                "normalizedKey" to priceKey,
                "displayName" to cleanName,
                "category" to line.category.trim().ifEmpty { "Despensa y Conservas" }.take(50),
                "lastPriceEur" to line.unitPriceEur.coerceIn(0.0, 10000.0),
                "storeName" to store,
                "barcode" to (matchedItem?.barcode ?: ""),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
            chunkWrites++
          }
        }

        if (chunkWrites > 0) {
          batch.commit().await()
        }
      }

      Result.success(opsCount)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "users/$uid/price_history", auth)
      Result.failure(e)
    }
  }

  suspend fun deletePriceHistoryEntry(priceId: String): Result<Unit> {
    val cleanId = priceId.trim()
    if (cleanId.isEmpty()) return Result.failure(IllegalArgumentException("ID de historial inválido."))
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val path = "users/$uid/price_history/$cleanId"
    return try {
      priceHistoryCollection(uid).document(cleanId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path, auth)
      Result.failure(e)
    }
  }
}
