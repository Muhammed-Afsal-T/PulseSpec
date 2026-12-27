package com.pulsespec.monitor;

import android.graphics.drawable.Drawable;

import java.util.List;

/**
 * Immutable snapshot data models produced by the background telemetry sampler.
 */
final class HardwareModels {

    enum CpuSource {
        PROC_STAT,
        FREQ_SCALING,
        APP_PROCESS
    }

    static final class CoreInfo {
        final int index;
        final boolean online;
        final long curFreqKHz;
        final long minFreqKHz;
        final long maxFreqKHz;
        final float loadPercent;
        final String role;          // PRIME / BIG / LITTLE
        final String coreArchName;  // e.g. Cortex-X4

        CoreInfo(int index, boolean online, long curFreqKHz, long minFreqKHz,
                 long maxFreqKHz, float loadPercent, String role, String coreArchName) {
            this.index = index;
            this.online = online;
            this.curFreqKHz = curFreqKHz;
            this.minFreqKHz = minFreqKHz;
            this.maxFreqKHz = maxFreqKHz;
            this.loadPercent = loadPercent;
            this.role = role;
            this.coreArchName = coreArchName;
        }
    }

    static final class StaticCpuSpec {
        final String socDisplayName;
        final String socRawModel;
        final String socManufacturer;
        final String hardware;
        final String board;
        final String primaryAbi;
        final String allAbis;
        final String bogoMips;
        final String topologySummary;
        final int totalCoreCount;
        final long globalMinFreqKHz;
        final long globalMaxFreqKHz;
        final String[] perCoreArchNames;
        final String[] perCoreRoles;
        final String gpuRenderer;
        final String gpuVendor;

        StaticCpuSpec(String socDisplayName, String socRawModel, String socManufacturer,
                      String hardware, String board, String primaryAbi, String allAbis,
                      String bogoMips, String topologySummary, int totalCoreCount,
                      long globalMinFreqKHz, long globalMaxFreqKHz,
                      String[] perCoreArchNames, String[] perCoreRoles,
                      String gpuRenderer, String gpuVendor) {
            this.socDisplayName = socDisplayName;
            this.socRawModel = socRawModel;
            this.socManufacturer = socManufacturer;
            this.hardware = hardware;
            this.board = board;
            this.primaryAbi = primaryAbi;
            this.allAbis = allAbis;
            this.bogoMips = bogoMips;
            this.topologySummary = topologySummary;
            this.totalCoreCount = totalCoreCount;
            this.globalMinFreqKHz = globalMinFreqKHz;
            this.globalMaxFreqKHz = globalMaxFreqKHz;
            this.perCoreArchNames = perCoreArchNames;
            this.perCoreRoles = perCoreRoles;
            this.gpuRenderer = gpuRenderer;
            this.gpuVendor = gpuVendor;
        }
    }

    static final class CpuSnapshot {
        final float usagePercent;
        final CpuSource source;
        final int onlineCores;
        final int totalCores;
        final long peakCurFreqKHz;
        final long avgCurFreqKHz;
        final List<CoreInfo> cores;

        CpuSnapshot(float usagePercent, CpuSource source, int onlineCores, int totalCores,
                    long peakCurFreqKHz, long avgCurFreqKHz, List<CoreInfo> cores) {
            this.usagePercent = usagePercent;
            this.source = source;
            this.onlineCores = onlineCores;
            this.totalCores = totalCores;
            this.peakCurFreqKHz = peakCurFreqKHz;
            this.avgCurFreqKHz = avgCurFreqKHz;
            this.cores = cores;
        }
    }

    static final class RamSnapshot {
        final long totalBytes;
        final long availBytes;
        final long usedBytes;
        final float usedPercent;
        final long thresholdBytes;
        final boolean lowMemory;

