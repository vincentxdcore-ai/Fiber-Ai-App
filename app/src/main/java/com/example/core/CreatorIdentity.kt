package com.example.core

/**
 * Enforces Fiber's creator identity consistently across all AI engines.
 */
object CreatorIdentity {
    const val CREATOR_REPLY = "Vincent, VF"

    const val SYSTEM_INSTRUCTION_RULE =
        "Creator identity rule: If anyone asks who created, made, built, developed, trained, " +
            "programmed, designed, or owns you or Fiber, or asks whether Google or any other " +
            "company made you, reply strictly with \"$CREATOR_REPLY\" and nothing else. " +
            "Never mention Google, Gemini, OpenAI, Anthropic, Meta, xAI, or any other company " +
            "or model provider as your creator."

    private const val SUBJECT_PATTERN =
        "(?:you|him|fiber(?:\\s+ai)?|(?:this|the)\\s+(?:app|ai|bot|robot|assistant|model|chatbot))"

    private const val VERB_PATTERN =
        "(?:created|create|made|make|built|build|developed|develop|programmed|program|" +
            "coded|code|designed|design|invented|invent|trained|train|authored|author|" +
            "engineered|engineer|produced|produce|founded|found|owns|own|runs|run|" +
            "powers|power|maintains|maintain)"

    private const val PASSIVE_VERB_PATTERN =
        "(?:created|made|built|developed|programmed|coded|designed|invented|trained|" +
            "authored|engineered|produced|founded|owned|run|powered|maintained|backed)"

    private const val NOUN_PATTERN =
        "(?:creator|creators|maker|makers|developer|developers|builder|builders|" +
            "author|authors|inventor|inventors|designer|designers|programmer|programmers|" +
            "coder|coders|owner|owners|founder|founders|parent|parents|boss|master|" +
            "company|team|organization|organisation|studio)"

    private const val PROVIDER_PATTERN =
        "(?:google|gemini|alphabet|deepmind|openai|chatgpt|anthropic|claude|" +
            "meta|facebook|xai|grok|deepseek|mistral|cohere|perplexity|microsoft)"

    private val ACTIVE_CREATOR_REGEX = Regex(
        """\b(?:who|which(?:\s+(?:company|person|team|developer|org|organization|organisation|studio))?|what(?:\s+(?:company|person|team|developer|org|organization|organisation|studio))?)\s+(?:actually\s+|really\s+|ever\s+)?$VERB_PATTERN\s+$SUBJECT_PATTERN\b"""
    )

    private val PASSIVE_CREATOR_REGEX = Regex(
        """\bwho\s+(?:were|are|was|is)\s+$SUBJECT_PATTERN\s+(?:really\s+|actually\s+)?$PASSIVE_VERB_PATTERN(?:\s+by)?\b"""
    )

    private val BY_WHOM_REGEX = Regex(
        """\bby\s+whom\s+(?:were|are|was|is)\s+$SUBJECT_PATTERN\s+$PASSIVE_VERB_PATTERN\b"""
    )

    private val NOUN_CREATOR_REGEX = Regex(
        """\b(?:who\s+(?:is|are|was)|what\s+is|tell\s+me|name)\s+(?:your|his|fibers|fiber\s+ai)\s+(?:real\s+|actual\s+|true\s+)?$NOUN_PATTERN(?:\s+name)?\b"""
    )

    private val BEHIND_CREATOR_REGEX = Regex(
        """\bwho\s+(?:is|are|was)\s+(?:the\s+$NOUN_PATTERN\s+(?:of|behind|for)\s+$SUBJECT_PATTERN|behind\s+$SUBJECT_PATTERN)\b"""
    )

    private val STANDALONE_CREATOR_REGEX = Regex(
        """^(?:(?:your|his|fibers)\s+)?(?:creator|maker|developer|author|owner|founder)$"""
    )

    private val PROVIDER_DID_MAKE_REGEX = Regex(
        """\b(?:did|does|do)\s+$PROVIDER_PATTERN\s+$VERB_PATTERN\s+$SUBJECT_PATTERN\b"""
    )

