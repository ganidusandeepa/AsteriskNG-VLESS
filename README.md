# AsteriskNG VLESS (`arm64-v8a`)

Root-first VLESS Android client based on AsteriskNG featuring:
- **120Hz-optimized Material 3 + Apple Liquid Glass UI** (single blur pass on dock, GPU `graphicsLayer` motion, readable selected kernel engine tiles)
- **Normal VPN coexistence (`tun+`)** and per-app UID bypass
- **Upgraded Mobile Keep-Alive (No VPN Required)** using real HTTP/HTTPS `Range` GET bursts against live `speedtest.net` (`*.ooklaserver.net:8080`), `fast.com` (`*.oca.nflxvideo.net`), or custom domain/URL — bound directly to cellular with automatic failover, burst size selector (`1 KB` / `16 KB` / `64 KB` / `256 KB`), live Mbps readout, and independent Mobile Data Only / Screen-Off Backoff toggles
- **R8-minified, resource-shrunk `arm64-v8a` release build** (signed with debug keystore for direct Android install)

## Download & Install
- **APK:** [`AsteriskNG-arm64-v8a-release.apk`](./AsteriskNG-arm64-v8a-release.apk) (`arm64-v8a` only, `24.0 MiB` / `25,139,388` bytes)
- **SHA-256:** `1aaba2053f41fb96f994b6eb0da8e6afcbabdd0839d2431064fbd37203b1266c`

> **Note on TLS / `allowInsecure`:** Bundled Xray-core v26.12.25 permanently removed `"allowInsecure": true` (it rejects configs that set it). Use **VLESS + REALITY** (no certificate pinning needed) or **VLESS + TLS** with a valid CA certificate; only self-signed TLS servers require `pinnedPeerCertSha256` (`pcs`).
