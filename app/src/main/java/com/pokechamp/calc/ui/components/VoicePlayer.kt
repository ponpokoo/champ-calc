package com.pokechamp.calc.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRouting
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pokechamp.calc.data.local.VoiceSound

@Composable
internal fun rememberVoicePlayer(enabled: Set<VoiceSound>): VoicePlayer {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val player = remember(context, lifecycle) { VoicePlayer(context, lifecycle) }
    SideEffect { player.enabled = enabled }
    DisposableEffect(player) {
        player.attach()
        onDispose { player.detach() }
    }
    return player
}

internal fun isHeadphone(type: Int) = when (type) {
    AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_HEARING_AID -> true
    else -> false
}

// All callbacks, including track preparation, run on the main thread.
internal class VoicePlayer(private val context: Context, private val lifecycle: Lifecycle) {
    var enabled: Set<VoiceSound> = emptySet()
    private val manager = context.getSystemService(AudioManager::class.java)
    private val tracks = mutableListOf<MediaPlayer>()
    private var playing: VoiceSound? = null
    private var route: Int? = null
    private val observer = LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_STOP) stop()
    }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY ||
                manager.ringerMode != AudioManager.RINGER_MODE_NORMAL) stop()
        }
    }

    fun attach() {
        lifecycle.addObserver(observer)
        ContextCompat.registerReceiver(context, receiver, IntentFilter().apply {
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun detach() {
        lifecycle.removeObserver(observer)
        context.unregisterReceiver(receiver)
        stop()
    }

    fun stop() {
        playing = null
        route = null
        tracks.forEach { it.release() }
        tracks.clear()
    }

    fun stopResult() {
        if (playing == VoiceSound.RESULT) stop()
    }

    fun result(summary: String) = play(VoiceSound.RESULT, voiceResultClips(summary))
    fun prompt(prompt: VoicePrompt) = play(VoiceSound.GUIDANCE, listOf("guidance/${prompt.clip}.ogg"))
    fun ready(): Boolean {
        play(VoiceSound.READY, listOf("mic_ready.wav"))
        return playing == VoiceSound.READY
    }

    private fun checkRoute(player: MediaPlayer) {
        if (player !in tracks) return
        val device = player.routedDevice ?: return
        if ((route != null && device.id != route) ||
            (manager.ringerMode != AudioManager.RINGER_MODE_NORMAL && !isHeadphone(device.type))) {
            stop()
            return
        }
        route = device.id
        tracks.forEach { it.setVolume(1f, 1f) }
    }

    private fun play(sound: VoiceSound, clips: List<String>) {
        stop()
        if (sound !in enabled || clips.isEmpty() || !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) ||
            manager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) return
        val privateOnly = manager.ringerMode != AudioManager.RINGER_MODE_NORMAL
        if (privateOnly && manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).none { isHeadphone(it.type) }) return
        playing = sound
        var pending = clips.size
        try {
            for (clip in clips) {
                val player = MediaPlayer()
                tracks.add(player)
                player.setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(if (sound == VoiceSound.READY) AudioAttributes.CONTENT_TYPE_SONIFICATION
                        else AudioAttributes.CONTENT_TYPE_SPEECH).build())
                // A connected headset need not be the actual media route.
                if (privateOnly) player.setVolume(0f, 0f)
                player.addOnRoutingChangedListener(AudioRouting.OnRoutingChangedListener {
                    checkRoute(player)
                }, Handler(Looper.getMainLooper()))
                player.setOnErrorListener { _, what, extra ->
                    if (player in tracks) {
                        Log.w("VoicePlayer", "Playback error $what/$extra")
                        stop()
                    }
                    true
                }
                player.setOnCompletionListener {
                    if (player == tracks.lastOrNull()) stop()
                }
                player.setOnPreparedListener {
                    if (player in tracks && --pending == 0) {
                        try {
                            // The clips already contain the pause between verdict and percentage.
                            if (tracks.size == 2) tracks.first().setNextMediaPlayer(tracks.last())
                            tracks.first().start()
                            checkRoute(tracks.first())
                        } catch (e: RuntimeException) {
                            Log.w("VoicePlayer", "Cannot start playback", e)
                            stop()
                        }
                    }
                }
                context.assets.openFd("voice/output/$clip").use {
                    player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
                player.prepareAsync()
            }
        } catch (e: Exception) {
            Log.w("VoicePlayer", "Cannot load audio", e)
            stop()
        }
    }
}
