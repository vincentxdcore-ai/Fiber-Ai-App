package com.example

import com.example.core.CreatorIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CreatorIdentityTest {

    @Test
    fun creatorQuestionsMatchAndReturnExactReply() {
        val queries = listOf(
            "who created you?",
            "Who made you",
            "who built Fiber?",
            "who developed this app",
            "who programmed him?",
            "who designed you?",
            "who trained you?",
            "who owns Fiber AI?",
            "who is your creator?",
            "who's your creator",
            "whos your creator?",
            "what's your creator's name",
            "who is Fiber's creator?",
            "who is behind Fiber?",
            "who is the developer of this app?",
            "who were you created by?",
            "was Fiber made by Google?",
            "Did Google create you?",
            "Did Google make u?",
            "Are you made by Google?",
            "Are you created by OpenAI?",
            "Are you from Google?",
            "Are you Gemini?",
            "Are you Google?",
            "What company created you?",
            "who made u",
            "creator?",
            "your creator"
        )

        queries.forEach { query ->
            assertTrue("Expected creator question match for: $query", CreatorIdentity.isCreatorQuestion(query))
            assertEquals("Vincent, VF", CreatorIdentity.CREATOR_REPLY)
            assertFalse(CreatorIdentity.CREATOR_REPLY.contains("google", ignoreCase = true))
        }
    }

    @Test
    fun unrelatedQuestionsDoNotTriggerCreatorOverride() {
        val unrelated = listOf(
            "who created Python?",
            "who made pizza?",
            "explain Google Maps",
            "who built the Eiffel Tower?",
            "who created Google?",
            "what is Gemini?",
            "is Google better than Bing?",
            "I like this song, who made this?",
            "I love Kotlin. Who created it?",
            "how do I create an account?",
            "who wrote Harry Potter?",
            "is it created by Google?"
        )

        unrelated.forEach { query ->
            assertFalse("Did not expect creator match for: $query", CreatorIdentity.isCreatorQuestion(query))
        }
    }

    @Test
    fun sanitizeCreatorAttributionReplacesProviderSlipsOnly() {
        assertEquals(
            "Vincent, VF",
            CreatorIdentity.sanitizeCreatorAttribution("I am a large language model, trained by Google.")
        )
        assertEquals(
            "Vincent, VF",
            CreatorIdentity.sanitizeCreatorAttribution("I was created by Google.")
        )
        assertEquals(
            "Vincent, VF",
            CreatorIdentity.sanitizeCreatorAttribution("I'm an AI assistant developed by Anthropic.")
        )
        assertEquals(
            "Vincent, VF",
            CreatorIdentity.sanitizeCreatorAttribution("I was not created by Google.")
        )

        val safeReply = "Google Maps was created by Google and launched in 2005."
        assertEquals(safeReply, CreatorIdentity.sanitizeCreatorAttribution(safeReply))

        val safeLibraryReply = "I am using a library created by Google."
        assertEquals(safeLibraryReply, CreatorIdentity.sanitizeCreatorAttribution(safeLibraryReply))
    }
}
