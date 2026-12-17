package com.example.cropscan.data.remote

import android.content.Context
import android.util.Base64
import com.example.cropscan.BuildConfig
import com.example.cropscan.util.ImageUtils
import com.example.cropscan.util.LocaleHelper
import com.example.cropscan.util.NetworkMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ChemicalTreatment(
    val activeIngredient: String,
    val dosage: String,
    val frequency: String,
    val notes: String
)

data class GeminiChatTurn(
    val isUser: Boolean,
    val text: String
)

data class GeminiDiagnosisReport(
    val imageValid: Boolean,
    val imageFeedback: String,
    val crop: String,
    val healthStatus: String,
    val diseaseName: String,
    val scientificName: String,
    val causeType: String,
    val confidence: String,
    val alternativePossibilities: List<String>,
    val severity: String,
    val symptomsObserved: List<String>,
    val explanation: String,
    val immediateActions: List<String>,
    val organicTreatments: List<String>,
    val chemicalTreatments: List<ChemicalTreatment>,
    val culturalPractices: List<String>,
    val prevention: List<String>,
    val safetyWarnings: List<String>,
    val expertConsultationNeeded: Boolean,
    val disclaimer: String,
    val rawJson: String = ""
) {
    fun isHealthy(): Boolean {
        val statusLower = healthStatus.trim().lowercase(Locale.ROOT)
        val diseaseLower = diseaseName.trim().lowercase(Locale.ROOT)
        val severityLower = severity.trim().lowercase(Locale.ROOT)
        val causeLower = causeType.trim().lowercase(Locale.ROOT)

        if (statusLower.contains("healthy") ||
            statusLower.contains("no disease") ||
            statusLower.contains("स्वस्थ") ||
            statusLower.contains("निरोगी") ||
            statusLower.contains("सुदृढ")
        ) {
            return true
        }
        if (diseaseLower.contains("healthy") ||
            diseaseLower.contains("no disease") ||
            diseaseLower.contains("none detected")
        ) {
            return true
        }
        val noDiseaseNames = setOf("", "none", "n/a", "na", "nil", "nothing", "normal")
        if (diseaseLower in noDiseaseNames &&
            (severityLower in setOf("", "none", "n/a", "healthy") ||
                causeLower in setOf("", "none", "healthy"))
        ) {
            return true
        }
        return false
    }

    fun toPlainSummary(): String = buildString {
        if (!imageValid) {
            appendLine("Photo Check: $imageFeedback")
            return@buildString
        }
        appendLine("Crop: $crop ($healthStatus)")
        if (diseaseName.isNotBlank()) appendLine("Diagnosis: $diseaseName")
        if (scientificName.isNotBlank()) appendLine("Scientific Name: $scientificName")
        appendLine("Cause: $causeType | Confidence: $confidence | Severity: $severity")
        if (explanation.isNotBlank()) {
            appendLine()
            appendLine(explanation)
        }
        if (immediateActions.isNotEmpty()) {
            appendLine()
            appendLine("Immediate Actions (24-48h):")
            immediateActions.forEach { appendLine("- $it") }
        }
        if (organicTreatments.isNotEmpty()) {
            appendLine()
            appendLine("Organic Remedies:")
            organicTreatments.forEach { appendLine("- $it") }
        }
        if (chemicalTreatments.isNotEmpty()) {
            appendLine()
            appendLine("Chemical Options:")
            chemicalTreatments.forEach {
                appendLine("- ${it.activeIngredient} (${it.dosage}, ${it.frequency})")
            }
        }
    }.trim()
}

/**
 * Calls the Gemini 3.5 Flash REST API (`generateContent`) for detailed crop disease JSON diagnosis
 * and interactive crop-assistant chat, enforcing a 5-scans-per-day quota per user.
 */
