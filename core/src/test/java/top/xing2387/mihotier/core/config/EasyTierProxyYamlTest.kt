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
        // Phone case: no proxy-networks passed (it owns no LAN to announce).
        val block = EasyTierProxyYaml.buildProxyBlock("EasyTier-内网桥接", profile, peers)
        assertTrue(block.contains("type: easytier"))
        assertTrue(block.contains("udp: true"))
        assertTrue(block.contains("network-name: \"my-net\""))
        assertTrue(block.contains("network-secret: \"s3cret\""))
        assertTrue(block.contains("ipv4: \"10.144.0.9/24\""))
        assertTrue(block.contains("no-listener: true"))
        assertTrue(block.contains("- \"tcp://public.easytier.top:11010\""))
        assertFalse(block.contains("socks5"))
        // The phone must not announce subnets it does not own: "子网代理" is
        // for the node that actually sits on that LAN (e.g. the home node).
        assertFalse(block.contains("proxy-networks:"))
    }

    @Test
    fun buildProxyBlock_onlyEmitsProxyNetworksWhenExplicitlyGiven() {
        // The home node case: it announces its LAN so peers can reach it.
        val block = EasyTierProxyYaml.buildProxyBlock(
            "home", profile, peers, listOf("192.168.1.0/24")
        )
        assertTrue(block.contains("proxy-networks:"))
        assertTrue(block.contains("- \"192.168.1.0/24\""))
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
    fun upsertNamedProxy_matchesIndentedExistingProxies() {
        // Real-world subscription: existing proxies are indented two spaces.
        // The inserted item must be a sibling at the SAME indent, otherwise
        // mihomo fails with "yaml: did not find expected key" (v1.4.0-1.4.3 bug).
        val raw = """mixed-port: 7890
proxies:
  - name: "ss1"
    type: ss
    server: 1.2.3.4
    port: 8388
  - name: "vmess1"
    type: vmess
    server: 5.6.7.8
    port: 443
rules:
  - MATCH,DIRECT
""".trimIndent()
        val block = EasyTierProxyYaml.buildProxyBlock("EasyTier-内网桥接", profile, peers)
        val out = EasyTierProxyYaml.upsertNamedProxy(raw, "EasyTier-内网桥接", block)
        val lines = out.lines()
        val etLine = lines.first { it.contains("EasyTier-内网桥接") }
        val ssLine = lines.first { it.contains("name: \"ss1\"") }
        // All three proxies must share one indent level.
        assertTrue(
            "inserted item must match existing indent",
            etLine.indexOf("- name:") == ssLine.indexOf("- name:")
        )
        // Its fields must be one level deeper than the dash.
        val typeLine = lines.first { it.trimStart().startsWith("type: easytier") }
        assertTrue(typeLine.indexOf("type:") > etLine.indexOf("- name:"))
        assertTrue(out.contains("name: \"vmess1\""))
    }

    @Test
    fun escapeYamlValue_escapesQuotesAndBackslashes() {
        assertTrue(EasyTierProxyYaml.escapeYamlValue("a\"b\\c") == "a\\\"b\\\\c")
    }
}
