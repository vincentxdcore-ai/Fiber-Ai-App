package com.example.data.voice

import com.example.data.ai.ApiDetector
import com.example.data.network.FiberHttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

enum class VoiceApiProvider(
    val displayName: String,
    val defaultEndpoint: String,
    val defaultModel: String,
    val supportedModels: List<String>,
    val modelPlaceholder: String,
    val voiceIdLabel: String,
    val voiceIdPlaceholder: String
) {
    FISH_AUDIO(
        displayName = "Fish Audio",
        defaultEndpoint = "https://api.fish.audio",
        defaultModel = "s1",
        supportedModels = listOf("s1", "s1-mini", "speech-1.6", "speech-1.5", "speech-1.4"),
        modelPlaceholder = "e.g. s1, speech-1.6, speech-1.5",
        voiceIdLabel = "Voice ID (reference_id)",
        voiceIdPlaceholder = "e.g. 8ccfe37143c2450bacc72dbf643fd270"
    );

    companion object {
        fun isModelSupported(model: String, provider: VoiceApiProvider = FISH_AUDIO): Boolean {
            val clean = model.trim().lowercase()
            if (clean.isEmpty()) return false
            return provider.supportedModels.any { it.lowercase() == clean }
        }
    }
}

data class VoiceModelSummary(
    val id: String,
    val title: String,
    val state: String = ""
)

sealed interface VoiceScanState {
    data object Idle : VoiceScanState
    data object Scanning : VoiceScanState
    data class Result(
        val apiActive: Boolean,
        val apiLatencyMs: Long,
        val creditBalance: String?,
        val modelName: String,
        val modelSupported: Boolean,
        val modelStatusNote: String,
        val voiceId: String,
        val voiceFound: Boolean?,
        val voiceTitle: String?,
        val voiceStatusNote: String,
        val discoveredVoices: List<VoiceModelSummary>,
        val summary: String,
        val errorMessage: String? = null
    ) : VoiceScanState {
        val isFullyReady: Boolean
            get() = apiActive && modelSupported && (voiceId.isBlank() || voiceFound == true)
    }
}

object VoiceApiScanner {

    fun parseModelLookup(body: String, fallbackId: String): VoiceModelSummary? {
        if (body.isBlank()) return null
        return runCatching {
            val json = JSONObject(body)
            val id = json.optString("_id").ifBlank { json.optString("id") }.ifBlank { fallbackId }.trim()
            val title = json.optString("title").ifBlank { json.optString("name") }.ifBlank { "Voice $id" }.trim()
            val state = json.optString("state").trim()
            if (id.isNotBlank()) VoiceModelSummary(id = id, title = title, state = state) else null
        }.getOrNull()
    }

