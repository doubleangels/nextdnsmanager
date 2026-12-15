package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.validation.IpLiteral
import org.junit.Assert.assertEquals
import org.junit.Test

class IpLiteralTest {

    @Test
    fun ipv4() {
        val cases = mapOf(
            "0.0.0.0" to true, "192.168.1.1" to true, "255.255.255.255" to true,
            "256.1.1.1" to false, "1.2.3" to false, "1.2.3.4.5" to false, "01.2.3.4" to false,
            "1.2.3.-4" to false, "a.b.c.d" to false, "" to false, "1..2.3" to false, " 1.2.3.4" to false,
            "1.2.3.4 " to false, "0x7f.0.0.1" to false,
        )
        for ((input, expected) in cases) assertEquals("'$input'", expected, IpLiteral.isIpv4(input))
    }

    @Test
    fun ipv6() {
        val cases = mapOf(
            "::" to true, "::1" to true, "2001:db8::1" to true, "fe80::1:2:3:4" to true,
            "2001:0db8:0000:0000:0000:ff00:0042:8329" to true, "::ffff:192.0.2.1" to true,
            "1:2:3:4:5:6:7::" to true, "1:2:3:4:5:6:1.2.3.4" to true,
            "1:2:3:4:5:6:7:8:9" to false, "1:2:3:4:5:6:7" to false, "1::2::3" to false,
            "12345::1" to false, "g::1" to false, "fe80::1%eth0" to false, ":1:2" to false,
            "::1.2.3.4.5" to false, "1:2:3:4:5:6:7:1.2.3.4" to false, "" to false,
        )
        for ((input, expected) in cases) assertEquals("'$input'", expected, IpLiteral.isIpv6(input))
    }
}
