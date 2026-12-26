# AsteriskNG VLESS (`arm64-v8a`)

Root-first VLESS Android client based on AsteriskNG featuring:
- **Pure AMOLED `#000000` / `#FFFFFF` Stitch UI** — zero navy/blue tints or radial glow blobs; vivid colors (`#22C55E`, `#F59E0B`, `#EF4444`) strictly for semantic live status
- **Draggable Liquid Glass Dock + Optical Refraction Lens** — horizontal drag-to-scrub with rubber-band edges, slot haptic ticks, droplet velocity stretch, and API 33+ AGSL convex-meniscus refraction shader (`0 FPS` idle, Battery Saver safe)
- **Live Stitch Vector Telemetry & Lottie Animations** — real `TrafficStats` RX throughput sparkline, 14-sample Keep-Alive stability bars + `% LOSS`, 4-bar node signal strength indicators, animated `Kernel Packet Topology` (`TPROXY` vs `Normal VPN` coexistence), and monochrome Lottie animations (`anim_vpn_orbit`, `anim_keepalive_pulse`, `anim_node_scan`)
- **Rust Keep-Alive Root Daemon (`libasterisk_keepalive.so`)** — `SO_BINDTODEVICE` on cellular (`rmnet*` / `ccmni*`), `rustls` + `ring`, Ookla/Fast.com live discovery, HTTP/HTTPS `Range` GET bursts, automatic fallback to hardened foreground service on unrooted phones
- **Normal VPN coexistence (`tun+`)** and per-app UID bypass
- **R8-minified, resource-shrunk `arm64-v8a` release build** (signed with debug keystore for direct Android install)

## Download & Install
- **APK:** [`AsteriskNG-arm64-v8a-release.apk`](./AsteriskNG-arm64-v8a-release.apk) (`arm64-v8a` only, `24.75 MiB` / `25,955,406` bytes)
- **SHA-256:** `c55abbba1ba0d5d060e3eaa6aa379fa2e0c655bbe0eaf9a14fcfaaa37d560d54`

> **Note on TLS / `allowInsecure`:** Bundled Xray-core v26.12.25 permanently removed `"allowInsecure": true` (it rejects configs that set it). Use **VLESS + REALITY** (no certificate pinning needed) or **VLESS + TLS** with a valid CA certificate; only self-signed TLS servers require `pinnedPeerCertSha256` (`pcs`).