    fun parseDiscoveredVoices(body: String): List<VoiceModelSummary> {
        if (body.isBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(body)
            val items = root.optJSONArray("items") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until items.length()) {
                    val obj = items.optJSONObject(i) ?: continue
                    val id = obj.optString("_id").trim()
                    val title = obj.optString("title").ifBlank { id.take(10) }.trim()
                    val state = obj.optString("state").trim()
                    if (id.isNotBlank()) {
                        add(VoiceModelSummary(id = id, title = title, state = state))
                    }
                }
            }.distinctBy { it.id }.take(8)
        }.getOrDefault(emptyList())
    }

    fun parseCreditBalance(body: String): String? {
        if (body.isBlank()) return null
        return runCatching {
            val json = JSONObject(body)
            val raw = when {
                json.has("credit") -> json.optString("credit")
                json.has("balance") -> json.optString("balance")
                else -> ""
            }.trim()
            raw.takeIf { it.isNotEmpty() && it != "null" }
        }.getOrNull()
    }

    suspend fun scanFishAudio(
        rawApiKey: String,
        modelName: String,
        voiceId: String,
        customEndpoint: String = ""
    ): VoiceScanState.Result = withContext(Dispatchers.IO) {
        val cleanKey = ApiDetector.extractCleanKey(rawApiKey)
        val cleanModel = modelName.trim().ifBlank { VoiceApiProvider.FISH_AUDIO.defaultModel }
        val cleanVoiceId = voiceId.trim()
        val baseUrl = ApiDetector.normalizeHttpsEndpoint(customEndpoint)
            .ifBlank { VoiceApiProvider.FISH_AUDIO.defaultEndpoint }
            .trimEnd('/')

        val modelSupported = VoiceApiProvider.isModelSupported(cleanModel, VoiceApiProvider.FISH_AUDIO)
        val modelStatusNote = if (modelSupported) {
            "Model '$cleanModel' is supported by Fish Audio."
        } else {
            "Model '$cleanModel' is not in Fish Audio's known list (${VoiceApiProvider.FISH_AUDIO.supportedModels.joinToString(", ")})."
        }

        if (cleanKey.isEmpty()) {
            return@withContext VoiceScanState.Result(
                apiActive = false,
                apiLatencyMs = 0L,
                creditBalance = null,
                modelName = cleanModel,
                modelSupported = modelSupported,
                modelStatusNote = modelStatusNote,
                voiceId = cleanVoiceId,
                voiceFound = null,
                voiceTitle = null,
                voiceStatusNote = "Add a Fish Audio API key first to scan voice availability.",
                discoveredVoices = emptyList(),
                summary = "Voice API box is blank.",
                errorMessage = "Paste your Fish Audio API key to scan."
            )
        }

        if (customEndpoint.trim().isNotEmpty() &&
            !customEndpoint.trim().startsWith("https://", ignoreCase = true)
        ) {
            return@withContext VoiceScanState.Result(
                apiActive = false,
                apiLatencyMs = 0L,
                creditBalance = null,
                modelName = cleanModel,
                modelSupported = modelSupported,
                modelStatusNote = modelStatusNote,
                voiceId = cleanVoiceId,
                voiceFound = null,
                voiceTitle = null,
                voiceStatusNote = "Custom endpoint must start with https://.",
                discoveredVoices = emptyList(),
                summary = "Invalid endpoint URL.",
                errorMessage = "Endpoint must start with https://."
            )
        }

        // Step 1: Verify Voice API key is active via wallet credit endpoint
        val creditReq = Request.Builder()
            .url("$baseUrl/wallet/self/api-credit")
            .addHeader("Authorization", "Bearer $cleanKey")
            .get()
            .build()

        val startMs = System.currentTimeMillis()
        var latencyMs: Long
        var creditBalance: String? = null
        try {
            FiberHttpClient.healthCheck.newCall(creditReq).execute().use { resp ->
                latencyMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val body = resp.body?.string().orEmpty()
                when {
                    resp.isSuccessful -> {
                        creditBalance = parseCreditBalance(body)
                    }
                    resp.code == 401 || resp.code == 403 -> {
                        return@withContext VoiceScanState.Result(
                            apiActive = false,
                            apiLatencyMs = latencyMs,
                            creditBalance = null,
                            modelName = cleanModel,
                            modelSupported = modelSupported,
                            modelStatusNote = modelStatusNote,
                            voiceId = cleanVoiceId,
                            voiceFound = null,
                            voiceTitle = null,
                            voiceStatusNote = "Voice check skipped because the API key was rejected.",
                            discoveredVoices = emptyList(),
                            summary = "API key rejected (HTTP ${resp.code}).",
                            errorMessage = "Fish Audio rejected this API key (HTTP ${resp.code})."
                        )
                    }
                    resp.code == 429 -> {
                        return@withContext VoiceScanState.Result(
                            apiActive = false,
                            apiLatencyMs = latencyMs,
                            creditBalance = null,
                            modelName = cleanModel,
                            modelSupported = modelSupported,
                            modelStatusNote = modelStatusNote,
                            voiceId = cleanVoiceId,
                            voiceFound = null,
                            voiceTitle = null,
                            voiceStatusNote = "Rate limited while checking voice.",
                            discoveredVoices = emptyList(),
                            summary = "Fish Audio rate limited (HTTP 429).",
                            errorMessage = "Rate limited (HTTP 429). Wait a moment and scan again."
                        )
                    }
                    else -> {
                        return@withContext VoiceScanState.Result(
                            apiActive = false,
                            apiLatencyMs = latencyMs,
                            creditBalance = null,
                            modelName = cleanModel,
                            modelSupported = modelSupported,
                            modelStatusNote = modelStatusNote,
                            voiceId = cleanVoiceId,
                            voiceFound = null,
                            voiceTitle = null,
                            voiceStatusNote = "Could not reach voice catalog.",
                            discoveredVoices = emptyList(),
                            summary = "Fish Audio returned HTTP ${resp.code}.",
                            errorMessage = "Voice API returned HTTP ${resp.code}."
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            return@withContext VoiceScanState.Result(
                apiActive = false,
                apiLatencyMs = 0L,
                creditBalance = null,
                modelName = cleanModel,
                modelSupported = modelSupported,
                modelStatusNote = modelStatusNote,
                voiceId = cleanVoiceId,
                voiceFound = null,
                voiceTitle = null,
                voiceStatusNote = "Offline or DNS unreachable.",
                discoveredVoices = emptyList(),
                summary = "Offline — cannot reach Fish Audio.",
                errorMessage = "Check your internet connection and try again."
            )
        } catch (_: SocketTimeoutException) {
            return@withContext VoiceScanState.Result(
                apiActive = false,
                apiLatencyMs = 0L,
                creditBalance = null,
                modelName = cleanModel,
                modelSupported = modelSupported,
                modelStatusNote = modelStatusNote,
                voiceId = cleanVoiceId,
                voiceFound = null,
                voiceTitle = null,
                voiceStatusNote = "Request timed out.",
                discoveredVoices = emptyList(),
                summary = "Fish Audio timed out.",
                errorMessage = "Connection timed out. Try scanning again."
            )
        } catch (e: IOException) {
            return@withContext VoiceScanState.Result(
                apiActive = false,
                apiLatencyMs = 0L,
                creditBalance = null,
                modelName = cleanModel,
                modelSupported = modelSupported,
                modelStatusNote = modelStatusNote,
                voiceId = cleanVoiceId,
                voiceFound = null,
                voiceTitle = null,
                voiceStatusNote = "Network error.",
                discoveredVoices = emptyList(),
                summary = "Network error.",
                errorMessage = e.localizedMessage ?: "Network error contacting Fish Audio."
            )
        }

        // Step 2: Check whether the typed Voice ID exists and is accessible
        var voiceFound: Boolean? = null
        var voiceTitle: String? = null
        var voiceStatusNote: String

        if (cleanVoiceId.isNotEmpty()) {
            val lookupReq = Request.Builder()
                .url("$baseUrl/model/$cleanVoiceId")
                .addHeader("Authorization", "Bearer $cleanKey")
                .get()
                .build()
            val lookupResult = runCatching {
                FiberHttpClient.healthCheck.newCall(lookupReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    when {
                        resp.isSuccessful -> {
                            val summary = parseModelLookup(body, cleanVoiceId)
                            Triple(true, summary?.title ?: "Voice $cleanVoiceId", summary?.state.orEmpty())
                        }
                        resp.code == 404 -> Triple(false, null, "404")
                        resp.code == 403 -> Triple(false, null, "403")
                        else -> Triple(null, null, "HTTP ${resp.code}")
                    }
                }
            }.getOrElse { Triple(null, null, "network") }

            voiceFound = lookupResult.first
            voiceTitle = lookupResult.second
            voiceStatusNote = when {
                lookupResult.first == true -> {
                    val stateSuffix = lookupResult.third.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    "Found: ${lookupResult.second}$stateSuffix"
                }
                lookupResult.third == "404" -> "Voice ID '$cleanVoiceId' was not found on Fish Audio."
                lookupResult.third == "403" -> "Voice ID '$cleanVoiceId' is private or restricted for this key."
                else -> "Could not verify Voice ID (${lookupResult.third})."
            }
        } else {
            voiceStatusNote = "No Voice ID entered — Fish Audio will use its default voice."
        }

        // Step 3: Fetch popular/accessible voices so user can tap any discovered voice
        val discoveredVoices = runCatching {
            val listReq = Request.Builder()
                .url("$baseUrl/model?page_size=8&sort_by=task_count")
                .addHeader("Authorization", "Bearer $cleanKey")
                .get()
                .build()
            FiberHttpClient.healthCheck.newCall(listReq).execute().use { resp ->
                if (!resp.isSuccessful) emptyList()
                else parseDiscoveredVoices(resp.body?.string().orEmpty())
            }
        }.getOrDefault(emptyList())

        val summary = when {
            modelSupported && (cleanVoiceId.isBlank() || voiceFound == true) ->
                "Voice API active (${latencyMs}ms) • Model & voice ready"
            !modelSupported ->
                "API active (${latencyMs}ms) • Unsupported model '$cleanModel'"
            voiceFound == false ->
                "API active (${latencyMs}ms) • Voice ID not found"
            else ->
                "Voice API active (${latencyMs}ms)"
        }

        VoiceScanState.Result(
            apiActive = true,
            apiLatencyMs = latencyMs,
            creditBalance = creditBalance,
            modelName = cleanModel,
            modelSupported = modelSupported,
            modelStatusNote = modelStatusNote,
            voiceId = cleanVoiceId,
            voiceFound = voiceFound,
            voiceTitle = voiceTitle,
            voiceStatusNote = voiceStatusNote,
            discoveredVoices = discoveredVoices,
            summary = summary
        )
    }
}
