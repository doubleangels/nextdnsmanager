package com.doubleangels.nextdnsmanagement.platform.cert

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BlockPageCertificateTest {

    @Test
    fun readsTheRealStore() {
        // A fresh emulator has no user certificates, so the answer is known.
        assertEquals(CertificateStatus.NotInstalled, BlockPageCertificate.status())
    }

    @Test
    fun matchesOnlyNextDnsNames() {
        assertTrue(BlockPageCertificate.isNextDns("CN=NextDNS Root CA,O=NextDNS\\, Inc.,C=US"))
        assertTrue(BlockPageCertificate.isNextDns("O=nextdns"))
        assertFalse(BlockPageCertificate.isNextDns("CN=Example Root,OU=NextDNS fans,O=Example"))
        assertFalse(BlockPageCertificate.isNextDns("CN=Example Root"))
    }
}
