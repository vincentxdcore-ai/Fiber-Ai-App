package com.example.data.ai

import com.example.data.preferences.FiberSettings

enum class AiProvider(val displayName: String) {
    GEMINI_BUILTIN("Fiber Core"),
    CUSTOM_API("Custom API"),
    OPENAI("ChatGPT"),
    ANTHROPIC("Claude"),
    GEMINI_API("Gemini API"),
    XAI("Grok"),
    META_AI("Meta AI"),
    DEEPSEEK("DeepSeek"),
    GROQ("Groq"),
    MISTRAL("Mistral"),
    PERPLEXITY("Perplexity"),
    COHERE("Cohere"),
    OPENROUTER("OpenRouter")
}

data class FiberModelOption(
    val id: String,
    val displayName: String,
    val shortName: String,
    val provider: AiProvider,
    val description: String,
    val supportsVision: Boolean = true,
    val requiredApiProvider: DetectedApiProvider? = null
) {
    val isAvailable: Boolean
        get() = isAvailable("")

    fun isAvailable(customApiKey: String): Boolean = when (provider) {
        AiProvider.GEMINI_BUILTIN -> true
        else -> ApiDetector.extractCleanKey(customApiKey).isNotEmpty()
    }

    fun isAvailable(settings: FiberSettings): Boolean = when {
        provider == AiProvider.GEMINI_BUILTIN -> true
        provider == AiProvider.CUSTOM_API -> settings.openAiApiKey.isNotBlank() || settings.providerApiKeys.isNotEmpty()
        requiredApiProvider != null -> settings.keyForProvider(requiredApiProvider).isNotBlank()
        else -> settings.openAiApiKey.isNotBlank()
    }
}

fun resolveOpenAiApiKey(customOpenAiKey: String = ""): String {
    val clean = ApiDetector.extractCleanKey(customOpenAiKey)
    return if (clean.isNotEmpty() && clean != "MY_OPENAI_API_KEY") clean else ""
}

fun openAiKeyConfigured(customOpenAiKey: String = ""): Boolean =
    resolveOpenAiApiKey(customOpenAiKey).isNotEmpty()

