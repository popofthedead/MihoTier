package top.xing2387.mihotier.core.config

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EasyTierProxyYamlTest {
    private val profile = EasyTierNetworkProfile(
        networkName = "my-net",
        networkSecret = "s3cret",
        hostname = "android-phone",
        dhcp = false,
        virtualIpv4 = "10.144.0.9",
        networkLength = 24,
    )
    private val peers = listOf("tcp://public.easytier.top:11010", "udp://1.2.3.4:11010")

    @Test
    fun buildProxyBlock_containsNativeEasytierWithUdp() {
        val block = EasyTierProxyYaml.buildProxyBlock("EasyTier-内网桥接", profile, peers, listOf("192.168.1.0/24"))
        assertTrue(block.contains("type: easytier"))
        assertTrue(block.contains("udp: true"))
        assertTrue(block.contains("network-name: \"my-net\""))
        assertTrue(block.contains("network-secret: \"s3cret\""))
        assertTrue(block.contains("ipv4: \"10.144.0.9/24\""))
        assertTrue(block.contains("no-listener: true"))
        assertTrue(block.contains("- \"tcp://public.easytier.top:11010\""))
        assertTrue(block.contains("proxy-networks:"))
        assertTrue(block.contains("- \"192.168.1.0/24\""))
        assertFalse(block.contains("socks5"))
    }

    @Test
    fun upsertNamedProxy_addsProxiesBlockBeforeRules() {
        val raw = "port: 7890\nmode: rule\nrules:\n  - MATCH,DIRECT\n"
        val block = EasyTierProxyYaml.buildProxyBlock("EasyTier-内网桥接", profile, peers, listOf("192.168.1.0/24"))
        val out = EasyTierProxyYaml.upsertNamedProxy(raw, "EasyTier-内网桥接", block)
        assertTrue(out.contains("proxies:"))
        assertTrue(out.indexOf("proxies:") < out.indexOf("rules:"))
        assertTrue(out.contains("type: easytier"))
    }

    @Test
    fun upsertNamedProxy_replacesExistingEntry() {
        val raw = """proxies:
  - name: "EasyTier-内网桥接"
    type: socks5
    server: 127.0.0.1
    port: 10888
  - name: "other"
    type: ss
rules:
  - MATCH,DIRECT
""".trimIndent()
        val block = EasyTierProxyYaml.buildProxyBlock("EasyTier-内网桥接", profile, peers, listOf("192.168.1.0/24"))
        val out = EasyTierProxyYaml.upsertNamedProxy(raw, "EasyTier-内网桥接", block)
        assertFalse(out.contains("type: socks5"))
        assertTrue(out.contains("type: easytier"))
        assertTrue(out.contains("- name: \"other\""))
        assertTrue(out.lines().count { it.trim() == "- name: \"EasyTier-内网桥接\"" } == 1)
    }

    @Test
    fun escapeYamlValue_escapesQuotesAndBackslashes() {
        assertTrue(EasyTierProxyYaml.escapeYamlValue("a\"b\\c") == "a\\\"b\\\\c")
    }
}
