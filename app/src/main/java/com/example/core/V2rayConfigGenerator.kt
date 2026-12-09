package com.example.core

import com.example.data.model.ServerConfig
import org.json.JSONArray
import org.json.JSONObject

data class VpnRoutingSettings(
    val bypassLan: Boolean = true,
    val bypassIran: Boolean = true,
    val blockAds: Boolean = false,
    val routingMode: String = "BYPASS_LAN", // "GLOBAL_PROXY", "BYPASS_LAN", "BYPASS_IRAN_AND_LAN"
    val domainStrategy: String = "IPOnDemand", // "IPOnDemand", "IPIfNonMatch", "AsIs"
    val customDirectRules: String = "",
    val customProxyRules: String = "",
    val customBlockRules: String = "",
    val enableIpv6: Boolean = false,
    val forwardUdp: Boolean = true,
    val enableSniffing: Boolean = true,
    val sniffingRouteOnly: Boolean = false,
    val enableMux: Boolean = false,
    val muxConcurrency: Int = 8,
    val muxXudpConcurrency: Int = 8,
    val allowInsecureGlobal: Boolean = false,
    val logLevel: String = "warning", // "debug", "info", "warning", "error", "none"
    val primaryDns: String = "1.1.1.1",
    val secondaryDns: String = "8.8.8.8",
    val localSocksPort: Int = 10808,
    val localHttpPort: Int = 10809,
    val perAppMode: String = "ALL", // "ALL", "ALLOW_SELECTED", "DISALLOW_SELECTED"
    val selectedPackages: Set<String> = emptySet(),
    val enableFragment: Boolean = true,
    val fragmentLength: String = "20-60",
    val fragmentInterval: String = "5-15",
    val selectedDnsPreset: String = "کلودفلر (Cloudflare)",
    val allowLanConnection: Boolean = false,
    val enableFakeDns: Boolean = false,
    val enableLocalDns: Boolean = true,
    val delayTestUrl: String = "https://www.gstatic.com/generate_204",
    val vpnMtu: Int = 1500,
    val batterySaverMode: Boolean = false,
    val blockQuic: Boolean = true,
    val globalFingerprint: String = "",
    val fragmentPackets: String = "1-3",
    val domainMatcher: String = "hybrid",
    val dnsStrategy: String = "UseIPv4",
    val chainOverWarp: Boolean = false,
    val warpChainPrivateKey: String = "",
    val warpChainPublicKey: String = "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo=",
    val warpChainEndpoint: String = "162.159.192.1",
    val warpChainPort: Int = 2408,
    val warpChainAddress: String = "172.16.0.2/32",
    val warpChainReserved: String = ""
)

object V2rayConfigGenerator {

    private val PRIVATE_CIDRS = listOf(
        "10.0.0.0/8",
        "100.64.0.0/10",
        "127.0.0.0/8",
        "169.254.0.0/16",
        "172.16.0.0/12",
        "192.0.0.0/24",
        "192.168.0.0/16",
        "224.0.0.0/4",
        "255.255.255.255/32",
        "fc00::/7",
        "fe80::/10",
        "::1/128"
    )

    private val BUILTIN_AD_DOMAINS = listOf(
        "domain:doubleclick.net",
        "domain:googlesyndication.com",
        "domain:googleadservices.com",
        "domain:adservice.google.com",
        "domain:ads.youtube.com"
    )

    private val SUPPORTED_XRAY_PROTOCOLS = setOf(
        "VLESS", "VMESS", "TROJAN", "HYSTERIA2", "HYSTERIA",
        "SHADOWSOCKS", "SOCKS", "HTTP", "WIREGUARD", "CUSTOM"
    )

    /**
     * Validates that a ServerConfig can genuinely be executed by Xray-core.
     * Returns null when valid, or an actionable diagnostic message when invalid.
     */
    fun validateServerConfig(config: ServerConfig): String? {
        val proto = config.protocol.trim().uppercase()
        if (proto == "OPENVPN") {
            return "پروتکل OpenVPN در هسته Xray پشتیبانی نمی‌شود؛ از VLESS، VMess، Trojan، Hysteria2، Shadowsocks یا WireGuard استفاده کنید."
        }
        if (proto !in SUPPORTED_XRAY_PROTOCOLS) {
            return "پروتکل نامعتبر: $proto"
        }
        if (proto == "CUSTOM") {
            val raw = config.wsHeaders.trim()
            if (!raw.startsWith("{")) {
                return "متن کانفیگ خام JSON نامعتبر است"
            }
            return try {
                val obj = JSONObject(raw)
                val obs = obj.optJSONArray("outbounds")
                if (obs == null || obs.length() == 0) {
                    "فایل JSON فاقد بخش outbounds است"
                } else {
                    null
                }
            } catch (e: Exception) {
                "ساختار JSON نامعتبر: ${e.message}"
            }
        }

        val host = cleanHost(config.server)
        if (host.isBlank()) {
            return "آدرس سرور (Server Host / IP) خالی است"
        }
        if (config.port !in 1..65535) {
            return "شماره پورت نامعتبر است (${config.port})"
        }
        if (proto in setOf("VLESS", "VMESS") && config.passwordOrUuid.isBlank()) {
            return "شناسه UUID برای سرور $proto وارد نشده است"
        }
        if (proto in setOf("TROJAN", "HYSTERIA2", "HYSTERIA", "SHADOWSOCKS") && config.passwordOrUuid.isBlank()) {
            return "رمز عبور برای سرور $proto وارد نشده است"
        }
        if (proto == "WIREGUARD" && (config.passwordOrUuid.isBlank() || config.publicKey.isBlank())) {
            return "کلید خصوصی یا کلید عمومی WireGuard وارد نشده است"
        }
        return null
    }

