package dev.telepromptor.wifi

import dev.telepromptor.connection.readWireLine
import dev.telepromptor.protocol.MAX_WIRE_BYTES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress

class PairingCodeTest {
    @Test
    fun codeCarriesTheCertificatePinAndAUniqueSessionToken() {
        val address = InetAddress.getByName("192.168.4.1") as Inet4Address
        val certificate = byteArrayOf(1, 2, 3)
        val code = PairingCode.create(address, 43210, certificate)
        assertEquals(code, PairingCode.parse(code.encode()))
        assertEquals(certificateDigest(certificate), code.fingerprint)
        assertNotEquals(code.token, PairingCode.create(address, 43210, certificate).token)
    }

    @Test
    fun rejectsOtherQrFormatsAndUnexpectedDestinations() {
        val code = PairingCode("10.1.2.3", 43210, "a".repeat(43), "b".repeat(43))
        assertNull(PairingCode.parse("https://example.org"))
        assertNull(PairingCode.parse(code.copy(address = "example.org").encode()))
        assertNull(PairingCode.parse(code.copy(address = "8.8.8.8").encode()))
        assertNull(PairingCode.parse(code.copy(address = "192.168.2.256").encode()))
        assertNull(PairingCode.parse(code.copy(port = 0).encode()))
        assertNull(PairingCode.parse(code.copy(token = "short").encode()))
        assertNull(PairingCode.parse(code.encode().replace("/1/", "/2/")))
    }

    @Test
    fun sharedWireReaderRejectsOversizedFrames() {
        val stream = "first\nsecond\nunterminated".byteInputStream()
        assertEquals("first", stream.readWireLine())
        assertEquals("second", stream.readWireLine())
        assertNull(stream.readWireLine())
        assertThrows(IOException::class.java) { "x".repeat(MAX_WIRE_BYTES + 1).byteInputStream().readWireLine() }
    }
}
