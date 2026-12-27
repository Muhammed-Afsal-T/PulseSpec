package com.pulsespec.monitor;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Debug;
import android.os.Environment;
import android.os.PowerManager;
import android.os.Process;
import android.os.StatFs;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.WindowManager;

import com.pulsespec.monitor.HardwareModels.BatterySnapshot;
import com.pulsespec.monitor.HardwareModels.CoreInfo;
import com.pulsespec.monitor.HardwareModels.CpuSnapshot;
import com.pulsespec.monitor.HardwareModels.CpuSource;
import com.pulsespec.monitor.HardwareModels.DeviceSnapshot;
import com.pulsespec.monitor.HardwareModels.NetworkSnapshot;
import com.pulsespec.monitor.HardwareModels.ProcessSelfSnapshot;
import com.pulsespec.monitor.HardwareModels.RamSnapshot;
import com.pulsespec.monitor.HardwareModels.StaticCpuSpec;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.HardwareModels.ThermalSnapshot;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Background-thread hardware telemetry sampler.
 * Implements a 3-tier non-root CPU utilization engine:
 *   Tier 1: /proc/stat delta ticks (when permitted by SELinux / older Android)
 *   Tier 2: capacity-weighted cpufreq clock scaling across cores/policies (Android 8–16+)
 *   Tier 3: current app process CPU time fallback
 */
public final class SystemTelemetry {

    private static final String CPU_DIR = "/sys/devices/system/cpu";
    private static final String CPUFREQ_POLICY_DIR = "/sys/devices/system/cpu/cpufreq";
    private static final Pattern CORE_DIR_PATTERN = Pattern.compile("^cpu(\\d+)$");
    private static final Pattern NUM_PATTERN = Pattern.compile("(\\d+)");

    private final Context context;
    private final ActivityManager activityManager;
    private final PowerManager powerManager;
    private final BatteryMonitor batteryMonitor;
    private final NetworkMonitor networkMonitor;
    private final AppsMonitor appsMonitor;

    private StaticCpuSpec staticCpu;
    private String[] policyDirByCore;
    private long[] minFreqCache;
    private long[] maxFreqCache;

    // Tier 1 (/proc/stat) state
    private boolean procStatBlocked = false;
    private long prevTotalAll = -1;
    private long prevIdleAll = -1;
    private long[] prevTotalCore;
    private long[] prevIdleCore;

    // Tier 3 (app process fallback) state
    private long prevAppCpuMs = -1;
    private long prevWallMs = -1;

    // Thermal cache
    private String bestThermalZonePath;
    private String bestThermalZoneName;
    private boolean thermalZoneScanned = false;
    private long lastHeadroomMs = 0;
    private float cachedHeadroom = Float.NaN;

    SystemTelemetry(Context context) {
        this.context = context.getApplicationContext();
        this.activityManager = (ActivityManager) this.context.getSystemService(Context.ACTIVITY_SERVICE);
        this.powerManager = (PowerManager) this.context.getSystemService(Context.POWER_SERVICE);
        this.batteryMonitor = new BatteryMonitor(this.context);
        this.networkMonitor = new NetworkMonitor(this.context);
        this.appsMonitor = new AppsMonitor(this.context);
    }

    public void resetBatterySession() {
        batteryMonitor.resetSession();
    }

    public void setDualCellEnabled(boolean enabled) {
        batteryMonitor.setDualCellEnabled(enabled);
    }

    public void resetNetworkSession() {
        networkMonitor.resetSession();
    }

    public AppsMonitor getAppsMonitor() {
        return appsMonitor;
    }

