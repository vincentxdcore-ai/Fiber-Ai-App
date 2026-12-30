package com.example

import com.example.data.voice.VoiceApiProvider
import com.example.data.voice.VoiceApiScanner
import com.example.data.voice.VoiceScanState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceApiScannerTest {

    @Test
    fun fishAudioModelSupportValidation() {
        assertTrue(VoiceApiProvider.isModelSupported("s1"))
        assertTrue(VoiceApiProvider.isModelSupported("S1-MINI"))
        assertTrue(VoiceApiProvider.isModelSupported(" speech-1.6 "))
        assertTrue(VoiceApiProvider.isModelSupported("speech-1.5"))
        assertTrue(VoiceApiProvider.isModelSupported("speech-1.4"))
        assertFalse(VoiceApiProvider.isModelSupported("nonexistent-voice-99"))
        assertFalse(VoiceApiProvider.isModelSupported(""))
    }

    @Test
    fun parseFishAudioCreditBalance() {
        assertEquals("12.50", VoiceApiScanner.parseCreditBalance("""{"credit": "12.50"}"""))
        assertEquals("4.2", VoiceApiScanner.parseCreditBalance("""{"balance": 4.2}"""))
        assertNull(VoiceApiScanner.parseCreditBalance("""{"other": true}"""))
        assertNull(VoiceApiScanner.parseCreditBalance(""))
    }

    @Test
    fun parseFishAudioModelLookupAndDiscovery() {
        val single = VoiceApiScanner.parseModelLookup(
            body = """{"_id":"8ccfe37143c2450bacc72dbf643fd270","title":"Custom Voice","state":"trained"}""",
            fallbackId = "fallback"
        )
        assertNotNull(single)
        assertEquals("8ccfe37143c2450bacc72dbf643fd270", single?.id)
        assertEquals("Custom Voice", single?.title)
        assertEquals("trained", single?.state)

        val list = VoiceApiScanner.parseDiscoveredVoices(
            """{"items":[{"_id":"abc123","title":"Narrator","state":"trained"},{"_id":"def456","title":"Calm"}]}"""
        )
        assertEquals(2, list.size)
        assertEquals("Narrator", list[0].title)
        assertEquals("def456", list[1].id)
    }

    @Test
    fun scanResultReadinessFlags() {
        val ready = VoiceScanState.Result(
            apiActive = true,
            apiLatencyMs = 140,
            creditBalance = "5.00",
            modelName = "s1",
            modelSupported = true,
            modelStatusNote = "ok",
            voiceId = "8ccfe37143c2450bacc72dbf643fd270",
            voiceFound = true,
            voiceTitle = "My Voice",
            voiceStatusNote = "Found",
            discoveredVoices = emptyList(),
            summary = "Ready"
        )
        assertTrue(ready.isFullyReady)

        val missingVoice = ready.copy(voiceFound = false)
        assertFalse(missingVoice.isFullyReady)

        val badModel = ready.copy(modelSupported = false)
        assertFalse(badModel.isFullyReady)

        val blankVoiceAllowed = ready.copy(voiceId = "", voiceFound = null)
        assertTrue(blankVoiceAllowed.isFullyReady)
    }
}
