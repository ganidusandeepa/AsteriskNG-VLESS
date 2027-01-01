# AsteriskNG VLESS (`arm64-v8a`)

Root-first VLESS Android client based on AsteriskNG (**full source code on the [`main`](../../tree/main) branch**), featuring:
- **Material 3 Expressive Dark UI (Stitch `8608726843549178542`)**
  - Tonal dark surfaces (`#0C0E10` → `#111416` → `#171A1D` → `#1C2023` → `#22262A`), sage-emerald `#AAD0AB` / `#395A3D` primary, slate `#B9C8DE` / `#2E3C4E` secondary, amber `#FFB148`, coral `#FF716A`
  - Custom `VlessM3Switch` & updated `AppleCapsuleSwitch` with dark forest thumbs + checkmarks, sage gradient `ThroughputSparkline`, sage-tinted active carrier presets (`Hutch LK`), and slate segmented controls while keeping `0 FPS` idle connected state
- **Keep-Alive Mobile Data Auto-Stop / Auto-Start**
  - **Auto-Stop on Mobile Data Off:** stops keep-alive automatically (2s debounce for tower/SIM handoffs) when mobile data disconnects
  - **Auto-Start on Mobile Data On:** starts keep-alive automatically when mobile data connects (both toggles available in **Keep-Alive Sheet** and **Settings → Mobile Keep-Alive**)
- **11 New Root & Non-Root Enhancements**
  - **Connected Hotspot / USB Clients & Tether Traffic (`RootTetherInspector`):** on-demand Refresh under **Settings → VPN Sharing** reads `/proc/net/arp`, `dnsmasq.leases`, and `/proc/net/dev` (zero polling)
  - **Per-Network Auto-Profiles (`NetworkAutoProfile`):** event-driven `ConnectivityManager.NetworkCallback` pauses on trusted Wi-Fi (optional SSID filter) and resumes on mobile data
  - **Root Kill Switch (`RootKillSwitch`):** strictly ROOT-only reversible `iptables`/`ip6tables` chain `ASTERISK_KS` blocking cellular leaks while allowing `lo`, `tun+`, `asterisk0`, mark `0x20000`, own UID, private CIDRs, and DHCP
  - **Root Boot Auto-Start & Quick Settings Tile Sync:** toggles `RootBootScriptUseCase` and broadcasts `QuickSettingsTileRefreshReceiver` directly from **Settings → Automation, Kill Switch & Failover**
  - **Dual-SIM / Active Cellular Interface Picker:** picks `Auto` or an active cellular interface (`rmnet*`/`ccmni*`) passed as `preferred_iface=` to the rebuilt Rust keep-alive daemon
  - **Auto-Failover / Smart Node Selector (`AutoFailoverHelper`):** ranks working nodes by latency, auto-selects fastest on `Test All` in **Nodes**, and retries the fastest fallback node on connect failure
  - **Backup & Restore (JSON):** wired directly to `AppBackupUseCase` and `SettingsRestoreConfirmDialog` in **Settings → Backup & Restore**
  - **Share / Export VLESS URI & QR Code:** pure-AMOLED QR modal next to Edit/Delete in **Nodes** with `generateQrCodeImageBitmap()`, Copy URI, and Android Share sheet
  - **Non-Root Auto-Fallback Prompt:** banner on **Home** when Root mode is selected without root, offering 1-tap `Use VPN Mode`
  - **Monthly Data Limit Alerts (`MonthlyDataCapAlert`):** clickable `Cap` badge (`Off`/`10`/`25`/`50`/`100`/`200 GB`) + progress bar on **Monthly Data Usage** card with one-shot `80%`/`100%` notifications
  - **Non-Root / Local Proxy Share Card:** card on **Home** showing LAN/Hotspot `IP:Port`, username, show/hide password, Copy buttons, and loopback-only safety warning when unprotected
