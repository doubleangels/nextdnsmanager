package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.model.CatalogNames
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogNamesTest {
    @Test
    fun knownIdsUseBrandNamesAndNewOnesStayReadable() {
        assertEquals("Amazon Alexa", CatalogNames.native("alexa"))
        assertEquals("Disney+", CatalogNames.service("disneyplus"))
        assertEquals("Brand New Thing", CatalogNames.service("brand-new_thing"))
        assertEquals("Oisd", CatalogNames.native("oisd"))
        assertEquals("NextDNS Ads & Trackers Blocklist", CatalogNames.blocklist("nextdns-recommended", null))
        assertEquals("OISD", CatalogNames.blocklist("oisd", "OISD"))
        assertEquals("Some List", CatalogNames.blocklist("some-list", " "))
        assertEquals("--", CatalogNames.readable("--"))
    }
}
