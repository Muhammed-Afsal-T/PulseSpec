# PulseSpec

Lightweight, zero-permission, offline Android CPU & RAM monitor (`minSdk 24`, `targetSdk 35`).

## Download APK
Download **`PulseSpec.apk`** from the [Releases](../../releases) page and install it on your Android phone.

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