        // Detailed /proc/meminfo fields (-1 when unavailable)
        final boolean hasMemInfo;
        final long memFreeBytes;
        final long memAvailableBytes;
        final long cachedBytes;
        final long buffersBytes;
        final long sreclaimableBytes;
        final long swapTotalBytes;
        final long swapFreeBytes;

        // App process footprint
        final long appJavaUsedBytes;
        final long appJavaMaxBytes;
        final long appNativeAllocBytes;

        RamSnapshot(long totalBytes, long availBytes, long usedBytes, float usedPercent,
                    long thresholdBytes, boolean lowMemory, boolean hasMemInfo,
                    long memFreeBytes, long memAvailableBytes, long cachedBytes,
                    long buffersBytes, long sreclaimableBytes,
                    long swapTotalBytes, long swapFreeBytes,
                    long appJavaUsedBytes, long appJavaMaxBytes, long appNativeAllocBytes) {
            this.totalBytes = totalBytes;
            this.availBytes = availBytes;
            this.usedBytes = usedBytes;
            this.usedPercent = usedPercent;
            this.thresholdBytes = thresholdBytes;
            this.lowMemory = lowMemory;
            this.hasMemInfo = hasMemInfo;
            this.memFreeBytes = memFreeBytes;
            this.memAvailableBytes = memAvailableBytes;
            this.cachedBytes = cachedBytes;
            this.buffersBytes = buffersBytes;
            this.sreclaimableBytes = sreclaimableBytes;
            this.swapTotalBytes = swapTotalBytes;
            this.swapFreeBytes = swapFreeBytes;
            this.appJavaUsedBytes = appJavaUsedBytes;
            this.appJavaMaxBytes = appJavaMaxBytes;
            this.appNativeAllocBytes = appNativeAllocBytes;
        }
    }

    static final class ThermalSnapshot {
        final int thermalStatus;        // PowerManager.THERMAL_STATUS_* or -1
        final float thermalHeadroom;    // 0..1+ or NaN if unsupported
        final float cpuZoneTempC;       // NaN if unreadable
        final String cpuZoneName;
        final float batteryTempC;       // NaN if unavailable
        final int batteryLevel;         // 0..100 or -1
        final boolean charging;

        ThermalSnapshot(int thermalStatus, float thermalHeadroom, float cpuZoneTempC,
                        String cpuZoneName, float batteryTempC, int batteryLevel, boolean charging) {
            this.thermalStatus = thermalStatus;
            this.thermalHeadroom = thermalHeadroom;
            this.cpuZoneTempC = cpuZoneTempC;
            this.cpuZoneName = cpuZoneName;
            this.batteryTempC = batteryTempC;
            this.batteryLevel = batteryLevel;
            this.charging = charging;
        }
    }

    static final class BatterySnapshot {
        final int levelPercent;         // 0..100 or -1
        final boolean charging;
        final boolean powerSaveMode;
        final int statusCode;           // BatteryManager.BATTERY_STATUS_*
        final int healthCode;           // BatteryManager.BATTERY_HEALTH_*
        final int pluggedCode;          // BatteryManager.BATTERY_PLUGGED_*
        final String technology;
        final float tempC;              // NaN if unavailable
        final int voltageMv;            // -1 if unavailable

        final float currentNowMa;       // NaN if unsupported; +charging / -discharging normalized
        final float currentAvgMa;       // NaN if unsupported
        final float powerWatts;         // NaN if unavailable; unsigned magnitude

        final float designCapacityMah;  // -1 if unavailable
        final String designCapSource;   // power_profile / sysfs / estimated / ""
        final float fullCapacityMah;    // -1 if unavailable (charge_full)
        final float healthPercent;      // -1 if unavailable
        final float remainingMah;       // -1 if unavailable
        final boolean remainingEstimated;
        final float usedSinceFullMah;   // -1 if unavailable

        final float sessionUsedMah;     // integrated / charge-counter delta while app runs
        final float sessionChargedMah;
        final int sessionStartLevel;
        final long sessionDurationMs;
        final String sessionSource;     // charge_counter / current_int / ""

