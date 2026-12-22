package com.example.data.ai

enum class DetectedApiProvider(
    val displayName: String,
    val defaultEndpoint: String,
    val defaultModelId: String,
    val keyPrefixHint: String
) {
    OPENAI(
        displayName = "OpenAI",
        defaultEndpoint = "https://api.openai.com/v1",
        defaultModelId = "gpt-4o-mini",
        keyPrefixHint = "sk-... or sk-proj-..."
    ),
    ANTHROPIC(
        displayName = "Anthropic Claude",
        defaultEndpoint = "https://api.anthropic.com/v1",
        defaultModelId = "claude-3-5-sonnet-latest",
        keyPrefixHint = "sk-ant-..."
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        defaultEndpoint = "https://openrouter.ai/api/v1",
        defaultModelId = "openai/gpt-4o-mini",
        keyPrefixHint = "sk-or-v1-..."
    ),
    GROQ(
        displayName = "Groq",
        defaultEndpoint = "https://api.groq.com/openai/v1",
        defaultModelId = "llama-3.3-70b-versatile",
        keyPrefixHint = "gsk_..."
    ),
    XAI(
        displayName = "xAI Grok",
        defaultEndpoint = "https://api.x.ai/v1",
        defaultModelId = "grok-2-latest",
        keyPrefixHint = "xai-..."
    ),
    GEMINI_API(
        displayName = "Google Gemini API",
        defaultEndpoint = "https://generativelanguage.googleapis.com/v1beta",
        defaultModelId = "gemini-2.5-flash",
        keyPrefixHint = "AIza..."
    ),
    DEEPSEEK(
        displayName = "DeepSeek",
        defaultEndpoint = "https://api.deepseek.com/v1",
        defaultModelId = "deepseek-chat",
        keyPrefixHint = "sk-..."
    ),
    OPENAI_COMPATIBLE(
        displayName = "Custom OpenAI-Compatible",
        defaultEndpoint = "",
        defaultModelId = "gpt-4o-mini",
        keyPrefixHint = "Custom HTTPS bearer token"
    ),
    UNKNOWN(
        displayName = "Unrecognized",
        defaultEndpoint = "",
        defaultModelId = "",
        keyPrefixHint = ""
    )
}

data class ApiDetectionResult(
    val provider: DetectedApiProvider,
    val extractedKeyLength: Int,
    val maskedKey: String,
    val resolvedEndpoint: String,
    val confidenceLabel: String
)

object ApiDetector {
    private val knownTokenRegex = Regex(
        """(sk-ant-[A-Za-z0-9\-_]{10,}|sk-or-v1-[A-Za-z0-9\-_]{10,}|sk-proj-[A-Za-z0-9\-_]{10,}|sk-svcacct-[A-Za-z0-9\-_]{10,}|gsk_[A-Za-z0-9\-_]{10,}|xai-[A-Za-z0-9\-_]{10,}|AIza[0-9A-Za-z\-_]{20,}|hf_[A-Za-z0-9]{10,}|sk-[A-Za-z0-9\-_]{12,})"""
    )

    /**
     * API Reader: extracts a clean token even if the user pastes a header ("Bearer ..."),
     * a .env assignment ("OPENAI_API_KEY=..."), or surrounding quotes/whitespace.
     */
    fun extractCleanKey(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""

        knownTokenRegex.find(trimmed)?.value?.let { return it }

        var cleaned = trimmed
            .removePrefix("Authorization:")
            .removePrefix("authorization:")
            .trim()
        if (cleaned.startsWith("Bearer ", ignoreCase = true)) {
            cleaned = cleaned.substring(7).trim()
        }
        val eqIdx = cleaned.indexOf('=')
        if (eqIdx in 1..40 && cleaned.substring(0, eqIdx).none { it.isWhitespace() }) {
            cleaned = cleaned.substring(eqIdx + 1).trim()
        }
        return cleaned
            .trim('"', '\'', '`', ' ', '\t', '\n', '\r')
            .takeIf { token -> token.isNotEmpty() && !token.any { ch -> ch.isWhitespace() } }
            ?: ""
    }

    fun maskKey(rawKey: String): String {
        val clean = extractCleanKey(rawKey)
        if (clean.isEmpty()) return ""
        if (clean.length <= 10) return "••••••"
        val prefixLen = minOf(6, clean.length / 3)
        val suffixLen = minOf(4, clean.length / 4)
        return "${clean.take(prefixLen)}••••${clean.takeLast(suffixLen)}"
    }

    fun detectProvider(rawInput: String, customEndpoint: String = ""): ApiDetectionResult {
        val key = extractCleanKey(rawInput)
        val cleanEndpoint = normalizeHttpsEndpoint(customEndpoint)

        if (key.isEmpty()) {
            return ApiDetectionResult(
                provider = DetectedApiProvider.UNKNOWN,
                extractedKeyLength = 0,
                maskedKey = "",
                resolvedEndpoint = cleanEndpoint,
                confidenceLabel = "Enter or paste an API key to auto-detect."
            )
        }

        val provider = when {
            key.startsWith("sk-ant-") -> DetectedApiProvider.ANTHROPIC
            key.startsWith("sk-or-v1-") -> DetectedApiProvider.OPENROUTER
            key.startsWith("gsk_") -> DetectedApiProvider.GROQ
            key.startsWith("xai-") -> DetectedApiProvider.XAI
            key.startsWith("AIza") -> DetectedApiProvider.GEMINI_API
            key.startsWith("sk-proj-") || key.startsWith("sk-svcacct-") -> DetectedApiProvider.OPENAI
            key.startsWith("sk-") && cleanEndpoint.contains("deepseek", ignoreCase = true) ->
                DetectedApiProvider.DEEPSEEK
            key.startsWith("sk-") && cleanEndpoint.isEmpty() -> DetectedApiProvider.OPENAI
            key.startsWith("hf_") && cleanEndpoint.isEmpty() -> DetectedApiProvider.OPENAI_COMPATIBLE
            cleanEndpoint.isNotEmpty() -> DetectedApiProvider.OPENAI_COMPATIBLE
            else -> DetectedApiProvider.UNKNOWN
        }

        val resolvedEndpoint = when {
            cleanEndpoint.isNotEmpty() -> cleanEndpoint
            provider == DetectedApiProvider.OPENAI_COMPATIBLE && key.startsWith("hf_") ->
                "https://router.huggingface.co/v1"
            else -> provider.defaultEndpoint
        }

        val label = when (provider) {
            DetectedApiProvider.UNKNOWN ->
                "Key read (${maskKey(key)}), provider not recognized. Add an HTTPS base URL or use a standard key."
            DetectedApiProvider.OPENAI_COMPATIBLE ->
                "Detected: ${provider.displayName} (${maskKey(key)})"
            else ->
                "Auto-detected: ${provider.displayName} (${maskKey(key)})"
        }

        return ApiDetectionResult(
            provider = provider,
            extractedKeyLength = key.length,
            maskedKey = maskKey(key),
            resolvedEndpoint = resolvedEndpoint,
            confidenceLabel = label
        )
    }

    fun normalizeHttpsEndpoint(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("https://", ignoreCase = true)) trimmed else ""
    }
}
