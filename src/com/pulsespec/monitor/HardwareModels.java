package com.pulsespec.monitor;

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

    static final class DeviceSnapshot {
        final String deviceName;
        final String androidVersion;
        final int apiLevel;
        final String securityPatch;
        final String kernelVersion;
        final long uptimeMs;
        final long storageTotalBytes;
        final long storageFreeBytes;

        DeviceSnapshot(String deviceName, String androidVersion, int apiLevel,
                       String securityPatch, String kernelVersion, long uptimeMs,
                       long storageTotalBytes, long storageFreeBytes) {
            this.deviceName = deviceName;
            this.androidVersion = androidVersion;
            this.apiLevel = apiLevel;
            this.securityPatch = securityPatch;
            this.kernelVersion = kernelVersion;
            this.uptimeMs = uptimeMs;
            this.storageTotalBytes = storageTotalBytes;
            this.storageFreeBytes = storageFreeBytes;
        }
    }

    static final class TelemetrySnapshot {
        final StaticCpuSpec staticCpu;
        final CpuSnapshot cpu;
        final RamSnapshot ram;
        final ThermalSnapshot thermal;
        final DeviceSnapshot device;

        TelemetrySnapshot(StaticCpuSpec staticCpu, CpuSnapshot cpu, RamSnapshot ram,
                          ThermalSnapshot thermal, DeviceSnapshot device) {
            this.staticCpu = staticCpu;
            this.cpu = cpu;
            this.ram = ram;
            this.thermal = thermal;
            this.device = device;
        }
    }

    private HardwareModels() {}
}
