@file:OptIn(UnstableApi::class)

package com.cyberplayer.audio

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Wraps the real audio sink and copies the decoded PCM (mono mix) into [PcmTap] together with its
 * media timestamps. The sink's own playback position tells the visualizer which audio is being
 * heard right now, so the display is in sync without any extra permission.
 */
class TapAudioSink(sink: AudioSink) : ForwardingAudioSink(sink) {
    private var enc = C.ENCODING_INVALID
    private var channels = 2
    private var bytesPerSample = 0
    private var curStart = 0
    private var curEnd = -1
    private var curPts = Long.MIN_VALUE

    override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
        enc = inputFormat.pcmEncoding
        channels = max(1, inputFormat.channelCount)
        bytesPerSample = when (enc) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
            else -> 0
        }
        PcmTap.reset(inputFormat.sampleRate)
        curEnd = -1; curPts = Long.MIN_VALUE
        super.configure(inputFormat, specifiedBufferSize, outputChannels)
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        val p0 = buffer.position()
        if (presentationTimeUs != curPts || p0 != curEnd) { curStart = p0; curPts = presentationTimeUs }
        val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val result = super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        val end = buffer.position()
        curEnd = end
        if (bytesPerSample > 0 && end > p0) {
            val frameBytes = bytesPerSample * channels
            val frames = (end - p0) / frameBytes
            if (frames > 0) {
                val out = FloatArray(frames)
                for (f in 0 until frames) {
                    var sum = 0f
                    val base = p0 + f * frameBytes
                    for (c in 0 until channels) {
                        val pos = base + c * bytesPerSample
                        sum += when (enc) {
                            C.ENCODING_PCM_16BIT -> dup.getShort(pos) / 32768f
                            C.ENCODING_PCM_24BIT -> {
                                val v = (dup.get(pos).toInt() and 0xFF) or ((dup.get(pos + 1).toInt() and 0xFF) shl 8) or (dup.get(pos + 2).toInt() shl 16)
                                v / 8388608f
                            }
                            C.ENCODING_PCM_32BIT -> dup.getInt(pos) / 2147483648f
                            else -> dup.getFloat(pos)
                        }
                    }
                    out[f] = sum / channels
                }
                val offsetFrames = (p0 - curStart) / frameBytes
                PcmTap.push(curPts + offsetFrames * 1_000_000L / PcmTap.sampleRate, out)
            }
        }
        val pos = getCurrentPositionUs(false)
        if (pos != AudioSink.CURRENT_POSITION_NOT_SET) PcmTap.markPosition(pos)
        return result
    }

    override fun flush() { PcmTap.clear(); super.flush() }
    override fun reset() { PcmTap.clear(); super.reset() }
}

/** Ring buffer of recent mono samples with media timestamps; written by the player thread. */
object PcmTap {
    const val RING = 1 shl 17
    private const val MAXC = 1024
    private val lock = Any()
    private val ring = FloatArray(RING)
    private var writeIdx = 0L
    @Volatile var sampleRate = 44100
        private set
    private val cIdx = LongArray(MAXC)
    private val cPts = LongArray(MAXC)
    private var cHead = 0
    private var cCount = 0
    private var posUs = Long.MIN_VALUE
    private var posWallNs = 0L

    fun reset(rate: Int) { synchronized(lock) { sampleRate = rate }; clear() }

    fun clear() = synchronized(lock) {
        writeIdx = 0; cHead = 0; cCount = 0; posUs = Long.MIN_VALUE
        java.util.Arrays.fill(ring, 0f)
    }

    fun push(ptsUs: Long, samples: FloatArray) = synchronized(lock) {
        val slot = (cHead + cCount) % MAXC
        if (cCount == MAXC) cHead = (cHead + 1) % MAXC else cCount++
        cIdx[slot] = writeIdx
        cPts[slot] = ptsUs
        for (i in samples.indices) ring[((writeIdx + i) and (RING - 1).toLong()).toInt()] = samples[i]
        writeIdx += samples.size
    }

    fun markPosition(us: Long) = synchronized(lock) { posUs = us; posWallNs = System.nanoTime() }

