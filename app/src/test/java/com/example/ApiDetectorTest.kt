package com.example

import com.example.data.ai.ApiDetector
import com.example.data.ai.DetectedApiProvider
import com.example.data.ai.FiberModelCatalog
import com.example.data.ai.openAiKeyConfigured
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiDetectorTest {

    @Test
    fun extractCleanKey_stripsBearerAndEnvAssignment() {
        val sample = "sk-proj-1234567890abcdef1234"
        assertEquals(sample, ApiDetector.extractCleanKey("Authorization: Bearer $sample"))
        assertEquals(sample, ApiDetector.extractCleanKey("OPENAI_API_KEY=\"$sample\""))
        assertEquals("", ApiDetector.extractCleanKey("   "))
    }

    @Test
    fun detectProvider_identifiesSupportedKeyPrefixes() {
        assertEquals(
            DetectedApiProvider.OPENAI,
            ApiDetector.detectProvider("sk-proj-testkey1234567890").provider
        )
        assertEquals(
            DetectedApiProvider.ANTHROPIC,
            ApiDetector.detectProvider("sk-ant-api03-testkey123456").provider
        )
        assertEquals(
            DetectedApiProvider.GROQ,
            ApiDetector.detectProvider("gsk_testkey1234567890").provider
        )
        assertEquals(
            DetectedApiProvider.OPENROUTER,
            ApiDetector.detectProvider("sk-or-v1-testkey1234567890").provider
        )
        assertEquals(
            DetectedApiProvider.XAI,
            ApiDetector.detectProvider("xai-testkey1234567890").provider
        )
        assertEquals(
            DetectedApiProvider.GEMINI_API,
            ApiDetector.detectProvider("AIzaSyTestKeyValue1234567890123").provider
        )
    }

    @Test
    fun customEndpoint_enforcesHttpsOnly() {
        assertEquals("", ApiDetector.normalizeHttpsEndpoint("http://insecure.example.com/v1"))
        assertEquals(
            "https://api.example.com/v1",
            ApiDetector.normalizeHttpsEndpoint("https://api.example.com/v1/")
        )
    }

    @Test
    fun customApiModel_requiresNonEmptyUserKeyAndNeverDefaultsToConfigured() {
        val customModel = FiberModelCatalog.findById("custom-api")
        assertFalse(customModel.isAvailable(""))
        assertFalse(openAiKeyConfigured(""))
        assertTrue(customModel.isAvailable("gsk_validtestkey12345"))
    }
}
