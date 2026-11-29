package dev.telepromptor.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.Socket
import java.security.Principal
import java.security.PrivateKey
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager

private const val HOST_KEY = "telepromptor-wifi-host"

@Suppress("DEPRECATION") // Enumerate Wi-Fi even when mobile data is the default network.
private fun wifiNetworks(manager: ConnectivityManager): List<Network> =
    manager.allNetworks.filter {
        manager.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }

internal fun wifiNetwork(
    context: Context,
    host: InetAddress,
): Network? {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    return wifiNetworks(manager).firstOrNull { network ->
        manager.getLinkProperties(network)?.routes?.any { route ->
            route.destination.prefixLength > 0 && route.matches(host)
        } == true
    }
}

internal fun localWifiAddress(context: Context): Inet4Address? {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val wifiAddress =
        wifiNetworks(manager).firstNotNullOfOrNull { network ->
            manager
                .getLinkProperties(network)
                ?.linkAddresses
                ?.map { it.address }
                ?.filterIsInstance<Inet4Address>()
                ?.firstOrNull { privateIpv4(it.hostAddress.orEmpty()) }
        }
    if (wifiAddress != null) return wifiAddress
    // A phone hosting a hotspot may have no Wi-Fi Network in ConnectivityManager.
    return NetworkInterface
        .getNetworkInterfaces()
        .toList()
        .asSequence()
        .filter { device -> listOf("wlan", "ap", "swlan", "softap").any(device.name::startsWith) }
        .filter { it.isUp }
        .flatMap {
            it.inetAddresses
                .toList()
                .asSequence()
                .filterIsInstance<Inet4Address>()
        }.firstOrNull { privateIpv4(it.hostAddress.orEmpty()) }
}

internal fun hostTls(): Pair<SSLContext, ByteArray> {
    val (key, certificate) = createWifiIdentity()
    val host = HostKeyManager(key, certificate)
    return SSLContext.getInstance("TLS").apply { init(arrayOf(host), null, null) } to certificate.encoded
}

private class HostKeyManager(
    private val key: PrivateKey,
    private val certificate: X509Certificate,
) : X509ExtendedKeyManager() {
    override fun getServerAliases(
        keyType: String,
        issuers: Array<out Principal>?,
    ): Array<String>? = if (keyType.substringBefore('_') == key.algorithm) arrayOf(HOST_KEY) else null

    override fun chooseServerAlias(
        keyType: String,
        issuers: Array<out Principal>?,
        socket: Socket?,
    ): String? = getServerAliases(keyType, issuers)?.firstOrNull()

    override fun chooseEngineServerAlias(
        keyType: String,
        issuers: Array<out Principal>?,
        engine: SSLEngine?,
    ): String? = getServerAliases(keyType, issuers)?.firstOrNull()

    override fun getCertificateChain(alias: String?): Array<X509Certificate>? = if (alias == HOST_KEY) arrayOf(certificate) else null

    override fun getPrivateKey(alias: String?): PrivateKey? = key.takeIf { alias == HOST_KEY }

    override fun getClientAliases(
        keyType: String,
        issuers: Array<out Principal>?,
    ): Array<String>? = null

    override fun chooseClientAlias(
        keyTypes: Array<out String>,
        issuers: Array<out Principal>?,
        socket: Socket?,
    ): String? = null
}

internal fun clientTls(fingerprint: String): SSLContext {
    val pin =
        object : X509TrustManager {
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

            override fun checkClientTrusted(
                chain: Array<X509Certificate>,
                authType: String,
            ): Unit = throw CertificateException("Client certificates are not used")

            override fun checkServerTrusted(
                chain: Array<X509Certificate>,
                authType: String,
            ) {
                val certificate = chain.firstOrNull() ?: throw CertificateException("Host certificate missing")
                if (certificateDigest(certificate.encoded) != fingerprint) throw HostPinMismatch()
                certificate.checkValidity()
            }
        }
    return SSLContext.getInstance("TLS").apply { init(null, arrayOf(pin), null) }
}

internal fun modernTls(protocols: Array<String>): Array<String> = protocols.filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()

internal class HostPinMismatch : CertificateException("Host certificate does not match the QR code")
