package kt.sanatani.wapower.features

import kt.sanatani.wapower.calls.ActiveCallInfo
import kt.sanatani.wapower.calls.CallAudioMixMode
import kt.sanatani.wapower.calls.CallDeckState
import kt.sanatani.wapower.core.WaNotificationHelper
import kt.sanatani.wapower.core.WaUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Step7CallsMixerAndNotificationTest {

    @Test
    fun callAudioMixMode_exposesExpectedWireAndLabels() {
        assertEquals(
            listOf(
                CallAudioMixMode.MIC_ONLY,
                CallAudioMixMode.MEDIA_ONLY,
                CallAudioMixMode.MIC_AND_MEDIA,
            ),
            CallAudioMixMode.entries,
        )
        assertEquals("mic", CallAudioMixMode.MIC_ONLY.wire)
        assertEquals("media", CallAudioMixMode.MEDIA_ONLY.wire)
        assertEquals("mix", CallAudioMixMode.MIC_AND_MEDIA.wire)
    }

    @Test
    fun callDeckState_andActiveCallInfo_defaultsMatchMixerAndExclusiveLock() {
        val deck = CallDeckState()
        assertEquals(CallAudioMixMode.MIC_ONLY, deck.audioMixMode)
        assertEquals(100, deck.micGainPct)
        assertEquals(100, deck.mediaGainPct)
        assertFalse(deck.micMuted)
        assertFalse(deck.speakerOn)
        assertTrue(deck.frontCamera)

        val call = ActiveCallInfo(
            callId = "call-1",
            peer = "919999999999@s.whatsapp.net",
            peerDisplay = "Peer",
            direction = "out",
            isVideo = true,
            phase = "active",
            videoMediaActive = true,
            cameraActive = false,
        )
        assertTrue(call.videoMediaActive)
        assertFalse(call.cameraActive)
    }

    @Test
    fun notifIdForChat_isDeterministicAndAboveServiceAndCallIds() {
        val a1 = WaNotificationHelper.notifIdForChat("919999999999@s.whatsapp.net")
        val a2 = WaNotificationHelper.notifIdForChat("919999999999@s.whatsapp.net")
        val b = WaNotificationHelper.notifIdForChat("120363000000000000@g.us")
        assertEquals(a1, a2)
        assertNotEquals(a1, b)
        assertTrue(a1 >= 2000)
        assertTrue(b >= 2000)
    }

    @Test
    fun waUiState_manuallyStoppedDefaultsFalseAndSupportsStopGuard() {
        val initial = WaUiState()
        assertFalse(initial.manuallyStopped)
        val stopped = initial.copy(manuallyStopped = true)
        assertTrue(stopped.manuallyStopped)
    }
}
