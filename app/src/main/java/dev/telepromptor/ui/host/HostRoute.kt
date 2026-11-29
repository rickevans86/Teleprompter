package dev.telepromptor.ui.host

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.telepromptor.connection.VolumeShortcut
import dev.telepromptor.protocol.Role
import dev.telepromptor.service.HostService
import dev.telepromptor.ui.client.fractionAt

@Composable
fun HostRoute(
    back: () -> Unit,
    model: HostModel = hiltViewModel(),
    sharedScript: Intent? = null,
    consumeSharedScript: () -> Unit = {},
) {
    val live = model.live
    val context = LocalContext.current
    val view by live.session.view.collectAsStateWithLifecycle()
    var section by rememberSaveable { mutableStateOf("editor") }
    var useCountdown by rememberSaveable { mutableStateOf(false) }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var speedSpan by remember { mutableIntStateOf(1) }
    var shortcut by rememberSaveable { mutableStateOf(VolumeShortcut.OFF) }
    val session = model.session

    LaunchedEffect(sharedScript) {
        if (sharedScript != null) section = "editor"
    }

    fun stopAndLeave() {
        context.stopService(Intent(context, HostService::class.java))
        session.endIf(Role.HOST)
        back()
    }

    BackHandler {
        when (section) {
            "connect" -> section = "panel"
            "panel" -> section = "editor"
            else -> stopAndLeave()
        }
    }
    DisposableEffect(live, section, shortcut, useCountdown) {
        live.volumeShortcut = if (section == "panel") shortcut else VolumeShortcut.OFF
        live.onVolumePlayback = { model.togglePlayback(useCountdown) }
        onDispose {
            live.volumeShortcut = VolumeShortcut.OFF
            live.onVolumePlayback = null
        }
    }

    when (section) {
        "connect" -> HostConnections(live, back = { section = "panel" })
        "panel" -> {
            LaunchedEffect(speedSpan, view.motion.state.speedPxPerSec) {
                model.setPlaybackRate(speedSpan)
            }
            HostPanel(
                view = view,
                countdown = useCountdown,
                shortcut = shortcut,
                back = { section = "editor" },
                connect = { section = "connect" },
                playPause = { model.togglePlayback(useCountdown) },
                restart = { model.restart(useCountdown) },
                seek = model::seekManually,
                update = session::update,
                onCountdown = { useCountdown = it },
                onShortcut = { shortcut = it },
                onTravel = { speedSpan = it },
                voiceControls = {
                    VoiceControls(model, enabled = view.script != null) { script, anchor ->
                        textLayout?.takeIf { it.layoutInput.text.text == script }?.fractionAt(anchor)
                    }
                },
                onTextLayout = { textLayout = it },
                voiceActive =
                    model.voiceStatus
                        .collectAsStateWithLifecycle()
                        .value.active,
            )
        }
        else ->
            ScriptEditor(
                back = ::stopAndLeave,
                live = {
                    model.startScript(it)
                    section = "panel"
                },
                sharedScript = sharedScript,
                consumeSharedScript = consumeSharedScript,
            )
    }
}