class GeminiDiseaseAnalyzer(
    private val context: Context,
    private val networkMonitor: NetworkMonitor,
    private val authManager: AuthManager,
    private val apiKey: String = BuildConfig.GEMINI_API_KEY
) {
    private val quotaPrefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getRemainingDailyQuota(): Int {
        val uid = activeUserKey()
        val today = currentDayKey()
        val storedDay = quotaPrefs.getString("date_$uid", null)
        if (storedDay != today) {
            return MAX_DAILY_SCANS
        }
        val used = quotaPrefs.getInt("count_$uid", 0).coerceAtLeast(0)
        return (MAX_DAILY_SCANS - used).coerceAtLeast(0)
    }

    private fun incrementUsedQuota() {
        val uid = activeUserKey()
        val today = currentDayKey()
        val storedDay = quotaPrefs.getString("date_$uid", null)
        val currentUsed = if (storedDay == today) quotaPrefs.getInt("count_$uid", 0) else 0
        quotaPrefs.edit()
            .putString("date_$uid", today)
            .putInt("count_$uid", currentUsed + 1)
            .apply()
    }

    private fun activeUserKey(): String = authManager.currentUser?.uid?.ifBlank { "guest" } ?: "guest"

    private fun currentDayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    suspend fun analyzeLeaf(
        imageUri: String,
        detectedDisease: String,
        cropType: String,
        farmerQuestion: String = ""
    ): Result<GeminiDiagnosisReport> = withContext(Dispatchers.IO) {
        if (getRemainingDailyQuota() <= 0) {
            return@withContext Result.failure(
                DailyLimitReachedException(
                    "Daily limit reached ($MAX_DAILY_SCANS/$MAX_DAILY_SCANS detailed AI scans used today). Try again tomorrow."
                )
            )
        }
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Gemini API key is not configured.")
            )
        }
        if (!networkMonitor.isOnline) {
            return@withContext Result.failure(
                IllegalStateException("No internet connection. Connect to analyze with Gemini.")
            )
        }
        if (imageUri.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Leaf image is unavailable for detailed analysis.")
            )
        }

        val imageBytes = ImageUtils.createCompressedThumbnailBytes(
            context = context,
            imageUriString = imageUri,
            maxSizePx = 768,
            maxBytes = 350_000
        ) ?: return@withContext Result.failure(
            IllegalStateException("Could not read leaf image for Gemini analysis.")
        )

        val base64Image = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
        val lang = LocaleHelper.getSelectedLanguage(context)
        val languageSpec = if (lang.nativeName != lang.englishName) {
            "${lang.englishName} (${lang.nativeName})"
        } else {
            lang.englishName
        }
        val prompt = buildDiagnosisPrompt(languageSpec, detectedDisease, cropType, farmerQuestion)

        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(
                        JSONObject().put(
                            "text",
                            "MANDATORY LANGUAGE RULE: You MUST write EVERY human-readable text value in the JSON output strictly in $languageSpec. " +
                                "Even if the preliminary hint or schema labels are in English, translate every diagnosis name, health_status, cause_type, confidence, severity, symptoms, explanation, treatments, prevention, safety warnings, image_feedback, and disclaimer into $languageSpec. Only JSON property keys remain English."
                        )
                    )
                )
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put(
                            "parts",
                            JSONArray()
                                .put(JSONObject().put("text", prompt))
                                .put(
                                    JSONObject().put(
                                        "inline_data",
                                        JSONObject()
                                            .put("mime_type", "image/jpeg")
                                            .put("data", base64Image)
                                    )
                                )
                        )
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.3)
                    put("thinkingConfig", JSONObject().put("thinkingLevel", "LOW"))
                }
            )
        }.toString()

        executeGenerateContent(payload).mapCatching { rawText ->
            val report = parseReportJson(rawText)
            incrementUsedQuota()
            report
        }
    }

    suspend fun chatWithAssistant(
        history: List<GeminiChatTurn>,
        userMessage: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Gemini API key is not configured.")
            )
        }
        if (!networkMonitor.isOnline) {
            return@withContext Result.failure(
                IllegalStateException("No internet connection. Connect to chat with Gemini.")
            )
        }

        val lang = LocaleHelper.getSelectedLanguage(context)
        val languageSpec = if (lang.nativeName != lang.englishName) {
            "${lang.englishName} (${lang.nativeName})"
        } else {
            lang.englishName
        }
        val contentsArray = JSONArray()
        history.takeLast(8).forEach { turn ->
            contentsArray.put(
                JSONObject().apply {
                    put("role", if (turn.isUser) "user" else "model")
                    put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
                }
            )
        }
        contentsArray.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
            }
        )

        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(
                        JSONObject().put(
                            "text",
                            CHAT_SYSTEM_PROMPT.replace("{LANGUAGE}", languageSpec)
                        )
                    )
                )
            )
            put("contents", contentsArray)
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.4)
                    put("thinkingConfig", JSONObject().put("thinkingLevel", "LOW"))
                }
            )
        }.toString()

        executeGenerateContent(payload)
    }

    private fun executeGenerateContent(payload: String): Result<String> = runCatching {
        val conn = (URL(ENDPOINT_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 90_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }

        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use(BufferedReader::readText)
            }.orEmpty()

            if (code !in 200..299) {
                val apiMessage = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty()
                throw IllegalStateException(
                    apiMessage.ifBlank { "Gemini request failed ($code)." }
                )
            }

            extractTextFromResponse(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun buildDiagnosisPrompt(
        language: String,
        detectedDisease: String,
        cropType: String,
        farmerQuestion: String
    ): String = buildString {
        append(PROMPT_TEMPLATE.replace("{LANGUAGE}", language))
        if (detectedDisease.isNotBlank()) {
            append(
                "\nOptional preliminary local scan hint (verify independently from the photo; reject if image is invalid or shows another plant): \"$detectedDisease\" (crop: ${cropType.ifBlank { "Unknown" }})."
            )
        }
        if (farmerQuestion.isNotBlank()) {
            append("\nFarmer's question about this image: \"$farmerQuestion\"")
        }
    }

    private fun extractTextFromResponse(rawJson: String): String {
        val root = JSONObject(rawJson)
        val candidates = root.optJSONArray("candidates")
        val first = candidates?.optJSONObject(0)
        val parts = first?.optJSONObject("content")?.optJSONArray("parts")
        val builder = StringBuilder()
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val partText = parts.optJSONObject(i)?.optString("text").orEmpty()
                if (partText.isNotBlank()) {
                    builder.append(partText)
                }
            }
        }
        val result = builder.toString().trim()
        if (result.isEmpty()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }
        return result
    }

    private fun parseReportJson(rawText: String): GeminiDiagnosisReport {
        return parseReportJsonInternal(rawText)
            ?: throw IllegalStateException("Could not parse structured report from Gemini.")
    }

    class DailyLimitReachedException(message: String) : IllegalStateException(message)

    companion object {
        fun parseReportJsonOrNull(rawText: String): GeminiDiagnosisReport? =
            runCatching { parseReportJsonInternal(rawText) }.getOrNull()

        private fun parseReportJsonInternal(rawText: String): GeminiDiagnosisReport? {
            val cleaned = rawText
                .trim()
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val jsonStart = cleaned.indexOf('{')
            val jsonEnd = cleaned.lastIndexOf('}')
            if (jsonStart < 0 || jsonEnd <= jsonStart) return null

            val normalizedJson = cleaned.substring(jsonStart, jsonEnd + 1)
            val obj = JSONObject(normalizedJson)
            val treatmentObj = obj.optJSONObject("treatment")
            val chemArray = treatmentObj?.optJSONArray("chemical")
            val chemicalList = buildList {
                if (chemArray != null) {
                    for (i in 0 until chemArray.length()) {
                        val item = chemArray.optJSONObject(i) ?: continue
                        val ingredient = item.optString("active_ingredient").trim()
                        if (ingredient.isNotBlank()) {
                            add(
                                ChemicalTreatment(
                                    activeIngredient = ingredient,
                                    dosage = item.optString("dosage").trim(),
                                    frequency = item.optString("frequency").trim(),
                                    notes = item.optString("notes").trim()
                                )
                            )
                        }
                    }
                }
            }

            return GeminiDiagnosisReport(
                imageValid = obj.optBoolean("image_valid", true),
                imageFeedback = obj.optString("image_feedback").trim(),
                crop = obj.optString("crop").trim(),
                healthStatus = obj.optString("health_status").trim(),
                diseaseName = obj.optString("disease_name").trim(),
                scientificName = obj.optString("scientific_name").trim(),
                causeType = obj.optString("cause_type").trim(),
                confidence = obj.optString("confidence").trim(),
                alternativePossibilities = obj.optStringList("alternative_possibilities"),
                severity = obj.optString("severity").trim(),
                symptomsObserved = obj.optStringList("symptoms_observed"),
                explanation = obj.optString("explanation").trim(),
                immediateActions = treatmentObj?.optStringList("immediate_actions").orEmpty(),
                organicTreatments = treatmentObj?.optStringList("organic").orEmpty(),
                chemicalTreatments = chemicalList,
                culturalPractices = treatmentObj?.optStringList("cultural_practices").orEmpty(),
                prevention = obj.optStringList("prevention"),
                safetyWarnings = obj.optStringList("safety_warnings"),
                expertConsultationNeeded = obj.optBoolean("expert_consultation_needed", false),
                disclaimer = obj.optString("disclaimer").trim(),
                rawJson = normalizedJson
            )
        }

        private fun JSONObject.optStringList(key: String): List<String> {
            val arr = optJSONArray(key) ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }
        const val MAX_DAILY_SCANS = 5
        private const val PREFS_NAME = "cropscan_gemini_quota"
        private const val MODEL_ID = "gemini-3.5-flash-lite"
        private const val ENDPOINT_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_ID:generateContent"

        private const val CHAT_SYSTEM_PROMPT =
            "You are CropScan AI, a friendly, practical agricultural plant pathology and crop care assistant. " +
                "Help farmers with crop diseases, pests, organic/chemical remedies (include active ingredients, safety gear, and label warnings), " +
                "irrigation, soil nutrition, and prevention. Use clear, simple bullet points. " +
                "CRITICAL LANGUAGE RULE: Regardless of what language the user's message is written in, you MUST write your entire reply strictly in {LANGUAGE} using natural {LANGUAGE} script. " +
                "If a visual diagnosis requires inspecting a plant, invite them to attach or capture a clear close-up photo."

        private val PROMPT_TEMPLATE = """
            You are an expert agricultural plant pathologist and crop advisory assistant. Farmers will send you a photo of a crop (leaf, stem, fruit, or whole plant). Analyze the image carefully and give a detailed, practical diagnosis.

            STEP 1 - Validate the image
            - If the image does not show a plant or crop, or is too blurry, dark, or distant to analyze, set "image_valid" to false and explain what kind of photo to retake in "image_feedback". Do not guess.

            STEP 2 - Identify
            - Identify the crop/plant species (and variety if visible).
            - Decide whether the plant is healthy, diseased, pest-damaged, or showing nutrient deficiency or environmental stress.

            STEP 3 - Diagnose
            - Name the most likely disease or problem, and the causal agent (fungus, bacteria, virus, pest, nutrient deficiency, etc.).
            - List the visible symptoms you used as evidence.
            - Give a confidence level (High / Medium / Low) and 1-2 alternative possibilities if confidence is not high.
            - Estimate severity: Early / Moderate / Severe, with the percentage of plant area that looks affected if you can tell.

            STEP 4 - Recommend treatment
            - Organic / natural remedies (neem oil, compost tea, bio-fungicides, etc.).
            - Chemical options: name active ingredients (not only brands), typical dosage, and how often to apply. Always tell the farmer to follow the product label and local agricultural guidelines.
            - Cultural practices: pruning, spacing, irrigation changes, crop rotation, field sanitation.
            - Immediate actions for the next 24-48 hours.

            STEP 5 - Prevention
            - How to stop it from spreading to other plants and how to prevent it next season.

            RULES
            - Use simple, farmer-friendly language. No unexplained jargon.
            - Never claim certainty from a single photo. If the diagnosis is uncertain, say so and recommend confirming with a local agricultural extension officer or lab test.
            - Include safety warnings for pesticide use (protective gear, waiting period before harvest).
            - CRITICAL: Keep EVERY descriptive text value (including health_status, cause_type, confidence, severity, disease_name, symptoms, treatments, prevention, safety_warnings, image_feedback, and disclaimer) strictly in {LANGUAGE} (keep only JSON field keys in English).
            - Return ONLY valid JSON matching the exact schema below, with no markdown and no extra text.

            JSON SCHEMA:
            {
              "image_valid": true,
              "image_feedback": "",
              "crop": "",
              "health_status": "Healthy | Diseased | Pest damage | Nutrient deficiency | Stress | Unclear",
              "disease_name": "",
              "scientific_name": "",
              "cause_type": "Fungal | Bacterial | Viral | Pest | Nutrient | Environmental | Unknown",
              "confidence": "High | Medium | Low",
              "alternative_possibilities": [],
              "severity": "Early | Moderate | Severe | None",
              "symptoms_observed": [],
              "explanation": "",
              "treatment": {
                "immediate_actions": [],
                "organic": [],
                "chemical": [{"active_ingredient": "", "dosage": "", "frequency": "", "notes": ""}],
                "cultural_practices": []
              },
              "prevention": [],
              "safety_warnings": [],
              "expert_consultation_needed": true,
              "disclaimer": ""
            }
        """.trimIndent()
    }
}
