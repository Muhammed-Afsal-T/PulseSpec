# PulseSpec

Lightweight, offline Android Task & System Monitor inspired by Windows Task Manager (`minSdk 24`, `targetSdk 35`).

## Download APK
Direct download (~113 KB / 115,961 bytes, v2 & v3 signed, **NO `INTERNET` permission**):

- **[Download PulseSpec.apk (v1.1.0)](https://github.com/Muhammed-Afsal-T/PulseSpec/raw/refs/tags/v1.1.0/dist/PulseSpec.apk)**
- **SHA-256:** `ffcc25d09c827306c800ba22a18e25e713625717bc309bb724beb246f71d8cf9`

## Features (5-Tab Task Manager UI)
1. **Performance (`Perf`):**
   - 2×2 Task Manager live summary tiles (CPU, Memory, Network, Battery)
   - 3-tier non-root CPU % engine (`/proc/stat` → capacity-weighted `cpufreq` clock scaling → app process fallback)
   - Animated CPU & RAM arc gauges + 60s sparklines
   - System overview (active cores, peak clock, launcher apps, own threads & open FDs, display resolution & Hz, uptime)
   - Per-core live frequency grid (`PRIME` / `BIG` / `LITTLE`, ARM core decoding `Cortex-A53` → `C2-Ultra`)
   - Memory & separate ZRAM/Swap breakdown, Disk/Storage (`/data` & System partition), SoC & GPU (`EGL14`) identity
2. **Battery & mAh (`Battery`):**
   - Remaining `mAh`, **Used since 100% (`mAh`)**, **Live Session Used / Charged (`mAh`)** with Reset button
   - Design capacity (`sysfs` / `PowerProfile` / estimate), current full capacity & est. health %, cycle count (API 34+ / sysfs)
   - Normalized instant & average current (`mA`), power (`W`), voltage (`mV`), temperature, health, power source, charging/discharging ETA, Power Saver state, and 60s live current sparkline
3. **Network (`Network`):**
   - Live Download (`↓`) / Upload (`↑`) speeds with `KB/s ↔ Mbps` toggle, peak rates & packets/sec
   - Dual 60s auto-scaling sparklines
   - Session RX/TX (+ Reset) and since-boot Total, Mobile, Wi-Fi/Other, Packets & PulseSpec UID data
   - Transport (`Wi-Fi` / `Mobile` / `Ethernet` / `VPN`), link bandwidth, Wi-Fi link speed / frequency / standard (`Wi-Fi 4–7`), signal (`dBm`), interface, local IP(s), DNS, MTU
4. **Apps (`Apps`):**
   - Live own-process card (`PID`, `UID`, Java/Native heap, threads, open FDs, data)
   - Smooth searchable `ListView` of launcher apps (via `<queries>`, no `QUERY_ALL_PACKAGES`), filter (`All`/`User`/`System`), sort (`Name`/`Size`/`Usage`/`Data`), tap row to **Open**, **App Info / Force Stop**, or **Copy Pkg**
   - Optional `PACKAGE_USAGE_STATS` banner (user-granted in Settings) unlocks 24h foreground time, storage breakdown (app + data + cache), and 24h per-app network data
5. **Device (`Device`):**
   - Thermal status & headroom (API 30+), SoC sensor temp, battery temp, device/OS/security patch/kernel/display/uptime, storage summary, **Copy Full System Report**

Also includes instant **English / മലയാളം** toggle, **Dark / Light** theme, `0.5s` / `1s` / `2s` refresh rate, and built-in startup diagnostic error screen.

## Permissions & Privacy
- **NO `INTERNET` permission** — 100% offline, all data stays on your phone.
- `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` (normal install-time permissions, no prompt).
- `PACKAGE_USAGE_STATS` (optional special permission, only if you tap *Grant Usage Access* in the Apps tab).

## Build from Source
```bash
export ANDROID_HOME=/path/to/android-sdk   # platforms/android-35 & build-tools/35.0.0
export JAVA_HOME=/path/to/jdk-21
./build.sh
```
Output: `build/PulseSpec.apk`