- **Security Hardening, Keep-Alive Backoff, VPN DNS Fix, Usage Fallback & Root Hotspot/USB VPN Sharing**
  - **Random Local Proxy Password (`LocalProxyCredentials`):** fresh installs auto-generate a 20-char unambiguous password, and `localProxyListenAllInterfaces` requires credentials before binding off loopback
  - **Certificate Trust Confirmation (`TrustCertificateDialog`):** shows the full SHA-256 fingerprint before pinning, warns if it differs from a saved pin, and skips pinning when Android already trusts the certificate
  - **Subscription Deep-Link Confirmation (`MainActivity`):** prompts with the subscription name and URL before saving/fetching links opened from web pages
  - **Keep-Alive Backoff & Low-Power Defaults:** universal 5-minute (`300s`) screen-off interval, exponential failure backoff (`nextKeepAliveDelaySeconds`), `hasRecentMobileTraffic()`, **Low Power** preset, and lighter defaults (`60s` / `1 KB` `PingOnly`)
  - **Non-Root VPN DNS Fix (`VpnDefaults` / `XrayDnsConfig`):** uses in-tunnel DNS `172.19.0.2` (with `8.8.8.8` upstream fallback) so Android stops upgrading lookups to blocked DoQ/UDP-443
  - **Android 12+ `TrafficStats` Fallback & Source Tracking:** `MonthlyDataUsageStore` falls back to per-interface `TrafficStats` when `/proc/net/dev` is restricted and resets its baseline if the counter source changes (no fake spikes)
  - **Root VPN Sharing (Hotspot & USB):** dedicated **VPN Sharing (Root Hotspot & USB)** section in Settings backed by `asteriskd`'s `hotspotInterfaces` (`Wi-Fi Hotspot`, `USB Tethering`, `Bluetooth Tethering`, `Ethernet Sharing`)
- **Xray-core Low-Heat / Full-Speed Config Optimization** — `Full-Speed Direct Preset` now disables per-connection HTTP/TLS/QUIC `sniffing` on global routing, enables `serveStale` DNS, and disables redundant `parallelQuery` DNS alongside `Mux` off, `accessLog` off, `stats` API off, and `coreLogLevel = 4`; added a manual **Packet Sniffing** toggle under **Power & Throughput** (`AndroidLibXrayLite` `v26.12.25` & `hev-socks5-tunnel` `2.21.0` confirmed latest upstream)
- **App-Level Heat Fixes (0 FPS Idle + Reduced Wakeups)**
  - Stopped 3 continuous 120Hz idle animations: Hero Lottie orb now plays only while connecting (`0 FPS` idle when connected), Keep-Alive card Lottie replaced with a static icon, and Routing `Kernel Packet Topology` flow is static while resting
  - Isolated the 1-second session timer into `SessionTimerText` so it no longer recomposes the entire Home screen every second
  - Removed the 10s `SharedPreferences` write loop in `MonthlyDataUsageCard` (now samples once on `ON_START`, connect/disconnect, and manual Refresh) and slowed `ThroughputSparkline` polling from `1.5s` → `3s` with no root-shell spawning in the loop
  - Removed the `RootThermalSaver` kernel sysctl module (only fixes real heat inside AsteriskNG itself)
- **Config Delete, TLS Cert Pin Fetcher, Monthly Data Usage & NetMerge Coexistence**
  - **Config Delete:** Delete icon + AMOLED confirmation dialog in **Nodes** (`deleteServer()` disconnects cleanly first if removing the active running profile)
  - **Fetch Certificate Fingerprint (`pcs` SHA-256):** one-tap **Fetch Cert Pin (SHA-256)** in both the **Import VLESS URI** sheet and full TLS node editor (`TlsCertFingerprintFetcher`), automatically updating `&pcs=<sha256>` and stripping legacy `allowInsecure` flags
  - **Monthly Data Usage Card (Home):** persistent whole-month physical WAN `RX + TX` card (`MonthlyDataUsageStore`, excludes `tun*`/`v4-*`/`lo`/`wg*`/`ims`, reboot-safe monotonic deltas, month rollover, Mobile vs Wi-Fi hairline bar, `Reset` / refresh, zero background polling)
  - **NetMerge FOSS Coexistence (`org.netmerge.android`):** detects `org.netmerge.android` and automatically bypasses its UID alongside `tun+` ignore and `SO_MARK=0x20000` so NetMerge Wi-Fi + Cellular bonding works cleanly with AsteriskNG Root mode
