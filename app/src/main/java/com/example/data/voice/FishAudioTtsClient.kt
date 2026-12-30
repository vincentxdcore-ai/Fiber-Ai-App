package com.example.data.voice

import android.content.Context
import com.example.data.ai.ApiDetector
import com.example.data.network.FiberHttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

class FishAudioTtsClient {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun synthesizeSpeech(
        context: Context,
        text: String,
        apiKey: String,
        referenceId: String = "",
        model: String = "s1",
        speed: Float = 1.0f,
        endpoint: String = "https://api.fish.audio"
    ): Result<File> = withContext(Dispatchers.IO) {
        val cleanKey = ApiDetector.extractCleanKey(apiKey)
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("Add your Voice API key in the Voice API tab to enable Fish Audio.")
            )
        }
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Nothing to speak."))
        }

        val resolvedModel = model.trim().ifBlank { "s1" }
        val resolvedEndpoint = ApiDetector.normalizeHttpsEndpoint(endpoint).ifBlank { "https://api.fish.audio" }
        val cleanRef = referenceId.trim()

        val payload = JSONObject().apply {
            put("text", cleanText)
            put("format", "mp3")
            put("mp3_bitrate", 64)
            put("chunk_length", 120)
            put("normalize", true)
            put("latency", "low")
            if (cleanRef.isNotEmpty()) {
                put("reference_id", cleanRef)
            }
            put("prosody", JSONObject().apply {
                put("speed", speed.coerceIn(0.5f, 2.0f).toDouble())
                put("volume", 0)
            })
        }

        val request = Request.Builder()
            .url("$resolvedEndpoint/v1/tts")
            .addHeader("Authorization", "Bearer $cleanKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "audio/mpeg")
            .addHeader("model", resolvedModel)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        var outFile: File? = null
        try {
            FiberHttpClient.voiceDownload.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val rawBody = response.body?.string().orEmpty()
                    val serverDetail = extractErrorDetail(rawBody)
                    val errorHint = when (response.code) {
                        401, 403 -> serverDetail.ifBlank {
                            "Fish Audio API key was rejected (HTTP ${response.code})."
                        }
                        402 -> serverDetail.ifBlank {
                            "Fish Audio account credit is empty (HTTP 402)."
                        }
                        404 -> serverDetail.ifBlank {
                            "Voice model or ID '$cleanRef' was not found (HTTP 404). Check the Voice API tab."
                        }
                        400, 422 -> serverDetail.ifBlank {
                            "Voice model '$resolvedModel' or request was rejected (HTTP ${response.code})."
                        }
                        429 -> "Fish Audio rate limit reached (HTTP 429). Try again shortly."
                        else -> serverDetail.ifBlank {
                            "Fish Audio synthesis failed (HTTP ${response.code})."
                        }
                    }
                    return@withContext Result.failure(IOException(errorHint))
                }

                val body = response.body ?: return@withContext Result.failure(
                    IOException("Fish Audio returned an empty audio response.")
                )
                val target = File(context.cacheDir, "fish_tts_${UUID.randomUUID()}.mp3")
                outFile = target
                val buffer = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    BufferedOutputStream(FileOutputStream(target), 16 * 1024).use { output ->
                        var read = input.read(buffer)
                        while (read >= 0) {
                            output.write(buffer, 0, read)
                            read = input.read(buffer)
                        }
                        output.flush()
                    }
                }
                if (!target.exists() || target.length() == 0L) {
                    target.delete()
                    return@withContext Result.failure(IOException("Fish Audio produced empty audio."))
                }
                Result.success(target)
            }
        } catch (e: CancellationException) {
            outFile?.delete()
            throw e
        } catch (e: Exception) {
            outFile?.delete()
            Result.failure(
                IOException(e.localizedMessage ?: "Network error contacting Fish Audio.")
            )
        }
    }

    private fun extractErrorDetail(body: String): String {
        if (body.isBlank()) return ""
        return runCatching {
            val json = JSONObject(body)
            json.optString("message").ifBlank {
                json.optString("detail").ifBlank {
                    json.optJSONObject("error")?.optString("message").orEmpty()
                }
            }
        }.getOrDefault("").take(180)
    }
}
