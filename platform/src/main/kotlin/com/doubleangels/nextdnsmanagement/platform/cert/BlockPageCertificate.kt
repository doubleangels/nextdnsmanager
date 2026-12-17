package com.doubleangels.nextdnsmanagement.platform.cert

import java.security.KeyStore
import java.security.KeyStoreException
import java.security.cert.X509Certificate

/** Whether the NextDNS root certificate, which signs the HTTPS block page, is trusted on this device. */
public enum class CertificateStatus { Installed, NotInstalled, Unknown }

/**
 * Looks for the NextDNS root among the user-installed certificates in
 * `AndroidCAStore`, a public API that needs no permission. Browsers that trust
 * user certificates then show the block page instead of a certificate warning.
 */
public object BlockPageCertificate {

    public fun status(): CertificateStatus = try {
        val store = KeyStore.getInstance("AndroidCAStore").apply { load(null) }
        val found = store.aliases().toList()
            .filter { it.startsWith("user:") }
            .mapNotNull { store.getCertificate(it) as? X509Certificate }
            .any { isNextDns(it.subjectX500Principal.name) }
        if (found) CertificateStatus.Installed else CertificateStatus.NotInstalled
    } catch (_: KeyStoreException) {
        CertificateStatus.Unknown
    } catch (_: java.io.IOException) {
        CertificateStatus.Unknown
    } catch (_: java.security.GeneralSecurityException) {
        CertificateStatus.Unknown
    }

    /** Matches an organization or common name of NextDNS in an RFC 2253 subject. */
    internal fun isNextDns(subject: String): Boolean =
        subject.split(',').map { it.trim() }.any { part ->
            (part.startsWith("O=", ignoreCase = true) || part.startsWith("CN=", ignoreCase = true)) &&
                part.substringAfter('=').contains("NextDNS", ignoreCase = true)
        }
}
