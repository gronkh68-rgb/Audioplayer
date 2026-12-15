package com.cyberplayer.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class SpectrumEngineTest {
    private fun bandOf(hz: Double): Int =
        (kotlin.math.ln(hz / 40.0) / kotlin.math.ln(16000.0 / 40.0) * SpectrumEngine.BANDS).toInt()

    /** Feed 2 s of a sine in 1024-sample chunks with timestamps; the player "hears" t = 1.0 s. */
    private fun feed(freq: Double, amp: Double, switchAtUs: Long = -1L, freq2: Double = 0.0) {
        PcmTap.reset(44100)
        var n = 0
        while (n < 88200) {
            val chunk = FloatArray(1024) { i ->
                val t = (n + i) / 44100.0
                val f = if (switchAtUs >= 0 && t * 1e6 >= switchAtUs) freq2 else freq
                (amp * sin(2 * PI * f * (n + i) / 44100)).toFloat()
            }
            PcmTap.push(n * 1_000_000L / 44100, chunk)
            n += 1024
        }
        PcmTap.markPosition(1_000_000L)
        java.util.Arrays.fill(SpectrumEngine.levels, 0f)
        SpectrumEngine.tick(true)
    }

    @Test fun sineLandsInCorrectBand() {
        for (f in listOf(100.0, 440.0, 1000.0, 5000.0, 12000.0)) {
            feed(f, 0.5)
            val lv = SpectrumEngine.levels
            val peak = lv.indices.maxByOrNull { lv[it] }!!
            assertTrue("f=$f expected ${bandOf(f)} got $peak", kotlin.math.abs(peak - bandOf(f)) <= 1)
        }
    }

    @Test fun louderIsHigher_andSilenceIsZero() {
        feed(1000.0, 0.05); val quiet = SpectrumEngine.levels.max()
        feed(1000.0, 0.8); val loud = SpectrumEngine.levels.max()
        assertTrue("quiet=$quiet loud=$loud", loud > quiet + 0.1f)
        feed(1000.0, 0.0); assertEquals(0f, SpectrumEngine.levels.max(), 0.001f)
    }

    /** The display follows the *playback position*, not the newest buffered audio. */
    @Test fun followsPlaybackPosition_notBufferedAudio() {
        // 440 Hz until 1.5 s, then 5 kHz. Player is at 1.0 s -> must show 440 Hz even though 5 kHz is already buffered.
        feed(440.0, 0.5, switchAtUs = 1_500_000L, freq2 = 5000.0)
        val lv = SpectrumEngine.levels
        val peak = lv.indices.maxByOrNull { lv[it] }!!
        assertTrue("expected ${bandOf(440.0)} got $peak", kotlin.math.abs(peak - bandOf(440.0)) <= 1)
    }
}
