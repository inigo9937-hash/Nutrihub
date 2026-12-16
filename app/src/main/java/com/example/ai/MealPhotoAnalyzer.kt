package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import com.example.domain.model.NutrientLevel
import com.example.domain.model.QualityTier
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "MealPhotoAnalyzer"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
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

data class MealClarifyingQuestion(
  val id: String,
  val question: String,
  val quickOptions: List<String>,
)

data class MealAnalysisResult(
  val isFoodPhoto: Boolean,
  val dishName: String,
  val portionEstimate: String,
  val caloriesMin: Int,
  val caloriesMax: Int,
  val caloriesMid: Int,
  val proteinGrams: Double,
  val carbsGrams: Double,
  val fatGrams: Double,
  val sugarsLevel: NutrientLevel,
  val saltLevel: NutrientLevel,
  val qualityScore: Int,
  val qualityTier: QualityTier,
  val qualityVerdict: String,
  val detectedIngredients: List<String>,
  val containsGlutenLikely: Boolean,
  val glutenReason: String,
  val containsLactoseLikely: Boolean,
  val containsNutsLikely: Boolean,
  val isUltraprocessedOrUnhealthy: Boolean,
  val uncertaintyNote: String,
  val clarifyingQuestions: List<MealClarifyingQuestion> = emptyList(),
  val refinedWithUserAnswers: Boolean = false,
)

class MealPhotoAnalyzer {

  private val mealSchema =
    Schema.obj(
      properties =
        mapOf(
          "isFoodPhoto" to Schema.boolean(description = "True if the image clearly shows food or a meal"),
          "dishName" to Schema.string(description = "Spanish name of the dish"),
          "portionEstimate" to Schema.string(description = "Estimated serving weight or size in Spanish"),
          "caloriesMin" to Schema.integer(description = "Lower bound estimated kcal for the visible serving"),
          "caloriesMax" to Schema.integer(description = "Upper bound estimated kcal for the visible serving"),
          "caloriesMid" to Schema.integer(description = "Best midpoint estimate in kcal"),
          "proteinGrams" to Schema.double(description = "Estimated protein in grams"),
          "carbsGrams" to Schema.double(description = "Estimated carbohydrates in grams"),
          "fatGrams" to Schema.double(description = "Estimated fat in grams"),
          "sugarsLevel" to Schema.enumeration(listOf("LOW", "MODERATE", "HIGH")),
          "saltLevel" to Schema.enumeration(listOf("LOW", "MODERATE", "HIGH")),
          "qualityScore" to Schema.integer(description = "Qualitative nutrition score from 0 to 100"),
          "qualityVerdict" to Schema.string(description = "Qualitative nutritional evaluation in Spanish"),
          "detectedIngredients" to Schema.array(items = Schema.string(), description = "Visible ingredients in Spanish"),
          "containsGlutenLikely" to Schema.boolean(description = "True if dish likely contains wheat, pasta, bread, barley, rye, or gluten"),
          "glutenReason" to Schema.string(description = "Short Spanish explanation if gluten is likely, else empty"),
          "containsLactoseLikely" to Schema.boolean(description = "True if cheese, cream, milk, butter, or dairy is likely present"),
          "containsNutsLikely" to Schema.boolean(description = "True if tree nuts or peanuts are visible or typical"),
          "isUltraprocessedOrUnhealthy" to Schema.boolean(description = "True if fast food, fried ultraprocessed food, pastry, or high saturated fat/sugar"),
          "uncertaintyNote" to Schema.string(description = "Short Spanish note explaining hidden ingredients like oils or sauces"),
          "clarifyingQuestions" to
            Schema.array(
              description =
                "2 to 4 short, dish-specific Spanish guide questions with 3-4 quick tap options to refine calories (e.g. cooking method: cocido/plancha/frito, meat/fish weight in grams, added oil/sauce, gluten-free/regular).",
              items =
                Schema.obj(
                  properties =
                    mapOf(
                      "id" to Schema.string(description = "Short snake_case key"),
                      "question" to Schema.string(description = "Short Spanish question for the user"),
                      "quickOptions" to
                        Schema.array(
                          items = Schema.string(),
                          description = "3 to 4 concise Spanish answer choices",
                        ),
                    ),
                ),
            ),
        ),
      optionalProperties = listOf("glutenReason", "clarifyingQuestions"),
    )