object FiberModelCatalog {
    val all: List<FiberModelOption> = listOf(
        FiberModelOption(
            id = "gemini-4-hydrogen",
            displayName = "Fiber Hydrogen",
            shortName = "Hydrogen",
            provider = AiProvider.GEMINI_BUILTIN,
            description = "Built-in balanced reasoning, real-time streaming, and voice clarity. Ready with no key."
        ),
        FiberModelOption(
            id = "gemini-3.5-flash-lite",
            displayName = "Fiber Flash",
            shortName = "Flash",
            provider = AiProvider.GEMINI_BUILTIN,
            description = "Built-in ultra-low latency for brisk voice turns and quick drafting."
        ),
        FiberModelOption(
            id = "custom-api",
            displayName = "Custom API Model",
            shortName = "Custom API",
            provider = AiProvider.CUSTOM_API,
            description = "Universal BYOK engine. Auto-detects any pasted API key, endpoint, and model ID."
        ),
        FiberModelOption(
            id = "claude-3-5-sonnet-latest",
            displayName = "Claude 3.5 Sonnet",
            shortName = "Claude",
            provider = AiProvider.ANTHROPIC,
            description = "Anthropic flagship model for nuanced writing, reasoning, and coding.",
            requiredApiProvider = DetectedApiProvider.ANTHROPIC
        ),
        FiberModelOption(
            id = "claude-3-5-haiku-latest",
            displayName = "Claude 3.5 Haiku",
            shortName = "Haiku",
            provider = AiProvider.ANTHROPIC,
            description = "Fast, crisp Anthropic model tuned for responsive conversation.",
            requiredApiProvider = DetectedApiProvider.ANTHROPIC
        ),
        FiberModelOption(
            id = "gemini-3.5-flash-lite",
            displayName = "Gemini 3.5 Flash-Lite (API)",
            shortName = "Gemini 3.5 Lite",
            provider = AiProvider.GEMINI_API,
            description = "Fast, low-cost Google Gemini API model using your own AIza key from the blank box.",
            requiredApiProvider = DetectedApiProvider.GEMINI_API
        ),
        FiberModelOption(
            id = "gemini-3.6-flash",
            displayName = "Gemini 3.6 Flash (API)",
            shortName = "Gemini Flash",
            provider = AiProvider.GEMINI_API,
            description = "Balanced Google Gemini API model for reasoning, coding, and multimodal prompts.",
            requiredApiProvider = DetectedApiProvider.GEMINI_API
        ),
        FiberModelOption(
            id = "gpt-4o",
            displayName = "ChatGPT GPT-4o",
            shortName = "GPT-4o",
            provider = AiProvider.OPENAI,
            description = "Flagship OpenAI ChatGPT multimodal model using your blank-box API key.",
            requiredApiProvider = DetectedApiProvider.OPENAI
        ),
        FiberModelOption(
            id = "gpt-4o-mini",
            displayName = "ChatGPT GPT-4o mini",
            shortName = "4o mini",
            provider = AiProvider.OPENAI,
            description = "Fast, lightweight ChatGPT model using your blank-box API key.",
            requiredApiProvider = DetectedApiProvider.OPENAI
        ),
        FiberModelOption(
            id = "o3-mini",
            displayName = "OpenAI o3-mini",
            shortName = "o3-mini",
            provider = AiProvider.OPENAI,
            description = "Analytical OpenAI reasoning model for math, code, and structured logic.",
            supportsVision = false,
            requiredApiProvider = DetectedApiProvider.OPENAI
        ),
        FiberModelOption(
            id = "grok-2-latest",
            displayName = "Grok 2 (xAI)",
            shortName = "Grok",
            provider = AiProvider.XAI,
            description = "xAI Grok model via direct xAI streaming API.",
            supportsVision = false,
            requiredApiProvider = DetectedApiProvider.XAI
        ),
        FiberModelOption(
            id = "Llama-3.3-70B-Instruct",
            displayName = "Meta AI Llama 3.3",
            shortName = "Meta AI",
            provider = AiProvider.META_AI,
            description = "Meta AI Llama developer model via Meta Llama API.",
            supportsVision = false,
            requiredApiProvider = DetectedApiProvider.META_AI
        ),
        FiberModelOption(
            id = "deepseek-chat",
            displayName = "DeepSeek Chat",
            shortName = "DeepSeek",
            provider = AiProvider.DEEPSEEK,
            description = "DeepSeek general dialogue and reasoning engine.",
            supportsVision = false,
            requiredApiProvider = DetectedApiProvider.DEEPSEEK
        ),
        FiberModelOption(
            id = "llama-3.3-70b-versatile",
            displayName = "Groq Llama 3.3 70B",
            shortName = "Groq",
            provider = AiProvider.GROQ,
            description = "Ultra-fast Llama inference powered by Groq.",
            supportsVision = false,
            requiredApiProvider = DetectedApiProvider.GROQ
        ),
        FiberModelOption(
            id = "mistral-large-latest",
            displayName = "Mistral Large",
            shortName = "Mistral",
            provider = AiProvider.MISTRAL,
            description = "Mistral flagship multilingual and coding model.",
            supportsVision = false,
            requiredApiProvider = DetectedApiProvider.MISTRAL
        ),
        FiberModelOption(
            id = "sonar-pro",
            displayName = "Perplexity Sonar Pro",
            shortName = "Perplexity",
            provider = AiProvider.PERPLEXITY,
            description = "Live web-grounded answers powered by Perplexity Sonar.",
            supportsVision = false,
            requiredApiProvider = DetectedApiProvider.PERPLEXITY
        ),
        FiberModelOption(
            id = "command-r-plus",
            displayName = "Cohere Command R+",
            shortName = "Cohere",
            provider = AiProvider.COHERE,
            description = "Enterprise synthesis and structured analysis via Cohere.",
            supportsVision = false,
            requiredApiProvider = DetectedApiProvider.COHERE
        ),
        FiberModelOption(
            id = "openrouter/auto",
            displayName = "OpenRouter Auto",
            shortName = "OpenRouter",
            provider = AiProvider.OPENROUTER,
            description = "Access hundreds of models through a single OpenRouter key.",
            supportsVision = false,
            requiredApiProvider = DetectedApiProvider.OPENROUTER
        )
    )

    fun findById(id: String): FiberModelOption =
        all.firstOrNull { it.id == id } ?: all.first()

    fun preferredModelFor(provider: DetectedApiProvider): FiberModelOption =
        all.firstOrNull { it.requiredApiProvider == provider } ?: findById("custom-api")
}

data class NlpAnalysisResult(
    val summary: String,
    val sentiment: String,
    val sentimentScore: Double,
    val tone: String,
    val language: String,
    val readingLevel: String,
    val keyEntities: List<String>,
    val actionItems: List<String>,
    val polishedRewrite: String
)

data class ChatTurn(
    val role: String, // "user" or "assistant"
    val content: String
)

enum class NlpQuickAction(val label: String, val promptPrefix: String) {
    SUMMARIZE("Summarize", "Provide a concise, plain-language summary of the following text:\n\n"),
    REWRITE_NATURAL("Rewrite", "Rewrite the following text so it sounds clear, natural, and direct without fluff or emojis:\n\n"),
    TRANSLATE("Translate", "Identify the language of this text and translate it clearly into natural English (or Spanish if it is already English):\n\n"),
    PROOFREAD("Proofread", "Proofread the following text, fix grammar or phrasing issues, and briefly explain the key edits:\n\n"),
    KEY_TAKEAWAYS("Takeaways", "Extract the essential takeaways and concrete next steps from the following:\n\n")
}
