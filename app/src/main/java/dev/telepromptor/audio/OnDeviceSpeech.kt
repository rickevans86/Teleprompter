package dev.telepromptor.audio

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

internal fun supportsWordFollowing(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

internal class SpeechFailure(
    val code: Int,
) : IllegalStateException("Speech recognition failed")

internal fun onDeviceWords(context: Context) =
    callbackFlow {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        val request =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)

        fun start() {
            try {
                recognizer.startListening(request)
            } catch (error: IllegalStateException) {
                close(error)
            } catch (error: SecurityException) {
                close(error)
            }
        }

        fun listenAgain() {
            launch {
                delay(250)
                start()
            }
        }

        recognizer.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) = Unit

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() = Unit

                override fun onEvent(
                    eventType: Int,
                    params: Bundle?,
                ) = Unit

                override fun onPartialResults(partialResults: Bundle?) {
                    publish(partialResults)
                }

                override fun onResults(results: Bundle?) {
                    publish(results)
                    listenAgain()
                }

                override fun onError(error: Int) {
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> listenAgain()
                        else -> close(SpeechFailure(error))
                    }
                }

                private fun publish(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!text.isNullOrBlank()) trySend(text)
                }
            },
        )
        start()
        awaitClose { recognizer.destroy() }
    }.flowOn(Dispatchers.Main.immediate)
