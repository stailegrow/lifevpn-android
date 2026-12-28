package com.stailegrow.lifevpn.pairing

import org.junit.Assert.*
import org.junit.Test

class LanTargetPolicyTest {
    @Test fun onlyCanonicalPrivateLiteralAllowed() {
        for (host in listOf("10.0.0.21", "172.16.0.2", "172.31.255.254", "192.168.1.2")) {
            assertNotNull("expected private literal", LanTargetPolicy.privateIPv4(host))
        }
        for (host in listOf("example.com", "1.1.1.1", "127.0.0.1", "0.0.0.0", "100.64.1.2", "172.32.0.1", "169.254.1.1", "224.0.0.1", "192.168.001.2", "192.168.1.2 ", "192.168.1.2%0", "::ffff:192.168.1.2", "2130706433")) {
            assertNull("unsafe or noncanonical address", LanTargetPolicy.privateIPv4(host))
        }
    }

    @Test fun onlyAnotherHostOnCurrentLocalSubnetAllowed() {
        assertTrue(LanTargetPolicy.sameSubnetHost("192.168.1.2", "192.168.1.100", 24))
        assertTrue(LanTargetPolicy.sameSubnetHost("172.16.10.20", "172.16.12.2", 20))
        for (target in listOf("192.168.2.2", "192.168.1.0", "192.168.1.255", "192.168.1.100", "8.8.8.8")) {
            assertFalse(LanTargetPolicy.sameSubnetHost(target, "192.168.1.100", 24))
        }
        assertFalse(LanTargetPolicy.sameSubnetHost("192.168.1.2", "192.168.1.100", 0))
        assertFalse(LanTargetPolicy.sameSubnetHost("192.168.1.2", "192.168.1.100", 7))
        assertFalse(LanTargetPolicy.sameSubnetHost("192.168.1.2", "192.168.1.100", 31))
        assertFalse(LanTargetPolicy.sameSubnetHost("192.168.1.2", "192.168.1.100", 32))
        assertFalse(LanTargetPolicy.sameSubnetHost("192.168.1.2", "192.168.1.0", 24))
        assertFalse(LanTargetPolicy.sameSubnetHost("192.168.1.2", "192.168.1.255", 24))
    }
}
