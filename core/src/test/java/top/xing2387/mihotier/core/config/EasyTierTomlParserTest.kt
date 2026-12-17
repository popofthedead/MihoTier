package top.xing2387.mihotier.core.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EasyTierTomlParserTest {

    /** Real config shared by a server, with the secret redacted. */
    private val realConfig = """
        dhcp = true

        [network_identity]
        network_name = "SHU-FN"
        network_secret = "qwertyuiop"

        [[peer]]
        uri = "tcp://easytier.weiai.org.cn:11010"

        [[peer]]
        uri = "tcp://183.230.36.171:11010"

        [[peer]]
        uri = "txt://net.qicwken.top"

        [[peer]]
        uri = "https://et-public.lctn.top"

        [flags]
        enable_encryption = true
    """.trimIndent()

    @Test
    fun parse_realServerConfig() {
        val p = EasyTierTomlParser.parse(realConfig).getOrThrow()
        assertEquals("SHU-FN", p.networkName)
        assertEquals("qwertyuiop", p.networkSecret)
        assertEquals(true, p.dhcp)
        assertEquals(true, p.enableEncryption)
        assertEquals(4, p.peers.size)
        assertTrue(p.peers.contains("tcp://easytier.weiai.org.cn:11010"))
        // Non-tcp schemes must be preserved verbatim.
        assertTrue(p.peers.contains("txt://net.qicwken.top"))
        assertTrue(p.peers.contains("https://et-public.lctn.top"))
        assertTrue(p.hasNetworkIdentity)
    }

    @Test
    fun parse_staticIpv4AndListeners() {
        val p = EasyTierTomlParser.parse(
            """
            dhcp = false
            ipv4 = "10.126.126.5/24"
            listeners = ["tcp://0.0.0.0:11010", "udp://0.0.0.0:11010"]
            [network_identity]
            network_name = "n"
            network_secret = "s"
            """.trimIndent()
        ).getOrThrow()
        assertEquals(false, p.dhcp)
        assertEquals("10.126.126.5/24", p.ipv4)
        assertEquals(2, p.listeners.size)
    }

    @Test
    fun parse_ignoresUnknownKeysAndComments() {
        val p = EasyTierTomlParser.parse(
            """
            # a comment
            dhcp = true
            some_future_option = 42
            [network_identity]
            network_name = "n"
            network_secret = "s"
            [unknown_table]
            foo = "bar"
            """.trimIndent()
        ).getOrThrow()
        assertEquals("n", p.networkName)
    }

    @Test
    fun parse_rejectsNonEasytierText() {
        assertTrue(EasyTierTomlParser.parse("hello world").isFailure)
        assertTrue(EasyTierTomlParser.parse("").isFailure)
    }

    @Test
    fun applyTo_replacesNetworkingFieldsAndClearsTomlOverride() {
        val parsed = EasyTierTomlParser.parse(realConfig).getOrThrow()
        val base = EasyTierNetworkProfile(
            instanceName = "keep-me",
            networkName = "old",
            useCustomToml = true,
            customToml = "stale",
            proxyCidrs = listOf("192.168.55.0/24")
        )
        val out = EasyTierTomlParser.applyTo(base, parsed)
        assertEquals("keep-me", out.instanceName)          // identity preserved
        assertEquals("SHU-FN", out.networkName)
        assertEquals("qwertyuiop", out.networkSecret)
        assertEquals(NetworkingMethod.MANUAL, out.networkingMethod)
        assertEquals(4, out.peerUrls.size)
        assertEquals(listOf("192.168.55.0/24"), out.proxyCidrs) // LAN kept
        assertFalse(out.useCustomToml)
        assertEquals("", out.customToml)
    }
}
