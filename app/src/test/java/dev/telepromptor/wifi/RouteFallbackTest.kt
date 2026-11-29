package dev.telepromptor.wifi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class RouteFallbackTest {
    @Test
    fun keepsTheSelectedRouteWhenItConnects() {
        assertEquals("Wi-Fi", connectWithRouteFallback({ "Wi-Fi" }) { error("Default route was not needed") })
    }

    @Test
    fun triesTheDefaultRouteWhenTheWiFiSocketFails() {
        assertEquals("Default", connectWithRouteFallback({ throw IOException("Wi-Fi routing failed") }) { "Default" })
    }

    @Test
    fun propagatesPermissionDenialWithoutTryingAnotherRoute() {
        assertThrows(SecurityException::class.java) {
            connectWithRouteFallback({ throw SecurityException("Network denied") }) { error("Default route was not needed") }
        }
    }
}
