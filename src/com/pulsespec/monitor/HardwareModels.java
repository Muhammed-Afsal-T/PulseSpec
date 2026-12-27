package com.pulsespec.monitor;

import android.graphics.drawable.Drawable;

import java.util.List;

/**
 * Immutable snapshot data models produced by the background telemetry sampler.
 */
public final class HardwareModels {

    public enum CpuSource {
        PROC_STAT,
        FREQ_SCALING,
        APP_PROCESS
    }

    public static final class CoreInfo {
        public final int index;
        public final boolean online;
        public final long curFreqKHz;
        public final long minFreqKHz;
        public final long maxFreqKHz;
        public final float loadPercent;
        public final String role;          // PRIME / BIG / LITTLE
        public final String coreArchName;  // e.g. Cortex-X4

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

    public static final class StaticCpuSpec {
        public final String socDisplayName;
        public final String socRawModel;
        public final String socManufacturer;
        public final String hardware;
        public final String board;
        public final String primaryAbi;
        public final String allAbis;
        public final String bogoMips;
        public final String topologySummary;
        public final int totalCoreCount;
        public final long globalMinFreqKHz;
        public final long globalMaxFreqKHz;
        public final String[] perCoreArchNames;
        public final String[] perCoreRoles;
        public final String gpuRenderer;
        public final String gpuVendor;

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

    public static final class CpuSnapshot {
        public final float usagePercent;
        public final CpuSource source;
        public final int onlineCores;
        public final int totalCores;
        public final long peakCurFreqKHz;
        public final long avgCurFreqKHz;
        public final List<CoreInfo> cores;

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

    public static final class RamSnapshot {
        public final long totalBytes;
        public final long availBytes;
        public final long usedBytes;
        public final float usedPercent;
        public final long thresholdBytes;
        public final boolean lowMemory;

        // Detailed /proc/meminfo fields (-1 when unavailable)
        public final boolean hasMemInfo;
        public final long memFreeBytes;
        public final long memAvailableBytes;
        public final long cachedBytes;
        public final long buffersBytes;
        public final long sreclaimableBytes;
        public final long swapTotalBytes;
        public final long swapFreeBytes;

        // App process footprint
        public final long appJavaUsedBytes;
        public final long appJavaMaxBytes;
        public final long appNativeAllocBytes;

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

    public static final class ThermalSnapshot {
        public final int thermalStatus;        // PowerManager.THERMAL_STATUS_* or -1
        public final float thermalHeadroom;    // 0..1+ or NaN if unsupported
        public final float cpuZoneTempC;       // NaN if unreadable
        public final String cpuZoneName;
        public final float batteryTempC;       // NaN if unavailable
        public final int batteryLevel;         // 0..100 or -1
        public final boolean charging;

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

    public static final class BatterySnapshot {
        public final int levelPercent;         // 0..100 or -1
        public final boolean charging;
        public final boolean powerSaveMode;
        public final int statusCode;           // BatteryManager.BATTERY_STATUS_*
        public final int healthCode;           // BatteryManager.BATTERY_HEALTH_*
        public final int pluggedCode;          // BatteryManager.BATTERY_PLUGGED_*
        public final String technology;
        public final float tempC;              // NaN if unavailable
        public final int voltageMv;            // -1 if unavailable

        public final float currentNowMa;       // NaN if unsupported; +charging / -discharging normalized
        public final float currentAvgMa;       // NaN if unsupported
        public final float powerWatts;         // NaN if unavailable; unsigned magnitude

        public final float designCapacityMah;  // -1 if unavailable
        public final String designCapSource;   // power_profile / sysfs / estimated / ""
        public final float fullCapacityMah;    // -1 if unavailable (charge_full)
        public final float healthPercent;      // -1 if unavailable
        public final float remainingMah;       // -1 if unavailable
        public final boolean remainingEstimated;
        public final float usedSinceFullMah;   // -1 if unavailable

        public final float sessionUsedMah;     // integrated / charge-counter delta while app runs
        public final float sessionChargedMah;
        public final int sessionStartLevel;
        public final long sessionDurationMs;
        public final String sessionSource;     // charge_counter / current_int / ""

