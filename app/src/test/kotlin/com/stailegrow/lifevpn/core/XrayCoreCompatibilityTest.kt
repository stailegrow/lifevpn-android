package com.stailegrow.lifevpn.core

import com.stailegrow.lifevpn.model.RoutingConfig
import com.stailegrow.lifevpn.model.Transport
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

/** Optional real-core parser check. Set LIFE_XRAY_TEST_BINARY to a local Xray executable.
 * `run -test` only validates synthetic configurations; it never starts VPN or connects. */
class XrayCoreCompatibilityTest {
    @Test
    fun generatedConfigurationsParseWithRealCore() {
        val binary = System.getenv("LIFE_XRAY_TEST_BINARY")
        assumeTrue("Set LIFE_XRAY_TEST_BINARY to test the actual core", !binary.isNullOrBlank())
        val executable = File(binary!!)
        assertTrue(executable.canExecute())
        val id = "11111111-2222-4333-8444-555555555555"
        val reality = LinkParser.parse("vless://$id@example.invalid:443?security=reality&sni=example.org&fp=chrome&pbk=AQIDBAUGBwgJCgsMDQ4PEBESExQVFhcYGRobHB0eHyA&sid=abcd&type=tcp&flow=xtls-rprx-vision")
        val xhttp = LinkParser.parse("vless://$id@example.invalid:443?security=tls&sni=example.org&type=xhttp&path=%2Fapi&mode=packet-up")
        val grpc = LinkParser.parse("vless://$id@example.invalid:443?security=tls&sni=example.org&type=grpc&serviceName=test")
        val directDNS = RoutingConfig(bypassLAN=false, directDomains=listOf("domain:example.org"), remoteDNS="https://8.8.8.8/dns-query")
        val tun = XrayConfigBuilder.Options(tunFileDescriptor=42)
        val fixtures = linkedMapOf(
            "reality-vision-tun" to XrayConfigBuilder.makeJSON(reality, tun),
            "xhttp-packet-up-tun" to XrayConfigBuilder.makeJSON(xhttp, tun),
            "grpc-tun" to XrayConfigBuilder.makeJSON(grpc, tun),
            "explicit-dns-proxy" to XrayConfigBuilder.makeJSON(xhttp, XrayConfigBuilder.Options(routing=directDNS)),
            "probe" to XrayConfigBuilder.probeJSON(listOf(reality, xhttp), 19080),
        )
        // Verify all supported ordinary transports where the core accepts their standard config.
        for (transport in listOf(Transport.WS, Transport.HTTPUPGRADE)) {
            fixtures[transport.rawValue] = XrayConfigBuilder.makeJSON(xhttp.copy(transport=transport), tun)
        }
        val dir = Files.createTempDirectory("life-core-test").toFile()
        try {
            fixtures.forEach { (name, json) ->
                val config = File(dir, "$name.json").apply { writeText(json) }
                val log = File(dir, "$name.log")
                val process = ProcessBuilder(executable.absolutePath, "run", "-test", "-config", config.absolutePath)
                    .redirectErrorStream(true).redirectOutput(log).start()
                if (!process.waitFor(20, TimeUnit.SECONDS)) { process.destroyForcibly(); fail("$name parser timeout") }
                assertEquals("$name: ${log.readText()}", 0, process.exitValue())
            }
        } finally { dir.deleteRecursively() }
    }
}
