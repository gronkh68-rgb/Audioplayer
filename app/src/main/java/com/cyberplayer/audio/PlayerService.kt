@file:OptIn(UnstableApi::class)

package com.cyberplayer.audio

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class PlayerService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(PcmTapProcessor()))
                .build()
        }
        val player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(), true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                EqController.attach(applicationContext, audioSessionId)
                SpectrumEngine.attach(applicationContext, audioSessionId)
            }
        })
        EqController.attach(applicationContext, player.audioSessionId)
        SpectrumEngine.attach(applicationContext, player.audioSessionId)
        val open = android.content.Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_PLAYER
            flags = android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = android.app.PendingIntent.getActivity(
            this, 0, open, android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )
        session = MediaSession.Builder(this, player).setSessionActivity(pi).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        EqController.release()
        SpectrumEngine.release()
        super.onDestroy()
    }
}

/** Equalizer + bass boost bound to the player's audio session. Lives in the app process. */
object EqController {
    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var prefs: android.content.SharedPreferences? = null

    var available by mutableStateOf(false); private set
    var enabled by mutableStateOf(false); private set
    var bassStrength by mutableIntStateOf(0); private set
    var minLevel = -1500; private set
    var maxLevel = 1500; private set
    val freqsHz = mutableStateListOf<Int>()
    val levels = mutableStateListOf<Int>()

    fun attach(ctx: Context, sessionId: Int) {
        if (sessionId == 0 || sessionId == C.AUDIO_SESSION_ID_UNSET) return
        release()
        val p = ctx.getSharedPreferences("eq", Context.MODE_PRIVATE).also { prefs = it }
        try {
            val e = Equalizer(0, sessionId)
            eq = e
            minLevel = e.bandLevelRange[0].toInt()
            maxLevel = e.bandLevelRange[1].toInt()
            freqsHz.clear(); levels.clear()
            for (b in 0 until e.numberOfBands) {
                freqsHz.add(e.getCenterFreq(b.toShort()) / 1000)
                val lvl = p.getInt("band$b", 0).coerceIn(minLevel, maxLevel)
                levels.add(lvl)
                e.setBandLevel(b.toShort(), lvl.toShort())
            }
            enabled = p.getBoolean("enabled", false)
            e.enabled = enabled
            available = true
        } catch (t: Throwable) {
            eq = null
            available = false
        }
        try {
            val b = BassBoost(0, sessionId)
            bass = b
            bassStrength = p.getInt("bass", 0)
            if (b.strengthSupported) b.setStrength(bassStrength.toShort())
            b.enabled = enabled
        } catch (t: Throwable) {
            bass = null
        }
    }

    fun enable(on: Boolean) {
        enabled = on
        try { eq?.enabled = on; bass?.enabled = on } catch (_: Throwable) {}
        prefs?.edit()?.putBoolean("enabled", on)?.apply()
    }

    fun setBand(band: Int, level: Int) {
        if (band !in levels.indices) return
        levels[band] = level
        try { eq?.setBandLevel(band.toShort(), level.toShort()) } catch (_: Throwable) {}
        prefs?.edit()?.putInt("band$band", level)?.apply()
    }

    fun setBass(strength: Int) {
        bassStrength = strength
        try { if (bass?.strengthSupported == true) bass?.setStrength(strength.toShort()) } catch (_: Throwable) {}
        prefs?.edit()?.putInt("bass", strength)?.apply()
    }

    fun reset() {
        for (i in levels.indices) setBand(i, 0)
        setBass(0)
    }

    fun release() {
        try { eq?.release() } catch (_: Throwable) {}
        try { bass?.release() } catch (_: Throwable) {}
        eq = null; bass = null; available = false
    }
}
