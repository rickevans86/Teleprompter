package dev.telepromptor.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.Socket
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Principal
import java.security.PrivateKey
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager
import javax.security.auth.x500.X500Principal

private const val HOST_KEY = "telepromptor-wifi-host"
private const val ANDROID_KEY_STORE = "AndroidKeyStore"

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

@Synchronized
internal fun hostTls(): Pair<SSLContext, ByteArray> {
    val store = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
    if (!store.containsAlias(HOST_KEY)) {
        val spec =
            KeyGenParameterSpec
                .Builder(HOST_KEY, KeyProperties.PURPOSE_SIGN)
                .setAlgorithmParameterSpec(java.security.spec.ECGenParameterSpec("secp256r1"))
                .setCertificateSubject(X500Principal("CN=Telepromptor Wi-Fi host"))
                .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                .build()
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEY_STORE).apply {
            initialize(spec)
            generateKeyPair()
        }
    }
    val entry = store.getEntry(HOST_KEY, null) as KeyStore.PrivateKeyEntry
    val host = HostKeyManager(entry.privateKey, entry.certificate as X509Certificate)
    return SSLContext.getInstance("TLS").apply { init(arrayOf(host), null, null) } to entry.certificate.encoded
}

// Give Android TLS the exact KeyStore key whose certificate is encoded in the QR.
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
                if (certificateDigest(certificate.encoded) != fingerprint) throw CertificateException("Host does not match the QR code")
                certificate.checkValidity()
            }
        }
    return SSLContext.getInstance("TLS").apply { init(null, arrayOf(pin), null) }
}

internal fun modernTls(protocols: Array<String>): Array<String> = protocols.filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()
