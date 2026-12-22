package com.example.core

/**
 * Removes emojis, pictographs, variation selectors, and ZWJ sequences so Fiber
 * keeps responses calm, natural, and strictly emoji-free.
 */
object EmojiSanitizer {

    private val EMOJI_CODEPOINT_REGEX = Regex(
        "[\\p{So}\\p{Sk}\\uFE0E\\uFE0F\\u200D\\u20E3" +
            "\\x{1F000}-\\x{1FFFF}" +
            "\\x{2600}-\\x{27BF}" +
            "\\x{2300}-\\x{23FF}" +
            "\\x{2B00}-\\x{2BFF}" +
            "\\x{1F1E6}-\\x{1F1FF}]+"
    )

    private val EXTRA_SPACES_REGEX = Regex("[ \\t]{2,}")

    fun sanitize(text: String, stripEmojis: Boolean): String {
        if (!stripEmojis || text.isEmpty()) return text
        val cleaned = EMOJI_CODEPOINT_REGEX.replace(text, "")
        return cleaned.lines().joinToString("\n") { line ->
            // Preserve leading indentation for code blocks
            val leading = line.takeWhile { it == ' ' || it == '\t' }
            val rest = line.drop(leading.length)
            leading + EXTRA_SPACES_REGEX.replace(rest, " ").trimEnd()
        }
    }

    fun cleanForSpeech(text: String): String {
        val noCodeBlocks = Regex("```[\\s\\S]*?```").replace(text, "I included a code snippet on screen. ")
        val noInlineCode = noCodeBlocks.replace("`", "")
        val noMarkdown = Regex("[*_#>\"]+").replace(noInlineCode, "")
        return sanitize(noMarkdown, stripEmojis = true)
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun extractCodeArtifacts(markdown: String): List<Pair<String, String>> {
        val blockRegex = Regex("```([a-zA-Z0-9_+#.-]*)\\s*\\n([\\s\\S]*?)```")
        return blockRegex.findAll(markdown).map { match ->
            val lang = match.groupValues[1].trim().ifEmpty { "text" }
            val code = match.groupValues[2].trimEnd()
            lang to code
        }.filter { it.second.isNotBlank() }.toList()
    }
}