    /**
     * One-time heavy initialization. Must run on a background thread.
     */
    StaticCpuSpec initStaticSpec() {
        if (staticCpu != null) return staticCpu;

        int coreCount = detectCoreCount();
        policyDirByCore = buildPolicyMap(coreCount);
        minFreqCache = new long[coreCount];
        maxFreqCache = new long[coreCount];

        long globalMin = Long.MAX_VALUE;
        long globalMax = 0;
        for (int i = 0; i < coreCount; i++) {
            long minF = readFirstFreq(i, "cpuinfo_min_freq", "scaling_min_freq");
            long maxF = readFirstFreq(i, "cpuinfo_max_freq", "scaling_max_freq");
            minFreqCache[i] = minF;
            maxFreqCache[i] = maxF;
            if (minF > 0 && minF < globalMin) globalMin = minF;
            if (maxF > globalMax) globalMax = maxF;
        }
        if (globalMin == Long.MAX_VALUE) globalMin = 0;

        CpuInfoParsed parsed = parseProcCpuInfo(coreCount);
        String[] archNames = new String[coreCount];
        for (int i = 0; i < coreCount; i++) {
            String impl = parsed.implementers[i];
            String part = parsed.parts[i];
            String decoded = SoCDatabase.decodeCoreName(impl, part);
            archNames[i] = decoded != null ? decoded : "";
        }

        String[] roles = classifyRoles(coreCount, maxFreqCache);
        String topology = buildTopologySummary(coreCount, maxFreqCache, archNames);

        String apiSocModel = "";
        String apiSocMfg = "";
        if (Build.VERSION.SDK_INT >= 31) {
            apiSocModel = safeStr(Api31Soc.model());
            apiSocMfg = safeStr(Api31Soc.manufacturer());
        }

        String propSocModel = getSystemProp("ro.soc.model");
        String propSocMfg = getSystemProp("ro.soc.manufacturer");
        String propPlatform = getSystemProp("ro.board.platform");
        String propChip = firstValid(getSystemProp("ro.hardware.chipname"), getSystemProp("ro.chipname"));

        String socRaw = firstValid(
            apiSocModel,
            propSocModel,
            propChip,
            parsed.hardware,
            Build.HARDWARE,
            propPlatform,
            Build.BOARD
        );
        String socMfg = SoCDatabase.cleanManufacturer(firstValid(apiSocMfg, propSocMfg, ""));
        String socDisplay = SoCDatabase.resolveSoCName(
            firstValid(apiSocModel, propSocModel, propChip),
            socMfg,
            firstValid(parsed.hardware, Build.HARDWARE),
            firstValid(propPlatform, Build.BOARD)
        );

        String primaryAbi = Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0
            ? Build.SUPPORTED_ABIS[0] : "";
        String allAbis = Build.SUPPORTED_ABIS != null ? TextUtils.join(", ", Build.SUPPORTED_ABIS) : primaryAbi;

        GpuDetector.GpuInfo gpu = new GpuDetector.GpuInfo("", "");
        try {
            gpu = GpuDetector.detect();
        } catch (Throwable ignored) {
        }

        prevTotalCore = new long[coreCount];
        prevIdleCore = new long[coreCount];
        Arrays.fill(prevTotalCore, -1L);
        Arrays.fill(prevIdleCore, -1L);

        // If /proc/stat is accessible, grab a fast baseline so the first tick is accurate
        try {
            if (tryPrimeProcStat(coreCount)) {
                try {
                    Thread.sleep(160);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
        } catch (Throwable ignored) {
            procStatBlocked = true;
        }

        staticCpu = new StaticCpuSpec(
            socDisplay,
            socRaw == null ? "" : socRaw,
            socMfg,
            firstValid(parsed.hardware, Build.HARDWARE, ""),
            safeStr(Build.BOARD),
            safeStr(primaryAbi),
            safeStr(allAbis),
            safeStr(parsed.bogoMips),
            topology,
            coreCount,
            globalMin,
            globalMax,
            archNames,
            roles,
            gpu.renderer,
            gpu.vendor
        );
        return staticCpu;
    }

    TelemetrySnapshot sample() {
        StaticCpuSpec spec = initStaticSpec();
        CpuSnapshot cpu;
        try {
            cpu = sampleCpu(spec);
        } catch (Throwable t) {
            cpu = new CpuSnapshot(0f, CpuSource.APP_PROCESS, spec.totalCoreCount, spec.totalCoreCount,
                0L, 0L, new ArrayList<CoreInfo>());
        }
        RamSnapshot ram;
        try {
            ram = sampleRam();
        } catch (Throwable t) {
            ram = new RamSnapshot(0L, 0L, 0L, 0f, 0L, false, false,
                -1L, -1L, -1L, -1L, -1L, -1L, -1L, 0L, 0L, 0L);
        }
        ThermalSnapshot thermal;
        try {
            thermal = sampleThermal();
        } catch (Throwable t) {
            thermal = new ThermalSnapshot(-1, Float.NaN, Float.NaN, "", Float.NaN, -1, false);
        }
        BatterySnapshot battery;
        try {
            battery = batteryMonitor.sample();
        } catch (Throwable t) {
            battery = new BatterySnapshot(-1, false, false, 0, 0, 0, "", Float.NaN, -1,
                Float.NaN, Float.NaN, Float.NaN, -1f, "", -1f, -1f, -1f, false, -1f,
                0f, 0f, -1, 0L, "", -1, -1L, false, false, -1f);
        }
        NetworkSnapshot network;
        try {
            network = networkMonitor.sample();
        } catch (Throwable t) {
            network = new NetworkSnapshot(false, false, false, false, false, "Offline",
                0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0L, 0L, -1L, -1L, -1L, -1L, -1L, -1L,
                -1L, -1L, -1L, -1L, -1, -1, Integer.MIN_VALUE, -1, -1, -1, -1, "",
                "", "", "", -1);
        }
        ProcessSelfSnapshot selfProcess;
        try {
            selfProcess = sampleSelfProcess(ram, network);
        } catch (Throwable t) {
            selfProcess = new ProcessSelfSnapshot(Process.myPid(), Process.myUid(),
                1, -1, ram.appJavaUsedBytes, ram.appJavaMaxBytes, ram.appNativeAllocBytes,
                network.ownAppRxBytes, network.ownAppTxBytes);
        }
        DeviceSnapshot device;
        try {
            device = sampleDevice();
        } catch (Throwable t) {
            device = new DeviceSnapshot(safeStr(Build.MODEL), safeStr(Build.VERSION.RELEASE),
                Build.VERSION.SDK_INT, "", "", 0L, 0L, 0L, 0L, 0L, "", 0, 0f, 0);
        }
        return new TelemetrySnapshot(spec, cpu, ram, thermal, battery, network, selfProcess, device);
    }

    private ProcessSelfSnapshot sampleSelfProcess(RamSnapshot ram, NetworkSnapshot net) {
        int threads = 1;
        try {
            ThreadGroup tg = Thread.currentThread().getThreadGroup();
            if (tg != null) {
                while (tg.getParent() != null) tg = tg.getParent();
                threads = Math.max(1, tg.activeCount());
            } else {
                threads = Math.max(1, Thread.activeCount());
            }
        } catch (Throwable ignored) {
        }
        int openFds = -1;
        try {
            File fdDir = new File("/proc/self/fd");
            String[] list = fdDir.list();
            if (list != null) openFds = list.length;
        } catch (Throwable ignored) {
        }
        return new ProcessSelfSnapshot(
            Process.myPid(),
            Process.myUid(),
            threads,
            openFds,
            ram.appJavaUsedBytes,
            ram.appJavaMaxBytes,
            ram.appNativeAllocBytes,
            net.ownAppRxBytes,
            net.ownAppTxBytes
        );
    }

    private CpuSnapshot sampleCpu(StaticCpuSpec spec) {
        int total = spec.totalCoreCount;
        long[] curFreqs = new long[total];
        boolean[] online = new boolean[total];
        int onlineCount = 0;
        long peakFreq = 0;
        long freqSum = 0;
        int freqReadableCount = 0;

        for (int i = 0; i < total; i++) {
            boolean isOn = isCoreOnline(i);
            online[i] = isOn;
            if (isOn) {
                onlineCount++;
                long cur = readFirstFreq(i, "scaling_cur_freq", "cpuinfo_cur_freq");
                if (cur > 0) {
                    curFreqs[i] = cur;
                    freqSum += cur;
                    freqReadableCount++;
                    if (cur > peakFreq) peakFreq = cur;
                    if (cur > maxFreqCache[i]) maxFreqCache[i] = cur;
                }
            }
        }
        long avgFreq = freqReadableCount > 0 ? freqSum / freqReadableCount : 0;

        // Tier 1: /proc/stat delta ticks
        float overallUsage = Float.NaN;
        float[] perCoreProcLoad = new float[total];
        Arrays.fill(perCoreProcLoad, Float.NaN);
        CpuSource source = CpuSource.FREQ_SCALING;

        if (!procStatBlocked) {
            float procOverall = readProcStatDelta(perCoreProcLoad);
            if (!Float.isNaN(procOverall)) {
                overallUsage = procOverall;
                source = CpuSource.PROC_STAT;
            }
        }

        // Compute per-core scaling load (used directly in Tier 2 and as fallback in Tier 1)
        List<CoreInfo> coreInfos = new ArrayList<CoreInfo>(total);
        double weightedLoadSum = 0.0;
        double weightSum = 0.0;
        boolean anyScaleLoad = false;

        for (int i = 0; i < total; i++) {
            long minF = minFreqCache[i];
            long maxF = maxFreqCache[i];
            long curF = curFreqs[i];
            float scaleLoad = 0f;

            if (online[i] && curF > 0 && maxF > 0) {
                anyScaleLoad = true;
                if (maxF > minF && minF > 0) {
                    scaleLoad = clamp(((curF - minF) * 100f) / (float) (maxF - minF), 0f, 100f);
                } else {
                    scaleLoad = clamp((curF * 100f) / (float) maxF, 0f, 100f);
                }
            }

            float weight = maxF > 0 ? (float) maxF : 1f;
            weightedLoadSum += scaleLoad * weight;
            weightSum += weight;

            float coreLoad = (source == CpuSource.PROC_STAT && !Float.isNaN(perCoreProcLoad[i]))
                ? perCoreProcLoad[i]
                : scaleLoad;

            coreInfos.add(new CoreInfo(
                i,
                online[i],
                curF,
                minF,
                maxF,
                coreLoad,
                spec.perCoreRoles[i],
                spec.perCoreArchNames[i]
            ));
        }

        if (Float.isNaN(overallUsage)) {
            if (anyScaleLoad && weightSum > 0.0) {
                overallUsage = clamp((float) (weightedLoadSum / weightSum), 0f, 100f);
                source = CpuSource.FREQ_SCALING;
            } else {
                overallUsage = readAppProcessCpuPercent(total);
                source = CpuSource.APP_PROCESS;
            }
        }

        return new CpuSnapshot(overallUsage, source, onlineCount, total, peakFreq, avgFreq, coreInfos);
    }

    private boolean tryPrimeProcStat(int coreCount) {
        String content = readSmallText("/proc/stat", 16384);
        if (content == null || content.isEmpty()) {
            procStatBlocked = true;
            return false;
        }
        boolean foundCpu = false;
        String[] lines = content.split("\n");
        for (String line : lines) {
            if (line.startsWith("cpu ")) {
                long[] vals = parseStatTicks(line);
                if (vals != null) {
                    prevTotalAll = vals[0];
                    prevIdleAll = vals[1];
                    foundCpu = true;
                }
            } else if (line.startsWith("cpu")) {
                int sp = line.indexOf(' ');
                if (sp > 3) {
                    try {
                        int idx = Integer.parseInt(line.substring(3, sp));
                        if (idx >= 0 && idx < coreCount) {
                            long[] vals = parseStatTicks(line);
                            if (vals != null) {
                                prevTotalCore[idx] = vals[0];
                                prevIdleCore[idx] = vals[1];
                            }
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        if (!foundCpu) procStatBlocked = true;
        return foundCpu;
    }

    private float readProcStatDelta(float[] perCoreOut) {
        String content = readSmallText("/proc/stat", 16384);
        if (content == null || content.isEmpty()) {
            procStatBlocked = true;
            return Float.NaN;
        }

        float overall = Float.NaN;
        String[] lines = content.split("\n");
        for (String line : lines) {
            if (line.startsWith("cpu ")) {
                long[] vals = parseStatTicks(line);
                if (vals != null) {
                    long total = vals[0];
                    long idle = vals[1];
                    if (prevTotalAll >= 0 && total > prevTotalAll) {
                        long dTotal = total - prevTotalAll;
                        long dIdle = Math.max(0L, idle - prevIdleAll);
                        overall = clamp(((dTotal - dIdle) * 100f) / (float) dTotal, 0f, 100f);
                    }
                    prevTotalAll = total;
                    prevIdleAll = idle;
                }
            } else if (line.startsWith("cpu")) {
                int sp = line.indexOf(' ');
                if (sp > 3) {
                    try {
                        int idx = Integer.parseInt(line.substring(3, sp));
                        if (idx >= 0 && idx < perCoreOut.length) {
                            long[] vals = parseStatTicks(line);
                            if (vals != null) {
                                long total = vals[0];
                                long idle = vals[1];
                                if (prevTotalCore[idx] >= 0 && total > prevTotalCore[idx]) {
                                    long dTotal = total - prevTotalCore[idx];
                                    long dIdle = Math.max(0L, idle - prevIdleCore[idx]);
                                    perCoreOut[idx] = clamp(((dTotal - dIdle) * 100f) / (float) dTotal, 0f, 100f);
                                }
                                prevTotalCore[idx] = total;
                                prevIdleCore[idx] = idle;
                            }
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return overall;
    }

    private static long[] parseStatTicks(String line) {
        String[] tok = line.trim().split("\\s+");
        if (tok.length < 5) return null;
        try {
            long user = Long.parseLong(tok[1]);
            long nice = Long.parseLong(tok[2]);
            long sys = Long.parseLong(tok[3]);
            long idle = Long.parseLong(tok[4]);
            long iowait = tok.length > 5 ? Long.parseLong(tok[5]) : 0L;
            long irq = tok.length > 6 ? Long.parseLong(tok[6]) : 0L;
            long softirq = tok.length > 7 ? Long.parseLong(tok[7]) : 0L;
            long steal = tok.length > 8 ? Long.parseLong(tok[8]) : 0L;
            long total = user + nice + sys + idle + iowait + irq + softirq + steal;
            long idleAll = idle + iowait;
            return new long[] { total, idleAll };
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private float readAppProcessCpuPercent(int coreCount) {
        long nowWall = SystemClock.elapsedRealtime();
        long nowCpu = Process.getElapsedCpuTime();
        float pct = 0f;
        if (prevWallMs >= 0 && prevAppCpuMs >= 0 && nowWall > prevWallMs) {
            long dWall = nowWall - prevWallMs;
            long dCpu = Math.max(0L, nowCpu - prevAppCpuMs);
            pct = clamp((dCpu * 100f) / (float) (dWall * Math.max(1, coreCount)), 0f, 100f);
        }
        prevWallMs = nowWall;
        prevAppCpuMs = nowCpu;
        return pct;
    }

    private RamSnapshot sampleRam() {
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        long total = 0;
        long avail = 0;
        long threshold = 0;
        boolean lowMem = false;
        if (activityManager != null) {
            activityManager.getMemoryInfo(mi);
            total = mi.totalMem;
            avail = mi.availMem;
            threshold = mi.threshold;
            lowMem = mi.lowMemory;
        }

        // Parse /proc/meminfo for rich breakdown (cached, buffers, swap/ZRAM)
        long memTotalKb = -1, memFreeKb = -1, memAvailKb = -1;
        long buffersKb = -1, cachedKb = -1, sReclaimKb = -1;
        long swapTotalKb = -1, swapFreeKb = -1;
        boolean hasMemInfo = false;

        String memText = readSmallText("/proc/meminfo", 8192);
        if (memText != null && !memText.isEmpty()) {
            hasMemInfo = true;
            String[] lines = memText.split("\n");
            for (String line : lines) {
                int colon = line.indexOf(':');
                if (colon <= 0) continue;
                String key = line.substring(0, colon).trim();
                long kb = parseFirstLong(line.substring(colon + 1));
                if (kb < 0) continue;
                if ("MemTotal".equals(key)) memTotalKb = kb;
                else if ("MemFree".equals(key)) memFreeKb = kb;
                else if ("MemAvailable".equals(key)) memAvailKb = kb;
                else if ("Buffers".equals(key)) buffersKb = kb;
                else if ("Cached".equals(key)) cachedKb = kb;
                else if ("SReclaimable".equals(key)) sReclaimKb = kb;
                else if ("SwapTotal".equals(key)) swapTotalKb = kb;
                else if ("SwapFree".equals(key)) swapFreeKb = kb;
            }
        }

        if (total <= 0 && memTotalKb > 0) total = memTotalKb * 1024L;
        if (avail <= 0 && memAvailKb > 0) avail = memAvailKb * 1024L;

        long used = Math.max(0L, total - avail);
        float usedPct = total > 0 ? clamp((used * 100f) / (float) total, 0f, 100f) : 0f;

        Runtime rt = Runtime.getRuntime();
        long javaUsed = Math.max(0L, rt.totalMemory() - rt.freeMemory());
        long javaMax = rt.maxMemory();
        long nativeAlloc = 0L;
        try {
            nativeAlloc = Debug.getNativeHeapAllocatedSize();
        } catch (Throwable ignored) {
        }

        return new RamSnapshot(
            total,
            avail,
            used,
            usedPct,
            threshold,
            lowMem,
            hasMemInfo,
            memFreeKb >= 0 ? memFreeKb * 1024L : -1L,
            memAvailKb >= 0 ? memAvailKb * 1024L : -1L,
            cachedKb >= 0 ? cachedKb * 1024L : -1L,
            buffersKb >= 0 ? buffersKb * 1024L : -1L,
            sReclaimKb >= 0 ? sReclaimKb * 1024L : -1L,
            swapTotalKb >= 0 ? swapTotalKb * 1024L : -1L,
            swapFreeKb >= 0 ? swapFreeKb * 1024L : -1L,
            javaUsed,
            javaMax,
            nativeAlloc
        );
    }

    private ThermalSnapshot sampleThermal() {
        int status = -1;
        if (Build.VERSION.SDK_INT >= 29 && powerManager != null) {
            try {
                status = powerManager.getCurrentThermalStatus();
            } catch (Throwable ignored) {
            }
        }

        if (Build.VERSION.SDK_INT >= 30 && powerManager != null) {
            long now = SystemClock.elapsedRealtime();
            if (lastHeadroomMs == 0 || now - lastHeadroomMs >= 10_000L) {
                lastHeadroomMs = now;
                try {
                    float hr = powerManager.getThermalHeadroom(10);
                    if (!Float.isNaN(hr) && hr > 0f && hr < 5f) {
                        cachedHeadroom = hr;
                    }
                } catch (Throwable ignored) {
                }
            }
        }

        if (!thermalZoneScanned) {
            scanThermalZone();
            thermalZoneScanned = true;
        }
        float cpuTemp = Float.NaN;
        if (bestThermalZonePath != null) {
            String t = readFirstLine(bestThermalZonePath);
            cpuTemp = parseThermalTempC(t);
        }

        float battTemp = Float.NaN;
        int battLevel = -1;
        boolean charging = false;
        try {
            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent batt = context.registerReceiver(null, filter);
            if (batt != null) {
                int rawT = batt.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
                if (rawT != Integer.MIN_VALUE && rawT > -200 && rawT < 1500) {
                    battTemp = rawT / 10f;
                }
                int lvl = batt.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = batt.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (lvl >= 0 && scale > 0) {
                    battLevel = Math.round((lvl * 100f) / scale);
                }
                int st = batt.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
            }
        } catch (Throwable ignored) {
        }

        return new ThermalSnapshot(
            status,
            cachedHeadroom,
            cpuTemp,
            bestThermalZoneName == null ? "" : bestThermalZoneName,
            battTemp,
            battLevel,
            charging
        );
    }

    private void scanThermalZone() {
        int bestPriority = -1;
        for (int i = 0; i < 64; i++) {
            String base = "/sys/class/thermal/thermal_zone" + i;
            String type = readFirstLine(base + "/type");
            if (type == null || type.isEmpty()) continue;
            String low = type.toLowerCase(Locale.US);
            if (low.contains("batt") || low.contains("usb") || low.contains("chg")
                || low.contains("charger") || low.contains("skin") || low.contains("modem")) {
                continue;
            }
            int priority = 0;
            if (low.contains("cpuss") || low.equals("cpu") || low.startsWith("cpu-")) priority = 5;
            else if (low.contains("soc") || low.contains("tsens") || low.contains("big") || low.contains("ap_")) priority = 4;
            else if (low.contains("cpu") || low.contains("cluster")) priority = 3;
            else continue;

            if (priority <= bestPriority) continue;
            String tempPath = base + "/temp";
            float val = parseThermalTempC(readFirstLine(tempPath));
            if (!Float.isNaN(val)) {
                bestPriority = priority;
                bestThermalZonePath = tempPath;
                bestThermalZoneName = type.trim();
            }
        }
    }

    private static float parseThermalTempC(String raw) {
        if (raw == null || raw.isEmpty()) return Float.NaN;
        try {
            float v = Float.parseFloat(raw.trim());
            if (v > 1000f) v /= 1000f;
            else if (v > 150f) v /= 10f;
            if (v >= 10f && v <= 125f) return v;
        } catch (NumberFormatException ignored) {
        }
        return Float.NaN;
    }

    private DeviceSnapshot sampleDevice() {
        String mfg = safeStr(Build.MANUFACTURER);
        String model = safeStr(Build.MODEL);
        String name;
        if (!mfg.isEmpty() && !model.toLowerCase(Locale.US).startsWith(mfg.toLowerCase(Locale.US))) {
            String capMfg = Character.toUpperCase(mfg.charAt(0)) + mfg.substring(1);
            name = capMfg + " " + model;
        } else {
            name = model;
        }

        String kernel = System.getProperty("os.version");
        if (kernel == null) kernel = "";

        long storageTotal = 0;
        long storageFree = 0;
        try {
            File dataDir = Environment.getDataDirectory();
            StatFs sf = new StatFs(dataDir.getPath());
            storageTotal = sf.getTotalBytes();
            storageFree = sf.getAvailableBytes();
        } catch (Throwable ignored) {
        }

        long sysTotal = 0;
        long sysFree = 0;
        try {
            File rootDir = Environment.getRootDirectory();
            StatFs sf = new StatFs(rootDir.getPath());
            sysTotal = sf.getTotalBytes();
            sysFree = sf.getAvailableBytes();
        } catch (Throwable ignored) {
        }

        String displayRes = "";
        int displayDpi = 0;
        float displayHz = 0f;
        try {
            DisplayMetrics dm = context.getResources().getDisplayMetrics();
            displayDpi = dm.densityDpi;
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            if (wm != null) {
                @SuppressWarnings("deprecation")
                Display d = wm.getDefaultDisplay();
                if (d != null) {
                    DisplayMetrics real = new DisplayMetrics();
                    @SuppressWarnings("deprecation")
                    boolean ok = tryGetRealMetrics(d, real);
                    if (ok && real.widthPixels > 0 && real.heightPixels > 0) {
                        displayRes = real.widthPixels + " × " + real.heightPixels;
                        displayDpi = real.densityDpi;
                    } else if (dm.widthPixels > 0 && dm.heightPixels > 0) {
                        displayRes = dm.widthPixels + " × " + dm.heightPixels;
                    }
                    displayHz = d.getRefreshRate();
                }
            }
        } catch (Throwable ignored) {
        }

        return new DeviceSnapshot(
            name,
            safeStr(Build.VERSION.RELEASE),
            Build.VERSION.SDK_INT,
            safeStr(Build.VERSION.SECURITY_PATCH),
            kernel,
            SystemClock.elapsedRealtime(),
            storageTotal,
            storageFree,
            sysTotal,
            sysFree,
            displayRes,
            displayDpi,
            displayHz,
            appsMonitor.getCachedLauncherCount()
        );
    }

    @SuppressWarnings("deprecation")
    private static boolean tryGetRealMetrics(Display d, DisplayMetrics out) {
        try {
            d.getRealMetrics(out);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private int detectCoreCount() {
        int maxIdx = -1;
        // 1. Try /sys/devices/system/cpu/possible (e.g. "0-7")
        int possibleCount = parseCpuRangeCount(readFirstLine(CPU_DIR + "/possible"));
        if (possibleCount > 0) return possibleCount;

        // 2. Enumerate cpu[0-9]+ directories
        try {
            File dir = new File(CPU_DIR);
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    Matcher m = CORE_DIR_PATTERN.matcher(f.getName());
                    if (m.matches()) {
                        int idx = Integer.parseInt(m.group(1));
                        if (idx > maxIdx) maxIdx = idx;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        int fromDir = maxIdx >= 0 ? maxIdx + 1 : 0;
        int fromRuntime = Math.max(1, Runtime.getRuntime().availableProcessors());
        return Math.max(fromDir, fromRuntime);
    }

    private static int parseCpuRangeCount(String range) {
        if (range == null || range.trim().isEmpty()) return 0;
        int total = 0;
        String[] parts = range.trim().split(",");
        for (String p : parts) {
            String t = p.trim();
            int dash = t.indexOf('-');
            try {
                if (dash > 0) {
                    int a = Integer.parseInt(t.substring(0, dash).trim());
                    int b = Integer.parseInt(t.substring(dash + 1).trim());
                    if (b >= a) total += (b - a + 1);
                } else if (!t.isEmpty()) {
                    Integer.parseInt(t);
                    total += 1;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return total;
    }

    private String[] buildPolicyMap(int coreCount) {
        String[] map = new String[coreCount];
        try {
            File dir = new File(CPUFREQ_POLICY_DIR);
            File[] files = dir.listFiles();
            if (files == null) return map;
            for (File f : files) {
                if (!f.getName().startsWith("policy")) continue;
                String cpus = readFirstLine(f.getAbsolutePath() + "/related_cpus");
                if (cpus == null || cpus.isEmpty()) {
                    cpus = readFirstLine(f.getAbsolutePath() + "/affected_cpus");
                }
                if (cpus == null || cpus.isEmpty()) continue;
                String[] tokens = cpus.trim().split("\\s+");
                for (String tok : tokens) {
                    try {
                        int idx = Integer.parseInt(tok);
                        if (idx >= 0 && idx < coreCount) {
                            map[idx] = f.getAbsolutePath();
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return map;
    }

    private boolean isCoreOnline(int coreIndex) {
        if (coreIndex == 0) return true; // cpu0 is normally always online
        String raw = readFirstLine(CPU_DIR + "/cpu" + coreIndex + "/online");
        if (raw == null || raw.isEmpty()) return true;
        return !"0".equals(raw.trim());
    }

    private long readFirstFreq(int coreIndex, String... names) {
        String cpuBase = CPU_DIR + "/cpu" + coreIndex + "/cpufreq/";
        for (String name : names) {
            long val = parseFirstLong(readFirstLine(cpuBase + name));
            if (val > 0) return val;
        }
        if (policyDirByCore != null && coreIndex < policyDirByCore.length && policyDirByCore[coreIndex] != null) {
            String pBase = policyDirByCore[coreIndex] + "/";
            for (String name : names) {
                long val = parseFirstLong(readFirstLine(pBase + name));
                if (val > 0) return val;
            }
        }
        return 0L;
    }

    private static final class CpuInfoParsed {
        String hardware = "";
        String bogoMips = "";
        final String[] implementers;
        final String[] parts;

        CpuInfoParsed(int coreCount) {
            implementers = new String[coreCount];
            parts = new String[coreCount];
        }
    }

    private CpuInfoParsed parseProcCpuInfo(int coreCount) {
        CpuInfoParsed out = new CpuInfoParsed(coreCount);
        String text = readSmallText("/proc/cpuinfo", 32768);
        if (text == null || text.isEmpty()) return out;

        int currentProc = 0;
        String lastImpl = "";
        String lastPart = "";
        String[] lines = text.split("\n");
        for (String line : lines) {
            int colon = line.indexOf(':');
            if (colon <= 0) continue;
            String key = line.substring(0, colon).trim().toLowerCase(Locale.US);
            String val = line.substring(colon + 1).trim();
            if ("processor".equals(key)) {
                try {
                    currentProc = Integer.parseInt(val);
                } catch (NumberFormatException ignored) {
                }
            } else if ("hardware".equals(key) && out.hardware.isEmpty()) {
                out.hardware = val;
            } else if ("model name".equals(key) && out.hardware.isEmpty()) {
                out.hardware = val;
            } else if ("bogomips".equals(key) && out.bogoMips.isEmpty()) {
                out.bogoMips = val;
            } else if ("cpu implementer".equals(key)) {
                lastImpl = val;
                if (currentProc >= 0 && currentProc < coreCount) {
                    out.implementers[currentProc] = val;
                }
            } else if ("cpu part".equals(key)) {
                lastPart = val;
                if (currentProc >= 0 && currentProc < coreCount) {
                    out.parts[currentProc] = val;
                    if (out.implementers[currentProc] == null) {
                        out.implementers[currentProc] = lastImpl;
                    }
                }
            }
        }
        // Fill missing cores with last known part if homogeneous SoC omitted duplicates
        for (int i = 0; i < coreCount; i++) {
            if (out.parts[i] == null && !lastPart.isEmpty()) {
                out.parts[i] = lastPart;
                out.implementers[i] = lastImpl;
            }
        }
        return out;
    }

    private static String[] classifyRoles(int coreCount, long[] maxFreqs) {
        String[] roles = new String[coreCount];
        TreeMap<Long, Integer> distinct = new TreeMap<Long, Integer>();
        for (long f : maxFreqs) {
            if (f > 0) distinct.put(f, 1);
        }
        List<Long> tiers = new ArrayList<Long>(distinct.keySet());
        Collections.sort(tiers, Collections.reverseOrder());

        for (int i = 0; i < coreCount; i++) {
            long f = maxFreqs[i];
            if (f <= 0 || tiers.size() <= 1) {
                roles[i] = "CORE";
            } else if (tiers.size() >= 3) {
                if (f == tiers.get(0)) roles[i] = "PRIME";
                else if (f == tiers.get(tiers.size() - 1)) roles[i] = "LITTLE";
                else roles[i] = "BIG";
            } else {
                roles[i] = (f == tiers.get(0)) ? "BIG" : "LITTLE";
            }
        }
        return roles;
    }

    private static String buildTopologySummary(int coreCount, long[] maxFreqs, String[] archNames) {
        Map<String, Integer> counts = new HashMap<String, Integer>();
        List<String> order = new ArrayList<String>();
        for (int i = 0; i < coreCount; i++) {
            String label;
            String arch = archNames[i];
            long mhz = maxFreqs[i] > 0 ? Math.round(maxFreqs[i] / 1000.0) : 0;
            String ghzStr = mhz > 0 ? String.format(Locale.US, "%.2f GHz", mhz / 1000.0) : "";
            if (arch != null && !arch.isEmpty()) {
                label = ghzStr.isEmpty() ? arch : (arch + " @ " + ghzStr);
            } else if (!ghzStr.isEmpty()) {
                label = ghzStr;
            } else {
                label = "Core";
            }
            if (!counts.containsKey(label)) {
                counts.put(label, 1);
                order.add(label);
            } else {
                counts.put(label, counts.get(label) + 1);
            }
        }
        if (order.isEmpty()) return coreCount + " Cores";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < order.size(); i++) {
            if (i > 0) sb.append(" + ");
            String key = order.get(i);
            sb.append(counts.get(key)).append("x ").append(key);
        }
        return sb.toString();
    }

    private static String getSystemProp(String key) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method get = sp.getMethod("get", String.class, String.class);
            Object val = get.invoke(null, key, "");
            return val instanceof String ? ((String) val).trim() : "";
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String readFirstLine(String path) {
        BufferedReader br = null;
        try {
            br = new BufferedReader(new FileReader(path), 256);
            String line = br.readLine();
            return line == null ? null : line.trim();
        } catch (Throwable t) {
            return null;
        } finally {
            if (br != null) {
                try { br.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static String readSmallText(String path, int maxChars) {
        BufferedReader br = null;
        try {
            br = new BufferedReader(new FileReader(path), 2048);
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null && sb.length() < maxChars) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Throwable t) {
            return null;
        } finally {
            if (br != null) {
                try { br.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static long parseFirstLong(String text) {
        if (text == null || text.isEmpty()) return -1L;
        Matcher m = NUM_PATTERN.matcher(text);
        if (m.find()) {
            try {
                return Long.parseLong(m.group(1));
            } catch (NumberFormatException ignored) {
            }
        }
        return -1L;
    }

    private static float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }

    private static String safeStr(String s) {
        return s == null ? "" : s.trim();
    }

    private static String firstValid(String... vals) {
        return SoCDatabase.firstValid(vals);
    }

    // --- Shared formatting helpers ---

    public static String formatFreq(long kHz) {
        if (kHz <= 0) return "--";
        double mhz = kHz / 1000.0;
        if (mhz >= 1000.0) {
            return String.format(Locale.US, "%.2f GHz", mhz / 1000.0);
        }
        return String.format(Locale.US, "%.0f MHz", mhz);
    }

    public static String formatBytes(long bytes) {
        if (bytes < 0) return "--";
        double gib = bytes / (1024.0 * 1024.0 * 1024.0);
        if (gib >= 1.0) {
            return String.format(Locale.US, "%.2f GB", gib);
        }
        double mib = bytes / (1024.0 * 1024.0);
        return String.format(Locale.US, "%.0f MB", mib);
    }

    public static String formatShortGb(long bytes) {
        if (bytes < 0) return "--";
        double gib = bytes / (1024.0 * 1024.0 * 1024.0);
        if (gib >= 1.0) {
            return String.format(Locale.US, "%.1f GB", gib);
        }
        double mib = bytes / (1024.0 * 1024.0);
        return String.format(Locale.US, "%.0f MB", mib);
    }

    public static String estimatePhysicalRamTier(long usableBytes) {
        double gib = usableBytes / (1024.0 * 1024.0 * 1024.0);
        int[] tiers = { 1, 2, 3, 4, 6, 8, 12, 16, 18, 24, 32 };
        for (int t : tiers) {
            if (gib <= t * 1.04) return t + " GB";
        }
        return Math.round(gib) + " GB";
    }

    public static String formatUptime(long ms) {
        long sec = Math.max(0L, ms / 1000L);
        long days = sec / 86400L;
        long hrs = (sec % 86400L) / 3600L;
        long mins = (sec % 3600L) / 60L;
        long rem = sec % 60L;
        if (days > 0) return String.format(Locale.US, "%dd %dh %dm", days, hrs, mins);
        if (hrs > 0) return String.format(Locale.US, "%dh %dm %ds", hrs, mins, rem);
        return String.format(Locale.US, "%dm %ds", mins, rem);
    }

    public static String formatDurationShort(long ms) {
        if (ms < 0) return "--";
        long sec = ms / 1000L;
        long hrs = sec / 3600L;
        long mins = (sec % 3600L) / 60L;
        long rem = sec % 60L;
        if (hrs > 0) return String.format(Locale.US, "%dh %dm", hrs, mins);
        if (mins > 0) return String.format(Locale.US, "%dm %ds", mins, rem);
        return String.format(Locale.US, "%ds", rem);
    }

    public static String formatDataBytes(long bytes) {
        if (bytes < 0) return "--";
        if (bytes >= 1024L * 1024L * 1024L) {
            return String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
        }
        if (bytes >= 1024L * 1024L) {
            return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
        }
        if (bytes >= 1024L) {
            return String.format(Locale.US, "%.0f KB", bytes / 1024.0);
        }
        return bytes + " B";
    }

    public static String formatMah(float mah) {
        if (mah < 0f || Float.isNaN(mah)) return "--";
        if (mah >= 100f) return String.format(Locale.US, "%.0f mAh", mah);
        if (mah >= 10f) return String.format(Locale.US, "%.1f mAh", mah);
        return String.format(Locale.US, "%.2f mAh", mah);
    }

    public static String formatCount(long count) {
        if (count < 0) return "--";
        if (count >= 1_000_000L) return String.format(Locale.US, "%.2fM", count / 1_000_000.0);
        if (count >= 1_000L) return String.format(Locale.US, "%.1fK", count / 1_000.0);
        return String.valueOf(count);
    }

    private static final class Api31Soc {
        static String model() {
            try { return Build.SOC_MODEL; } catch (Throwable t) { return ""; }
        }
        static String manufacturer() {
            try { return Build.SOC_MANUFACTURER; } catch (Throwable t) { return ""; }
        }
    }
}