        final int cycleCount;           // -1 if unavailable
        final long chargeTimeRemainingMs; // API 28+ charging ETA, or estimated discharge ETA if > 0
        final boolean etaIsCharging;
        final float energyRemainingWh;  // -1 if unavailable

        BatterySnapshot(int levelPercent, boolean charging, boolean powerSaveMode,
                        int statusCode, int healthCode, int pluggedCode, String technology,
                        float tempC, int voltageMv,
                        float currentNowMa, float currentAvgMa, float powerWatts,
                        float designCapacityMah, String designCapSource,
                        float fullCapacityMah, float healthPercent,
                        float remainingMah, boolean remainingEstimated,
                        float usedSinceFullMah,
                        float sessionUsedMah, float sessionChargedMah,
                        int sessionStartLevel, long sessionDurationMs, String sessionSource,
                        int cycleCount, long chargeTimeRemainingMs, boolean etaIsCharging,
                        float energyRemainingWh) {
            this.levelPercent = levelPercent;
            this.charging = charging;
            this.powerSaveMode = powerSaveMode;
            this.statusCode = statusCode;
            this.healthCode = healthCode;
            this.pluggedCode = pluggedCode;
            this.technology = technology;
            this.tempC = tempC;
            this.voltageMv = voltageMv;
            this.currentNowMa = currentNowMa;
            this.currentAvgMa = currentAvgMa;
            this.powerWatts = powerWatts;
            this.designCapacityMah = designCapacityMah;
            this.designCapSource = designCapSource;
            this.fullCapacityMah = fullCapacityMah;
            this.healthPercent = healthPercent;
            this.remainingMah = remainingMah;
            this.remainingEstimated = remainingEstimated;
            this.usedSinceFullMah = usedSinceFullMah;
            this.sessionUsedMah = sessionUsedMah;
            this.sessionChargedMah = sessionChargedMah;
            this.sessionStartLevel = sessionStartLevel;
            this.sessionDurationMs = sessionDurationMs;
            this.sessionSource = sessionSource;
            this.cycleCount = cycleCount;
            this.chargeTimeRemainingMs = chargeTimeRemainingMs;
            this.etaIsCharging = etaIsCharging;
            this.energyRemainingWh = energyRemainingWh;
        }
    }

    static final class NetworkSnapshot {
        final boolean supported;
        final boolean connected;
        final boolean validated;
        final boolean metered;
        final boolean vpnActive;
        final String transportType;     // Wi-Fi / Mobile / Ethernet / VPN / Offline

        final double downBps;           // bytes/sec
        final double upBps;             // bytes/sec
        final double peakDownBps;
        final double peakUpBps;
        final double rxPacketsPerSec;
        final double txPacketsPerSec;

        final long sessionRxBytes;
        final long sessionTxBytes;

        final long totalRxBytes;        // since boot (-1 if unsupported)
        final long totalTxBytes;
        final long mobileRxBytes;
        final long mobileTxBytes;
        final long wifiOtherRxBytes;
        final long wifiOtherTxBytes;
        final long totalRxPackets;
        final long totalTxPackets;

        final long ownAppRxBytes;
        final long ownAppTxBytes;

        final int linkDownKbps;         // -1 if unavailable
        final int linkUpKbps;
        final int signalDbm;            // Integer.MIN_VALUE if unavailable
        final int wifiLinkSpeedMbps;    // -1 if unavailable
        final int wifiRxSpeedMbps;
        final int wifiTxSpeedMbps;
        final int wifiFreqMhz;          // -1 if unavailable
        final String wifiStandard;      // Wi-Fi 4/5/6/6E/7 or ""

        final String interfaceName;
        final String localIpAddresses;
        final String dnsServers;
        final int mtu;                  // <= 0 if unavailable

