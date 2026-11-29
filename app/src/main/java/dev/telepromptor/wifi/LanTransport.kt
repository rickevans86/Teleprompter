package dev.telepromptor.wifi

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.telepromptor.bluetooth.LinkAttempt
import dev.telepromptor.bluetooth.LinkEvent
import dev.telepromptor.bluetooth.Transport
import dev.telepromptor.bluetooth.readWireLine
import dev.telepromptor.protocol.Kind
import dev.telepromptor.protocol.Message
import dev.telepromptor.protocol.Wire
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.DataInputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import kotlin.coroutines.resume

private const val HANDSHAKE_TIMEOUT_MS = 5_000
internal const val LAN_PEER_PREFIX = "wifi/"

data class WifiHosting(
    val code: String? = null,
    val status: String? = null,
)

@Singleton
class LanTransport
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : Transport {
        private data class Packet(
            val lines: List<String>,
            val closeAfter: Boolean = false,
        )

        private class Link(
            val socket: SSLSocket,
        ) {
            val outbox = Channel<Packet>(64)
        }

        private val lock = Any()
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val inbox = Channel<LinkEvent>(128)
        override val events = inbox.receiveAsFlow()
        private val links = mutableMapOf<String, Link>()
        private var server: SSLServerSocket? = null
        private var listeningJob: Job? = null
        private var generation = 0
        private var nextPeer = 0L
        private val hostingState = MutableStateFlow(WifiHosting())
        val hosting = hostingState.asStateFlow()

        fun listen() =
            synchronized(lock) {
                if (listeningJob?.isActive == true) return@synchronized
                val ticket = ++generation
                hostingState.value = WifiHosting(status = "Opening Wi-Fi pairing…")
                listeningJob = scope.launch { acceptClients(ticket) }
            }

        fun stopListening() {
            val (listener, peers) =
                synchronized(lock) {
                    generation++
                    hostingState.value = WifiHosting()
                    listeningJob?.cancel()
                    listeningJob = null
                    val old = server
                    server = null
                    old to if (old == null) emptyList() else links.keys.toList()
                }
            scope.launch { runCatching { listener?.close() } }
            val goodbye = Wire.encode(Message(type = Kind.DISCONNECT))
            peers.forEach { close(it, goodbye) }
        }

        private fun acceptClients(ticket: Int) {
            var listener: SSLServerSocket? = null
            try {
                val address = localWifiAddress(context)
                if (address == null) {
                    hostingFailed(ticket, "Connect to Wi-Fi or turn on a hotspot, then try again.")
                    return
                }
                val (tls, certificate) = hostTls()
                val active = tls.serverSocketFactory.createServerSocket() as SSLServerSocket
                listener = active
                active.enabledProtocols = modernTls(active.supportedProtocols)
                active.bind(InetSocketAddress(address, 0))
                val pair = PairingCode.create(address, active.localPort, certificate)
                synchronized(lock) {
                    if (ticket != generation) return
                    server = active
                    hostingState.value = WifiHosting(code = pair.encode())
                }
                while (true) authenticateClient(active.accept() as SSLSocket, pair, ticket)
            } catch (_: Exception) {
                hostingFailed(ticket, "Wi-Fi pairing stopped. Check local network access and try again.")
            } finally {
                runCatching { listener?.close() }
            }
        }

        private fun hostingFailed(
            ticket: Int,
            message: String,
        ) = synchronized(lock) {
            if (ticket == generation) {
                server = null
                hostingState.value = WifiHosting(status = message)
            }
        }

        private fun authenticateClient(
            socket: SSLSocket,
            pair: PairingCode,
            ticket: Int,
        ) {
            val accepted =
                runCatching {
                    socket.soTimeout = HANDSHAKE_TIMEOUT_MS
                    socket.startHandshake()
                    val expected = pair.token.encodeToByteArray()
                    val received = ByteArray(expected.size)
                    DataInputStream(socket.inputStream).readFully(received)
                    if (!MessageDigest.isEqual(expected, received)) return@runCatching false
                    synchronized(lock) {
                        if (ticket != generation || links.size >= 3) return@synchronized false
                        socket.outputStream.write(1)
                        socket.outputStream.flush()
                        socket.soTimeout = 0
                        attach(socket) != null
                    }
                }.getOrDefault(false)
            if (!accepted) runCatching { socket.close() }
        }

        internal suspend fun connect(pair: PairingCode): LinkAttempt =
            suspendCancellableCoroutine { result ->
                val job =
                    scope.launch {
                        var pending: Socket? = null
                        var failure = "Can’t reach the Wi-Fi host. Use the same network or hotspot and scan a fresh code."
                        try {
                            val raw = Socket()
                            pending = raw
                            result.invokeOnCancellation { scope.launch { runCatching { raw.close() } } }
                            if (!result.isActive) return@launch
                            val address = InetAddress.getByName(pair.address)
                            wifiNetwork(context, address)?.bindSocket(raw)
                            raw.connect(InetSocketAddress(address, pair.port), HANDSHAKE_TIMEOUT_MS)
                            failure = "Wi-Fi host reached, but the secure connection failed. Stop Wi-Fi sharing and scan a fresh code."
                            val socket =
                                clientTls(pair.fingerprint)
                                    .socketFactory
                                    .createSocket(raw, pair.address, pair.port, true) as SSLSocket
                            pending = socket
                            socket.enabledProtocols = modernTls(socket.supportedProtocols)
                            socket.soTimeout = HANDSHAKE_TIMEOUT_MS
                            socket.startHandshake()
                            failure = "Wi-Fi pairing declined. Scan the current code and check for a free client slot."
                            socket.outputStream.write(pair.token.encodeToByteArray())
                            socket.outputStream.flush()
                            if (socket.inputStream.read() != 1) throw IOException("Host refused pairing")
                            socket.soTimeout = 0
                            val peer = synchronized(lock) { if (result.isActive) attach(socket) else null }
                            if (peer != null) pending = null
                            if (result.isActive) result.resume(peer?.let { LinkAttempt.Opened(it) } ?: LinkAttempt.Failed(failure))
                        } catch (_: SecurityException) {
                            if (result.isActive) {
                                result.resume(
                                    LinkAttempt.Failed(
                                        "Allow local network access in Android Settings before using Wi-Fi pairing.",
                                    ),
                                )
                            }
                        } catch (_: Exception) {
                            if (result.isActive) result.resume(LinkAttempt.Failed(failure))
                        } finally {
                            runCatching { pending?.close() }
                        }
                    }
                result.invokeOnCancellation { job.cancel() }
            }

        private fun attach(socket: SSLSocket): String? {
            val peer = "$LAN_PEER_PREFIX${++nextPeer}"
            val link = Link(socket)
            links[peer] = link
            if (!inbox.trySend(LinkEvent.Open(peer)).isSuccess) {
                links.remove(peer)
                return null
            }
            scope.launch {
                try {
                    val input = socket.inputStream.buffered()
                    while (true) {
                        val line = input.readWireLine() ?: break
                        inbox.send(LinkEvent.Line(peer, line))
                    }
                } catch (_: IOException) {
                    // Socket reads report disconnect through Closed.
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
                } catch (_: IOException) {
                    // Socket writes report disconnect through Closed.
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
            link: Link,
        ) {
            val removed = synchronized(lock) { links.remove(peer, link) }
            if (!removed) return
            link.outbox.close()
            runCatching { link.socket.close() }
            inbox.send(LinkEvent.Closed(peer))
        }
    }
