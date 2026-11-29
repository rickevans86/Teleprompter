package dev.telepromptor.wifi

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.telepromptor.connection.LinkAttempt
import dev.telepromptor.connection.LinkEvent
import dev.telepromptor.connection.Transport
import dev.telepromptor.connection.finishConnection
import dev.telepromptor.connection.readWireLine
import dev.telepromptor.protocol.Kind
import dev.telepromptor.protocol.Message
import dev.telepromptor.protocol.Wire
import kotlinx.coroutines.CancellationException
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
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLException
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket

private const val HANDSHAKE_TIMEOUT_MS = 5_000
private const val LAN_PEER_PREFIX = "wifi/"

data class WifiHosting(
    val code: String? = null,
    val endpoint: String? = null,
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
                    hostingState.value = WifiHosting(code = pair.encode(), endpoint = "${pair.address}:${pair.port}")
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
                val pending = AtomicReference<Socket?>()
                result.invokeOnCancellation {
                    scope.launch { runCatching { pending.getAndSet(null)?.close() } }
                }
                scope.launch {
                    var attached = false
                    var failure: String? = null
                    try {
                        val raw =
                            openTcp(pair) { socket ->
                                pending.set(socket)
                                if (!result.isActive) throw CancellationException()
                            }
                        failure = "Wi-Fi host reached, but the secure connection failed. Stop Wi-Fi sharing and scan a fresh code."
                        val socket =
                            clientTls(pair.fingerprint)
                                .socketFactory
                                .createSocket(raw, pair.address, pair.port, true) as SSLSocket
                        pending.set(socket)
                        if (!result.isActive) return@launch
                        socket.enabledProtocols = modernTls(socket.supportedProtocols)
                        socket.soTimeout = HANDSHAKE_TIMEOUT_MS
                        socket.startHandshake()
                        failure = "Wi-Fi pairing declined. Scan the current code and check for a free client slot."
                        socket.outputStream.write(pair.token.encodeToByteArray())
                        socket.outputStream.flush()
                        if (socket.inputStream.read() != 1) throw IOException("Host refused pairing")
                        socket.soTimeout = 0
                        val peer = synchronized(lock) { if (result.isActive) attach(socket) else null }
                        attached = peer != null
                        result.finishConnection(peer?.let { LinkAttempt.Opened(it) } ?: LinkAttempt.Failed(failure))
                    } catch (_: SecurityException) {
                        result.finishConnection(LinkAttempt.Failed("Allow local network access before using Wi-Fi pairing."))
                    } catch (error: SSLException) {
                        val message =
                            if (generateSequence<Throwable>(error) { it.cause }.any { it is HostPinMismatch }) {
                                "This code doesn’t match the sharing phone. Restart Wi-Fi sharing and scan the new code."
                            } else {
                                "The phone was reached, but TLS could not start. Update both devices and scan a new code."
                            }
                        result.finishConnection(LinkAttempt.Failed(message))
                    } catch (error: IOException) {
                        result.finishConnection(LinkAttempt.Failed(failure ?: tcpFailure(pair, error)))
                    } catch (_: GeneralSecurityException) {
                        result.finishConnection(LinkAttempt.Failed("Couldn’t set up secure Wi-Fi pairing. Scan a fresh code."))
                    } finally {
                        if (!attached) runCatching { pending.getAndSet(null)?.close() }
                    }
                }
            }

        private fun openTcp(
            pair: PairingCode,
            track: (Socket) -> Unit,
        ): Socket {
            val address = InetAddress.getByName(pair.address)
            val endpoint = InetSocketAddress(address, pair.port)
            val wifi = wifiNetwork(context, address)
            val preferred = wifi?.let { network -> { connectSocket(network.socketFactory.createSocket(), endpoint, track) } }
            return connectWithRouteFallback(preferred) { connectSocket(Socket(), endpoint, track) }
        }

        private fun connectSocket(
            socket: Socket,
            endpoint: InetSocketAddress,
            track: (Socket) -> Unit,
        ): Socket {
            try {
                track(socket)
                socket.connect(endpoint, HANDSHAKE_TIMEOUT_MS)
                return socket
            } finally {
                if (!socket.isConnected) runCatching { socket.close() }
            }
        }

        private fun tcpFailure(
            pair: PairingCode,
            error: Exception,
        ): String {
            val endpoint = "${pair.address}:${pair.port}"
            return when (error) {
                is SocketTimeoutException -> "No reply from $endpoint. Try the host phone’s hotspot and scan a fresh code."
                is ConnectException -> "Couldn’t open $endpoint. Check that the host still shows that address and scan a fresh code."
                else -> "Can’t route to $endpoint. Use the host phone’s hotspot and scan a fresh code."
            }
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
