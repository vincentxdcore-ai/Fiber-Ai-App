package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.CreatorIdentity
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

class FiberAiEngine {
    companion object {
        private const val TAG = "FiberAiEngine"
        private const val PRIMARY_TIMEOUT_MS = 15_000L
        private const val FALLBACK_TIMEOUT_MS = 25_000L
        private const val DEFAULT_MODEL = "gemini-4-hydrogen"
        private const val FAST_MODEL = "gemini-3.5-flash-lite"
    }

    private val chatModelCache = ConcurrentHashMap<String, GenerativeModel>()

    private val openAiClient = OpenAiStreamingClient()
    private val customApiClient = CustomApiClient()

    private fun composeSystemInstruction(
        userName: String,
        isVoiceSession: Boolean,
        noEmojiPolicy: Boolean
    ): String {
        val parts = mutableListOf<String>()
        parts += "You are Fiber, a real-time natural language and voice assistant."
        parts += CreatorIdentity.SYSTEM_INSTRUCTION_RULE
        if (userName.isNotBlank()) {
            parts += "Address the user naturally when helpful; their name is $userName."
        }
        if (noEmojiPolicy) {
            parts += "Strict rule: output plain language without any emojis, emoticons, or decorative symbols."
        }
        if (isVoiceSession) {
            parts += "Voice reply mode: keep answers brief, conversational, and easy to listen to, typically one to three sentences without tables or code fences."
        } else {
            parts += "Keep tone calm, direct, and grounded. Skip scripted openings like 'Certainly' or 'Great question'. Format with clean prose or markdown code blocks only when useful."
        }
        return parts.joinToString(" ")
    }

    private fun requireFirebaseReady() {
        val ready = runCatching { FirebaseApp.getInstance() }.getOrNull() != null
        if (!ready) {
            throw IllegalStateException(
                "Firebase AI is not initialized in this APK build. Rebuild with app/google-services.json included, or switch to Custom API Model."
            )
        }
    }

