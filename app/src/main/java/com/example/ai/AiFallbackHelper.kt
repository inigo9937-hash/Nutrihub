package com.example.ai

import android.util.Log
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

internal object AiFallbackHelper {
  private val transientHttpRegex = Regex("\\b(?:429|503|504)\\b")
  private val nonTransientHttpRegex = Regex("\\b(?:400|401|403)\\b")
  private val transientPhrases =
    listOf(
      "unavailable",
      "overloaded",
      "high demand",
      "resource exhausted",
      "resource_exhausted",
      "quota",
      "rate limit",
      "too many requests",
      "deadline exceeded",
    )

  fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val msg = e.message.orEmpty().lowercase()
      if ("app check" in msg || nonTransientHttpRegex.containsMatchIn(msg)) return false
      return transientHttpRegex.containsMatchIn(msg) || transientPhrases.any { it in msg }
    }
    return false
  }

  suspend fun <T> runWithFallback(
    tag: String,
    primaryModel: GenerativeModel,
    fallbackModel: GenerativeModel,
    primaryTimeoutMs: Long = 25_000L,
    fallbackTimeoutMs: Long = 35_000L,
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(primaryTimeoutMs) { block(primaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(tag, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(tag, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(fallbackTimeoutMs) { block(fallbackModel) }
  }

  fun sanitizeJsonPayload(raw: String): String {
    var trimmed = raw.trim()
    if (trimmed.startsWith("```")) {
      trimmed = trimmed.substringAfter('\n', trimmed)
      if (trimmed.endsWith("```")) {
        trimmed = trimmed.removeSuffix("```")
      }
    }
    return trimmed.trim()
  }
}
