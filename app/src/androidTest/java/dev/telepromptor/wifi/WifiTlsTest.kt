package dev.telepromptor.wifi

import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.InetAddress
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocket

class WifiTlsTest {
    @Test
    fun hostKeyFromAndroidKeyStoreWorksWithPinnedTls() {
        val (tls, certificate) = hostTls()
        val address = InetAddress.getByName("127.0.0.1")
        tls.serverSocketFactory.createServerSocket(0, 1, address).use { server ->
            val worker = Executors.newSingleThreadExecutor()
            try {
                val received =
                    worker.submit<Int> {
                        (server.accept() as SSLSocket).use { socket ->
                            socket.soTimeout = 5_000
                            socket.inputStream.read()
                        }
                    }
                val client = clientTls(certificateDigest(certificate))
                (client.socketFactory.createSocket(address, server.localPort) as SSLSocket).use { socket ->
                    socket.soTimeout = 5_000
                    socket.startHandshake()
                    socket.outputStream.write(42)
                    socket.outputStream.flush()
                }
                assertEquals(42, received.get(5, TimeUnit.SECONDS).toInt())
            } finally {
                worker.shutdownNow()
            }
        }
    }
}