- **Ultra-Low-Battery Rust Daemon Optimizations (`libasterisk_keepalive.so`)** — `/proc/net/dev` active-traffic skip (skips periodic pulses when physical cellular `rmnet*`/`ccmni*` already moved `>= 8 KB`), zero-wakeup Wi-Fi / no-cellular standby via Linux `NETLINK_ROUTE` (`RTMGRP_LINK | RTMGRP_IPV4_IFADDR | RTMGRP_IPV6_IFADDR` with `poll(..., -1)`), and HTTP/TLS persistent socket reuse (`ReusablePulseClient`) during short intervals (`<= 60s`) with bounded `Content-Length`/chunked framing and redundant `status.json` flash-write suppression
- **Hutch LK HTTP 403 Fix** — omits `Range`, `?r=<nonce>`, and foreign `Referer` headers on Hutch/Custom targets, adds `Accept-Language` + `Sec-Fetch-*` headers, retries once cleanly on `403`, and treats WAF `403`/`405` on Custom endpoints as live bearer checks so keep-alive stops failing or hammering the WAF
- **GeoIP & Rule Resources Fix + Pure AMOLED Redesign** — verified jsDelivr CDN mirror fallback (`cdn.jsdelivr.net` / `testingcf.jsdelivr.net` / `fastly.jsdelivr.net`), proxy-to-direct fallback on HTTP `403`/`408`/`429`/`5xx` and IO errors, `Accept-Encoding: identity`, `.dat` HTML error-page rejection, resilient batch updates, live per-file progress bars + inline error text, and a redesigned pure-AMOLED `Geo & Rules` screen
- **VPN Exit IP Card** — new pure-AMOLED card on Home below the Hero card performing a single lookup on connect (or manual refresh, zero background polling) strictly via the local SOCKS5 tunnel proxy when available, with location/ISP, `TUNNEL` badge, copy, and hide/show toggle
- **Zero-Wakeup Rust Keep-Alive + 5-Min Hutch LK Screen-Off Backoff** — replaced 500 ms config polling with `inotify` + `poll` + signal self-pipe (`0` periodic wakeups), added 5-minute (`300s`) screen-off cadence specifically for Hutch LK (`oneapp.hutch.lk` / `*.hutch.lk`, guarded to Custom mode), and paused UI polling/sparkline timers when backgrounded
- **Opt-In Reversible Root Low-Latency TCP Tuner (`RootLowLatencyTuner`)** — Settings → Power & Throughput → **Low-Latency TCP (BBR)**: strictly ROOT-only allowlisted sysctl tuning (`bbr`, `fq`, `tcp_slow_start_after_idle=0`, `tcp_fastopen=3`, `tcp_mtu_probing=1`, `tcp_notsent_lowat=131072`, 16 MB buffers, SACK/window scaling/timestamps) with backup & restore in `filesDir/root_tcp_orig.kv`
- **Physical WAN Throughput Fix (`PhysicalThroughputSampler`)** — replaced `TrafficStats.getTotalRxBytes()` (which double/triple-counts `rmnet_data0` + `tun0` + `v4-rmnet*`) with physical WAN interface sampling from `/proc/net/dev` (or `TrafficStats.getMobileRxBytes()` on cellular VPN), refusing to show fake doubled speeds under Wi-Fi VPNs
- **Re-Malwack / Hosts-Block DNS Bypass (`libasterisk_keepalive.so`)** — filters `/system/etc/hosts` sinkhole IPs (`0.0.0.0`, `127.0.0.1`, `::`, `::1`, IPv4-mapped), automatically resolves via direct RFC 1035 UDP/53 (Android cellular `LinkProperties.dnsServers` first, then `1.1.1.1` / `8.8.8.8` / `9.9.9.9` bound via `SO_BINDTODEVICE` + `SO_MARK=0x20000`), and falls back to literal-IP DoH (`1.1.1.1` / `8.8.8.8`) if UDP/53 is blocked
- **Hutch LK Keep-Alive Preset** — one-tap carrier preset (`https://oneapp.hutch.lk/`, `5s` screen-on / `5m` screen-off, `1 KB`, `Mobile Data Only`) added to **Mobile Keep-Alive → Carrier Presets**
- **Full UI / Button Audit Fixes** — guarded dock drag zero-width `NaN` edge case, moved Keep-Alive config writes off the main thread with `@Synchronized` tmp-file safety, made the **Import VLESS URI** sheet scrollable, added empty-search feedback and atomic `toggleAppSplitKey()` in **Routing**
- **Surfshark / Normal VPN Chaining Fix (`RootVpnProtectMark`)** — injects Android's `PROTECTED_FROM_VPN` mark (`0x20000` / `131072`) onto root-mode Xray outbound sockets when `Normal VPN Coexistence` is ON so Xray's upstream VLESS connection never loops back into `tun0`
- **Rust Keep-Alive Timeout Fix (`libasterisk_keepalive.so`)** — filters out `fe80::` link-local/IMS interfaces, ranks cellular candidates via `/proc/net/route` + `v4-rmnet*` (464XLAT), sets `SO_MARK = 0x20000`, tries multiple IPv4/IPv6 addresses and cellular interfaces with unbound default fallback, and falls back from HTTPS to HTTP on Ookla TLS failures
- **Verified Crash Fixes (from real S20 AndroidRuntime log)**
  - Fixed `OneShotRimSweep` **Connect** crash (`IllegalArgumentException: attempting to set a color uniform using the non-color specific APIs: uAccent`) by switching `uAccent`/`uSecondary` to `uniform float4` + `setFloatUniform(r, g, b, a)`
  - Fixed **Keep-Alive** startup/toggle crash (`ExceptionInInitializerError` → ICU4C `PatternSyntaxException: \{[^{}]*}` in `KeepAliveConfig.kt`) by escaping `\{[^{}]*\}` (verified absent in release DEX)
  - Hardened `LensRefractionAgsl` & `OneShotRimSweep` shaders, `RustKeepAliveDaemon`, `MobileKeepAliveController`, `AnimatedVisibility` `selectedServer`, and async button handlers
