package com.cyberplayer.audio

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {
    private val vm: PlayerViewModel by viewModels()

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: android.content.Intent?) {
        if (intent?.action == ACTION_OPEN_PLAYER) vm.requestOpenPlayer()
    }

    companion object { const val ACTION_OPEN_PLAYER = "com.cyberplayer.audio.OPEN_PLAYER" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        handleIntent(intent)
        setContent {
            val alarm = vm.permissionChecked && !vm.hasAudioPermission && vm.allTracks.isEmpty()
            CyberTheme(alarm = alarm, reduceMotion = vm.reduceMotion) { MainScreen(vm) }
        }
    }
}
