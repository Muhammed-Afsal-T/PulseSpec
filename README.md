# PulseSpec

A calm, offline system monitor for Android built with pure Java and framework Views (`minSdk 24`, `targetSdk 35`, no Gradle/AndroidX/Compose).

## Download APK
Direct download (~539 KB / 551,699 bytes, v2 & v3 signed, no `INTERNET` permission):

- **[Download PulseSpec.apk (v2.1.0)](https://github.com/Muhammed-Afsal-T/PulseSpec/raw/refs/tags/v2.1.0/dist/PulseSpec.apk)**
- **SHA-256:** `c31fad787dfdebcc186bbf869f485efd11ad527ab27cc5d945fcf2bf59f92d44`

## What's in PulseSpec 2.1.0
PulseSpec 2.1.0 adds a focused **Tools** tab and Device Info features while keeping the calm Geist precision design and offline privacy guarantee:

- **5-tab structure:** **Overview**, **Battery**, **Network**, **Tools**, and **Apps**, plus **CPU**, **Memory**, **Storage**, **Device**, and **Settings** detail screens.
- **Hardware info (under Tools & Storage):**
  - **Display:** resolution, DPI, estimated inches, refresh rate, supported modes, HDR types, wide color gamut, brightness, orientation.
  - **Camera:** Camera2 metadata without `CAMERA` permission (megapixels, sensor resolution, aperture, focal length, sensor size, OIS, flash, RAW, max video size).
  - **DRM and codecs:** Widevine security level (L1/L3), vendor, version, max HDCP level, and video/audio hardware decoder list.
  - **Sensors:** live readings for accelerometer, gyroscope, light, proximity, magnetometer, barometer, and other available sensors (listeners run only while visible).
  - **External storage:** mounted SD card / external volumes shown in **Storage**.
- **Hardware tests (under Tools):**
  - **Screen:** full-screen Red, Green, Blue, White, Black, Gray cycle (tap to advance, double-tap or back to exit).
  - **Touch:** multi-touch pointer tracker with active/max pointer count and estimated sampling Hz.
  - **Speaker:** zero-asset stereo 440 Hz tone test (Left, Right, Stereo, Stop).
  - **Vibration:** short, long, and double-pulse haptic test.
  - **Button:** Volume Up and Volume Down key press check.
- **Floating monitor overlay:** optional draggable pill displaying live FPS, CPU usage (or peak clock if app-only), temperature, and battery current (`SYSTEM_ALERT_WINDOW`, requested only when toggled on).
- **App Inspector & APK Export:** inspect Min/Target SDK, installer, native ABI, permissions count, component counts, and install/update dates; share base APK via read-only `ApkShareProvider`; export APK via Android's document picker (no storage permission).
- **Dual-cell battery option:** opt-in toggle under **Settings → Monitoring** for dual-cell devices.

## Calm Precision Design
- Geist typography (`Regular`, `Medium`, `SemiBold`, OFL license bundled in `assets/fonts/`), one accent color plus amber/red strictly for real warnings, 24dp rounded-stroke vector icons, and a minimal pulse-line adaptive launcher icon.
- Smooth live trace records in a ring buffer while screens are hidden; only the visible screen updates. Respects the system animator scale.
- Honest readings: estimated CPU values are labeled and explained; app-only fallback reads "Not available"; battery ETA appears on the hero only when Android provides it; unavailable rows and dividers hide cleanly.

## Permissions
- `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `VIBRATE` (normal install-time permissions).
- `PACKAGE_USAGE_STATS` (optional special access for Screen time and app Data usage).
- `SYSTEM_ALERT_WINDOW` (optional special access, requested only when enabling Floating monitor).
- **No `INTERNET`, `CAMERA`, `LOCATION`, `RECORD_AUDIO`, `READ_PHONE_STATE`, or storage permissions.**

## Architecture
- `theme/` — `AppTheme` reading `values/` and `values-night/` color tokens and caching Geist typefaces.
- `ui/` — reusable `SectionGroup`, `RowItem`, `ExpandableSection`, `LiveTraceView`, `ThinMeterView`, `StackedMeterView`, `SegmentedControl`, `BottomSheet`, `NumberTween`, `UiFactory`, `SafeLog`.
- `screen/` — `OverviewScreen`, `CpuDetailScreen`, `MemoryDetailScreen`, `StorageDetailScreen`, `DeviceDetailScreen`, `BatteryScreen`, `NetworkScreen`, `ToolsScreen`, `DisplayDetailScreen`, `CameraDetailScreen`, `DrmCodecsScreen`, `SensorsScreen`, `ScreenTestScreen`, `TouchTestScreen`, `SpeakerTestScreen`, `VibrationTestScreen`, `ButtonTestScreen`, `AppsScreen`, `SettingsScreen`.
- Data & services — `SystemTelemetry`, `BatteryMonitor`, `NetworkMonitor`, `AppsMonitor`, `HardwareInspector`, `SoCDatabase`, `GpuDetector`, `TelemetryHistory`, `HardwareModels`, `ApkShareProvider`, `FloatingMonitorService`.

## Build from Source
```bash
export ANDROID_HOME=/path/to/android-sdk   # platforms/android-35 & build-tools/35.0.0
export JAVA_HOME=/path/to/jdk-21
./build.sh
```
Output: `build/PulseSpec.apk`

## Font License
Bundled Geist fonts (`Geist-Regular.ttf`, `Geist-Medium.ttf`, `Geist-SemiBold.ttf`) are Copyright 2024 The Geist Project Authors under the SIL Open Font License 1.1 (`assets/fonts/OFL.txt`).
