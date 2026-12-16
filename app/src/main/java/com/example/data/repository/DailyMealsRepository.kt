package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.domain.model.DailyMealEntry
import com.example.domain.model.NewDailyMealDraft
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class DailyMealsRepository(
  context: Context,
  private val auth: FirebaseAuth = Firebase.auth,
) {

  private val db: FirebaseFirestore =
    FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))

  private fun mealsCollection(userId: String) =
    db.collection("users").document(userId).collection("daily_meals")

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Inicia sesión con Google para guardar tu resumen diario.")

  fun observeMealsForDate(userId: String, dateKey: String): Flow<Result<List<DailyMealEntry>>> {
    val path = "users/$userId/daily_meals"
    return mealsCollection(userId)
      .whereEqualTo("dateKey", dateKey)
      .snapshots(MetadataChanges.EXCLUDE)
      .map { snapshot ->
        val entries =
          snapshot.documents.mapNotNull { doc ->
            doc.toObject(
              DailyMealEntry::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          }.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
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

  suspend fun addMealEntry(draft: NewDailyMealDraft): Result<Unit> {
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val cleanTitle = draft.title.trim().take(120)
    if (cleanTitle.isEmpty()) {
      return Result.failure(IllegalArgumentException("El nombre del plato no puede quedar vacío."))
    }
    val docRef = mealsCollection(uid).document()
    val payload =
      hashMapOf<String, Any>(
        "userId" to uid,
        "dateKey" to draft.dateKey,
        "mealType" to draft.mealType.trim().ifEmpty { "Comida" }.take(30),
        "title" to cleanTitle,
        "source" to if (draft.source == "barcode") "barcode" else "photo",
        "caloriesKcal" to draft.caloriesKcal.coerceIn(0, 15000),
        "proteinGrams" to draft.proteinGrams.coerceIn(0.0, 1000.0),
        "carbsGrams" to draft.carbsGrams.coerceIn(0.0, 1000.0),
        "fatGrams" to draft.fatGrams.coerceIn(0.0, 1000.0),
        "highSugar" to draft.highSugar,
        "highSalt" to draft.highSalt,
        "ultraprocessed" to draft.ultraprocessed,
        "createdAt" to FieldValue.serverTimestamp(),
      )
    return try {
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "users/$uid/daily_meals/${docRef.id}", auth)
      Result.failure(e)
    }
  }

  suspend fun deleteMealEntry(mealId: String): Result<Unit> {
    val cleanId = mealId.trim()
    if (cleanId.isEmpty()) {
      return Result.failure(IllegalArgumentException("ID de comida inválido."))
    }
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val path = "users/$uid/daily_meals/$cleanId"
    return try {
      mealsCollection(uid).document(cleanId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path, auth)
      Result.failure(e)
    }
  }
}
