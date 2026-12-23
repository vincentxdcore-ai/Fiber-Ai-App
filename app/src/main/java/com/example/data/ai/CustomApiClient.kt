package com.example.data.ai

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

class CustomApiException(message: String) : Exception(message)

class CustomApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun streamChat(
        apiKey: String,
        customEndpoint: String,
        customModelName: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        userMessage: String,
        imageBitmap: Bitmap? = null,
        preferredProvider: DetectedApiProvider? = null
    ): Flow<String> = flow {
        val cleanKey = ApiDetector.extractCleanKey(apiKey)
        if (cleanKey.isEmpty()) {
            throw CustomApiException(
                "This model requires an API key. Open Voice and Engines and enter your key in the blank box."
            )
        }

        val detection = ApiDetector.detectProvider(cleanKey, customEndpoint, preferredProvider)
        if (detection.provider == DetectedApiProvider.UNKNOWN || detection.resolvedEndpoint.isEmpty()) {
            throw CustomApiException(
                "Could not auto-detect an API provider from your key. Select a provider chip in Voice and Engines."
            )
        }

        val modelId = customModelName.trim().ifBlank { detection.provider.defaultModelId }
        when (detection.provider) {
            DetectedApiProvider.ANTHROPIC -> {
                streamAnthropicChat(
                    apiKey = cleanKey,
                    endpointBase = detection.resolvedEndpoint,
                    modelId = modelId,
                    systemPrompt = systemPrompt,
                    history = history,
                    userMessage = userMessage,
                    imageBitmap = imageBitmap
                ).collect { emit(it) }
            }
            DetectedApiProvider.GEMINI_API -> {
                streamGeminiRestChat(
                    apiKey = cleanKey,
                    endpointBase = detection.resolvedEndpoint,
                    modelId = modelId,
                    systemPrompt = systemPrompt,
                    history = history,
                    userMessage = userMessage,
                    imageBitmap = imageBitmap
                ).collect { emit(it) }
            }
            else -> {
                streamOpenAiCompatibleChat(
                    apiKey = cleanKey,
                    provider = detection.provider,
                    endpointBase = detection.resolvedEndpoint,
                    modelId = modelId,
                    systemPrompt = systemPrompt,
                    history = history,
                    userMessage = userMessage,
                    imageBitmap = imageBitmap
                ).collect { emit(it) }
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun streamOpenAiCompatibleChat(
        apiKey: String,
        provider: DetectedApiProvider,
        endpointBase: String,
        modelId: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        userMessage: String,
        imageBitmap: Bitmap?
    ): Flow<String> = flow {
        val messages = JSONArray().apply {
            val sysRole = if (modelId.startsWith("o3")) "developer" else "system"
            put(JSONObject().apply {
                put("role", sysRole)
                put("content", systemPrompt)
            })
            history.takeLast(18).forEach { turn ->
                put(JSONObject().apply {
                    put("role", if (turn.role == "assistant") "assistant" else "user")
                    put("content", turn.content)
                })
            }
            if (imageBitmap != null && !modelId.startsWith("o3")) {
                val base64 = bitmapToBase64Jpeg(imageBitmap)
                val parts = JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "text")
                        put("text", userMessage.ifBlank { "Describe this image clearly and concisely." })
                    })
                    put(JSONObject().apply {
                        put("type", "image_url")
                        put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$base64"))
                    })
                }
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", parts)
                })
            } else {
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userMessage)
                })
            }
        }

        val payload = JSONObject().apply {
            put("model", modelId)
            put("stream", true)
            put("messages", messages)
            if (!modelId.startsWith("o3") && !modelId.contains("reasoner", ignoreCase = true)) {
                put("temperature", 0.65)
            }
        }

        val request = Request.Builder()
            .url("${endpointBase.trimEnd('/')}/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val body = response.body?.string().orEmpty()
                throw CustomApiException(formatHttpError(provider.displayName, response.code, body))
            }
            val source = response.body?.source()
                ?: throw CustomApiException("${provider.displayName} returned an empty stream.")

            while (currentCoroutineContext().isActive && !source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data == "[DONE]") break
                if (data.isEmpty()) continue

                val deltaText = runCatching {
                    val obj = JSONObject(data)
                    val choices = obj.optJSONArray("choices") ?: return@runCatching ""
                    if (choices.length() == 0) return@runCatching ""
                    val delta = choices.getJSONObject(0).optJSONObject("delta") ?: return@runCatching ""
                    delta.optString("content", "")
                }.getOrDefault("")
                if (deltaText.isNotEmpty()) emit(deltaText)
            }
        }
    }

    private fun streamAnthropicChat(
        apiKey: String,
        endpointBase: String,
        modelId: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        userMessage: String,
        imageBitmap: Bitmap?
    ): Flow<String> = flow {
        val messages = JSONArray().apply {
            history.takeLast(18).forEach { turn ->
                put(JSONObject().apply {
                    put("role", if (turn.role == "assistant") "assistant" else "user")
                    put("content", turn.content)
                })
            }
            if (imageBitmap != null) {
                val base64 = bitmapToBase64Jpeg(imageBitmap)
                val parts = JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "image")
                        put("source", JSONObject().apply {
                            put("type", "base64")
                            put("media_type", "image/jpeg")
                            put("data", base64)
                        })
                    })
                    put(JSONObject().apply {
                        put("type", "text")
                        put("text", userMessage.ifBlank { "Describe this image clearly and concisely." })
                    })
                }
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", parts)
                })
            } else {
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userMessage)
                })
            }
        }

        val payload = JSONObject().apply {
            put("model", modelId)
            put("max_tokens", 2048)
            put("stream", true)
            put("system", systemPrompt)
            put("messages", messages)
        }

        val request = Request.Builder()
            .url("${endpointBase.trimEnd('/')}/messages")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val body = response.body?.string().orEmpty()
                throw CustomApiException(formatHttpError("Anthropic Claude", response.code, body))
            }
            val source = response.body?.source()
                ?: throw CustomApiException("Anthropic returned an empty stream.")

            while (currentCoroutineContext().isActive && !source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data.isEmpty() || data == "[DONE]") continue

                val deltaText = runCatching {
                    val obj = JSONObject(data)
                    if (obj.optString("type") == "content_block_delta") {
                        val delta = obj.optJSONObject("delta")
                        if (delta?.optString("type") == "text_delta") {
                            delta.optString("text", "")
                        } else ""
                    } else ""
                }.getOrDefault("")
                if (deltaText.isNotEmpty()) emit(deltaText)
            }
        }
    }

    private fun streamGeminiRestChat(
        apiKey: String,
        endpointBase: String,
        modelId: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        userMessage: String,
        imageBitmap: Bitmap?
    ): Flow<String> = flow {
        val contents = JSONArray().apply {
            history.takeLast(16).forEach { turn ->
                put(JSONObject().apply {
                    put("role", if (turn.role == "assistant") "model" else "user")
                    put("parts", JSONArray().put(JSONObject().put("text", turn.content)))
                })
            }
            val parts = JSONArray().apply {
                if (imageBitmap != null) {
                    put(JSONObject().put("inlineData", JSONObject().apply {
                        put("mimeType", "image/jpeg")
                        put("data", bitmapToBase64Jpeg(imageBitmap))
                    }))
                }
                put(JSONObject().put("text", userMessage.ifBlank { "Describe this image clearly and concisely." }))
            }
            put(JSONObject().apply {
                put("role", "user")
                put("parts", parts)
            })
        }

        val payload = JSONObject().apply {
            put("systemInstruction", JSONObject().put(
                "parts",
                JSONArray().put(JSONObject().put("text", systemPrompt))
            ))
            put("contents", contents)
        }

        val safeModel = modelId.removePrefix("models/")
        val request = Request.Builder()
            .url("${endpointBase.trimEnd('/')}/models/$safeModel:streamGenerateContent?alt=sse")
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val body = response.body?.string().orEmpty()
                throw CustomApiException(formatHttpError("Google Gemini API", response.code, body))
            }
            val source = response.body?.source()
                ?: throw CustomApiException("Google Gemini API returned an empty stream.")

            while (currentCoroutineContext().isActive && !source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data.isEmpty() || data == "[DONE]") continue

                val deltaText = runCatching {
                    val obj = JSONObject(data)
                    val candidates = obj.optJSONArray("candidates") ?: return@runCatching ""
                    if (candidates.length() == 0) return@runCatching ""
                    val parts = candidates.getJSONObject(0)
                        .optJSONObject("content")
                        ?.optJSONArray("parts") ?: return@runCatching ""
                    buildString {
                        for (i in 0 until parts.length()) {
                            append(parts.optJSONObject(i)?.optString("text").orEmpty())
                        }
                    }
                }.getOrDefault("")
                if (deltaText.isNotEmpty()) emit(deltaText)
            }
        }
    }

    suspend fun completeJson(
        apiKey: String,
        customEndpoint: String,
        customModelName: String,
        systemPrompt: String,
        userPrompt: String,
        preferredProvider: DetectedApiProvider? = null
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = ApiDetector.extractCleanKey(apiKey)
        if (cleanKey.isEmpty()) {
            throw CustomApiException("Enter your API key in Voice and Engines to run NLP analysis with this model.")
        }
        val detection = ApiDetector.detectProvider(cleanKey, customEndpoint, preferredProvider)
        if (detection.provider == DetectedApiProvider.UNKNOWN || detection.resolvedEndpoint.isEmpty()) {
            throw CustomApiException("Could not auto-detect an API provider from your key.")
        }
        val modelId = customModelName.trim().ifBlank { detection.provider.defaultModelId }

        when (detection.provider) {
            DetectedApiProvider.ANTHROPIC -> {
                val payload = JSONObject().apply {
                    put("model", modelId)
                    put("max_tokens", 2048)
                    put("system", systemPrompt)
                    put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", userPrompt)))
                }
                val request = Request.Builder()
                    .url("${detection.resolvedEndpoint.trimEnd('/')}/messages")
                    .addHeader("x-api-key", cleanKey)
                    .addHeader("anthropic-version", "2023-06-01")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw CustomApiException(formatHttpError("Anthropic Claude", response.code, body))
                    }
                    val contentArr = JSONObject(body).getJSONArray("content")
                    extractJsonObject(contentArr.getJSONObject(0).getString("text"))
                }
            }
            DetectedApiProvider.GEMINI_API -> {
                val payload = JSONObject().apply {
                    put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                    put("contents", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                    }))
                    put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
                }
                val safeModel = modelId.removePrefix("models/")
                val request = Request.Builder()
                    .url("${detection.resolvedEndpoint.trimEnd('/')}/models/$safeModel:generateContent")
                    .addHeader("x-goog-api-key", cleanKey)
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw CustomApiException(formatHttpError("Google Gemini API", response.code, body))
                    }
                    val text = JSONObject(body)
                        .getJSONArray("candidates")
                        .getJSONObject(0)
                        .getJSONObject("content")
                        .getJSONArray("parts")
                        .getJSONObject(0)
                        .getString("text")
                    extractJsonObject(text)
                }
            }
            else -> {
                val payload = JSONObject().apply {
                    put("model", modelId)
                    put("messages", JSONArray().apply {
                        put(JSONObject().put("role", "system").put("content", systemPrompt))
                        put(JSONObject().put("role", "user").put("content", userPrompt))
                    })
                }
                val request = Request.Builder()
                    .url("${detection.resolvedEndpoint.trimEnd('/')}/chat/completions")
                    .addHeader("Authorization", "Bearer $cleanKey")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw CustomApiException(formatHttpError(detection.provider.displayName, response.code, body))
                    }
                    val text = JSONObject(body)
                        .getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                    extractJsonObject(text)
                }
            }
        }
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
    }

    private fun formatHttpError(providerName: String, code: Int, body: String): String {
        val parsed = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        return when (code) {
            401, 403 -> "$providerName rejected the API key (HTTP $code). Verify it in Voice and Engines."
            429 -> "$providerName rate limit or quota reached (HTTP 429). Switch to Fiber Core or retry shortly."
            404 -> parsed.ifBlank { "Model ID not found on $providerName (HTTP 404). Check the Model ID in Voice and Engines." }
            else -> parsed.ifBlank { "$providerName request failed with HTTP $code." }
        }
    }

    private fun bitmapToBase64Jpeg(bitmap: Bitmap): String {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)
        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }
}
