# AsteriskNG VLESS (`arm64-v8a`)

Root-first VLESS Android client based on AsteriskNG featuring:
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
- **APK:** [`AsteriskNG-arm64-v8a-release.apk`](./AsteriskNG-arm64-v8a-release.apk) (`arm64-v8a` only, `24.76 MiB` / `25,958,406` bytes)
- **SHA-256:** `7f81fee7f37a7f14b24f844c5a7429d448fcbb1d18c3ac66b69944b67fa9bd6e`

> **Note on TLS / `allowInsecure`:** Bundled Xray-core v26.12.25 permanently removed `"allowInsecure": true`. Legacy `insecure=1` / `allowInsecure=1` VLESS links now auto-convert on import using `verifyPeerCertByName` (`vcn`) when `sni != host`; if a server uses a **self-signed** certificate, add `&pcs=<SHA256_HEX>` for certificate pinning.