  private val systemPrompt =
    content {
      text(
        "Eres un nutricionista clínico experto en valoración cualitativa y cálculo calórico de platos a partir de fotografías. " +
          "Responde siempre en español claro y realista. Estima las calorías y macronutrientes de la ración visible " +
          "teniendo en cuenta densidad energética, método de cocinado, salsas y aceite habitual. " +
          "Además, genera 2 a 4 preguntas guía breves y específicas para ese plato concreto (por ejemplo: si está cocido, a la plancha o frito; " +
          "peso aproximado de la carne/pescado o ración en gramos; aceite o salsa añadida; si lleva gluten/lácteos ocultos) con 3 o 4 opciones rápidas cada una. " +
          "Cuando el usuario aporte respuestas o detalles adicionales (peso exacto, cocción, sin aceite, sin gluten, etc.), ajusta con precisión el rango de calorías (más estrecho), macros, puntuación cualitativa y alertas. " +
          "Si no es comida o no se distingue un alimento, pon isFoodPhoto=false."
      )
    }

  private fun mealConfig(level: ThinkingLevel) =
    generationConfig {
      responseMimeType = "application/json"
      responseSchema = mealSchema
      maxOutputTokens = 4096
      thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

  private val primaryModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-4-hydrogen",
      generationConfig = mealConfig(ThinkingLevel.LOW),
      systemInstruction = systemPrompt,
    )
  }

  private val fallbackModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.5-flash-lite",
      generationConfig = mealConfig(ThinkingLevel.MINIMAL),
      systemInstruction = systemPrompt,
    )
  }

  suspend fun analyzeMeal(
    bitmap: Bitmap,
    userClarifications: Map<String, String> = emptyMap(),
    extraNote: String = "",
  ): MealAnalysisResult {
    val hasClarifications = userClarifications.isNotEmpty() || extraNote.isNotBlank()
    val clarificationText =
      if (!hasClarifications) {
        ""
      } else {
        buildString {
          append("\n\nEl usuario ha aportado estos datos exactos sobre el plato para afinar el cálculo:\n")
          userClarifications.forEach { (question, answer) ->
            append("- $question: $answer\n")
          }
          if (extraNote.isNotBlank()) {
            append("- Nota adicional del usuario: ${extraNote.trim()}\n")
          }
          append(
            "Recalcula y ajusta con precisión las calorías (estrechando el rango mínimo-máximo), macronutrientes, " +
              "calidad nutricional y alérgenos según estas indicaciones."
          )
        }
      }

    val prompt =
      content {
        image(bitmap)
        text(
          "Analiza este plato de comida: identifica el plato, los ingredientes visibles, estima " +
            "la ración, un rango realista de calorías (mínimo, máximo y punto medio), macronutrientes, " +
            "semáforo cualitativo de azúcares y sal, calidad global (0-100), posibles alérgenos o riesgos, " +
            "y entre 2 y 4 preguntas guía rápidas específicas del plato con opciones seleccionables para afinar la estimación." +
            clarificationText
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
      throw IllegalStateException("El modelo no devolvió resultados para la imagen.")
    }

    val json = JSONObject(jsonString)
    val isFood = json.optBoolean("isFoodPhoto", true)
    val score = json.optInt("qualityScore", 50).coerceIn(0, 100)
    val tier =
      when {
        score >= 78 -> QualityTier.EXCELLENT
        score >= 58 -> QualityTier.GOOD
        score >= 38 -> QualityTier.MODERATE
        else -> QualityTier.POOR
      }

    val ingredientsArr = json.optJSONArray("detectedIngredients")
    val ingredients =
      if (ingredientsArr != null) {
        (0 until ingredientsArr.length()).mapNotNull { idx ->
          ingredientsArr.optString(idx).takeIf { it.isNotBlank() }
        }
      } else {
        emptyList()
      }

    val questionsArr = json.optJSONArray("clarifyingQuestions")
    val clarifyingQuestions = mutableListOf<MealClarifyingQuestion>()
    if (questionsArr != null) {
      for (i in 0 until questionsArr.length()) {
        val qObj = questionsArr.optJSONObject(i) ?: continue
        val qText = qObj.optString("question", "").trim()
        if (qText.isEmpty()) continue
        val optsArr = qObj.optJSONArray("quickOptions")
        val options =
          if (optsArr != null) {
            (0 until optsArr.length()).mapNotNull { idx ->
              optsArr.optString(idx).trim().takeIf { it.isNotEmpty() }
            }.take(4)
          } else {
            emptyList()
          }
        if (options.isNotEmpty()) {
          clarifyingQuestions +=
            MealClarifyingQuestion(
              id = qObj.optString("id", "q_$i").ifBlank { "q_$i" },
              question = qText,
              quickOptions = options,
            )
        }
      }
    }

    val calMin = json.optInt("caloriesMin", 0).coerceAtLeast(0)
    val calMax = json.optInt("caloriesMax", calMin).coerceAtLeast(calMin)
    val calMid = json.optInt("caloriesMid", (calMin + calMax) / 2).coerceIn(calMin, calMax.coerceAtLeast(calMin))

    return MealAnalysisResult(
      isFoodPhoto = isFood,
      dishName = json.optString("dishName", "Plato analizado"),
      portionEstimate = json.optString("portionEstimate", "1 ración estándar"),
      caloriesMin = calMin,
      caloriesMax = calMax,
      caloriesMid = calMid,
      proteinGrams = json.optDouble("proteinGrams", 0.0).coerceAtLeast(0.0),
      carbsGrams = json.optDouble("carbsGrams", 0.0).coerceAtLeast(0.0),
      fatGrams = json.optDouble("fatGrams", 0.0).coerceAtLeast(0.0),
      sugarsLevel = NutrientLevel.fromRaw(json.optString("sugarsLevel")),
      saltLevel = NutrientLevel.fromRaw(json.optString("saltLevel")),
      qualityScore = score,
      qualityTier = tier,
      qualityVerdict = json.optString("qualityVerdict", ""),
      detectedIngredients = ingredients,
      containsGlutenLikely = json.optBoolean("containsGlutenLikely", false),
      glutenReason = json.optString("glutenReason", ""),
      containsLactoseLikely = json.optBoolean("containsLactoseLikely", false),
      containsNutsLikely = json.optBoolean("containsNutsLikely", false),
      isUltraprocessedOrUnhealthy = json.optBoolean("isUltraprocessedOrUnhealthy", false),
      uncertaintyNote =
        json.optString(
          "uncertaintyNote",
          "Estimación visual aproximada; el aceite, salsas ocultas y el peso real pueden variar el total.",
        ),
      clarifyingQuestions = clarifyingQuestions.take(4),
      refinedWithUserAnswers = hasClarifications,
    )
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val msg = e.message.orEmpty().lowercase()
      if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in msg }
    }
    return false
  }

  private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
  }

  companion object {
    suspend fun decodeAndResizeBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? =
      withContext(Dispatchers.IO) {
        try {
          val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
          context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
          }
          val origW = boundsOpts.outWidth
          val origH = boundsOpts.outHeight
          if (origW <= 0 || origH <= 0) return@withContext null

          var sampleSize = 1
          val longest = max(origW, origH)
          while (longest / sampleSize > maxDim * 2) {
            sampleSize *= 2
          }

          val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
          val decoded =
            context.contentResolver.openInputStream(uri)?.use { stream ->
              BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

          val rotationDegrees =
            try {
              context.contentResolver.openInputStream(uri)?.use { exifStream ->
                when (
                  ExifInterface(exifStream)
                    .getAttributeInt(
                      ExifInterface.TAG_ORIENTATION,
                      ExifInterface.ORIENTATION_NORMAL,
                    )
                ) {
                  ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                  ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                  ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                  else -> 0f
                }
              } ?: 0f
            } catch (_: Exception) {
              0f
            }

          val rotated =
            if (rotationDegrees != 0f) {
              val m = Matrix().apply { postRotate(rotationDegrees) }
              Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true).also {
                if (it !== decoded) decoded.recycle()
              }
            } else {
              decoded
            }

          val curLongest = max(rotated.width, rotated.height)
          if (curLongest <= maxDim) return@withContext rotated

          val scale = maxDim.toFloat() / curLongest.toFloat()
          val targetW = (rotated.width * scale).roundToInt().coerceAtLeast(1)
          val targetH = (rotated.height * scale).roundToInt().coerceAtLeast(1)
          Bitmap.createScaledBitmap(rotated, targetW, targetH, true).also {
            if (it !== rotated) rotated.recycle()
          }
        } catch (e: Exception) {
          Log.e(TAG, "Failed to decode meal bitmap", e)
          null
        }
      }
  }
}
