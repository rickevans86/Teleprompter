package dev.telepromptor.wifi

import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.BasicConstraints
import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.asn1.x509.KeyUsage
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.ByteArrayInputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.Date
import java.util.concurrent.TimeUnit

/** A fresh identity for each Wi-Fi sharing session, kept in memory and authenticated by the QR pin. */
internal fun createWifiIdentity(): Pair<PrivateKey, X509Certificate> {
    val keyPair =
        KeyPairGenerator
            .getInstance("EC")
            .apply {
                initialize(ECGenParameterSpec("secp256r1"))
            }.generateKeyPair()
    val name = X500Name("CN=Telepromptor Wi-Fi host")
    val now = System.currentTimeMillis()
    val certificate =
        JcaX509v3CertificateBuilder(
            name,
            BigInteger(128, SecureRandom()).setBit(127),
            Date(now - TimeUnit.DAYS.toMillis(1)),
            Date(now + TimeUnit.DAYS.toMillis(7)),
            name,
            keyPair.public,
        ).addExtension(Extension.basicConstraints, true, BasicConstraints(false))
            .addExtension(Extension.keyUsage, true, KeyUsage(KeyUsage.digitalSignature))
            .build(JcaContentSignerBuilder("SHA256withECDSA").build(keyPair.private))
    val x509 =
        CertificateFactory
            .getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(certificate.encoded)) as X509Certificate
    return keyPair.private to x509
}
