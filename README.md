# PulseSpec

A calm, offline system monitor for Android built with pure Java and framework Views (`minSdk 24`, `targetSdk 35`, no Gradle/AndroidX/Compose).

## Download APK
Direct download (~507 KB / 518,856 bytes, v2 & v3 signed, no `INTERNET` permission):

- **[Download PulseSpec.apk (v2.0.0)](https://github.com/Muhammed-Afsal-T/PulseSpec/raw/refs/tags/v2.0.0/dist/PulseSpec.apk)**
- **SHA-256:** `f38fa1c20a9d9ca42e92eef443c69c22fd0cba6d0e7c63072bb85e179e38fa01`

## What's in PulseSpec 2.0
- **4-tab structure:** **Overview**, **Battery**, **Network**, and **Apps**, with **CPU**, **Memory**, **Storage**, **Device**, and **Settings** as focused detail screens.
- **Calm precision design:** Geist typography (`Regular`, `Medium`, `SemiBold`, OFL license bundled in `assets/fonts/`), one accent color plus amber/red strictly for real warnings, 24dp rounded-stroke vector icons, and a minimal pulse-line adaptive launcher icon.
- **Smooth live trace:** Plain ring-buffer history records while screens are hidden; only the visible screen updates. Respects the system animator scale.
- **Honest readings:** Estimated CPU values are labeled and explained; app-only fallback reads "Not available"; battery ETA appears on the hero only when Android provides it; unavailable rows and dividers hide cleanly.
- **Permissions:** `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` (normal), and optional `PACKAGE_USAGE_STATS` (Settings → Usage access). No `INTERNET` permission.

## Architecture
- `theme/` — `AppTheme` reading `values/` and `values-night/` color tokens and caching Geist typefaces.
- `ui/` — reusable `SectionGroup`, `RowItem`, `ExpandableSection`, `LiveTraceView`, `ThinMeterView`, `StackedMeterView`, `SegmentedControl`, `BottomSheet`, `NumberTween`, `UiFactory`, `SafeLog`.
- `screen/` — `OverviewScreen`, `CpuDetailScreen`, `MemoryDetailScreen`, `StorageDetailScreen`, `DeviceDetailScreen`, `BatteryScreen`, `NetworkScreen`, `AppsScreen`, `SettingsScreen`.
- Data layer — `SystemTelemetry`, `BatteryMonitor`, `NetworkMonitor`, `AppsMonitor`, `SoCDatabase`, `GpuDetector`, `TelemetryHistory`, `HardwareModels`.

## Build from Source
```bash
export ANDROID_HOME=/path/to/android-sdk   # platforms/android-35 & build-tools/35.0.0
export JAVA_HOME=/path/to/jdk-21
./build.sh
```
Output: `build/PulseSpec.apk`

## Font License
Bundled Geist fonts (`Geist-Regular.ttf`, `Geist-Medium.ttf`, `Geist-SemiBold.ttf`) are Copyright 2024 The Geist Project Authors under the SIL Open Font License 1.1 (`assets/fonts/OFL.txt`).
