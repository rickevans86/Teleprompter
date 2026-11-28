package dev.telepromptor.wifi

import java.net.Inet4Address
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

private const val PREFIX = "telepromptor://wifi/1/"
private const val KEY_BYTES = 32
private val keySyntax = Regex("[A-Za-z0-9_-]{43}")
private val octetSyntax = Regex("0|[1-9][0-9]{0,2}")

internal fun privateIpv4(value: String): Boolean {
    val fields = value.split('.')
    if (fields.size != 4 || fields.any { !octetSyntax.matches(it) || it.toInt() > 255 }) return false
    val first = fields[0].toInt()
    val second = fields[1].toInt()
    return first == 10 || (first == 172 && second in 16..31) || (first == 192 && second == 168)
}

internal data class PairingCode(
    val address: String,
    val port: Int,
    val fingerprint: String,
    val token: String,
) {
    fun encode(): String = "$PREFIX$address/$port/$fingerprint/$token"

    companion object {
        fun parse(value: String): PairingCode? {
            if (!value.startsWith(PREFIX) || value.length > 150) return null
            val parts = value.removePrefix(PREFIX).split('/')
            if (parts.size != 4) return null
            val address = parts[0]
            val port = parts[1].toIntOrNull()?.takeIf { it in 1..65535 }
            val fingerprint = parts[2]
            val token = parts[3]
            val validKeys = keySyntax.matches(fingerprint) && keySyntax.matches(token)
            return port?.takeIf { privateIpv4(address) && validKeys }?.let { PairingCode(address, it, fingerprint, token) }
        }

        fun create(
            address: Inet4Address,
            port: Int,
            certificate: ByteArray,
        ): PairingCode {
            val token = ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes)
            return PairingCode(requireNotNull(address.hostAddress), port, certificateDigest(certificate), encodeKey(token))
        }
    }
}

internal fun certificateDigest(certificate: ByteArray): String = encodeKey(MessageDigest.getInstance("SHA-256").digest(certificate))

private fun encodeKey(value: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(value)
