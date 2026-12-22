package com.example.data.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

sealed interface ApiCheckState {
    data object Idle : ApiCheckState
    data class Checking(val providerName: String) : ApiCheckState
    data class OnlineValid(
        val provider: DetectedApiProvider,
        val latencyMs: Long,
        val discoveredModels: List<String>,
        val summary: String
    ) : ApiCheckState

    data class OnlineInvalidKey(
        val provider: DetectedApiProvider,
        val httpCode: Int,
        val latencyMs: Long,
        val message: String
    ) : ApiCheckState

    data class OnlineRateLimited(
        val provider: DetectedApiProvider,
        val latencyMs: Long,
        val message: String
    ) : ApiCheckState

    data class OfflineOrError(
        val provider: DetectedApiProvider,
        val message: String
    ) : ApiCheckState
}

object ApiHealthChecker {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun checkOnline(
        rawKey: String,
        customEndpoint: String = ""
    ): ApiCheckState = withContext(Dispatchers.IO) {
        val cleanKey = ApiDetector.extractCleanKey(rawKey)
        if (cleanKey.isEmpty()) {
            return@withContext ApiCheckState.OfflineOrError(
                provider = DetectedApiProvider.UNKNOWN,
                message = "The API box is blank. Paste an API key first."
            )
        }

        if (customEndpoint.trim().isNotEmpty() &&
            !customEndpoint.trim().startsWith("https://", ignoreCase = true)
        ) {
            return@withContext ApiCheckState.OfflineOrError(
                provider = DetectedApiProvider.UNKNOWN,
                message = "Custom base URL must start with https:// to protect your API key."
            )
        }

        val detection = ApiDetector.detectProvider(cleanKey, customEndpoint)
        if (detection.provider == DetectedApiProvider.UNKNOWN || detection.resolvedEndpoint.isEmpty()) {
            return@withContext ApiCheckState.OfflineOrError(
                provider = DetectedApiProvider.UNKNOWN,
                message = "Could not auto-detect an endpoint for this key. Add an https:// base URL or paste an OpenAI, Anthropic, Groq, OpenRouter, xAI, or Gemini key."
            )
        }

        val probeUrl = "${detection.resolvedEndpoint.trimEnd('/')}/models"
        val requestBuilder = Request.Builder()
            .url(probeUrl)
            .get()

        when (detection.provider) {
            DetectedApiProvider.ANTHROPIC -> {
                requestBuilder
                    .addHeader("x-api-key", cleanKey)
                    .addHeader("anthropic-version", "2023-06-01")
            }
            DetectedApiProvider.GEMINI_API -> {
                requestBuilder.addHeader("x-goog-api-key", cleanKey)
            }
            else -> {
                requestBuilder.addHeader("Authorization", "Bearer $cleanKey")
            }
        }

        val startMs = System.currentTimeMillis()
        try {
            client.newCall(requestBuilder.build()).execute().use { response ->
                val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val body = response.body?.string().orEmpty()
                when {
                    response.isSuccessful -> {
                        val models = parseDiscoveredModels(detection.provider, body)
                        val modelPreview = if (models.isNotEmpty()) {
                            " • ${models.size} models found"
                        } else {
                            ""
                        }
                        ApiCheckState.OnlineValid(
                            provider = detection.provider,
                            latencyMs = latency,
                            discoveredModels = models,
                            summary = "${detection.provider.displayName} is online (${latency}ms)$modelPreview"
                        )
                    }
                    response.code == 401 || response.code == 403 -> {
                        ApiCheckState.OnlineInvalidKey(
                            provider = detection.provider,
                            httpCode = response.code,
                            latencyMs = latency,
                            message = "${detection.provider.displayName} is online (${latency}ms), but the key was rejected (HTTP ${response.code})."
                        )
                    }
                    response.code == 429 -> {
                        ApiCheckState.OnlineRateLimited(
                            provider = detection.provider,
                            latencyMs = latency,
                            message = "${detection.provider.displayName} is online (${latency}ms), currently rate-limited (HTTP 429)."
                        )
                    }
                    else -> {
                        ApiCheckState.OfflineOrError(
                            provider = detection.provider,
                            message = "${detection.provider.displayName} returned HTTP ${response.code}."
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            ApiCheckState.OfflineOrError(
                provider = detection.provider,
                message = "Offline or DNS unreachable for ${detection.provider.displayName}."
            )
        } catch (_: SocketTimeoutException) {
            ApiCheckState.OfflineOrError(
                provider = detection.provider,
                message = "${detection.provider.displayName} timed out. Check your internet connection."
            )
        } catch (e: IOException) {
            ApiCheckState.OfflineOrError(
                provider = detection.provider,
                message = e.localizedMessage ?: "Network error contacting ${detection.provider.displayName}."
            )
        }
    }

    private fun parseDiscoveredModels(provider: DetectedApiProvider, body: String): List<String> {
        return runCatching {
            val root = JSONObject(body)
            val result = mutableListOf<String>()
            when (provider) {
                DetectedApiProvider.GEMINI_API -> {
                    val arr = root.optJSONArray("models")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val name = arr.optJSONObject(i)?.optString("name").orEmpty()
                                .removePrefix("models/")
                            if (name.isNotBlank()) result += name
                        }
                    }
                }
                else -> {
                    val arr = root.optJSONArray("data")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val id = arr.optJSONObject(i)?.optString("id").orEmpty()
                            if (id.isNotBlank()) result += id
                        }
                    }
                }
            }
            result.distinct().take(12)
        }.getOrDefault(emptyList())
    }
}