- **VLESS Importer Auto-Conversion** — automatically strips legacy `insecure=1` / `allowInsecure=1` flags and infers `verifyPeerCertByName` (`vcn=<host>`) when `sni` differs from the server/WS host (preserving any explicit `pcs` pin)
- **Pure AMOLED `#000000` / `#FFFFFF` Stitch UI** — zero navy/blue tints or radial glow blobs; vivid colors (`#22C55E`, `#F59E0B`, `#EF4444`) strictly for semantic live status
- **Draggable Liquid Glass Dock + Optical Refraction Lens** — horizontal drag-to-scrub with rubber-band edges, slot haptic ticks, droplet velocity stretch, and hardened API 33+ AGSL refraction shader (`0 FPS` idle, Battery Saver safe)
- **Live Stitch Vector Telemetry & Lottie Animations** — physical WAN RX throughput sparkline, 14-sample Keep-Alive stability bars + `% LOSS`, 4-bar node signal strength indicators, static low-power `Kernel Packet Topology`, and monochrome Lottie animations
- **Rust Keep-Alive Root Daemon (`libasterisk_keepalive.so`)** — `SO_BINDTODEVICE` on cellular, `rustls` + `ring`, Ookla/Fast.com live discovery, HTTP/HTTPS `Range` GET bursts, automatic fallback to hardened foreground service on unrooted phones
- **R8-minified, resource-shrunk `arm64-v8a` release build** (signed with debug keystore for direct Android install)

## Download & Install
- **APK:** [`AsteriskNG-arm64-v8a-release.apk`](./AsteriskNG-arm64-v8a-release.apk) (`arm64-v8a` only, `24.89 MiB` / `26,095,886` bytes)
- **SHA-256:** `6fa446336f1277f817f32fd4e8d6244ddc5863a8df4fa836627c234046da1876`
- **Source Code:** [`main` branch](../../tree/main)
- **Tests / Lint:** 17/17 Rust tests, 71/71 Android unit tests (18 suites), 0 lint errors (16 warnings, 1 note)

> **Note on TLS / `allowInsecure`:** Bundled Xray-core v26.12.25 permanently removed `"allowInsecure": true`. Legacy `insecure=1` / `allowInsecure=1` VLESS links now auto-convert on import using `verifyPeerCertByName` (`vcn`) when `sni != host`; if a server uses a **self-signed** certificate, add `&pcs=<SHA256_HEX>` for certificate pinning.
