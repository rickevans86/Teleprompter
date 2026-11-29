package dev.telepromptor.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedInputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

private val APP_UUID = UUID.fromString("e68d9913-0044-4c17-810a-7652e57ca4cd")

@SuppressLint("MissingPermission")
@Singleton
class RfcommTransport
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : Transport {
        private data class Packet(
            val lines: List<String>,
            val closeAfter: Boolean = false,
        )

        private class Connection(
            val socket: BluetoothSocket,
        ) {
            val outbox = Channel<Packet>(64)
        }

        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val inbox = Channel<LinkEvent>(128)
        override val events = inbox.receiveAsFlow()
        private val lock = Any()
        private val links = mutableMapOf<String, Connection>()
        private var listener: BluetoothServerSocket? = null
        private var generation = 0
        private var nextLink = 0L
        private val mutableListening = MutableStateFlow("")
        val listening = mutableListening.asStateFlow()

        fun listen() {
            val (ticket, previous) =
                synchronized(lock) {
                    val old = listener
                    listener = null
                    ++generation to old
                }
            mutableListening.value = "Starting Bluetooth listener…"
            scope.launch {
                var server: BluetoothServerSocket? = null
                try {
                    runCatching { previous?.close() }
                    val active =
                        adapter?.listenUsingRfcommWithServiceRecord("Telepromptor", APP_UUID)
                            ?: throw IOException("Bluetooth unavailable")
                    server = active
                    synchronized(lock) {
                        if (ticket != generation) return@launch
                        listener = active
                        mutableListening.value = "Waiting for clients"
                    }
                    while (true) {
                        val socket = active.accept()
                        val accepted =
                            synchronized(lock) {
                                if (ticket != generation || links.size >= 3) false else attach(socket) != null
                            }
                        if (!accepted) runCatching { socket.close() }
                    }
                } catch (_: Exception) {
                    synchronized(lock) {
                        if (ticket == generation) {
                            mutableListening.value = "Bluetooth listener stopped. Restart hosting."
                        }
                    }
                } finally {
                    runCatching { server?.close() }
                }
            }
        }

        fun stopListening() {
            val previous =
                synchronized(lock) {
                    generation++
                    mutableListening.value = ""
                    listener.also { listener = null }
                }
            scope.launch { runCatching { previous?.close() } }
        }

        suspend fun connect(address: String): LinkAttempt =
            suspendCancellableCoroutine { result ->
                val job =
                    scope.launch {
                        val pending = AtomicReference<BluetoothSocket?>()
                        result.invokeOnCancellation { scope.launch { runCatching { pending.getAndSet(null)?.close() } } }
                        var attached = false
                        try {
                            val radio = adapter ?: throw IOException("Bluetooth unavailable")
                            if (!result.isActive) return@launch
                            radio.cancelDiscovery()
                            val device = radio.getRemoteDevice(address)
                            if (!awaitBond(device)) {
                                result.finishConnection(
                                    LinkAttempt.Failed("Pairing didn’t finish. Pair in Android Bluetooth settings and retry."),
                                )
                                return@launch
                            }
                            if (!result.isActive) return@launch
                            if (!stopDiscovery(radio)) {
                                result.finishConnection(LinkAttempt.Failed("Bluetooth is still scanning. Wait a moment and retry."))
                                return@launch
                            }
                            val socket =
                                openRfcomm(device) { socket ->
                                    pending.set(socket)
                                    if (!result.isActive) throw CancellationException()
                                }
                            val peer = synchronized(lock) { if (result.isActive) attach(socket) else null }
                            attached = peer != null
                            result.finishConnection(
                                peer?.let { LinkAttempt.Opened(it) }
                                    ?: LinkAttempt.Failed("This Bluetooth device is already connected."),
                            )
                        } catch (_: SecurityException) {
                            result.finishConnection(LinkAttempt.Failed("Allow Nearby devices access before connecting over Bluetooth."))
                        } catch (_: Exception) {
                            result.finishConnection(
                                LinkAttempt.Failed("Bluetooth link failed. On the host, go to Clients → Use Bluetooth → Start hosting."),
                            )
                        } finally {
                            if (!attached) runCatching { pending.getAndSet(null)?.close() }
                        }
                    }
                result.invokeOnCancellation { job.cancel() }
            }

        private suspend fun openRfcomm(
            device: BluetoothDevice,
            track: (BluetoothSocket) -> Unit,
        ): BluetoothSocket =
            try {
                connectRfcomm(device, track)
            } catch (_: IOException) {
                delay(450)
                connectRfcomm(device, track)
            }

        private fun connectRfcomm(
            device: BluetoothDevice,
            track: (BluetoothSocket) -> Unit,
        ): BluetoothSocket {
            val socket = device.createRfcommSocketToServiceRecord(APP_UUID)
            try {
                track(socket)
                socket.connect()
                return socket
            } finally {
                if (!socket.isConnected) runCatching { socket.close() }
            }
        }

        private suspend fun stopDiscovery(radio: BluetoothAdapter): Boolean {
            radio.cancelDiscovery()
            return withTimeoutOrNull(4_000) {
                while (radio.isDiscovering) delay(100)
                true
            } ?: false
        }

        private suspend fun awaitBond(device: BluetoothDevice): Boolean {
            val initial = device.bondState
            return when {
                initial == BluetoothDevice.BOND_BONDED -> true
                initial == BluetoothDevice.BOND_NONE && !device.createBond() -> false
                else ->
                    withTimeoutOrNull(25_000) {
                        var started = initial == BluetoothDevice.BOND_BONDING
                        var state = device.bondState
                        while (state != BluetoothDevice.BOND_BONDED && (state != BluetoothDevice.BOND_NONE || !started)) {
                            if (state == BluetoothDevice.BOND_BONDING) started = true
                            delay(250)
                            state = device.bondState
                        }
                        state == BluetoothDevice.BOND_BONDED
                    } ?: false
            }
        }

        @Suppress("ReturnCount")
        private fun attach(socket: BluetoothSocket): String? {
            val address = socket.remoteDevice.address
            if (links.values.any { it.socket.remoteDevice.address == address }) return null
            val peer = "$address/${++nextLink}"
            val link = Connection(socket)
            links[peer] = link
            if (!inbox.trySend(LinkEvent.Open(peer)).isSuccess) {
                links.remove(peer)
                return null
            }
            scope.launch {
                try {
                    val input = BufferedInputStream(socket.inputStream)
                    while (true) {
                        val line = input.readWireLine() ?: break
                        inbox.send(LinkEvent.Line(peer, line))
                    }
                } catch (_: Exception) {
                    // Socket failure is reported through Closed.
                } finally {
                    finish(peer, link)
                }
            }
            scope.launch {
                try {
                    val output = socket.outputStream.buffered()
                    for (packet in link.outbox) {
                        packet.lines.forEach { output.write(it.encodeToByteArray()) }
                        output.flush()
                        if (packet.closeAfter) break
                    }
                } catch (_: Exception) {
                    // Socket failure is reported through Closed.
                } finally {
                    finish(peer, link)
                }
            }
            return peer
        }

        override fun send(
            peer: String,
            lines: List<String>,
        ) {
            val link = synchronized(lock) { links[peer] } ?: return
            if (!link.outbox.trySend(Packet(lines)).isSuccess) scope.launch { finish(peer, link) }
        }

        override fun close(
            peer: String,
            finalLine: String?,
        ) {
            val link = synchronized(lock) { links[peer] } ?: return
            if (finalLine == null || !link.outbox.trySend(Packet(listOf(finalLine), true)).isSuccess) {
                scope.launch { finish(peer, link) }
            }
        }

        private suspend fun finish(
            peer: String,
            link: Connection,
        ) {
            val removed =
                synchronized(lock) {
                    if (links[peer] !== link) {
                        false
                    } else {
                        links.remove(peer)
                        if (!inbox.trySend(LinkEvent.Closed(peer)).isSuccess) {
                            scope.launch { inbox.send(LinkEvent.Closed(peer)) }
                        }
                        true
                    }
                }
            if (!removed) return
            link.outbox.close()
            runCatching { link.socket.close() }
        }
    }
