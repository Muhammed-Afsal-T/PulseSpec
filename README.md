# PulseSpec

Lightweight, zero-permission, offline Android CPU & RAM monitor (`minSdk 24`, `targetSdk 35`).

## Download APK
Direct download (77 KB / 79,097 bytes, v2 & v3 signed, 0 permissions):

- **[Download PulseSpec.apk (v1.0.1)](https://github.com/Muhammed-Afsal-T/PulseSpec/raw/refs/tags/v1.0.1/dist/PulseSpec.apk)**
- **SHA-256:** `fb89b405090824f0ec68dc8f4206bf123970cf5da0801add2c7e249958ec6d50`
- **v1.0.1 fixes:** Deferred `WindowInsetsController` until after `setContentView()`, isolated API 29/30/31 calls, caught `SecurityException` in `/proc` & `/sys` readers, and added an in-app diagnostic screen (`Copy Error Log`).

## Features
- **3-Tier CPU % Engine (No Root):**
  1. `/proc/stat` kernel delta ticks (when permitted)
  2. Capacity-weighted `cpufreq` clock-scaling estimate across cores/policies (Android 8–16+)
  3. App process CPU fallback
- **SoC & Core Identification:** `Build.SOC_MODEL` / `Build.SOC_MANUFACTURER`, `/proc/cpuinfo` ARM core decoding (`Cortex-A53` → `C2-Ultra`), Snapdragon / Dimensity / Helio / Exynos / Tensor mapping, and `EGL14` GPU renderer detection.
- **RAM & ZRAM Monitoring:** `ActivityManager.MemoryInfo` + `/proc/meminfo` breakdown (`Used`, `Cached + Buffers`, `Free`, separate `ZRAM / Swap`).
- **Live UI:** Animated arc gauges, 60-second sparkline charts, per-core live frequency grid, thermal & battery info, **English / മലയാളം** toggle, **Dark / Light** theme, `0.5s` / `1s` / `2s` refresh rate, and `Copy Specs Report`.
- **Privacy:** 0 permissions requested (no `INTERNET` permission).

## Build from Source
```bash
export ANDROID_HOME=/path/to/android-sdk   # platforms/android-35 & build-tools/35.0.0
export JAVA_HOME=/path/to/jdk-21
./build.sh
```
Output: `build/PulseSpec.apk`
