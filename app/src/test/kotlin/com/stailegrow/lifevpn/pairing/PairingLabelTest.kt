package com.stailegrow.lifevpn.pairing

import com.stailegrow.lifevpn.model.Subscription
import com.stailegrow.lifevpn.ui.components.pairingLabel
import org.junit.Assert.*
import org.junit.Test

class PairingLabelTest {
    private val url = "https://example.invalid/sub/private-test-token?key=synthetic"
    @Test fun onlySafeNameOrHostDisplayedNotSubscriptionLink() {
        assertEquals("Home VPN", pairingLabel(Subscription(name = "Home VPN", url = url)))
        for (name in listOf("", url, "https://example.invalid/another-private-token", "private-test-token", "Bad\nname")) {
            val result = pairingLabel(Subscription(name = name, url = url))
            assertEquals("example.invalid", result)
            assertFalse(result.contains("token"))
            assertFalse(result.contains("synthetic"))
        }
    }
}
