package com.example.ai

import android.util.Log
import com.example.data.local.HealthAlertProfile
import com.example.domain.model.NewShoppingItemDraft
import com.example.domain.model.SupermarketSection
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ShoppingListAiAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES =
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

data class AiShoppingSuggestion(
  val summary: String,
  val estimatedTotalEur: Double,
  val items: List<NewShoppingItemDraft>,
)

class ShoppingListAiAssistant {

  private val validCategories = SupermarketSection.entries.map { it.labelEs }

  private val suggestionSchema =
    Schema.obj(
      properties =
        mapOf(
          "summary" to
            Schema.string(
              description = "Brief helpful Spanish summary of the suggested shopping list"
            ),
          "items" to
            Schema.array(
              description = "List of supermarket items in Spanish",
              items =
                Schema.obj(
                  properties =
                    mapOf(
                      "name" to Schema.string(description = "Specific Spanish supermarket item name"),
                      "category" to Schema.enumeration(validCategories),
                      "quantity" to Schema.integer(description = "Whole number quantity >= 1"),
                      "unitLabel" to Schema.string(description = "Short unit label: ud, kg, L, pack, bandeja"),
                      "estimatedUnitPriceEur" to
                        Schema.double(
                          description = "Realistic approximate reference price per unit in Spain in EUR"
                        ),
                    ),
                ),
            ),
        ),
    )

  private val systemPrompt =
    content {
      text(
        "Eres un asistente práctico para preparar la lista de la compra de supermercado en España. " +
          "Genera listas realistas, equilibradas y priorizando alimentos frescos o poco procesados. " +
          "Incluye precios orientativos realistas en euros (indicando claramente que son estimaciones de referencia). " +
          "Respeta estrictamente las restricciones de salud del usuario cuando se indiquen."
      )
    }

  private fun listConfig(level: ThinkingLevel) =
    generationConfig {
      responseMimeType = "application/json"
      responseSchema = suggestionSchema
      maxOutputTokens = 4096
      thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

  private val primaryModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-4-hydrogen",
      generationConfig = listConfig(ThinkingLevel.LOW),
      systemInstruction = systemPrompt,
    )
  }

  private val fallbackModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.5-flash-lite",
      generationConfig = listConfig(ThinkingLevel.MINIMAL),
      systemInstruction = systemPrompt,
    )
  }

  suspend fun suggestShoppingList(
    userPrompt: String,
    profile: HealthAlertProfile,
  ): AiShoppingSuggestion {
    val cleanPrompt = userPrompt.trim()
    require(cleanPrompt.isNotEmpty()) { "Describe qué compra o menú quieres preparar." }

    val constraints = buildList {
      if (profile.alertCeliacGluten) add("sin gluten (apto celíacos)")
      if (profile.alertDiabetesSugar) add("bajo en azúcares añadidos")
      if (profile.alertHypertensionSalt) add("bajo en sal / sodio")
      if (profile.alertUnhealthyQuality) add("evitar ultraprocesados")
      if (profile.alertLactose) add("sin lactosa")
      if (profile.alertNuts) add("sin frutos secos ni cacahuetes")
    }
    val dietaryNote =
      if (constraints.isEmpty()) "Sin restricciones médicas específicas activadas."
      else "Restricciones activas del perfil de salud: ${constraints.joinToString(", ")}."

    val prompt =
      content {
        text(
          "Prepara una lista de la compra en español para esta petición: \"$cleanPrompt\".\n" +
            "$dietaryNote\n" +
            "Devuelve entre 5 y 16 artículos concretos con su categoría, cantidad entera, unidad y precio unitario orientativo en euros."
        )
      }

    val jsonString =
      runWithFallback { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            buffer.append(delta)
          }
        }
        buffer.toString()
      }

    if (jsonString.isBlank()) {
      throw IllegalStateException("El asistente no pudo generar sugerencias en este momento.")
    }

    val json = JSONObject(jsonString)
    val summary = json.optString("summary", "Lista sugerida según tu petición")
    val itemsArray = json.optJSONArray("items")
    val drafts = mutableListOf<NewShoppingItemDraft>()
    if (itemsArray != null) {
      for (i in 0 until itemsArray.length()) {
        val obj = itemsArray.optJSONObject(i) ?: continue
        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) continue
        val rawCategory = obj.optString("category", SupermarketSection.PANTRY.labelEs)
        val category =
          if (rawCategory in validCategories) rawCategory else SupermarketSection.PANTRY.labelEs
        val qty = obj.optLong("quantity", 1L).coerceIn(1L, 99L)
        val unitLabel = obj.optString("unitLabel", "ud").trim().ifEmpty { "ud" }.take(20)
        val unitPrice = obj.optDouble("estimatedUnitPriceEur", 0.0).coerceIn(0.0, 500.0)
        drafts +=
          NewShoppingItemDraft(
            name = name.take(120),
            category = category,
            quantity = qty,
            unitLabel = unitLabel,
            estimatedUnitPriceEur = unitPrice,
          )
      }
    }

    val estimatedTotal = drafts.sumOf { it.estimatedUnitPriceEur * it.quantity }
    return AiShoppingSuggestion(
      summary = summary,
      estimatedTotalEur = estimatedTotal,
      items = drafts,
    )
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val msg = e.message.orEmpty().lowercase()
      if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
      return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
        TRANSIENT_PHRASES.any { it in msg }
    }
    return false
  }

  private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
  }
}
