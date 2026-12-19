package com.pokechamp.calc.ui.components

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

// Request a short speech endpoint. The app separately keeps unfinished drafts open.
internal const val VOICE_SILENCE_MS = 1_200
internal const val VOICE_DRAFT_WAIT_MS = 5_000L

internal sealed interface VoiceFeedback {
    data class Silence(val fraction: Float) : VoiceFeedback
    enum class Stage(val label: String) : VoiceFeedback {
        LOADING("認識モデルを準備中…"),
        ANALYZING("音声を解析中…"),
        MATCHING("辞書と照合中…"),
        RETRYING("候補を再確認中…")
    }
}

internal interface VoiceRecognizer {
    fun setFeedbackListener(listener: (VoiceFeedback) -> Unit) = Unit
    fun setRecognitionListener(listener: RecognitionListener)
    fun startListening()
    fun stopListening()
    fun cancel()
    fun destroy()
}

internal fun deviceVoiceAvailable(context: Context): Boolean =
    Build.VERSION.SDK_INT >= 31 && runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

internal class AndroidVoiceRecognizer(context: Context, private val request: VoiceRequest) : VoiceRecognizer {
    private val recognizer = if (request.onDevice) {
        check(Build.VERSION.SDK_INT >= 31 && deviceVoiceAvailable(context))
        SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
    } else SpeechRecognizer.createSpeechRecognizer(context)

    override fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ja-JP")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            if (Build.VERSION.SDK_INT >= 33) {
                if (request.hints.isNotEmpty()) {
                    putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(request.hints))
                }
                putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION,
                    RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, VOICE_SILENCE_MS)
            }
        }
        recognizer.startListening(intent)
    }

    override fun setRecognitionListener(listener: RecognitionListener) = recognizer.setRecognitionListener(listener)
    override fun stopListening() = recognizer.stopListening()
    override fun cancel() = recognizer.cancel()
    override fun destroy() = recognizer.destroy()
}
