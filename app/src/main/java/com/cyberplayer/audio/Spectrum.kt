@file:OptIn(UnstableApi::class)

package com.cyberplayer.audio

import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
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

/** Taps decoded PCM on its way to the speaker (pass-through) into a ring buffer. */
class PcmTapProcessor : BaseAudioProcessor() {
    private var channels = 2

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        if (enc != C.ENCODING_PCM_16BIT && enc != C.ENCODING_PCM_FLOAT) return AudioProcessor.AudioFormat.NOT_SET
        channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        PcmTap.sampleRate = inputAudioFormat.sampleRate
        PcmTap.float = enc == C.ENCODING_PCM_FLOAT
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val dup = inputBuffer.duplicate().order(ByteOrder.nativeOrder())
        val bytesPer = if (PcmTap.float) 4 else 2
        val frames = size / (bytesPer * channels)
        var pos = dup.position()
        for (f in 0 until frames) {
            var sum = 0f
            for (c in 0 until channels) {
                sum += if (PcmTap.float) dup.getFloat(pos) else dup.getShort(pos) / 32768f
                pos += bytesPer
            }
            PcmTap.push(sum / channels)
        }
        replaceOutputBuffer(size).put(inputBuffer).flip()
    }

    override fun onFlush() { PcmTap.clear() }
}

object PcmTap {
    const val RING = 1 shl 15
    val ring = FloatArray(RING)
    @Volatile var writeIdx = 0L
    @Volatile var sampleRate = 44100
    @Volatile var float = false

    fun push(v: Float) {
        val w = writeIdx
        ring[(w and (RING - 1).toLong()).toInt()] = v
        writeIdx = w + 1
    }

    fun clear() { java.util.Arrays.fill(ring, 0f) }
}

/**
 * Real-time spectrum. Primary source: android.media.audiofx.Visualizer (taps the real output mix,
 * needs RECORD_AUDIO). Fallback: FFT over the decoded PCM stream with a latency offset.
 */
object SpectrumEngine {
    const val BANDS = 48
    private const val N = 2048
    private const val PCM_DELAY_MS = 170

    /** Normalised (0..1) band levels for the UI. */
    val levels = FloatArray(BANDS)
    var sourceName by mutableStateOf("PCM")
        private set
    var micGranted by mutableStateOf(false)
        private set

    private var viz: Visualizer? = null
    private var sessionId = 0

    private val window = FloatArray(N) { (0.5 - 0.5 * cos(2 * PI * it / (N - 1))).toFloat() }
    private val re = FloatArray(N)
    private val im = FloatArray(N)
    private val cosT = FloatArray(N / 2) { cos(-2 * PI * it / N).toFloat() }
    private val sinT = FloatArray(N / 2) { sin(-2 * PI * it / N).toFloat() }
    private val edges = DoubleArray(BANDS + 1) { 40.0 * (16000.0 / 40.0).pow(it.toDouble() / BANDS) }

    fun attach(ctx: Context, id: Int) {
        sessionId = id
        refreshPermission(ctx)
        start()
    }

    fun refreshPermission(ctx: Context) {
        val ok = ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val changed = ok != micGranted
        micGranted = ok
        if (changed) start()
    }

    private fun start() {
        stopViz()
        if (!micGranted || sessionId == 0) { sourceName = "PCM"; return }
        try {
            val v = Visualizer(sessionId)
            v.enabled = false
            v.captureSize = Visualizer.getCaptureSizeRange()[1]
            val rate = Visualizer.getMaxCaptureRate()
            v.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(vis: Visualizer?, waveform: ByteArray?, samplingRate: Int) {}
                override fun onFftDataCapture(vis: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                    if (fft != null) fromVisualizer(fft, samplingRate / 1000.0)
                }
            }, rate, false, true)
            v.enabled = true
            viz = v
            sourceName = "LIVE"
        } catch (t: Throwable) {
            viz = null
            sourceName = "PCM"
        }
    }

    private fun stopViz() {
        try { viz?.enabled = false; viz?.release() } catch (_: Throwable) {}
        viz = null
    }

    fun release() { stopViz(); sessionId = 0 }

    private fun toLevel(amp: Double, hz: Double): Float {
        // amp: linear 0..1 relative to full scale; +3 dB/octave tilt above 500 Hz for readability
        val tilt = if (hz > 500) 3.0 * ln(hz / 500.0) / ln(2.0) else 0.0
        val db = 20 * log10(amp + 1e-7) + tilt
        return ((db + 72) / 66).coerceIn(0.0, 1.0).toFloat()
    }

    private fun fromVisualizer(fft: ByteArray, sr: Double) {
        val bins = fft.size / 2
        val binHz = sr / 2 / bins
        for (b in 0 until BANDS) {
            val k0 = (edges[b] / binHz).toInt().coerceIn(1, bins - 1)
            val k1 = max(k0, (edges[b + 1] / binHz).toInt()).coerceIn(1, bins - 1)
            var m = 0.0
            for (k in k0..k1) m = max(m, hypot(fft[2 * k].toDouble(), fft[2 * k + 1].toDouble()))
            levels[b] = toLevel(m / 128.0, (edges[b] + edges[b + 1]) / 2)
        }
    }

    /** Called once per UI frame. */
    fun tick(playing: Boolean) {
        if (viz != null) {
            if (!playing) for (i in 0 until BANDS) levels[i] *= 0.8f
            return
        }
        if (!playing) { for (i in 0 until BANDS) levels[i] *= 0.8f; return }
        val sr = PcmTap.sampleRate
        val end = PcmTap.writeIdx - (sr * PCM_DELAY_MS / 1000)
        if (end < N) return
        val mask = (PcmTap.RING - 1).toLong()
        for (i in 0 until N) {
            re[i] = PcmTap.ring[((end - N + i) and mask).toInt()] * window[i]
            im[i] = 0f
        }
        fft()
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
