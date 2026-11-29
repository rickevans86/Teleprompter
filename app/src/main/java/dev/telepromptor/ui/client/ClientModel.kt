package dev.telepromptor.ui.client

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.telepromptor.bluetooth.LinkAttempt
import dev.telepromptor.bluetooth.LiveSession
import dev.telepromptor.protocol.RetryDelay
import dev.telepromptor.protocol.Role
import dev.telepromptor.wifi.PairingCode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

data class ClientConnection(
    val status: String? = "Select the phone running HOST mode.",
    val showDisplay: Boolean = false,
    val connecting: Boolean = false,
)

@HiltViewModel
class ClientModel
    @Inject
    constructor(
        val live: LiveSession,
    ) : ViewModel() {
        private val mutableConnection = MutableStateFlow(ClientConnection())
        val connection = mutableConnection.asStateFlow()
        private var connectionJob: Job? = null

        fun connect(address: String) = connectTo { live.radio.connect(address) }

        fun connectQr(value: String) {
            val pair = PairingCode.parse(value)
            if (pair == null) {
                mutableConnection.value = ClientConnection("That is not a Telepromptor Wi-Fi code.")
            } else {
                connectTo { live.wifi.connect(pair) }
            }
        }

        private fun connectTo(open: suspend () -> LinkAttempt) {
            if (connectionJob?.isActive == true) return
            val session = live.session
            session.begin(Role.CLIENT)
            mutableConnection.value = ClientConnection("Connecting…", connecting = true)
            connectionJob =
                viewModelScope.launch {
                    val retry = RetryDelay()
                    var hasConnected = false
                    while (isActive) {
                        val attempt = withTimeoutOrNull(40_000) { open() }
                        val peer = (attempt as? LinkAttempt.Opened)?.peer
                        var negotiated = false
                        try {
                            if (peer != null) {
                                val ready =
                                    withTimeoutOrNull(7_000) {
                                        session.view.first { peer in it.peers || it.removedByHost }
                                    }
                                if (ready?.removedByHost == true) {
                                    mutableConnection.value =
                                        ClientConnection("Host declined the connection. Check for a free client slot.")
                                    session.endIf(Role.CLIENT)
                                    return@launch
                                }
                                negotiated = ready != null
                            }
                            if (peer != null && negotiated) {
                                hasConnected = true
                                retry.connected()
                                mutableConnection.value = ClientConnection(status = null, showDisplay = true)
                                val lost = session.view.first { peer !in it.peers || it.removedByHost }
                                if (lost.removedByHost) {
                                    mutableConnection.value = ClientConnection("Disconnected by host")
                                    session.endIf(Role.CLIENT)
                                    return@launch
                                }
                            }
                        } finally {
                            if (peer != null && !negotiated) live.closeLink(peer)
                        }
                        if (!hasConnected) {
                            mutableConnection.value = ClientConnection(connectionFailure(attempt))
                            session.endIf(Role.CLIENT)
                            return@launch
                        }
                        mutableConnection.value = ClientConnection("Connection lost. Reconnecting…", showDisplay = true)
                        delay(retry.afterFailure())
                    }
                }
        }

        fun disconnect() {
            connectionJob?.cancel()
            connectionJob = null
            live.session.endIf(Role.CLIENT)
            mutableConnection.value = ClientConnection("Disconnected")
        }

        override fun onCleared() {
            disconnect()
            super.onCleared()
        }
    }

private fun connectionFailure(attempt: LinkAttempt?): String =
    when (attempt) {
        is LinkAttempt.Failed -> attempt.message
        is LinkAttempt.Opened -> "Link opened, but the host didn’t start a Telepromptor session. Restart hosting and retry."
        null -> "Connection timed out. Check the host and try again."
    }