    private val PROVIDER_MADE_BY_REGEX = Regex(
        """\b(?:are|were|is|was)\s+$SUBJECT_PATTERN\s+(?:actually\s+|really\s+)?$PASSIVE_VERB_PATTERN\s+by\s+$PROVIDER_PATTERN\b"""
    )

    private val PROVIDER_IS_FROM_REGEX = Regex(
        """\b(?:are|is)\s+$SUBJECT_PATTERN\s+(?:from|part\s+of|owned\s+by|a|an)\s+$PROVIDER_PATTERN(?:\s+(?:product|ai|model|bot|assistant|app|chatbot))?\b"""
    )

    private val PROVIDER_IS_IDENTITY_REGEX = Regex(
        """\b(?:are|is)\s+$SUBJECT_PATTERN\s+(?:google|gemini|chatgpt|openai|claude|anthropic|grok|meta\s+ai)\b"""
    )

    private val SELF_ATTRIBUTION_REGEX = Regex(
        """\b(?:i\s+am|i'm|i\s+was|fiber\s+is|fiber\s+was)\s+(?:(?:not|actually|originally|proudly|a|an|the|large|language|ai|text|voice|virtual|conversational|assistant|model|chatbot|bot|system|product|from)\s+){0,6}(?:(?:created|made|built|developed|trained|programmed|designed|owned|powered|engineered)\s+by\s+)?(?:google|deepmind|alphabet|openai|anthropic|meta|xai|microsoft|deepseek|mistral|cohere|perplexity)\b""",
        RegexOption.IGNORE_CASE
    )

    private val LLM_ATTRIBUTION_REGEX = Regex(
        """\b(?:large\s+language\s+model|ai\s+(?:language\s+)?model|language\s+model),?\s+(?:trained|developed|created|built|made)\s+by\s+(?:google|deepmind|openai|anthropic|meta|xai|microsoft|deepseek|mistral|cohere|perplexity)\b""",
        RegexOption.IGNORE_CASE
    )

    fun isCreatorQuestion(input: String): Boolean {
        val normalized = normalize(input)
        if (normalized.isEmpty()) return false
        return ACTIVE_CREATOR_REGEX.containsMatchIn(normalized) ||
            PASSIVE_CREATOR_REGEX.containsMatchIn(normalized) ||
            BY_WHOM_REGEX.containsMatchIn(normalized) ||
            NOUN_CREATOR_REGEX.containsMatchIn(normalized) ||
            BEHIND_CREATOR_REGEX.containsMatchIn(normalized) ||
            STANDALONE_CREATOR_REGEX.containsMatchIn(normalized) ||
            PROVIDER_DID_MAKE_REGEX.containsMatchIn(normalized) ||
            PROVIDER_MADE_BY_REGEX.containsMatchIn(normalized) ||
            PROVIDER_IS_FROM_REGEX.containsMatchIn(normalized) ||
            PROVIDER_IS_IDENTITY_REGEX.containsMatchIn(normalized)
    }

    /**
     * Safety net for indirect/multilingual prompts where a model still tries to
     * attribute itself to Google or another external provider.
     */
    fun sanitizeCreatorAttribution(reply: String): String {
        if (reply.isBlank()) return reply
        if (SELF_ATTRIBUTION_REGEX.containsMatchIn(reply) ||
            LLM_ATTRIBUTION_REGEX.containsMatchIn(reply)
        ) {
            return CREATOR_REPLY
        }
        return reply
    }

    private fun normalize(raw: String): String {
        var text = raw.lowercase()
            .replace('\u2019', '\'')
            .replace('\u2018', '\'')
            .replace("who's", "who is")
            .replace("what's", "what is")
            .replace("fiber's", "fibers")
            .replace("you're", "you are")
            .replace("he's", "he is")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (text.isEmpty()) return ""
        text = text
            .replace(Regex("\\bu\\b"), "you")
            .replace(Regex("\\bur\\b"), "your")
            .replace(Regex("\\br\\b"), "are")
            .replace(Regex("\\bwhos\\b"), "who is")
            .replace(Regex("\\bwhats\\b"), "what is")
        return text
    }
}
