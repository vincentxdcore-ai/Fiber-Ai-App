package com.example.data.ai

enum class DetectedApiProvider(
    val displayName: String,
    val shortBadge: String,
    val defaultEndpoint: String,
    val defaultModelId: String,
    val keyPrefixHint: String,
    val isVoiceProvider: Boolean = false
) {
    OPENAI(
        displayName = "ChatGPT (OpenAI)",
        shortBadge = "ChatGPT",
        defaultEndpoint = "https://api.openai.com/v1",
        defaultModelId = "gpt-4o-mini",
        keyPrefixHint = "sk-... or sk-proj-..."
    ),
    ANTHROPIC(
        displayName = "Claude (Anthropic)",
        shortBadge = "Claude",
        defaultEndpoint = "https://api.anthropic.com/v1",
        defaultModelId = "claude-3-5-sonnet-latest",
        keyPrefixHint = "sk-ant-..."
    ),
    GEMINI_API(
        displayName = "Google Gemini API",
        shortBadge = "Gemini API",
        defaultEndpoint = "https://generativelanguage.googleapis.com/v1beta",
        defaultModelId = "gemini-2.5-flash",
        keyPrefixHint = "AIza..."
    ),
    XAI(
        displayName = "Grok (xAI)",
        shortBadge = "Grok",
        defaultEndpoint = "https://api.x.ai/v1",
        defaultModelId = "grok-2-latest",
        keyPrefixHint = "xai-..."
    ),
    META_AI(
        displayName = "Meta AI (Llama)",
        shortBadge = "Meta AI",
        defaultEndpoint = "https://api.llama.com/compat/v1",
        defaultModelId = "Llama-3.3-70B-Instruct",
        keyPrefixHint = "LLM|..."
    ),
    GROQ(
        displayName = "Groq",
        shortBadge = "Groq",
        defaultEndpoint = "https://api.groq.com/openai/v1",
        defaultModelId = "llama-3.3-70b-versatile",
        keyPrefixHint = "gsk_..."
    ),
    DEEPSEEK(
        displayName = "DeepSeek",
        shortBadge = "DeepSeek",
        defaultEndpoint = "https://api.deepseek.com/v1",
        defaultModelId = "deepseek-chat",
        keyPrefixHint = "sk-..."
    ),
    MISTRAL(
        displayName = "Mistral AI",
        shortBadge = "Mistral",
        defaultEndpoint = "https://api.mistral.ai/v1",
        defaultModelId = "mistral-large-latest",
        keyPrefixHint = "Mistral API key"
    ),
    PERPLEXITY(
        displayName = "Perplexity",
        shortBadge = "Perplexity",
        defaultEndpoint = "https://api.perplexity.ai",
        defaultModelId = "sonar-pro",
        keyPrefixHint = "pplx-..."
    ),
    COHERE(
        displayName = "Cohere",
        shortBadge = "Cohere",
        defaultEndpoint = "https://api.cohere.ai/compatibility/v1",
        defaultModelId = "command-r-plus",
        keyPrefixHint = "Cohere key"
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        shortBadge = "OpenRouter",
        defaultEndpoint = "https://openrouter.ai/api/v1",
        defaultModelId = "openrouter/auto",
        keyPrefixHint = "sk-or-v1-..."
    ),
    TOGETHER(
        displayName = "Together AI",
        shortBadge = "Together",
        defaultEndpoint = "https://api.together.xyz/v1",
        defaultModelId = "meta-llama/Llama-3.3-70B-Instruct-Turbo",
        keyPrefixHint = "tgp_v1_..."
    ),
    FIREWORKS(
        displayName = "Fireworks AI",
        shortBadge = "Fireworks",
        defaultEndpoint = "https://api.fireworks.ai/inference/v1",
        defaultModelId = "accounts/fireworks/models/llama-v3p3-70b-instruct",
        keyPrefixHint = "fw_..."
    ),
    HUGGINGFACE(
        displayName = "Hugging Face",
        shortBadge = "HuggingFace",
        defaultEndpoint = "https://router.huggingface.co/v1",
        defaultModelId = "meta-llama/Llama-3.3-70B-Instruct",
        keyPrefixHint = "hf_..."
    ),
    FISH_AUDIO(
        displayName = "Fish Audio (Live Voice)",
        shortBadge = "Fish Audio",
        defaultEndpoint = "https://api.fish.audio",
        defaultModelId = "s1",
        keyPrefixHint = "Fish Audio API key",
        isVoiceProvider = true
    ),
    OPENAI_COMPATIBLE(
        displayName = "Custom HTTPS API",
        shortBadge = "Custom",
        defaultEndpoint = "",
        defaultModelId = "gpt-4o-mini",
        keyPrefixHint = "Custom HTTPS bearer token"
    ),
    UNKNOWN(
        displayName = "Unrecognized",
        shortBadge = "Unknown",
        defaultEndpoint = "",
        defaultModelId = "",
        keyPrefixHint = ""
    );

    companion object {
        val selectableProviders: List<DetectedApiProvider> = entries.filter { it != UNKNOWN }
    }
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
        """(sk-ant-[A-Za-z0-9\-_]{10,}|sk-or-v1-[A-Za-z0-9\-_]{10,}|sk-proj-[A-Za-z0-9\-_]{10,}|sk-svcacct-[A-Za-z0-9\-_]{10,}|gsk_[A-Za-z0-9\-_]{10,}|xai-[A-Za-z0-9\-_]{10,}|pplx-[A-Za-z0-9\-_]{10,}|tgp_v1_[A-Za-z0-9\-_]{10,}|fw_[A-Za-z0-9\-_]{10,}|LLM\|[A-Za-z0-9|_\-]{10,}|AIza[0-9A-Za-z\-_]{20,}|hf_[A-Za-z0-9]{10,}|sk-[A-Za-z0-9\-_]{12,})"""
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

    fun detectProvider(
        rawInput: String,
        customEndpoint: String = "",
        preferredProvider: DetectedApiProvider? = null
    ): ApiDetectionResult {
        val key = extractCleanKey(rawInput)
        val cleanEndpoint = normalizeHttpsEndpoint(customEndpoint)

        if (key.isEmpty()) {
            val targetName = preferredProvider?.takeIf { it != DetectedApiProvider.UNKNOWN }?.displayName
            val label = if (targetName != null) {
                "Selected $targetName. Paste or enter your API key in the blank box."
            } else {
                "Enter or paste an API key to auto-detect (Claude, Gemini, ChatGPT, Grok, Meta AI, etc.)."
            }
            return ApiDetectionResult(
                provider = preferredProvider ?: DetectedApiProvider.UNKNOWN,
                extractedKeyLength = 0,
                maskedKey = "",
                resolvedEndpoint = cleanEndpoint.ifEmpty { preferredProvider?.defaultEndpoint.orEmpty() },
                confidenceLabel = label
            )
        }

        val autoDetected = when {
            key.startsWith("sk-ant-") -> DetectedApiProvider.ANTHROPIC
            key.startsWith("sk-or-v1-") -> DetectedApiProvider.OPENROUTER
            key.startsWith("gsk_") -> DetectedApiProvider.GROQ
            key.startsWith("xai-") -> DetectedApiProvider.XAI
            key.startsWith("pplx-") -> DetectedApiProvider.PERPLEXITY
            key.startsWith("LLM|") -> DetectedApiProvider.META_AI
            key.startsWith("tgp_v1_") -> DetectedApiProvider.TOGETHER
            key.startsWith("fw_") -> DetectedApiProvider.FIREWORKS
            key.startsWith("AIza") -> DetectedApiProvider.GEMINI_API
            key.startsWith("hf_") -> DetectedApiProvider.HUGGINGFACE
            key.startsWith("sk-proj-") || key.startsWith("sk-svcacct-") -> DetectedApiProvider.OPENAI
            key.startsWith("sk-") && cleanEndpoint.contains("deepseek", ignoreCase = true) ->
                DetectedApiProvider.DEEPSEEK
            key.startsWith("sk-") -> DetectedApiProvider.OPENAI
            else -> detectFromEndpoint(cleanEndpoint)
        }

        val resolvedProvider = when {
            preferredProvider != null && preferredProvider != DetectedApiProvider.UNKNOWN -> preferredProvider
            autoDetected != DetectedApiProvider.UNKNOWN -> autoDetected
            cleanEndpoint.isNotEmpty() -> DetectedApiProvider.OPENAI_COMPATIBLE
            else -> DetectedApiProvider.UNKNOWN
        }

        val resolvedEndpoint = cleanEndpoint.ifEmpty { resolvedProvider.defaultEndpoint }

        val label = when {
            preferredProvider != null && preferredProvider != DetectedApiProvider.UNKNOWN ->
                "Using ${resolvedProvider.displayName} (${maskKey(key)})"
            resolvedProvider == DetectedApiProvider.UNKNOWN ->
                "Key read (${maskKey(key)}). Tap a provider chip above (Meta AI, DeepSeek, Mistral, Cohere) or enter an https:// URL."
            else ->
                "Auto-detected: ${resolvedProvider.displayName} (${maskKey(key)})"
        }

        return ApiDetectionResult(
            provider = resolvedProvider,
            extractedKeyLength = key.length,
            maskedKey = maskKey(key),
            resolvedEndpoint = resolvedEndpoint,
            confidenceLabel = label
        )
    }

    private fun detectFromEndpoint(endpoint: String): DetectedApiProvider {
        if (endpoint.isEmpty()) return DetectedApiProvider.UNKNOWN
        val lower = endpoint.lowercase()
        return when {
            "anthropic" in lower -> DetectedApiProvider.ANTHROPIC
            "generativelanguage.googleapis.com" in lower -> DetectedApiProvider.GEMINI_API
            "api.x.ai" in lower -> DetectedApiProvider.XAI
            "llama.com" in lower -> DetectedApiProvider.META_AI
            "groq.com" in lower -> DetectedApiProvider.GROQ
            "deepseek" in lower -> DetectedApiProvider.DEEPSEEK
            "mistral" in lower -> DetectedApiProvider.MISTRAL
            "perplexity" in lower -> DetectedApiProvider.PERPLEXITY
            "cohere" in lower -> DetectedApiProvider.COHERE
            "openrouter" in lower -> DetectedApiProvider.OPENROUTER
            "together" in lower -> DetectedApiProvider.TOGETHER
            "fireworks" in lower -> DetectedApiProvider.FIREWORKS
            "huggingface" in lower -> DetectedApiProvider.HUGGINGFACE
            "fish.audio" in lower -> DetectedApiProvider.FISH_AUDIO
            "openai.com" in lower -> DetectedApiProvider.OPENAI
            else -> DetectedApiProvider.OPENAI_COMPATIBLE
        }
    }

    fun normalizeHttpsEndpoint(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("https://", ignoreCase = true)) trimmed else ""
    }
}
