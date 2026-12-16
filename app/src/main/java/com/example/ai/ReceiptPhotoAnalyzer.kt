package com.example.ai

import android.graphics.Bitmap
import android.util.Log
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

private const val TAG = "ReceiptPhotoAnalyzer"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 38_000L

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

data class ReceiptLineItem(
  val name: String,
  val category: String,
  val quantity: Long,
  val unitPriceEur: Double,
  val lineTotalEur: Double,
)

data class ReceiptAnalysisResult(
  val isReceiptPhoto: Boolean,
  val storeName: String,
  val receiptTotalEur: Double,
  val items: List<ReceiptLineItem>,
)

class ReceiptPhotoAnalyzer {

  private val validCategories = SupermarketSection.entries.map { it.labelEs }

  private val receiptSchema =
    Schema.obj(
      properties =
        mapOf(
          "isReceiptPhoto" to Schema.boolean(description = "True if the image shows a supermarket or grocery receipt"),
          "storeName" to Schema.string(description = "Supermarket or store name printed on the receipt, or empty"),
          "receiptTotalEur" to Schema.double(description = "Total amount paid in EUR shown at the bottom of the receipt"),
          "items" to
            Schema.array(
              description = "Purchased grocery items extracted from the receipt",
              items =
                Schema.obj(
                  properties =
                    mapOf(
                      "name" to Schema.string(description = "Clean readable Spanish product name expanded from abbreviations if obvious"),
                      "category" to Schema.enumeration(validCategories),
                      "quantity" to Schema.integer(description = "Quantity purchased >= 1"),
                      "unitPriceEur" to Schema.double(description = "Unit price in EUR >= 0"),
                      "lineTotalEur" to Schema.double(description = "Total line amount in EUR >= 0"),
                    ),
                ),
            ),
        ),
    )

  private val systemPrompt =
    content {
      text(
        "Eres un especialista en lectura de tickets de supermercado en España. " +
          "Extrae de forma fiel el nombre de la tienda, el importe total pagado y cada línea de producto con su cantidad, precio unitario y total en euros. " +
          "Convierte abreviaturas evidentes de ticket a un nombre claro en español (por ejemplo 'L. SEMI 1L' -> 'Leche semidesnatada 1L', 'TOMATE PERA' -> 'Tomate pera'). " +
          "Ignora líneas que no sean productos comprados (IVA, tarjetas, descuentos globales, número de caja). Si no es un ticket de compra, marca isReceiptPhoto=false."
      )
    }

  private fun receiptConfig(level: ThinkingLevel) =
    generationConfig {
      responseMimeType = "application/json"
      responseSchema = receiptSchema
      maxOutputTokens = 4096
      thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

  private val primaryModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-4-hydrogen",
      generationConfig = receiptConfig(ThinkingLevel.LOW),
      systemInstruction = systemPrompt,
    )
  }

  private val fallbackModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.5-flash-lite",
      generationConfig = receiptConfig(ThinkingLevel.MINIMAL),
      systemInstruction = systemPrompt,
    )
  }

  suspend fun analyzeReceipt(bitmap: Bitmap): ReceiptAnalysisResult {
    val prompt =
      content {
        image(bitmap)
        text(
          "Lee este ticket de supermercado y extrae tienda, total y lista de artículos con cantidad, precio unitario y subtotal en euros."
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
      throw IllegalStateException("No se obtuvo respuesta al leer el ticket.")
    }

    val json = JSONObject(jsonString)
    val isReceipt = json.optBoolean("isReceiptPhoto", true)
    val storeName = json.optString("storeName", "").trim().take(80)
    val rawItems = json.optJSONArray("items")
    val parsedItems = mutableListOf<ReceiptLineItem>()

    if (rawItems != null) {
      for (i in 0 until rawItems.length()) {
        val obj = rawItems.optJSONObject(i) ?: continue
        val name = obj.optString("name", "").trim().take(120)
        if (name.isEmpty()) continue
        val rawCat = obj.optString("category", SupermarketSection.PANTRY.labelEs)
        val category = if (rawCat in validCategories) rawCat else SupermarketSection.PANTRY.labelEs
        val qty = obj.optLong("quantity", 1L).coerceIn(1L, 99L)
        val lineTotal = obj.optDouble("lineTotalEur", 0.0).coerceIn(0.0, 10000.0)
        val unitPriceRaw = obj.optDouble("unitPriceEur", 0.0).coerceIn(0.0, 10000.0)
        val unitPrice =
          when {
            unitPriceRaw > 0.0 -> unitPriceRaw
            lineTotal > 0.0 -> (lineTotal / qty)
            else -> 0.0
          }
        val finalLine = if (lineTotal > 0.0) lineTotal else unitPrice * qty

        parsedItems +=
          ReceiptLineItem(
            name = name,
            category = category,
            quantity = qty,
            unitPriceEur = unitPrice,
            lineTotalEur = finalLine,
          )
      }
    }

    val computedSum = parsedItems.sumOf { it.lineTotalEur }
    val declaredTotal = json.optDouble("receiptTotalEur", computedSum).coerceAtLeast(0.0)

    return ReceiptAnalysisResult(
      isReceiptPhoto = isReceipt,
      storeName = storeName,
      receiptTotalEur = if (declaredTotal > 0.0) declaredTotal else computedSum,
      items = parsedItems,
    )
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val msg = e.message.orEmpty().lowercase()
      if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
      return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
    }
    return false
  }

  private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary receipt model timed out; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(TAG, "Primary receipt model transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
  }
}
