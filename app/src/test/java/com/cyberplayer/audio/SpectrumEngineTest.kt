package com.cyberplayer.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

class SpectrumEngineTest {
    private fun bandOf(hz: Double): Int {
        val ratio = (16000.0 / 40.0)
        return (kotlin.math.ln(hz / 40.0) / kotlin.math.ln(ratio) * SpectrumEngine.BANDS).toInt()
    }

    private fun feed(freq: Double, amp: Double) {
        PcmTap.sampleRate = 44100
        PcmTap.clear()
        PcmTap.writeIdx = 0
        for (i in 0 until 44100) PcmTap.push((amp * sin(2 * PI * freq * i / 44100)).toFloat())
        java.util.Arrays.fill(SpectrumEngine.levels, 0f)
        SpectrumEngine.tick(true)
    }

    @Test fun sineLandsInCorrectBand() {
        for (f in listOf(100.0, 440.0, 1000.0, 5000.0, 12000.0)) {
            feed(f, 0.5)
            val lv = SpectrumEngine.levels
            val peak = lv.indices.maxByOrNull { lv[it] }!!
            println("f=$f expectedBand=${bandOf(f)} peakBand=$peak level=${lv[peak]}")
            assertTrue("f=$f expected ${bandOf(f)} got $peak", kotlin.math.abs(peak - bandOf(f)) <= 1)
        }
    }

    @Test fun louderIsHigher_andSilenceIsZero() {
        feed(1000.0, 0.05); val quiet = SpectrumEngine.levels.max()
        feed(1000.0, 0.8); val loud = SpectrumEngine.levels.max()
        assertTrue("quiet=$quiet loud=$loud", loud > quiet + 0.1f)
        feed(1000.0, 0.0); assertEquals(0f, SpectrumEngine.levels.max(), 0.001f)
    }
}
