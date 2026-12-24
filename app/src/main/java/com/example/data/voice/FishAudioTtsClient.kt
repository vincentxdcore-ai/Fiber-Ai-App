package com.example.data.voice

import android.content.Context
import com.example.data.ai.ApiDetector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

class FishAudioTtsClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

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
                IllegalStateException("Add your Fish Audio API key in Voice and Engines to enable Fish Audio Live Voice.")
            )
        }
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Nothing to speak."))
        }

        val resolvedModel = model.trim().ifBlank { "s1" }
        val resolvedEndpoint = ApiDetector.normalizeHttpsEndpoint(endpoint).ifBlank { "https://api.fish.audio" }

        val payload = JSONObject().apply {
            put("text", cleanText)
            put("format", "mp3")
            put("mp3_bitrate", 128)
            put("normalize", true)
            put("latency", "balanced")
            val cleanRef = referenceId.trim()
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
            .addHeader("model", resolvedModel)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        var outFile: File? = null
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errorHint = when (response.code) {
                        401, 403 -> "Fish Audio API key was rejected (HTTP ${response.code})."
                        402 -> "Fish Audio account credit is empty (HTTP 402)."
                        404 -> "Fish Audio voice reference ID was not found (HTTP 404)."
                        429 -> "Fish Audio rate limit reached (HTTP 429). Try again shortly."
                        else -> "Fish Audio synthesis failed (HTTP ${response.code})."
                    }
                    return@withContext Result.failure(IOException(errorHint))
                }

                val body = response.body ?: return@withContext Result.failure(
                    IOException("Fish Audio returned an empty audio response.")
                )
                val target = File(context.cacheDir, "fish_tts_${UUID.randomUUID()}.mp3")
                outFile = target
                body.byteStream().use { input ->
                    FileOutputStream(target).use { output ->
                        input.copyTo(output)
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
}
