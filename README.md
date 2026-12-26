# AsteriskNG VLESS (`arm64-v8a`)

Root-first VLESS Android client based on AsteriskNG (**full source code on the [`main`](../../tree/main) branch**), featuring:
- **Zero-Wakeup Rust Keep-Alive + 5-Min Hutch LK Screen-Off Backoff** — replaced 500 ms config polling with `inotify` + `poll` + signal self-pipe (`0` periodic wakeups), added 5-minute (`300s`) screen-off cadence specifically for Hutch LK (`oneapp.hutch.lk` / `*.hutch.lk`, guarded to Custom mode), and paused UI polling/sparkline timers when backgrounded
- **Opt-In Reversible Root Low-Latency TCP Tuner (`RootLowLatencyTuner`)** — Settings → Power & Throughput → **Low-Latency TCP (BBR)**: strictly ROOT-only allowlisted sysctl tuning (`bbr`, `fq`, `tcp_slow_start_after_idle=0`, `tcp_fastopen=3`, `tcp_mtu_probing=1`, `tcp_notsent_lowat=131072`, 16 MB buffers, SACK/window scaling/timestamps) with backup & restore in `filesDir/root_tcp_orig.kv`
- **Physical WAN Throughput Fix (`PhysicalThroughputSampler`)** — replaced `TrafficStats.getTotalRxBytes()` (which double/triple-counts `rmnet_data0` + `tun0` + `v4-rmnet*`) with physical WAN interface sampling from `/proc/net/dev` (or `TrafficStats.getMobileRxBytes()` on cellular VPN), refusing to show fake doubled speeds under Wi-Fi VPNs
- **Re-Malwack / Hosts-Block DNS Bypass (`libasterisk_keepalive.so`)** — filters `/system/etc/hosts` sinkhole IPs (`0.0.0.0`, `127.0.0.1`, `::`, `::1`, IPv4-mapped), automatically resolves via direct RFC 1035 UDP/53 (Android cellular `LinkProperties.dnsServers` first, then `1.1.1.1` / `8.8.8.8` / `9.9.9.9` bound via `SO_BINDTODEVICE` + `SO_MARK=0x20000`), and falls back to literal-IP DoH (`1.1.1.1` / `8.8.8.8`) if UDP/53 is blocked
- **Hutch LK Keep-Alive Preset** — one-tap carrier preset (`https://oneapp.hutch.lk/`, `5s` screen-on / `5m` screen-off, `16 KB`, `Mobile Data Only`) added to **Mobile Keep-Alive → Carrier Presets**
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
- **Live Stitch Vector Telemetry & Lottie Animations** — physical WAN RX throughput sparkline, 14-sample Keep-Alive stability bars + `% LOSS`, 4-bar node signal strength indicators, animated `Kernel Packet Topology`, and monochrome Lottie animations
- **Rust Keep-Alive Root Daemon (`libasterisk_keepalive.so`)** — `SO_BINDTODEVICE` on cellular, `rustls` + `ring`, Ookla/Fast.com live discovery, HTTP/HTTPS `Range` GET bursts, automatic fallback to hardened foreground service on unrooted phones
- **R8-minified, resource-shrunk `arm64-v8a` release build** (signed with debug keystore for direct Android install)

## Download & Install
- **APK:** [`AsteriskNG-arm64-v8a-release.apk`](./AsteriskNG-arm64-v8a-release.apk) (`arm64-v8a` only, `24.78 MiB` / `25,984,006` bytes)
- **SHA-256:** `97efc78b10046a53a4ad470c134922bdf867aec7a5acf9b9331f3ab0e76b8e50`
- **Source Code:** [`main` branch (`d09b883`)](../../tree/main)
- **Tests / Lint:** 11/11 Rust tests, 37/37 Android unit tests, 0 lint errors

> **Note on TLS / `allowInsecure`:** Bundled Xray-core v26.12.25 permanently removed `"allowInsecure": true`. Legacy `insecure=1` / `allowInsecure=1` VLESS links now auto-convert on import using `verifyPeerCertByName` (`vcn`) when `sni != host`; if a server uses a **self-signed** certificate, add `&pcs=<SHA256_HEX>` for certificate pinning.