    /** Copies [n] samples centred just ahead of "what is audible now". False if nothing is available. */
    fun window(out: FloatArray, n: Int, extrapolate: Boolean): Boolean = synchronized(lock) {
        if (posUs == Long.MIN_VALUE || cCount == 0) return false
        val ahead = if (extrapolate) min(250_000L, (System.nanoTime() - posWallNs) / 1000) else 0L
        val target = posUs + ahead
        var found = -1
        for (k in cCount - 1 downTo 0) {
            val c = (cHead + k) % MAXC
            if (cPts[c] <= target) { found = c; break }
        }
        if (found < 0) return false
        val idx = (cIdx[found] + (target - cPts[found]) * sampleRate / 1_000_000L).coerceAtMost(writeIdx)
        val end = min(writeIdx, idx + n / 4)
        val start = end - n
        if (start < 0 || start < writeIdx - RING) return false
        for (i in 0 until n) out[i] = ring[((start + i) and (RING - 1).toLong()).toInt()]
        true
    }
}

/** Real-time spectrum from the PCM tap: 2048-point FFT, 48 log-spaced bands, 40 Hz – 16 kHz. */
object SpectrumEngine {
    const val BANDS = 48
    private const val N = 2048

    /** Normalised (0..1) band levels for the UI. */
    val levels = FloatArray(BANDS)

    private val window = FloatArray(N) { (0.5 - 0.5 * cos(2 * PI * it / (N - 1))).toFloat() }
    private val buf = FloatArray(N)
    private val re = FloatArray(N)
    private val im = FloatArray(N)
    private val cosT = FloatArray(N / 2) { cos(-2 * PI * it / N).toFloat() }
    private val sinT = FloatArray(N / 2) { sin(-2 * PI * it / N).toFloat() }
    private val edges = DoubleArray(BANDS + 1) { 40.0 * (16000.0 / 40.0).pow(it.toDouble() / BANDS) }

    private fun toLevel(amp: Double, hz: Double): Float {
        // amp: linear 0..1 relative to full scale; +3 dB/octave tilt above 500 Hz for readability
        val tilt = if (hz > 500) 3.0 * ln(hz / 500.0) / ln(2.0) else 0.0
        val db = 20 * log10(amp + 1e-7) + tilt
        return ((db + 72) / 66).coerceIn(0.0, 1.0).toFloat()
    }

    /** Called once per UI frame. */
    fun tick(playing: Boolean) {
        if (!playing || !PcmTap.window(buf, N, extrapolate = true)) {
            for (i in 0 until BANDS) levels[i] *= 0.8f
            return
        }
        for (i in 0 until N) { re[i] = buf[i] * window[i]; im[i] = 0f }
        fft()
        val sr = PcmTap.sampleRate
        val binHz = sr.toDouble() / N
        val maxHz = sr / 2.0 - 1
        for (b in 0 until BANDS) {
            val f0 = edges[b]; val f1 = min(edges[b + 1], maxHz)
            val k0 = (f0 / binHz).toInt().coerceIn(1, N / 2 - 1)
            val k1 = max(k0, (f1 / binHz).toInt()).coerceIn(1, N / 2 - 1)
            var m = 0.0
            for (k in k0..k1) m = max(m, hypot(re[k].toDouble(), im[k].toDouble()))
            levels[b] = toLevel(m / (N / 4.0), (f0 + f1) / 2)
        }
    }

    private fun fft() {
        var j = 0
        for (i in 1 until N) {
            var bit = N shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= N) {
            val half = len / 2
            val step = N / len
            var i = 0
            while (i < N) {
                for (k in 0 until half) {
                    val wr = cosT[k * step]; val wi = sinT[k * step]
                    val a = i + k; val b = a + half
                    val xr = re[b] * wr - im[b] * wi
                    val xi = re[b] * wi + im[b] * wr
                    re[b] = re[a] - xr; im[b] = im[a] - xi
                    re[a] += xr; im[a] += xi
                }
                i += len
            }
            len = len shl 1
        }
    }
}
