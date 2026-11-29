package dev.telepromptor.wifi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket

class WifiTlsLoopbackTest {
    @Test
    fun freshHostNegotiatesPinnedTls12And13() {
        val (host, cert) = hostTls()
        val client = clientTls(certificateDigest(cert))
        for (protocol in listOf("TLSv1.2", "TLSv1.3")) {
            withListener(host, protocol) { port, received ->
                clientSocket(client, port, protocol).use { socket ->
                    socket.startHandshake()
                    assertEquals(protocol, socket.session.protocol)
                    socket.outputStream.write(42)
                    socket.outputStream.flush()
                }
                assertEquals(42, received())
            }
        }
    }

    @Test
    fun aNewHostRejectsThePinFromAnEarlierSharingSession() {
        val (_, oldCert) = hostTls()
        val (host, newCert) = hostTls()
        val pin = certificateDigest(oldCert)
        assertNotEquals(pin, certificateDigest(newCert))
        withListener(host, "TLSv1.2") { port, _ ->
            val error =
                assertThrows(SSLException::class.java) {
                    clientSocket(clientTls(pin), port, "TLSv1.2").use { it.startHandshake() }
                }
            assertTrue(generateSequence<Throwable>(error) { it.cause }.any { it is HostPinMismatch })
        }
    }

    private fun withListener(
        host: SSLContext,
        protocol: String,
        check: (Int, () -> Int) -> Unit,
    ) {
        val address = InetAddress.getLoopbackAddress()
        (host.serverSocketFactory.createServerSocket(0, 1, address) as SSLServerSocket).use { server ->
            server.enabledProtocols = arrayOf(protocol)
            val worker = Executors.newSingleThreadExecutor()
            try {
                val received =
                    worker.submit<Int> {
                        (server.accept() as SSLSocket).use { socket ->
                            socket.soTimeout = 5_000
                            socket.inputStream.read()
                        }
                    }
                check(server.localPort) { received.get(5, TimeUnit.SECONDS).toInt() }
            } finally {
                worker.shutdownNow()
            }
        }
    }

    private fun clientSocket(
        client: SSLContext,
        port: Int,
        protocol: String,
    ): SSLSocket =
        (client.socketFactory.createSocket(InetAddress.getLoopbackAddress(), port) as SSLSocket).apply {
            soTimeout = 5_000
            enabledProtocols = arrayOf(protocol)
        }
}