        public final int cycleCount;           // -1 if unavailable
        public final long chargeTimeRemainingMs; // API 28+ charging ETA, or estimated discharge ETA if > 0
        public final boolean etaIsCharging;
        public final boolean etaIsSystem;      // true only when provided directly by BatteryManager.computeChargeTimeRemaining
        public final float energyRemainingWh;  // -1 if unavailable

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
                        boolean etaIsSystem, float energyRemainingWh) {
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
            this.etaIsSystem = etaIsSystem;
            this.energyRemainingWh = energyRemainingWh;
        }
    }

    public static final class NetworkSnapshot {
        public final boolean supported;
        public final boolean connected;
        public final boolean validated;
        public final boolean metered;
        public final boolean vpnActive;
        public final String transportType;     // Wi-Fi / Mobile / Ethernet / VPN / Offline

        public final double downBps;           // bytes/sec
        public final double upBps;             // bytes/sec
        public final double peakDownBps;
        public final double peakUpBps;
        public final double rxPacketsPerSec;
        public final double txPacketsPerSec;

        public final long sessionRxBytes;
        public final long sessionTxBytes;

        public final long totalRxBytes;        // since boot (-1 if unsupported)
        public final long totalTxBytes;
        public final long mobileRxBytes;
        public final long mobileTxBytes;
        public final long wifiOtherRxBytes;
        public final long wifiOtherTxBytes;
        public final long totalRxPackets;
        public final long totalTxPackets;

        public final long ownAppRxBytes;
        public final long ownAppTxBytes;

        public final int linkDownKbps;         // -1 if unavailable
        public final int linkUpKbps;
        public final int signalDbm;            // Integer.MIN_VALUE if unavailable
        public final int wifiLinkSpeedMbps;    // -1 if unavailable
        public final int wifiRxSpeedMbps;
        public final int wifiTxSpeedMbps;
        public final int wifiFreqMhz;          // -1 if unavailable
        public final String wifiStandard;      // Wi-Fi 4/5/6/6E/7 or ""

        public final String interfaceName;
        public final String localIpAddresses;
        public final String dnsServers;
        public final int mtu;                  // <= 0 if unavailable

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

    public static final class ProcessSelfSnapshot {
        public final int pid;
        public final int uid;
        public final int threadCount;
        public final int openFdCount;          // -1 if unreadable
        public final long javaUsedBytes;
        public final long javaMaxBytes;
        public final long nativeAllocBytes;
        public final long rxBytes;
        public final long txBytes;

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

    public static final class AppEntry {
        public final String label;
        public final String packageName;
        public final String versionName;
        public final int uid;
        public final int targetSdk;
        public final boolean systemApp;
        public final long apkSizeBytes;
        public final long firstInstallMs;
        public final long lastUpdateMs;
        public final Drawable icon;

        // Optional metrics populated when Usage Access is granted (-1 if unavailable)
        public final long foregroundTime24hMs;
        public final long lastTimeUsedMs;
        public final long totalStorageBytes;   // app + data + cache
        public final long dataSizeBytes;
        public final long cacheSizeBytes;
        public final long netBytes24h;         // mobile + Wi-Fi bytes in last 24h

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

    public static final class DeviceSnapshot {
        public final String deviceName;
        public final String androidVersion;
        public final int apiLevel;
        public final String securityPatch;
        public final String kernelVersion;
        public final long uptimeMs;
        public final long storageTotalBytes;
        public final long storageFreeBytes;
        public final long systemTotalBytes;
        public final long systemFreeBytes;
        public final String displayRes;
        public final int displayDpi;
        public final float displayRefreshHz;
        public final int installedLauncherCount;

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

    public static final class TelemetrySnapshot {
        public final StaticCpuSpec staticCpu;
        public final CpuSnapshot cpu;
        public final RamSnapshot ram;
        public final ThermalSnapshot thermal;
        public final BatterySnapshot battery;
        public final NetworkSnapshot network;
        public final ProcessSelfSnapshot selfProcess;
        public final DeviceSnapshot device;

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