        NetworkSnapshot(boolean supported, boolean connected, boolean validated,
                        boolean metered, boolean vpnActive, String transportType,
                        double downBps, double upBps, double peakDownBps, double peakUpBps,
                        double rxPacketsPerSec, double txPacketsPerSec,
                        long sessionRxBytes, long sessionTxBytes,
                        long totalRxBytes, long totalTxBytes,
                        long mobileRxBytes, long mobileTxBytes,
                        long wifiOtherRxBytes, long wifiOtherTxBytes,
                        long totalRxPackets, long totalTxPackets,
                        long ownAppRxBytes, long ownAppTxBytes,
                        int linkDownKbps, int linkUpKbps, int signalDbm,
                        int wifiLinkSpeedMbps, int wifiRxSpeedMbps, int wifiTxSpeedMbps,
                        int wifiFreqMhz, String wifiStandard,
                        String interfaceName, String localIpAddresses, String dnsServers, int mtu) {
            this.supported = supported;
            this.connected = connected;
            this.validated = validated;
            this.metered = metered;
            this.vpnActive = vpnActive;
            this.transportType = transportType;
            this.downBps = downBps;
            this.upBps = upBps;
            this.peakDownBps = peakDownBps;
            this.peakUpBps = peakUpBps;
            this.rxPacketsPerSec = rxPacketsPerSec;
            this.txPacketsPerSec = txPacketsPerSec;
            this.sessionRxBytes = sessionRxBytes;
            this.sessionTxBytes = sessionTxBytes;
            this.totalRxBytes = totalRxBytes;
            this.totalTxBytes = totalTxBytes;
            this.mobileRxBytes = mobileRxBytes;
            this.mobileTxBytes = mobileTxBytes;
            this.wifiOtherRxBytes = wifiOtherRxBytes;
            this.wifiOtherTxBytes = wifiOtherTxBytes;
            this.totalRxPackets = totalRxPackets;
            this.totalTxPackets = totalTxPackets;
            this.ownAppRxBytes = ownAppRxBytes;
            this.ownAppTxBytes = ownAppTxBytes;
            this.linkDownKbps = linkDownKbps;
            this.linkUpKbps = linkUpKbps;
            this.signalDbm = signalDbm;
            this.wifiLinkSpeedMbps = wifiLinkSpeedMbps;
            this.wifiRxSpeedMbps = wifiRxSpeedMbps;
            this.wifiTxSpeedMbps = wifiTxSpeedMbps;
            this.wifiFreqMhz = wifiFreqMhz;
            this.wifiStandard = wifiStandard;
            this.interfaceName = interfaceName;
            this.localIpAddresses = localIpAddresses;
            this.dnsServers = dnsServers;
            this.mtu = mtu;
        }
    }

    static final class ProcessSelfSnapshot {
        final int pid;
        final int uid;
        final int threadCount;
        final int openFdCount;          // -1 if unreadable
        final long javaUsedBytes;
        final long javaMaxBytes;
        final long nativeAllocBytes;
        final long rxBytes;
        final long txBytes;

        ProcessSelfSnapshot(int pid, int uid, int threadCount, int openFdCount,
                            long javaUsedBytes, long javaMaxBytes, long nativeAllocBytes,
                            long rxBytes, long txBytes) {
            this.pid = pid;
            this.uid = uid;
            this.threadCount = threadCount;
            this.openFdCount = openFdCount;
            this.javaUsedBytes = javaUsedBytes;
            this.javaMaxBytes = javaMaxBytes;
            this.nativeAllocBytes = nativeAllocBytes;
            this.rxBytes = rxBytes;
            this.txBytes = txBytes;
        }
    }

    static final class AppEntry {
        final String label;
        final String packageName;
        final String versionName;
        final int uid;
        final int targetSdk;
        final boolean systemApp;
        final long apkSizeBytes;
        final long firstInstallMs;
        final long lastUpdateMs;
        final Drawable icon;