    private fun buildChatModel(
        modelId: String,
        level: ThinkingLevel,
        systemText: String
    ): GenerativeModel {
        requireFirebaseReady()
        val cacheKey = "$modelId|$level|${systemText.hashCode()}"
        return chatModelCache.getOrPut(cacheKey) {
            Firebase.ai.generativeModel(
                modelName = modelId,
                systemInstruction = content { text(systemText) },
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = level }
                }
            )
        }
    }

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Brief plain-text summary"),
            "sentiment" to Schema.enumeration(
                values = listOf("Positive", "Neutral", "Negative", "Mixed"),
                description = "Overall emotional polarity"
            ),
            "sentimentScore" to Schema.double(description = "Range from -1.0 to 1.0"),
            "tone" to Schema.string(description = "Dominant writing tone"),
            "language" to Schema.string(description = "Detected language"),
            "readingLevel" to Schema.string(description = "Style or complexity level"),
            "keyEntities" to Schema.array(
                items = Schema.string(),
                description = "Important names, topics, or concepts"
            ),
            "actionItems" to Schema.array(
                items = Schema.string(),
                description = "Next actions found in text"
            ),
            "polishedRewrite" to Schema.string(description = "Crisp emoji-free rewrite")
        )
    )

    private fun buildAnalysisModel(modelId: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelId,
            systemInstruction = content {
                text("Extract structured NLP insights as JSON without emojis in any field.")
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = analysisSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryAnalysisModel by lazy {
        buildAnalysisModel(DEFAULT_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackAnalysisModel by lazy {
        buildAnalysisModel(FAST_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun shouldFailOver(error: Throwable): Boolean {
        if (error is RequestTimeoutException || error is QuotaExceededException) return true
        if (error is ServerException) {
            val lower = error.message.orEmpty().lowercase()
            if ("app check" in lower || "400" in lower || "401" in lower || "403" in lower) {
                return false
            }
            return listOf("429", "503", "504", "unavailable", "overloaded", "quota", "rate limit", "deadline")
                .any { it in lower }
        }
        return false
    }

    private suspend fun executeAnalysisWithFailover(inputText: String): String {
        requireFirebaseReady()
        val prompt = "Analyze this passage and return structured JSON metrics:\n\n$inputText"
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                val out = StringBuilder()
                primaryAnalysisModel.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let(out::append)
                }
                out.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Analysis primary timed out; switching to fast model", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!shouldFailOver(e)) throw e
            Log.w(TAG, "Analysis primary transient failure; switching to fast model", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            val out = StringBuilder()
            fallbackAnalysisModel.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let(out::append)
            }
            out.toString()
        }
    }

    fun streamReply(
        modelOption: FiberModelOption,
        userName: String,
        history: List<ChatTurn>,
        userMessage: String,
        imageBitmap: Bitmap? = null,
        voiceMode: Boolean = false,
        strictNoEmoji: Boolean = true,
        openAiApiKey: String = "",
        customApiEndpoint: String = "",
        customModelName: String = "",
        customProviderOverride: DetectedApiProvider? = null
    ): Flow<String> {
        if (CreatorIdentity.isCreatorQuestion(userMessage)) {
            return flow { emit(CreatorIdentity.CREATOR_REPLY) }
        }

        val sysText = composeSystemInstruction(userName, voiceMode, strictNoEmoji)

        if (modelOption.provider != AiProvider.GEMINI_BUILTIN) {
            val isCustomModel = modelOption.provider == AiProvider.CUSTOM_API
            val effectiveProvider = modelOption.requiredApiProvider ?: customProviderOverride
            val effectiveModel = if (isCustomModel) customModelName else modelOption.id
            val effectiveEndpoint = if (isCustomModel) customApiEndpoint else ""
            return customApiClient.streamChat(
                apiKey = openAiApiKey,
                customEndpoint = effectiveEndpoint,
                customModelName = effectiveModel,
                systemPrompt = sysText,
                history = history,
                userMessage = userMessage,
                imageBitmap = if (modelOption.supportsVision) imageBitmap else null,
                preferredProvider = effectiveProvider
            )
        }

        return flow {
            val effectiveModelId = if (voiceMode) FAST_MODEL else modelOption.id
            val level = if (effectiveModelId == FAST_MODEL) ThinkingLevel.MINIMAL else ThinkingLevel.LOW
            val primary = buildChatModel(effectiveModelId, level, sysText)
            val fallback = buildChatModel(FAST_MODEL, ThinkingLevel.MINIMAL, sysText)

            val priorTurns: List<Content> = history.takeLast(16).map { turn ->
                val sender = if (turn.role == "assistant") "model" else "user"
                content(sender) { text(turn.content) }
            }

            val userContent = content("user") {
                imageBitmap?.let { image(it) }
                text(userMessage.ifBlank { "Describe this image clearly and concisely." })
            }

            var receivedText = false
            try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    primary.startChat(history = priorTurns)
                        .sendMessageStream(userContent)
                        .collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                receivedText = true
                                emit(delta)
                            }
                        }
                }
                if (!receivedText) {
                    throw IllegalStateException("No response text was received. Please try again.")
                }
                return@flow
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                if (receivedText || modelOption.id == FAST_MODEL) throw e
                Log.w(TAG, "Primary chat stream timed out before first token; retrying fast model", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (receivedText || modelOption.id == FAST_MODEL || !shouldFailOver(e)) throw e
                Log.w(TAG, "Primary chat stream error before first token; retrying fast model", e)
            }

            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallback.startChat(history = priorTurns)
                    .sendMessageStream(userContent)
                    .collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            receivedText = true
                            emit(delta)
                        }
                    }
            }
            if (!receivedText) {
                throw IllegalStateException("No response text was received. Please try again.")
            }
        }
    }

    suspend fun analyzeText(
        inputText: String,
        modelOption: FiberModelOption,
        openAiApiKey: String = "",
        customApiEndpoint: String = "",
        customModelName: String = "",
        customProviderOverride: DetectedApiProvider? = null
    ): NlpAnalysisResult {
        val sys = "Output JSON with fields: summary, sentiment (Positive|Neutral|Negative|Mixed), sentimentScore (-1.0 to 1.0), tone, language, readingLevel, keyEntities (string[]), actionItems (string[]), polishedRewrite. Do not use emojis."
        val raw = if (modelOption.provider != AiProvider.GEMINI_BUILTIN && openAiApiKey.isNotBlank()) {
            val isCustomModel = modelOption.provider == AiProvider.CUSTOM_API
            customApiClient.completeJson(
                apiKey = openAiApiKey,
                customEndpoint = if (isCustomModel) customApiEndpoint else "",
                customModelName = if (isCustomModel) customModelName else modelOption.id,
                systemPrompt = sys,
                userPrompt = inputText,
                preferredProvider = modelOption.requiredApiProvider ?: customProviderOverride
            )
        } else {
            executeAnalysisWithFailover(inputText)
        }

        if (raw.isBlank()) {
            throw IllegalStateException("NLP analysis produced an empty response.")
        }

        val json = JSONObject(raw)
        val entities = json.optJSONArray("keyEntities")
        val actions = json.optJSONArray("actionItems")
        return NlpAnalysisResult(
            summary = json.optString("summary", ""),
            sentiment = json.optString("sentiment", "Neutral"),
            sentimentScore = json.optDouble("sentimentScore", 0.0).coerceIn(-1.0, 1.0),
            tone = json.optString("tone", "Neutral"),
            language = json.optString("language", "English"),
            readingLevel = json.optString("readingLevel", "Conversational"),
            keyEntities = buildList {
                if (entities != null) {
                    for (idx in 0 until entities.length()) {
                        entities.optString(idx).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            },
            actionItems = buildList {
                if (actions != null) {
                    for (idx in 0 until actions.length()) {
                        actions.optString(idx).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            },
            polishedRewrite = json.optString("polishedRewrite", "")
        )
    }
}
