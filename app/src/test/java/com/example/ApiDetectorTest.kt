package com.example

import com.example.data.ai.ApiDetector
import com.example.data.ai.DetectedApiProvider
import com.example.data.ai.FiberModelCatalog
import com.example.data.ai.openAiKeyConfigured
import com.example.data.preferences.FiberSettings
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
    fun detectProvider_identifiesAllSupportedKeyPrefixes() {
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
        assertEquals(
            DetectedApiProvider.META_AI,
            ApiDetector.detectProvider("LLM|1234567890|abcdef12345").provider
        )
        assertEquals(
            DetectedApiProvider.PERPLEXITY,
            ApiDetector.detectProvider("pplx-testkey1234567890").provider
        )
        assertEquals(
            DetectedApiProvider.TOGETHER,
            ApiDetector.detectProvider("tgp_v1_testkey1234567890").provider
        )
        assertEquals(
            DetectedApiProvider.FIREWORKS,
            ApiDetector.detectProvider("fw_testkey1234567890").provider
        )
        assertEquals(
            DetectedApiProvider.HUGGINGFACE,
            ApiDetector.detectProvider("hf_testkey1234567890").provider
        )
    }

    @Test
    fun detectProvider_honorsPreferredProviderForSharedOrUnprefixedKeys() {
        val deepSeek = ApiDetector.detectProvider(
            rawInput = "sk-deepseek-key1234567890",
            preferredProvider = DetectedApiProvider.DEEPSEEK
        )
        assertEquals(DetectedApiProvider.DEEPSEEK, deepSeek.provider)
        assertEquals("https://api.deepseek.com/v1", deepSeek.resolvedEndpoint)

        val mistral = ApiDetector.detectProvider(
            rawInput = "mistral-opaque-token-123456",
            preferredProvider = DetectedApiProvider.MISTRAL
        )
        assertEquals(DetectedApiProvider.MISTRAL, mistral.provider)
        assertEquals("https://api.mistral.ai/v1", mistral.resolvedEndpoint)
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

    @Test
    fun multiProviderVault_isolatesProviderModelAvailability() {
        val claudeModel = FiberModelCatalog.findById("claude-3-5-sonnet-latest")
        val grokModel = FiberModelCatalog.findById("grok-2-latest")
        val metaModel = FiberModelCatalog.findById("Llama-3.3-70B-Instruct")
        val perplexityModel = FiberModelCatalog.findById("sonar-pro")

        val settings = FiberSettings(
            providerApiKeys = mapOf(
                DetectedApiProvider.ANTHROPIC.name to "sk-ant-api03-testkey123456",
                DetectedApiProvider.META_AI.name to "LLM|123456|abcdef"
            )
        )

        assertTrue(claudeModel.isAvailable(settings))
        assertTrue(metaModel.isAvailable(settings))
        assertFalse(grokModel.isAvailable(settings))
        assertFalse(perplexityModel.isAvailable(settings))
        assertEquals(claudeModel.id, FiberModelCatalog.preferredModelFor(DetectedApiProvider.ANTHROPIC).id)
        assertEquals(metaModel.id, FiberModelCatalog.preferredModelFor(DetectedApiProvider.META_AI).id)
        assertEquals(perplexityModel.id, FiberModelCatalog.preferredModelFor(DetectedApiProvider.PERPLEXITY).id)
    }

    @Test
    fun fishAudio_providerDetectionAndClassification() {
        val byEndpoint = ApiDetector.detectProvider(
            rawInput = "fish-key-sample-1234567890",
            customEndpoint = "https://api.fish.audio"
        )
        assertEquals(DetectedApiProvider.FISH_AUDIO, byEndpoint.provider)
        assertTrue(byEndpoint.provider.isVoiceProvider)

        val byChip = ApiDetector.detectProvider(
            rawInput = "fish-key-sample-1234567890",
            preferredProvider = DetectedApiProvider.FISH_AUDIO
        )
        assertEquals(DetectedApiProvider.FISH_AUDIO, byChip.provider)
        assertEquals("https://api.fish.audio", byChip.resolvedEndpoint)
        assertEquals("s1", byChip.provider.defaultModelId)
    }
}