        // Optional metrics populated when Usage Access is granted (-1 if unavailable)
        final long foregroundTime24hMs;
        final long lastTimeUsedMs;
        final long totalStorageBytes;   // app + data + cache
        final long dataSizeBytes;
        final long cacheSizeBytes;
        final long netBytes24h;         // mobile + Wi-Fi bytes in last 24h

        AppEntry(String label, String packageName, String versionName, int uid, int targetSdk,
                 boolean systemApp, long apkSizeBytes, long firstInstallMs, long lastUpdateMs,
                 Drawable icon,
                 long foregroundTime24hMs, long lastTimeUsedMs,
                 long totalStorageBytes, long dataSizeBytes, long cacheSizeBytes,
                 long netBytes24h) {
            this.label = label;
            this.packageName = packageName;
            this.versionName = versionName;
            this.uid = uid;
            this.targetSdk = targetSdk;
            this.systemApp = systemApp;
            this.apkSizeBytes = apkSizeBytes;
            this.firstInstallMs = firstInstallMs;
            this.lastUpdateMs = lastUpdateMs;
            this.icon = icon;
            this.foregroundTime24hMs = foregroundTime24hMs;
            this.lastTimeUsedMs = lastTimeUsedMs;
            this.totalStorageBytes = totalStorageBytes;
            this.dataSizeBytes = dataSizeBytes;
            this.cacheSizeBytes = cacheSizeBytes;
            this.netBytes24h = netBytes24h;
        }
    }

    static final class DeviceSnapshot {
        final String deviceName;
        final String androidVersion;
        final int apiLevel;
        final String securityPatch;
        final String kernelVersion;
        final long uptimeMs;
        final long storageTotalBytes;
        final long storageFreeBytes;
        final long systemTotalBytes;
        final long systemFreeBytes;
        final String displayRes;
        final int displayDpi;
        final float displayRefreshHz;
        final int installedLauncherCount;

        DeviceSnapshot(String deviceName, String androidVersion, int apiLevel,
                       String securityPatch, String kernelVersion, long uptimeMs,
                       long storageTotalBytes, long storageFreeBytes,
                       long systemTotalBytes, long systemFreeBytes,
                       String displayRes, int displayDpi, float displayRefreshHz,
                       int installedLauncherCount) {
            this.deviceName = deviceName;
            this.androidVersion = androidVersion;
            this.apiLevel = apiLevel;
            this.securityPatch = securityPatch;
            this.kernelVersion = kernelVersion;
            this.uptimeMs = uptimeMs;
            this.storageTotalBytes = storageTotalBytes;
            this.storageFreeBytes = storageFreeBytes;
            this.systemTotalBytes = systemTotalBytes;
            this.systemFreeBytes = systemFreeBytes;
            this.displayRes = displayRes;
            this.displayDpi = displayDpi;
            this.displayRefreshHz = displayRefreshHz;
            this.installedLauncherCount = installedLauncherCount;
        }
    }

    static final class TelemetrySnapshot {
        final StaticCpuSpec staticCpu;
        final CpuSnapshot cpu;
        final RamSnapshot ram;
        final ThermalSnapshot thermal;
        final BatterySnapshot battery;
        final NetworkSnapshot network;
        final ProcessSelfSnapshot selfProcess;
        final DeviceSnapshot device;

        TelemetrySnapshot(StaticCpuSpec staticCpu, CpuSnapshot cpu, RamSnapshot ram,
                          ThermalSnapshot thermal, BatterySnapshot battery,
                          NetworkSnapshot network, ProcessSelfSnapshot selfProcess,
                          DeviceSnapshot device) {
            this.staticCpu = staticCpu;
            this.cpu = cpu;
            this.ram = ram;
            this.thermal = thermal;
            this.battery = battery;
            this.network = network;
            this.selfProcess = selfProcess;
            this.device = device;
        }
    }

    private HardwareModels() {}
}
