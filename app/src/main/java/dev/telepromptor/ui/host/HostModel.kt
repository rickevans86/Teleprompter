package dev.telepromptor.ui.host

import android.content.Context
import android.speech.SpeechRecognizer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.telepromptor.audio.ScriptWordMatcher
import dev.telepromptor.audio.SpeechFailure
import dev.telepromptor.audio.microphoneActivity
import dev.telepromptor.audio.onDeviceWords
import dev.telepromptor.connection.LiveSession
import dev.telepromptor.data.SavedScript
import dev.telepromptor.protocol.Role
import dev.telepromptor.protocol.Script
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class HostModel
    @Inject
    constructor(
        val live: LiveSession,
    ) : ViewModel() {
        val session = live.session
        private val mutableVoiceStatus = MutableStateFlow(VoiceStatus.OFF)
        val voiceStatus = mutableVoiceStatus.asStateFlow()
        private var microphone: Job? = null

        init {
            viewModelScope.launch {
                session.view.collect { view ->
                    if (view.script == null || (!view.motion.state.playing && view.motion.state.scrollOffset >= 1)) {
                        stopVoice()
                    }
                }
            }
        }

        fun startFollowing(
            context: Context,
            fractionAt: (String, Int) -> Double?,
        ) {
            val script = session.view.value.script ?: return
            if (microphone?.isActive == true) return
            prepareVoice()
            mutableVoiceStatus.value = VoiceStatus.FOLLOW_STARTING
            val previous = microphone
            microphone =
                viewModelScope.launch {
                    previous?.join()
                    val matcher = withContext(Dispatchers.Default) { ScriptWordMatcher(script.text) }
                    onDeviceWords(context.applicationContext)
                        .conflate()
                        .distinctUntilChanged()
                        .onStart { mutableVoiceStatus.value = VoiceStatus.FOLLOW_LISTENING }
                        .catch { error ->
                            val missingLanguage =
                                error is SpeechFailure &&
                                    error.code in
                                    setOf(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
                            mutableVoiceStatus.value = if (missingLanguage) VoiceStatus.FOLLOW_LANGUAGE else VoiceStatus.FOLLOW_ERROR
                        }.collect { transcript ->
                            if (script != session.view.value.script) return@collect
                            val state = session.view.value.motion.state
                            val anchor = state.textAnchor ?: (state.scrollOffset * script.text.length).toInt()
                            val match = withContext(Dispatchers.Default) { matcher.match(transcript, anchor) }
                            if (match != null) {
                                val fraction = fractionAt(script.text, match) ?: (match.toDouble() / script.text.length)
                                session.followWord(match, fraction)
                                mutableVoiceStatus.value = VoiceStatus.FOLLOW_MATCHED
                            }
                        }
                }
        }

        private fun prepareVoice() {
            session.stopCountdown()
            session.update { it.copy(playing = false) }
            if (session.view.value.motion.state.scrollOffset >= 1) session.seek(0.0)
        }

        fun startVoice() {
            val view = session.view.value
            if (microphone?.isActive == true || view.script == null) return
            prepareVoice()
            session.update { it.copy(textAnchor = null) }
            mutableVoiceStatus.value = VoiceStatus.STARTING
            val previous = microphone
            microphone =
                viewModelScope.launch {
                    previous?.join()
                    microphoneActivity()
                        .catch {
                            session.update { it.copy(playing = false) }
                            mutableVoiceStatus.value = VoiceStatus.ERROR
                        }.collect { speaking ->
                            session.update { it.copy(playing = speaking && it.scrollOffset < 1) }
                            mutableVoiceStatus.value = if (speaking) VoiceStatus.SPEAKING else VoiceStatus.LISTENING
                        }
                }
        }

        fun stopVoice() {
            microphone?.cancel()
            val wasActive = voiceStatus.value.active
            mutableVoiceStatus.value = VoiceStatus.OFF
            if (wasActive) session.update { it.copy(playing = false) }
        }

        fun togglePlayback(countdown: Boolean) {
            if (voiceStatus.value.active) stopVoice() else live.togglePlayback(countdown)
        }

        fun seekManually(fraction: Double) {
            if (voiceStatus.value.following) stopVoice()
            session.seek(fraction)
        }

        fun startScript(script: SavedScript) {
            stopVoice()
            session.begin(Role.HOST)
            session.script(Script(script.id, script.title, script.text))
        }

        fun setPlaybackRate(textHeightPx: Int) {
            session.update {
                it.copy(fractionsPerSecond = (it.speedPxPerSec / textHeightPx.toDouble()).coerceAtMost(100.0))
            }
        }

        fun restart(countdown: Boolean) {
            stopVoice()
            session.stopCountdown()
            session.update { it.copy(playing = false) }
            session.seek(0.0)
            session.play(if (countdown) 3 else 0)
        }
    }

enum class VoiceStatus(
    val active: Boolean,
    val following: Boolean = false,
) {
    OFF(false),
    STARTING(true),
    LISTENING(true),
    SPEAKING(true),
    ERROR(false),
    FOLLOW_STARTING(true, true),
    FOLLOW_LISTENING(true, true),
    FOLLOW_MATCHED(true, true),
    FOLLOW_LANGUAGE(false),
    FOLLOW_ERROR(false),
}
