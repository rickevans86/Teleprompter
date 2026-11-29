package dev.telepromptor.wifi

import java.io.IOException

internal fun <T> connectWithRouteFallback(
    wifiRoute: (() -> T)?,
    defaultRoute: () -> T,
): T {
    if (wifiRoute == null) return defaultRoute()
    return try {
        wifiRoute()
    } catch (_: IOException) {
        defaultRoute()
    }
}
