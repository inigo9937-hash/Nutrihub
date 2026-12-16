package com.example.ui.auth

import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "GoogleSignInHelper"

tailrec fun Context?.findActivity(): ComponentActivity? =
  when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
    trySend(firebaseAuth.currentUser)
  }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

suspend fun attemptAutoSignIn(context: Context, auth: FirebaseAuth): Boolean {
  val activity = context.findActivity() ?: return false
  return try {
    val serverClientId = context.getString(R.string.default_web_client_id)
    val credentialManager = CredentialManager.create(activity)
    val googleIdOption =
      GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(serverClientId)
        .setAutoSelectEnabled(true)
        .build()
    val request =
      GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    val result = credentialManager.getCredential(activity, request)
    val credential = result.credential
    if (credential is CustomCredential &&
      credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
      val googleIdCredential = GoogleIdTokenCredential.createFrom(credential.data)
      auth.signInWithCredential(
        GoogleAuthProvider.getCredential(googleIdCredential.idToken, null)
      ).await()
      true
    } else {
      false
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: GetCredentialException) {
    Log.d(TAG, "Silent auto sign-in unavailable: ${e.type}")
    false
  } catch (e: Exception) {
    Log.w(TAG, "Silent auto sign-in failed", e)
    false
  }
}

suspend fun onGoogleSignInClicked(
  context: Context,
  auth: FirebaseAuth,
  onError: (String) -> Unit,
) {
  val activity = context.findActivity()
  if (activity == null) {
    onError("No se pudo obtener la ventana activa para iniciar sesión.")
    return
  }
  try {
    val serverClientId = context.getString(R.string.default_web_client_id)
    val credentialManager = CredentialManager.create(activity)
    val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
    val request =
      GetCredentialRequest.Builder()
        .addCredentialOption(signInWithGoogleOption)
        .build()
    val result = credentialManager.getCredential(activity, request)
    val credential = result.credential
    if (credential is CustomCredential &&
      credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
      val googleIdCredential = GoogleIdTokenCredential.createFrom(credential.data)
      auth.signInWithCredential(
        GoogleAuthProvider.getCredential(googleIdCredential.idToken, null)
      ).await()
    } else {
      onError("Tipo de credencial inesperado al iniciar sesión con Google.")
    }
  } catch (e: GetCredentialCancellationException) {
    Log.w(TAG, "Google sign-in cancelled by user", e)
  } catch (e: NoCredentialException) {
    Log.e(TAG, "No Google credentials found on device", e)
    onError("No hay ninguna cuenta de Google configurada en este dispositivo.")
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    Log.e(TAG, "Google sign-in failed", e)
    onError("No se pudo iniciar sesión con Google: ${e.localizedMessage ?: "error inesperado"}")
  }
}

suspend fun signOutUser(context: Context, auth: FirebaseAuth) {
  withContext(NonCancellable) {
    try {
      val credentialManager = CredentialManager.create(context.applicationContext)
      credentialManager.clearCredentialState(ClearCredentialStateRequest())
    } catch (e: Exception) {
      Log.w(TAG, "Failed to clear credential state on sign-out", e)
    } finally {
      auth.signOut()
    }
  }
}

@Composable
fun GoogleSignInButton(
  auth: FirebaseAuth,
  onError: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var isLoading by remember { mutableStateOf(false) }

  Button(
    onClick = {
      if (isLoading) return@Button
      isLoading = true
      scope.launch {
        try {
          onGoogleSignInClicked(context, auth, onError)
        } finally {
          isLoading = false
        }
      }
    },
    enabled = !isLoading,
    modifier = modifier
      .fillMaxWidth()
      .height(52.dp)
      .testTag("google_signin_button"),
  ) {
    if (isLoading) {
      CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        strokeWidth = 2.dp,
        color = MaterialTheme.colorScheme.onPrimary,
      )
      Spacer(Modifier.width(10.dp))
      Text("Conectando…")
    } else {
      Icon(Icons.Outlined.AccountCircle, contentDescription = null)
      Spacer(Modifier.width(8.dp))
      Text(stringResource(R.string.shopping_google_signin))
    }
  }
}
