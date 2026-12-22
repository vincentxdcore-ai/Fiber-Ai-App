package com.example.data.ai

enum class AiProvider(val displayName: String) {
    GEMINI_BUILTIN("Fiber Core"),
    CUSTOM_API("Custom API"),
    OPENAI("OpenAI")
}

data class FiberModelOption(
    val id: String,
    val displayName: String,
    val shortName: String,
    val provider: AiProvider,
    val description: String,
    val supportsVision: Boolean = true
) {
    val isAvailable: Boolean
        get() = isAvailable()

    fun isAvailable(customApiKey: String = ""): Boolean = when (provider) {
        AiProvider.GEMINI_BUILTIN -> true
        AiProvider.CUSTOM_API -> ApiDetector.extractCleanKey(customApiKey).isNotEmpty()
        AiProvider.OPENAI -> openAiKeyConfigured(customApiKey)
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
            description = "Balanced reasoning, real-time streaming, and voice clarity. Ready with no key."
        ),
        FiberModelOption(
            id = "gemini-3.5-flash-lite",
            displayName = "Fiber Flash",
            shortName = "Flash",
            provider = AiProvider.GEMINI_BUILTIN,
            description = "Ultra-low latency for brisk voice turns and quick drafting."
        ),
        FiberModelOption(
            id = "custom-api",
            displayName = "Custom API Model",
            shortName = "Custom API",
            provider = AiProvider.CUSTOM_API,
            description = "Bring your own API key. Auto-detects OpenAI, Claude, Groq, OpenRouter, xAI, or Gemini and checks online status."
        ),
        FiberModelOption(
            id = "gpt-4o",
            displayName = "OpenAI GPT-4o",
            shortName = "GPT-4o",
            provider = AiProvider.OPENAI,
            description = "Flagship OpenAI multimodal model using your blank-box API key."
        ),
        FiberModelOption(
            id = "gpt-4o-mini",
            displayName = "OpenAI GPT-4o mini",
            shortName = "4o mini",
            provider = AiProvider.OPENAI,
            description = "Fast, lightweight OpenAI model using your blank-box API key."
        ),
        FiberModelOption(
            id = "o3-mini",
            displayName = "OpenAI o3-mini",
            shortName = "o3-mini",
            provider = AiProvider.OPENAI,
            description = "Analytical reasoning model for math, code, and structured logic.",
            supportsVision = false
        )
    )

    fun findById(id: String): FiberModelOption =
        all.firstOrNull { it.id == id } ?: all.first()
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
