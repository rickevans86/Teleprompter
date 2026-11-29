package dev.telepromptor.ui.host

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.telepromptor.audio.supportsWordFollowing

private enum class VoiceMode { SOUND, WORDS }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceControls(
    model: HostModel,
    enabled: Boolean,
    fractionAt: (String, Int) -> Double?,
) {
    val context = LocalContext.current
    val status by model.voiceStatus.collectAsStateWithLifecycle()
    val wordsAvailable = remember(context) { supportsWordFollowing(context) }
    var denied by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var requestedMode by remember { mutableStateOf<VoiceMode?>(null) }
    var pendingStart by remember { mutableStateOf<VoiceMode?>(null) }
    val permission = Manifest.permission.RECORD_AUDIO
    val request =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            denied = !granted
            pendingStart = requestedMode.takeIf { granted }
            requestedMode = null
        }
    LifecycleResumeEffect(model) {
        visible = true
        onPauseOrDispose {
            visible = false
            pendingStart = null
            model.stopVoice()
        }
    }
    LaunchedEffect(visible, pendingStart, enabled) {
        if (visible && enabled) {
            when (pendingStart) {
                VoiceMode.SOUND -> model.startVoice()
                VoiceMode.WORDS -> model.startFollowing(context, fractionAt)
                null -> Unit
            }
            pendingStart = null
        }
    }

    fun start(mode: VoiceMode) {
        denied = false
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            pendingStart = mode
        } else {
            requestedMode = mode
            request.launch(permission)
        }
    }

    if (!status.active) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { start(VoiceMode.SOUND) }, enabled = enabled) { Text("Start voice scrolling") }
            OutlinedButton(onClick = { start(VoiceMode.WORDS) }, enabled = enabled && wordsAvailable) { Text("Follow words") }
        }
    }
    val message = if (denied) "Microphone access is off. You can allow it in Android Settings." else voiceMessage(status, wordsAvailable)
    Text(message, style = MaterialTheme.typography.bodySmall)
}

private fun voiceMessage(
    status: VoiceStatus,
    wordsAvailable: Boolean,
): String =
    when (status) {
        VoiceStatus.OFF ->
            if (wordsAvailable) {
                "Follow words matches spoken English. Voice scrolling moves at the selected speed."
            } else {
                "Follow words needs an on-device recognizer on Android 12 or later. Voice scrolling is still available."
            }
        VoiceStatus.ERROR -> "Microphone unavailable. Try again or use Play."
        VoiceStatus.STARTING -> "Starting microphone…"
        VoiceStatus.LISTENING -> "Listening for speech…"
        VoiceStatus.SPEAKING -> "Scrolling while you speak"
        VoiceStatus.FOLLOW_STARTING -> "Preparing the script…"
        VoiceStatus.FOLLOW_LISTENING -> "Listening for matching English words…"
        VoiceStatus.FOLLOW_MATCHED -> "Following your words"
        VoiceStatus.FOLLOW_LANGUAGE ->
            "Offline English recognition is unavailable. Check your device’s speech settings or use voice scrolling."
        VoiceStatus.FOLLOW_ERROR -> "Could not continue on-device recognition. Try again or use voice scrolling."
    }
