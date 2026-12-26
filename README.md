# AsteriskNG VLESS (`arm64-v8a`)

Root-first VLESS Android client based on AsteriskNG (**full source code on the [`source`](../../tree/source) branch**), featuring:
- **Hutch LK Keep-Alive Preset** — one-tap carrier preset (`https://oneapp.hutch.lk/`, `5s`, `16 KB`, `Mobile Data Only`) added to **Mobile Keep-Alive → Carrier Presets**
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
- **Live Stitch Vector Telemetry & Lottie Animations** — real `TrafficStats` RX throughput sparkline, 14-sample Keep-Alive stability bars + `% LOSS`, 4-bar node signal strength indicators, animated `Kernel Packet Topology`, and monochrome Lottie animations
- **Rust Keep-Alive Root Daemon (`libasterisk_keepalive.so`)** — `SO_BINDTODEVICE` on cellular, `rustls` + `ring`, Ookla/Fast.com live discovery, HTTP/HTTPS `Range` GET bursts, automatic fallback to hardened foreground service on unrooted phones
- **R8-minified, resource-shrunk `arm64-v8a` release build** (signed with debug keystore for direct Android install)

## Download & Install
- **APK:** [`AsteriskNG-arm64-v8a-release.apk`](./AsteriskNG-arm64-v8a-release.apk) (`arm64-v8a` only, `24.76 MiB` / `25,965,130` bytes)
- **SHA-256:** `00c5fc760d67ae71f45de1de0746e5d29ebdbb6b18b64699691692642f5d119e`
- **Source Code:** [`source` branch (`cdf6973`)](../../tree/source)

> **Note on TLS / `allowInsecure`:** Bundled Xray-core v26.12.25 permanently removed `"allowInsecure": true`. Legacy `insecure=1` / `allowInsecure=1` VLESS links now auto-convert on import using `verifyPeerCertByName` (`vcn`) when `sni != host`; if a server uses a **self-signed** certificate, add `&pcs=<SHA256_HEX>` for certificate pinning.
