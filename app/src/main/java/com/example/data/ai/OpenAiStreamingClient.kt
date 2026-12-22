package com.example.data.ai

import android.graphics.Bitmap
import android.util.Base64
import com.example.BuildConfig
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

class OpenAiException(message: String) : Exception(message)

class OpenAiStreamingClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val endpoint = "https://api.openai.com/v1/chat/completions"

    fun streamChat(
        modelId: String,
        systemPrompt: String,
        history: List<ChatTurn>,
        userMessage: String,
        imageBitmap: Bitmap? = null
    ): Flow<String> = flow {
        val apiKey = BuildConfig.OPENAI_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == "MY_OPENAI_API_KEY") {
            throw OpenAiException(
                "OpenAI access is not configured yet. Add OPENAI_API_KEY in the AI Studio Secrets panel, or switch to Fiber Core for instant built-in AI."
            )
        }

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
                        put("text", userMessage.ifBlank { "Describe what you see in this image clearly and concisely." })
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
            if (!modelId.startsWith("o3")) {
                put("temperature", 0.65)
            }
        }

        val request = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errorBody = response.body?.string().orEmpty()
                val detail = extractErrorMessage(errorBody, response.code)
                throw OpenAiException(detail)
            }

            val source = response.body?.source()
                ?: throw OpenAiException("OpenAI returned an empty stream.")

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

                if (deltaText.isNotEmpty()) {
                    emit(deltaText)
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun completeJson(
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.OPENAI_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == "MY_OPENAI_API_KEY") {
            throw OpenAiException(
                "Add OPENAI_API_KEY in the AI Studio Secrets panel to run NLP analysis with OpenAI."
            )
        }

        val effectiveModel = if (modelId.startsWith("o3")) "gpt-4o-mini" else modelId
        val payload = JSONObject().apply {
            put("model", effectiveModel)
            put("response_format", JSONObject().put("type", "json_object"))
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                put(JSONObject().put("role", "user").put("content", userPrompt))
            })
        }

        val request = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw OpenAiException(extractErrorMessage(body, response.code))
            }
            val root = JSONObject(body)
            val choices = root.getJSONArray("choices")
            choices.getJSONObject(0).getJSONObject("message").getString("content")
        }
    }

    private fun extractErrorMessage(body: String, code: Int): String {
        val parsed = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        return when (code) {
            401 -> "OpenAI API key was rejected (401). Verify OPENAI_API_KEY in the Secrets panel."
            429 -> "OpenAI rate limit or quota reached (429). Switch to Fiber Core or retry shortly."
            404 -> parsed.ifBlank { "Selected OpenAI model is unavailable for this key." }
            else -> parsed.ifBlank { "OpenAI request failed with HTTP $code." }
        }
    }

    private fun bitmapToBase64Jpeg(bitmap: Bitmap): String {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)
        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }
}
