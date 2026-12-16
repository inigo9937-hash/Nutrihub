package com.example.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
  CREATE,
  UPDATE,
  DELETE,
  LIST,
  GET,
  WRITE,
}

fun handleFirestoreError(
  error: Throwable,
  operation: OperationType,
  path: String,
  auth: FirebaseAuth,
) {
  val rootError =
    generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
      ?: generateSequence(error) { it.cause }.firstOrNull { it !is CancellationException }
      ?: error
  val user = auth.currentUser
  val providers = JSONArray().apply {
    user?.providerData?.forEach { info ->
      put(
        JSONObject().apply {
          put("providerId", info.providerId)
          put("displayName", info.displayName ?: JSONObject.NULL)
          put("email", info.email ?: JSONObject.NULL)
          put("photoUrl", info.photoUrl?.toString() ?: JSONObject.NULL)
        }
      )
    }
  }
  val payload = JSONObject().apply {
    put("error", rootError.message ?: rootError.javaClass.simpleName)
    put("operationType", operation.name.lowercase())
    put("path", path)
    put(
      "authInfo",
      JSONObject().apply {
        put("userId", user?.uid ?: JSONObject.NULL)
        put("email", user?.email ?: JSONObject.NULL)
        put("emailVerified", user?.isEmailVerified ?: false)
        put("isAnonymous", user?.isAnonymous ?: false)
        put("tenantId", user?.tenantId ?: JSONObject.NULL)
        put("providerInfo", providers)
      },
    )
  }
  Log.e("FirestoreError", payload.toString())
}