    internal fun isIpLiteral(host: String): Boolean {
        val clean = cleanHost(host)
        if (clean.isBlank()) return false
        return Regex("""^(\d{1,3}\.){3}\d{1,3}$""").matches(clean) || clean.contains(":")
    }

    internal fun isPrivateOrLoopbackHost(host: String): Boolean {
        val clean = cleanHost(host).lowercase()
        if (clean.isBlank()) return false
        if (clean == "localhost" || clean.endsWith(".local") || clean == "::1") return true
        val m = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""").matchEntire(clean)
            ?: return false
        val a = m.groupValues[1].toIntOrNull() ?: return false
        val b = m.groupValues[2].toIntOrNull() ?: return false
        return a == 10 ||
            a == 127 ||
            (a == 192 && b == 168) ||
            (a == 172 && b in 16..31) ||
            (a == 169 && b == 254) ||
            (a == 100 && b in 64..127)
    }

    /**
     * Xray-core v26+ prohibits VLESS outbounds with security="none" and encryption="none"
     * unless target address is loopback/private IP. Bridging through 127.0.0.1 preserves
     * full transport/WebSocket behavior cleanly without modifying remote server requirements.
     */
    fun needsPlainVlessLoopbackBridge(config: ServerConfig): Boolean {
        if (!config.protocol.trim().equals("VLESS", ignoreCase = true)) return false
        val enc = config.securityMethod.trim().ifBlank { "none" }
        val hasVlessEnc = enc.isNotBlank() &&
            !enc.equals("none", ignoreCase = true) &&
            !enc.equals("auto", ignoreCase = true)
        if (hasVlessEnc) return false
        val sec = config.tlsSettings.trim().ifBlank { "none" }
        if (!sec.equals("none", ignoreCase = true)) return false
        val host = cleanHost(config.server)
        return host.isNotBlank() && !isPrivateOrLoopbackHost(host)
    }

    fun findAvailableLoopbackPort(preferredPort: Int): Int {
        if (preferredPort in 1024..65535) {
            val ok = runCatching {
                java.net.ServerSocket().use { sock ->
                    sock.reuseAddress = true
                    sock.bind(java.net.InetSocketAddress(java.net.InetAddress.getByName("127.0.0.1"), preferredPort))
                }
                true
            }.getOrDefault(false)
            if (ok) return preferredPort
        }
        return runCatching {
            java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")).use { it.localPort }
        }.getOrDefault(if (preferredPort in 1024..65535) preferredPort else 10819)
    }

    fun generateJson(
        config: ServerConfig,
        settings: VpnRoutingSettings,
        forDelayTest: Boolean = false,
        hasGeoIp: Boolean = XrayNativeBridge.hasGeoIpAvailable,
        hasGeoSite: Boolean = XrayNativeBridge.hasGeoSiteAvailable,
        preResolvedProxyIps: List<String> = emptyList(),
        plainVlessBridgePort: Int = 0
    ): String {
        // Custom full Xray JSON pass-through with inbound/stats compatibility patching
        if (config.protocol.equals("CUSTOM", ignoreCase = true) && config.wsHeaders.trim().startsWith("{")) {
            return generatePatchedCustomJson(config.wsHeaders, settings, forDelayTest, hasGeoIp, hasGeoSite)
        }

        val root = JSONObject()

        // 1. Log configuration
        root.put("log", JSONObject().apply {
            put("loglevel", if (forDelayTest) "none" else settings.logLevel.ifBlank { "warning" })
        })

        // 2. Stats & Policy (required for Libv2ray queryAllOutboundTrafficStats)
        if (!forDelayTest) {
            root.put("stats", JSONObject())
            root.put("policy", buildDefaultPolicy())
        }

        val effectiveBypassLan = settings.bypassLan && settings.routingMode != "GLOBAL_PROXY"
        val effectiveBypassIran = (settings.bypassIran || settings.routingMode == "BYPASS_IRAN_AND_LAN") &&
            settings.routingMode != "GLOBAL_PROXY"

        // 3. DNS configuration
        // For delay tests, always use reliable global public DNS (1.1.1.1 / 8.8.8.8) so domestic-only presets never break pings
        val serverHostClean = cleanHost(config.server)
        val validResolvedIps = preResolvedProxyIps
            .map { cleanHost(it) }
            .filter { isIpLiteral(it) }
            .distinct()
        val dns = JSONObject().apply {
            if (serverHostClean.isNotBlank() && !isIpLiteral(serverHostClean) && validResolvedIps.isNotEmpty()) {
                put("hosts", JSONObject().apply {
                    val primaryIp = validResolvedIps.firstOrNull { !it.contains(":") } ?: validResolvedIps.first()
                    put("full:$serverHostClean", primaryIp)
                })
            }
            val servers = JSONArray().apply {
                if (forDelayTest) {
                    // Use DoH + TCP DNS alongside UDP so ISP UDP-53 blocks never stall Real Delay probes
                    put("https://1.1.1.1/dns-query")
                    put("tcp://1.1.1.1")
                    put("tcp://8.8.8.8")
                    put("1.1.1.1")
                    put("localhost")
                } else {
                    if (settings.enableFakeDns) {
                        put("fakedns")
                    }
                    val dnsList = linkedSetOf<String>()
                    // Always place DoH + TCP DNS first so non-UDP-53 proxies (WS/gRPC/XHTTP/Mux/NAT) resolve domains instantly without 5s UDP stalls
                    dnsList.add("https://1.1.1.1/dns-query")
                    dnsList.add("tcp://1.1.1.1")
                    dnsList.add("tcp://8.8.8.8")
                    if (settings.primaryDns.isNotBlank()) dnsList.add(settings.primaryDns.trim())
                    if (settings.secondaryDns.isNotBlank()) dnsList.add(settings.secondaryDns.trim())
                    if ("1.1.1.1" !in dnsList && "8.8.8.8" !in dnsList) {
                        dnsList.add("1.1.1.1")
                    }
                    dnsList.forEach { put(it) }
                }
            }
            put("servers", servers)
            val resolvedDnsStrategy = when {
                settings.enableIpv6 && settings.dnsStrategy == "UseIPv4" -> "UseIP"
                settings.dnsStrategy in setOf("UseIPv4", "UseIP", "UseIPv6") -> settings.dnsStrategy
                settings.enableIpv6 -> "UseIP"
                else -> "UseIPv4"
            }
            put("queryStrategy", resolvedDnsStrategy)
        }
        root.put("dns", dns)

        if (settings.enableFakeDns && !forDelayTest) {
            root.put("fakedns", JSONArray().apply {
                put(JSONObject().apply {
                    put("ipPool", "198.18.0.0/15")
                    put("poolSize", 65535)
                })
            })
        }

        val needsPlainVlessBridge = needsPlainVlessLoopbackBridge(config)
        val resolvedBridgePort = when {
            !needsPlainVlessBridge -> 0
            plainVlessBridgePort in 1024..65535 -> plainVlessBridgePort
            !forDelayTest -> {
                val preferred = if (settings.localHttpPort in 1024..65520) settings.localHttpPort + 10 else 10819
                findAvailableLoopbackPort(preferred)
            }
            else -> 0
        }

        // 4. Inbounds (local SOCKS5 + HTTP for hev-socks5-tunnel + optional plain-VLESS bridge)
        if (!forDelayTest) {
            val inboundsArr = buildDefaultInbounds(settings)
            if (resolvedBridgePort > 0) {
                inboundsArr.put(JSONObject().apply {
                    put("tag", "vless-local-bridge")
                    put("port", resolvedBridgePort)
                    put("listen", "127.0.0.1")
                    put("protocol", "dokodemo-door")
                    put("settings", JSONObject().apply {
                        put("address", serverHostClean)
                        put("port", config.port)
                        put("network", "tcp")
                        put("followRedirect", false)
                    })
                })
            }
            root.put("inbounds", inboundsArr)
        }

        // 5. Outbounds
        val outbounds = JSONArray()
        val proto = config.protocol.lowercase()
        val extraMeta = parseExtraMeta(config.realitySettings)
        val hasWarp2 = proto == "wireguard" &&
            !forDelayTest &&
            !extraMeta["warp2_priv"].isNullOrBlank() &&
            !extraMeta["warp2_pub"].isNullOrBlank()
        val useGlobalWarpChain = !hasWarp2 &&
            !forDelayTest &&
            settings.chainOverWarp &&
            proto != "wireguard" &&
            settings.warpChainPrivateKey.isNotBlank() &&
            settings.warpChainPublicKey.isNotBlank()
        val hasWarpEntry = hasWarp2 || useGlobalWarpChain

        val secLower = config.tlsSettings.ifBlank { "none" }.lowercase()
        val useFragment = settings.enableFragment &&
            !hasWarpEntry &&
            proto in setOf("vless", "vmess", "trojan") &&
            secLower in setOf("tls", "reality") &&
            config.flow.isBlank()

        val proxyOutbound = buildOutbound(config, settings, useFragment, forDelayTest, resolvedBridgePort)
        if (hasWarpEntry) {
            val stream = proxyOutbound.optJSONObject("streamSettings") ?: JSONObject().also {
                proxyOutbound.put("streamSettings", it)
            }
            val sockopt = stream.optJSONObject("sockopt") ?: JSONObject().also {
                stream.put("sockopt", it)
            }
            sockopt.put("dialerProxy", "warp-entry")
            sockopt.put("tcpNoDelay", true)
            sockopt.put("tcpKeepAliveIdle", 30)
            sockopt.put("tcpKeepAliveInterval", 10)
        }
        outbounds.put(proxyOutbound)

        if (hasWarpEntry) {
            val w2HostRaw = if (hasWarp2) {
                extraMeta["warp2_ep"] ?: config.server
            } else {
                settings.warpChainEndpoint.ifBlank { "162.159.192.1" }
            }
            val w2Host = cleanHost(w2HostRaw)
            val w2Endpoint = if (w2Host.contains(":")) "[$w2Host]" else w2Host
            val w2Port = if (hasWarp2) {
                extraMeta["warp2_port"]?.toIntOrNull() ?: config.port
            } else {
                settings.warpChainPort.takeIf { it in 1..65535 } ?: 2408
            }
            val w2ReservedRaw = if (hasWarp2) extraMeta["warp2_res"] else settings.warpChainReserved
            val w2Reserved = w2ReservedRaw
                ?.split(",")
                ?.mapNotNull { it.trim().toIntOrNull() }
                ?.takeIf { it.isNotEmpty() }
            val w2Priv = if (hasWarp2) extraMeta["warp2_priv"].orEmpty() else settings.warpChainPrivateKey.trim()
            val w2Pub = if (hasWarp2) extraMeta["warp2_pub"].orEmpty() else settings.warpChainPublicKey.trim()
            val w2Addr = if (hasWarp2) {
                extraMeta["warp2_addr"]?.ifBlank { "172.16.0.2/32" } ?: "172.16.0.2/32"
            } else {
                settings.warpChainAddress.ifBlank { "172.16.0.2/32" }
            }

            val warpEntryOutbound = JSONObject().apply {
                put("tag", "warp-entry")
                put("protocol", "wireguard")
                put("settings", JSONObject().apply {
                    put("secretKey", w2Priv)
                    put("address", JSONArray().apply { put(w2Addr) })
                    put("peers", JSONArray().apply {
                        put(JSONObject().apply {
                            put("publicKey", w2Pub)
                            put("endpoint", "$w2Endpoint:$w2Port")
                            put("keepAlive", 25)
                        })
                    })
                    if (w2Reserved != null) {
                        put("reserved", JSONArray().apply { w2Reserved.forEach { put(it) } })
                    }
                    put("mtu", 1280)
                    put("workers", 4)
                    put("domainStrategy", if (settings.enableIpv6) "ForceIP" else "ForceIPv4")
                })
            }
            outbounds.put(warpEntryOutbound)
        }

        if (useFragment) {
            val fragmentOutbound = JSONObject().apply {
                put("tag", "fragment")
                put("protocol", "freedom")
                put("settings", JSONObject().apply {
                    put("domainStrategy", "AsIs")
                    put("fragment", JSONObject().apply {
                        val safePackets = settings.fragmentPackets.trim().let {
                            if (it.isBlank() || it.equals("tlshello", ignoreCase = true)) "1-3" else it
                        }
                        put("packets", safePackets)
                        put("length", settings.fragmentLength.ifBlank { "50-100" })
                        put("interval", settings.fragmentInterval.ifBlank { "10-20" })
                    })
                })
                put("streamSettings", JSONObject().apply {
                    put("sockopt", JSONObject().apply {
                        put("tcpNoDelay", true)
                    })
                })
            }
            outbounds.put(fragmentOutbound)
        }

        val directOutbound = JSONObject().apply {
            put("tag", "direct")
            put("protocol", "freedom")
            put("settings", JSONObject().apply {
                put(
                    "domainStrategy",
                    if (resolvedBridgePort > 0) {
                        if (settings.enableIpv6) "UseIP" else "UseIPv4"
                    } else {
                        "AsIs"
                    }
                )
            })
        }
        outbounds.put(directOutbound)

        val blockOutbound = JSONObject().apply {
            put("tag", "block")
            put("protocol", "blackhole")
            put("settings", JSONObject().apply {
                put("response", JSONObject().apply { put("type", "http") })
            })
        }
        outbounds.put(blockOutbound)

        if (!forDelayTest && settings.enableLocalDns) {
            outbounds.put(JSONObject().apply {
                put("tag", "dns-out")
                put("protocol", "dns")
            })
        }
        root.put("outbounds", outbounds)

        // 6. Routing rules
        val routing = JSONObject().apply {
            if (forDelayTest) {
                // Lean zero-dependency routing for instant Libv2ray.measureOutboundDelay
                put("domainStrategy", "AsIs")
                put("rules", JSONArray())
            } else {
                put("domainMatcher", settings.domainMatcher.ifBlank { "hybrid" })
                put("domainStrategy", settings.domainStrategy.ifBlank { "IPOnDemand" })
                val rules = JSONArray()

                if (resolvedBridgePort > 0) {
                    rules.put(JSONObject().apply {
                        put("type", "field")
                        put("inboundTag", JSONArray().apply { put("vless-local-bridge") })
                        put("outboundTag", "direct")
                    })
                }

                // Intercept TUN DNS queries through Xray's built-in dns-out
                if (settings.enableLocalDns) {
                    rules.put(JSONObject().apply {
                        put("type", "field")
                        put("inboundTag", JSONArray().apply { put("socks") })
                        put("port", "53")
                        put("outboundTag", "dns-out")
                    })
                }

                // User-defined custom Block rules
                appendRuleGroup(rules, "block", settings.customBlockRules, hasGeoIp, hasGeoSite)

                // Ad Blocker (uses geosite:category-ads-all if bundled, otherwise built-in domain rules)
                if (settings.blockAds) {
                    rules.put(JSONObject().apply {
                        put("type", "field")
                        put("outboundTag", "block")
                        put("domain", JSONArray().apply {
                            if (hasGeoSite) {
                                put("geosite:category-ads-all")
                            } else {
                                BUILTIN_AD_DOMAINS.forEach { put(it) }
                            }
                        })
                    })
                }

                // User-defined custom Proxy rules
                appendRuleGroup(rules, "proxy", settings.customProxyRules, hasGeoIp, hasGeoSite)

                // User-defined custom Direct rules
                appendRuleGroup(rules, "direct", settings.customDirectRules, hasGeoIp, hasGeoSite)

                // Private/LAN bypass using explicit RFC1918/reserved CIDRs (never crashes if geoip.dat absent)
                if (effectiveBypassLan) {
                    rules.put(JSONObject().apply {
                        put("type", "field")
                        put("outboundTag", "direct")
                        put("ip", JSONArray().apply {
                            PRIVATE_CIDRS.forEach { put(it) }
                        })
                    })
                }

                // Iran domestic traffic bypass
                if (effectiveBypassIran) {
                    rules.put(JSONObject().apply {
                        put("type", "field")
                        put("outboundTag", "direct")
                        put("domain", JSONArray().apply {
                            if (hasGeoSite) put("geosite:category-ir")
                            put("regexp:.*\\.ir$")
                        })
                    })
                    if (hasGeoIp) {
                        rules.put(JSONObject().apply {
                            put("type", "field")
                            put("outboundTag", "direct")
                            put("ip", JSONArray().apply {
                                put("geoip:ir")
                            })
                        })
                    }
                }

                if (!settings.forwardUdp) {
                    rules.put(JSONObject().apply {
                        put("type", "field")
                        put("outboundTag", "block")
                        put("network", "udp")
                    })
                } else if (settings.blockQuic) {
                    rules.put(JSONObject().apply {
                        put("type", "field")
                        put("outboundTag", "block")
                        put("network", "udp")
                        put("port", "443")
                    })
                }

                // Standard catch-all TCP & UDP traffic to primary proxy outbound
                rules.put(JSONObject().apply {
                    put("type", "field")
                    put("outboundTag", "proxy")
                    put("network", if (settings.forwardUdp) "tcp,udp" else "tcp")
                })

                put("rules", rules)
            }
        }
        root.put("routing", routing)

        return root.toString(2)
    }

    private fun generatePatchedCustomJson(
        rawJson: String,
        settings: VpnRoutingSettings,
        forDelayTest: Boolean,
        hasGeoIp: Boolean,
        hasGeoSite: Boolean
    ): String {
        return try {
            val root = JSONObject(rawJson)
            stripUnresolvableGeoRules(root, hasGeoIp, hasGeoSite)

            if (forDelayTest) {
                val removedInboundTags = mutableSetOf<String>()
                val inboundsArr = root.optJSONArray("inbounds")
                if (inboundsArr != null) {
                    for (i in 0 until inboundsArr.length()) {
                        inboundsArr.optJSONObject(i)?.optString("tag")?.takeIf { it.isNotBlank() }?.let {
                            removedInboundTags.add(it)
                        }
                    }
                }
                root.remove("inbounds")
                if (removedInboundTags.isNotEmpty()) {
                    val routingObj = root.optJSONObject("routing")
                    val rulesArr = routingObj?.optJSONArray("rules")
                    if (rulesArr != null) {
                        val kept = JSONArray()
                        for (i in 0 until rulesArr.length()) {
                            val rule = rulesArr.optJSONObject(i) ?: continue
                            val inboundTags = rule.optJSONArray("inboundTag")
                            if (inboundTags != null) {
                                val remainingTags = JSONArray()
                                for (j in 0 until inboundTags.length()) {
                                    val tag = inboundTags.optString(j)
                                    if (tag !in removedInboundTags) remainingTags.put(tag)
                                }
                                if (remainingTags.length() == 0) continue
                                rule.put("inboundTag", remainingTags)
                            }
                            kept.put(rule)
                        }
                        routingObj.put("rules", kept)
                    }
                }
                root.put("log", JSONObject().apply { put("loglevel", "none") })
            } else {
                if (!root.has("stats")) root.put("stats", JSONObject())
                if (!root.has("policy")) root.put("policy", buildDefaultPolicy())
                // Ensure local SOCKS/MIXED/HTTP inbounds match our TUN port and LAN sharing policy without port collision
                val listenHost = if (settings.allowLanConnection) "0.0.0.0" else "127.0.0.1"
                val inbounds = root.optJSONArray("inbounds")
                var hasMatchingPrimaryInbound = false
                if (inbounds != null) {
                    val sanitizedInbounds = JSONArray()
                    for (i in 0 until inbounds.length()) {
                        val ib = inbounds.optJSONObject(i) ?: continue
                        val proto = ib.optString("protocol").lowercase()
                        when (proto) {
                            "socks", "mixed" -> {
                                if (!hasMatchingPrimaryInbound) {
                                    ib.put("listen", listenHost)
                                    ib.put("port", settings.localSocksPort)
                                    hasMatchingPrimaryInbound = true
                                    sanitizedInbounds.put(ib)
                                }
                            }
                            "http" -> {
                                ib.put("listen", listenHost)
                                ib.put("port", settings.localHttpPort)
                                sanitizedInbounds.put(ib)
                            }
                            else -> sanitizedInbounds.put(ib)
                        }
                    }
                    root.put("inbounds", sanitizedInbounds)
                }
                if (!hasMatchingPrimaryInbound) {
                    val defaultInbounds = buildDefaultInbounds(settings)
                    val curInbounds = root.optJSONArray("inbounds")
                    if (curInbounds != null) {
                        for (i in 0 until curInbounds.length()) {
                            defaultInbounds.put(curInbounds.get(i))
                        }
                    }
                    root.put("inbounds", defaultInbounds)
                }
            }
            root.toString(2)
        } catch (_: Exception) {
            rawJson
        }
    }

    private fun stripUnresolvableGeoRules(root: JSONObject, hasGeoIp: Boolean, hasGeoSite: Boolean) {
        if (hasGeoIp && hasGeoSite) return
        val routing = root.optJSONObject("routing") ?: return
        val rules = routing.optJSONArray("rules") ?: return
        val cleanedRules = JSONArray()
        for (i in 0 until rules.length()) {
            val rule = rules.optJSONObject(i) ?: continue
            val ips = rule.optJSONArray("ip")
            if (ips != null && !hasGeoIp) {
                val filteredIps = JSONArray()
                for (j in 0 until ips.length()) {
                    val v = ips.optString(j)
                    if (v.equals("geoip:private", true)) {
                        PRIVATE_CIDRS.forEach { filteredIps.put(it) }
                    } else if (!v.startsWith("geoip:", true)) {
                        filteredIps.put(v)
                    }
                }
                if (filteredIps.length() > 0) rule.put("ip", filteredIps) else rule.remove("ip")
            }
            val domains = rule.optJSONArray("domain")
            if (domains != null && !hasGeoSite) {
                val filteredDomains = JSONArray()
                for (j in 0 until domains.length()) {
                    val v = domains.optString(j)
                    if (!v.startsWith("geosite:", true)) {
                        filteredDomains.put(v)
                    }
                }
                if (filteredDomains.length() > 0) rule.put("domain", filteredDomains) else rule.remove("domain")
            }
            val hasMatcher = rule.has("ip") || rule.has("domain") || rule.has("port") ||
                rule.has("network") || rule.has("inboundTag") || rule.has("protocol")
            if (hasMatcher) {
                cleanedRules.put(rule)
            }
        }
        routing.put("rules", cleanedRules)
    }

    private fun buildDefaultPolicy(): JSONObject {
        return JSONObject().apply {
            put("levels", JSONObject().apply {
                put("8", JSONObject().apply {
                    put("connIdle", 300)
                    put("downlinkOnly", 1)
                    put("handshake", 4)
                    put("uplinkOnly", 1)
                })
            })
            put("system", JSONObject().apply {
                put("statsOutboundDownlink", true)
                put("statsOutboundUplink", true)
            })
        }
    }

    private fun buildDefaultInbounds(settings: VpnRoutingSettings): JSONArray {
        val listenHost = if (settings.allowLanConnection) "0.0.0.0" else "127.0.0.1"
        return JSONArray().apply {
            put(JSONObject().apply {
                put("tag", "socks")
                put("port", settings.localSocksPort)
                put("listen", listenHost)
                put("protocol", "socks")
                put("settings", JSONObject().apply {
                    put("auth", "noauth")
                    // Always keep local SOCKS5 UDP enabled so TUN DNS queries (port 53 -> dns-out) succeed
                    put("udp", true)
                    put("userLevel", 8)
                })
                put("sniffing", JSONObject().apply {
                    put("enabled", settings.enableSniffing || settings.enableFakeDns)
                    put("destOverride", JSONArray().apply {
                        put("http")
                        put("tls")
                        put("quic")
                        if (settings.enableFakeDns) {
                            put("fakedns")
                        }
                    })
                    put("routeOnly", settings.sniffingRouteOnly)
                })
            })
            put(JSONObject().apply {
                put("tag", "http")
                put("port", settings.localHttpPort)
                put("listen", listenHost)
                put("protocol", "http")
                put("settings", JSONObject().apply {
                    put("userLevel", 8)
                })
            })
        }
    }

    private fun appendRuleGroup(
        rules: JSONArray,
        outboundTag: String,
        rawEntries: String,
        hasGeoIp: Boolean,
        hasGeoSite: Boolean
    ) {
        if (rawEntries.isBlank()) return
        val tokens = rawEntries
            .split(",", "\n", ";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return

        val domains = JSONArray()
        val ips = JSONArray()
        val ipPattern = Regex("^(\\d{1,3}\\.){3}\\d{1,3}(/\\d{1,2})?$")

        tokens.forEach { token ->
            when {
                token.equals("geoip:private", ignoreCase = true) -> {
                    PRIVATE_CIDRS.forEach { ips.put(it) }
                }
                token.startsWith("geoip:", ignoreCase = true) -> {
                    if (hasGeoIp) ips.put(token)
                }
                token.startsWith("geosite:", ignoreCase = true) -> {
                    if (hasGeoSite) domains.put(token)
                }
                ipPattern.matches(token) ||
                    (token.contains(":") &&
                        !token.startsWith("domain:", true) &&
                        !token.startsWith("full:", true) &&
                        !token.startsWith("regexp:", true) &&
                        !token.startsWith("keyword:", true)) -> ips.put(token)
                else -> domains.put(token)
            }
        }

        if (domains.length() > 0) {
            rules.put(JSONObject().apply {
                put("type", "field")
                put("outboundTag", outboundTag)
                put("domain", domains)
            })
        }
        if (ips.length() > 0) {
            rules.put(JSONObject().apply {
                put("type", "field")
                put("outboundTag", outboundTag)
                put("ip", ips)
            })
        }
    }

    private fun cleanHost(host: String): String =
        host.trim().removePrefix("[").removeSuffix("]")

    private fun buildOutbound(
        config: ServerConfig,
        settings: VpnRoutingSettings,
        useFragment: Boolean,
        forDelayTest: Boolean,
        plainVlessBridgePort: Int = 0
    ): JSONObject {
        val outbound = JSONObject()
        outbound.put("tag", "proxy")
        val proto = config.protocol.lowercase()
        val meta = parseExtraMeta(config.realitySettings)
        val serverHost = cleanHost(config.server)

        when (proto) {
            "vless" -> {
                outbound.put("protocol", "vless")
                val targetAddress = if (plainVlessBridgePort > 0) "127.0.0.1" else serverHost
                val targetPort = if (plainVlessBridgePort > 0) plainVlessBridgePort else config.port
                val vnext = JSONArray().apply {
                    put(JSONObject().apply {
                        put("address", targetAddress)
                        put("port", targetPort)
                        put("users", JSONArray().apply {
                            put(JSONObject().apply {
                                put("id", config.passwordOrUuid.trim())
                                val vlessEncryption = config.securityMethod.trim().takeIf {
                                    it.isNotBlank() && !it.equals("auto", ignoreCase = true)
                                } ?: "none"
                                put("encryption", vlessEncryption)
                                put("level", 8)
                                if (config.flow.isNotBlank()) {
                                    put("flow", config.flow.trim())
                                }
                            })
                        })
                    })
                }
                outbound.put("settings", JSONObject().apply { put("vnext", vnext) })
                outbound.put("streamSettings", buildStreamSettings(config, settings, useFragment, forDelayTest))
            }

            "vmess" -> {
                outbound.put("protocol", "vmess")
                val vnext = JSONArray().apply {
                    put(JSONObject().apply {
                        put("address", serverHost)
                        put("port", config.port)
                        put("users", JSONArray().apply {
                            put(JSONObject().apply {
                                put("id", config.passwordOrUuid.trim())
                                put("alterId", config.alterId)
                                put("level", 8)
                                put("security", config.securityMethod.ifBlank { "auto" })
                            })
                        })
                    })
                }
                outbound.put("settings", JSONObject().apply { put("vnext", vnext) })
                outbound.put("streamSettings", buildStreamSettings(config, settings, useFragment, forDelayTest))
            }

            "trojan" -> {
                outbound.put("protocol", "trojan")
                val servers = JSONArray().apply {
                    put(JSONObject().apply {
                        put("address", serverHost)
                        put("port", config.port)
                        put("password", config.passwordOrUuid)
                        put("level", 8)
                    })
                }
                outbound.put("settings", JSONObject().apply { put("servers", servers) })
                outbound.put("streamSettings", buildStreamSettings(config, settings, useFragment, forDelayTest))
            }

            "hysteria2", "hysteria" -> {
                outbound.put("protocol", "hysteria")
                outbound.put("settings", JSONObject().apply {
                    put("version", 2)
                    put("address", serverHost)
                    put("port", config.port)
                })
                val stream = JSONObject().apply {
                    put("network", "hysteria")
                    put("security", "tls")
                    put("hysteriaSettings", JSONObject().apply {
                        put("version", 2)
                        put("auth", config.passwordOrUuid)
                    })
                    val allowInsecure = settings.allowInsecureGlobal ||
                        meta["allowinsecure"] == "1" ||
                        meta["allowinsecure"] == "true"
                    val alpnList = meta["alpn"]?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
                        ?.ifEmpty { listOf("h3") } ?: listOf("h3")
                    put("tlsSettings", JSONObject().apply {
                        put("allowInsecure", allowInsecure)
                        if (config.sni.isNotBlank()) put("serverName", config.sni)
                        put("alpn", JSONArray().apply { alpnList.forEach { put(it) } })
                        meta["fp"]?.takeIf { it.isNotBlank() }?.let { put("fingerprint", it) }
                        meta["pinsha256"]?.takeIf { it.isNotBlank() }?.let { put("pinnedPeerCertificateSha256", it) }
                    })

                    val udpMasks = JSONArray()
                    if (config.wsHeaders.isNotBlank() && !config.networkType.equals("none", true)) {
                        udpMasks.put(JSONObject().apply {
                            put("type", "salamander")
                            put("settings", JSONObject().apply {
                                put("password", config.wsHeaders)
                            })
                        })
                    }
                    if (config.wsPath.isNotBlank() && config.wsPath != "/") {
                        udpMasks.put(JSONObject().apply {
                            put("type", "udphop")
                            put("settings", JSONObject().apply {
                                put("mode", "intervallocal,intervalremote")
                                put("interval", "30")
                                put("remotePorts", config.wsPath)
                            })
                        })
                    }
                    if (udpMasks.length() > 0) {
                        put("finalmask", JSONObject().apply {
                            put("udp", udpMasks)
                        })
                    }
                }
                outbound.put("streamSettings", stream)
            }

            "shadowsocks" -> {
                outbound.put("protocol", "shadowsocks")
                val servers = JSONArray().apply {
                    put(JSONObject().apply {
                        put("address", serverHost)
                        put("port", config.port)
                        put("method", config.securityMethod.ifBlank { "aes-256-gcm" })
                        put("password", config.passwordOrUuid)
                        put("level", 8)
                        put("ota", false)
                    })
                }
                outbound.put("settings", JSONObject().apply { put("servers", servers) })
                outbound.put("streamSettings", buildStreamSettings(config, settings, useFragment, forDelayTest))
            }

            "socks" -> {
                outbound.put("protocol", "socks")
                val servers = JSONArray().apply {
                    put(JSONObject().apply {
                        put("address", serverHost)
                        put("port", config.port)
                        if (config.passwordOrUuid.isNotEmpty()) {
                            val authParts = config.passwordOrUuid.split(":", limit = 2)
                            put("users", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("user", authParts[0])
                                    put("pass", authParts.getOrElse(1) { "" })
                                    put("level", 8)
                                })
                            })
                        }
                    })
                }
                outbound.put("settings", JSONObject().apply { put("servers", servers) })
            }

            "wireguard" -> {
                outbound.put("protocol", "wireguard")
                val mtu = meta["mtu"]?.toIntOrNull() ?: 1420
                val psk = meta["psk"].orEmpty()
                val reservedArr = meta["reserved"]
                    ?.split(",")
                    ?.mapNotNull { it.trim().toIntOrNull() }
                    ?.takeIf { it.isNotEmpty() }
                val endpointHost = if (serverHost.contains(":")) "[$serverHost]" else serverHost

                outbound.put("settings", JSONObject().apply {
                    put("secretKey", config.passwordOrUuid.trim())
                    put("address", JSONArray().apply {
                        val addresses = config.wsPath.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        if (addresses.isEmpty()) put("172.16.0.2/32") else addresses.forEach { put(it) }
                    })
                    put("peers", JSONArray().apply {
                        put(JSONObject().apply {
                            put("publicKey", config.publicKey.trim())
                            if (psk.isNotBlank()) put("preSharedKey", psk)
                            put("endpoint", "$endpointHost:${config.port}")
                            put("keepAlive", 25)
                        })
                    })
                    if (reservedArr != null) {
                        put("reserved", JSONArray().apply { reservedArr.forEach { put(it) } })
                    }
                    put("mtu", mtu)
                    put("workers", 4)
                    put("domainStrategy", if (settings.enableIpv6) "ForceIP" else "ForceIPv4")
                })
            }

            else -> { // HTTP
                outbound.put("protocol", "http")
                val servers = JSONArray().apply {
                    put(JSONObject().apply {
                        put("address", serverHost)
                        put("port", config.port)
                        if (config.passwordOrUuid.contains(":")) {
                            val parts = config.passwordOrUuid.split(":", limit = 2)
                            put("users", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("user", parts[0])
                                    put("pass", parts.getOrElse(1) { "" })
                                })
                            })
                        }
                    })
                }
                outbound.put("settings", JSONObject().apply { put("servers", servers) })
            }
        }

        val transportLower = config.transport.lowercase()
        val muxSupported = !forDelayTest &&
            settings.enableMux &&
            config.flow.isBlank() &&
            proto !in setOf("shadowsocks", "socks", "http", "trojan", "wireguard", "hysteria", "hysteria2") &&
            transportLower !in setOf("xhttp", "splithttp")

        if (muxSupported) {
            outbound.put("mux", JSONObject().apply {
                put("enabled", true)
                put("concurrency", settings.muxConcurrency.coerceIn(1, 1024))
                put("xudpConcurrency", settings.muxXudpConcurrency.coerceIn(1, 1024))
                put("xudpProxyUDP443", "reject")
            })
        }

        return outbound
    }

    private fun parseExtraMeta(metaStr: String): Map<String, String> = ConfigParser.parseExtraMetaMap(metaStr)

    private fun buildStreamSettings(
        config: ServerConfig,
        settings: VpnRoutingSettings,
        useFragment: Boolean,
        forDelayTest: Boolean
    ): JSONObject {
        val stream = JSONObject()
        val meta = parseExtraMeta(config.realitySettings)
        val rawTransport = config.transport.ifBlank { "tcp" }.lowercase()
        val network = when (rawTransport) {
            "websocket" -> "ws"
            "raw" -> "tcp"
            else -> rawTransport
        }
        stream.put("network", network)

        val sec = config.tlsSettings.ifBlank { "none" }.lowercase()
        val fingerprint = settings.globalFingerprint.trim().ifBlank {
            meta["fp"]?.ifBlank { "chrome" } ?: "chrome"
        }
        val allowInsecure = settings.allowInsecureGlobal ||
            meta["allowinsecure"] == "1" ||
            meta["allowinsecure"] == "true"
        val alpnList = meta["alpn"]?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        val hostHeader = config.wsHeaders.ifBlank { config.sni }.ifBlank {
            if (needsPlainVlessLoopbackBridge(config)) cleanHost(config.server) else ""
        }

        when (sec) {
            "tls" -> {
                stream.put("security", "tls")
                stream.put("tlsSettings", JSONObject().apply {
                    put("allowInsecure", allowInsecure)
                    val sniHost = config.sni.ifBlank { hostHeader }
                    if (sniHost.isNotBlank()) {
                        put("serverName", sniHost)
                    }
                    put("fingerprint", fingerprint)
                    if (alpnList.isNotEmpty()) {
                        put("alpn", JSONArray().apply { alpnList.forEach { put(it) } })
                    }
                    meta["cs"]?.takeIf { it.isNotBlank() }?.let {
                        put("cipherSuites", it)
                    }
                })
            }

            "reality" -> {
                stream.put("security", "reality")
                stream.put("realitySettings", JSONObject().apply {
                    put("show", false)
                    if (config.sni.isNotBlank()) {
                        put("serverName", config.sni)
                    }
                    if (config.publicKey.isNotBlank()) {
                        put("publicKey", config.publicKey)
                    }
                    if (config.shortId.isNotBlank()) {
                        put("shortId", config.shortId)
                    }
                    put("fingerprint", fingerprint)
                    val spiderX = meta["spx"] ?: ""
                    if (spiderX.isNotBlank()) {
                        put("spiderX", spiderX)
                    }
                    meta["pqv"]?.takeIf { it.isNotBlank() }?.let {
                        put("mldsa65Verify", it)
                    }
                })
            }

            else -> {
                stream.put("security", "none")
            }
        }

        when (network) {
            "ws" -> {
                stream.put("wsSettings", JSONObject().apply {
                    put("path", config.wsPath.ifBlank { "/" })
                    if (hostHeader.isNotBlank()) {
                        put("headers", JSONObject().apply {
                            put("Host", hostHeader)
                        })
                    }
                })
            }

            "httpupgrade" -> {
                stream.put("httpupgradeSettings", JSONObject().apply {
                    put("path", config.wsPath.ifBlank { "/" })
                    if (hostHeader.isNotBlank()) {
                        put("host", hostHeader)
                    }
                })
            }

            "splithttp", "xhttp" -> {
                stream.put("xhttpSettings", JSONObject().apply {
                    put("path", config.wsPath.ifBlank { "/" })
                    if (hostHeader.isNotBlank()) {
                        put("host", hostHeader)
                    }
                })
            }

            "h2", "http" -> {
                stream.put("network", "h2")
                stream.put("httpSettings", JSONObject().apply {
                    put("path", config.wsPath.ifBlank { "/" })
                    if (hostHeader.isNotBlank()) {
                        put("host", JSONArray().apply {
                            hostHeader.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { put(it) }
                        })
                    }
                })
            }

            "grpc" -> {
                stream.put("grpcSettings", JSONObject().apply {
                    val serviceName = config.grpcServiceName.ifBlank { config.wsPath.removePrefix("/") }
                    if (serviceName.isNotBlank()) {
                        put("serviceName", serviceName)
                    }
                    if (config.wsHeaders.isNotBlank()) {
                        put("authority", config.wsHeaders)
                    }
                    put("multiMode", config.networkType.equals("multi", ignoreCase = true))
                })
            }

            "tcp" -> {
                if (config.networkType.equals("http", ignoreCase = true)) {
                    stream.put("tcpSettings", JSONObject().apply {
                        put("header", JSONObject().apply {
                            put("type", "http")
                            put("request", JSONObject().apply {
                                put("path", JSONArray().apply { put(config.wsPath.ifBlank { "/" }) })
                                if (hostHeader.isNotBlank()) {
                                    put("headers", JSONObject().apply {
                                        put("Host", JSONArray().apply { put(hostHeader) })
                                    })
                                }
                            })
                        })
                    })
                } else {
                    stream.put("tcpSettings", JSONObject().apply {
                        put("header", JSONObject().apply { put("type", "none") })
                    })
                }
            }
        }

        val hasPerConfigFinalmask = meta["fmb64"]?.let { encodedFm ->
            val decoded = ExclusiveSubscriptions.decodeFinalmaskBase64(encodedFm)
            if (!decoded.isNullOrBlank() && decoded.trim().startsWith("{")) {
                runCatching {
                    stream.put("finalmask", JSONObject(decoded))
                    true
                }.getOrDefault(false)
            } else {
                false
            }
        } ?: false

        if (useFragment && !hasPerConfigFinalmask) {
            stream.put("sockopt", JSONObject().apply {
                put("dialerProxy", "fragment")
                put("tcpNoDelay", true)
                put("tcpKeepAliveIdle", 30)
                put("tcpKeepAliveInterval", 10)
            })
        } else {
            stream.put("sockopt", JSONObject().apply {
                put("tcpNoDelay", true)
                put("tcpKeepAliveIdle", 30)
                put("tcpKeepAliveInterval", 10)
            })
        }

        return stream
    }
}
