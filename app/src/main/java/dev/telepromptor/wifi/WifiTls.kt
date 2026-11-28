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
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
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
    val certificate = store.getCertificate(HOST_KEY).encoded
    val keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(store, null) }
    return SSLContext.getInstance("TLS").apply { init(keys.keyManagers, null, null) } to certificate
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
