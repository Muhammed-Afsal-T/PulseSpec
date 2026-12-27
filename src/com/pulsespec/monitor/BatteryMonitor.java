package com.pulsespec.monitor;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;

import com.pulsespec.monitor.HardwareModels.BatterySnapshot;

import java.io.BufferedReader;
import java.io.FileReader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * Detailed battery & mAh telemetry monitor.
 * Handles OEM unit quirks (µA vs mA, µAh vs mAh, inverted sign conventions),
 * PowerProfile/sysfs design capacity probing, health %, cycle count (API 34+),
 * and live session mAh consumed / charged tracking.
 */
final class BatteryMonitor {

    private static final String EXTRA_CYCLE_COUNT_STR = "android.os.extra.CYCLE_COUNT";

    private final Context context;
    private final BatteryManager batteryManager;
    private final PowerManager powerManager;

    private boolean staticProbed = false;
    private float designCapacityMah = -1f;
    private String designCapSource = "";
    private float fullCapacityMah = -1f;
    private int sysfsCycleCount = -1;

    // Session tracking state
    private boolean sessionInitialized = false;
    private long sessionStartElapsedMs = 0L;
    private int sessionStartLevel = -1;
    private float sessionUsedMah = 0f;
    private float sessionChargedMah = 0f;
    private String sessionSource = "";
    private long lastSampleElapsedMs = -1L;
    private float lastCounterMah = -1f;
    private volatile boolean dualCellEnabled = false;

    BatteryMonitor(Context context) {
        this.context = context.getApplicationContext();
        BatteryManager bm = null;
        PowerManager pm = null;
        try {
            bm = (BatteryManager) this.context.getSystemService(Context.BATTERY_SERVICE);
        } catch (Throwable ignored) {
        }
        try {
            pm = (PowerManager) this.context.getSystemService(Context.POWER_SERVICE);
        } catch (Throwable ignored) {
        }
        this.batteryManager = bm;
        this.powerManager = pm;
    }

    void setDualCellEnabled(boolean enabled) {
        this.dualCellEnabled = enabled;
    }

    synchronized void resetSession() {
        sessionInitialized = false;
        sessionUsedMah = 0f;
        sessionChargedMah = 0f;
        lastSampleElapsedMs = -1L;
        lastCounterMah = -1f;
        sessionStartLevel = -1;
        sessionStartElapsedMs = SystemClock.elapsedRealtime();
    }

    synchronized BatterySnapshot sample() {
        if (!staticProbed) {
            probeStaticCapacities();
            staticProbed = true;
        }

        int level = -1;
        int status = BatteryManager.BATTERY_STATUS_UNKNOWN;
        int health = BatteryManager.BATTERY_HEALTH_UNKNOWN;
        int plugged = 0;
        String technology = "";
        float tempC = Float.NaN;
        int voltageMv = -1;
        int cycleCount = sysfsCycleCount;

        try {
            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent batt = context.registerReceiver(null, filter);
            if (batt != null) {
                int rawLvl = batt.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = batt.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (rawLvl >= 0 && scale > 0) {
                    level = Math.max(0, Math.min(100, Math.round((rawLvl * 100f) / scale)));
                }
                status = batt.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN);
                health = batt.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN);
                plugged = batt.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
                String tech = batt.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
                if (tech != null) technology = tech.trim();

                int rawT = batt.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
                if (rawT != Integer.MIN_VALUE && rawT > -200 && rawT < 1500) {
                    tempC = rawT / 10f;
                }
                int rawV = batt.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
                if (rawV > 0) {
                    // Some quirky devices report volts in µV or V; standard Android is mV (2500..15000)
                    if (rawV > 100_000) voltageMv = Math.round(rawV / 1000f);
                    else if (rawV > 100) voltageMv = rawV;
                    else voltageMv = rawV * 1000;
                }
                if (Build.VERSION.SDK_INT >= 34) {
                    int cc = batt.getIntExtra(EXTRA_CYCLE_COUNT_STR, -1);
                    if (cc > 0) cycleCount = cc;
                }
            }
        } catch (Throwable ignored) {
        }

        // Refresh cycle count from sysfs if intent didn't provide it
        if (cycleCount <= 0) {
            int cc = readSysfsInt("/sys/class/power_supply/battery/cycle_count");
            if (cc > 0 && cc < 20000) cycleCount = cc;
        }

        boolean charging = (status == BatteryManager.BATTERY_STATUS_CHARGING)
            || (status == BatteryManager.BATTERY_STATUS_FULL)
            || (plugged > 0 && status != BatteryManager.BATTERY_STATUS_DISCHARGING
                && status != BatteryManager.BATTERY_STATUS_NOT_CHARGING);

        boolean powerSave = false;
        if (powerManager != null) {
            try {
                powerSave = powerManager.isPowerSaveMode();
            } catch (Throwable ignored) {
            }
        }

        // Instant & average current (normalized to mA, +charging / -discharging)
        float currentNowMa = Float.NaN;
        float currentAvgMa = Float.NaN;
        float chargeCounterMah = -1f;
        float energyWh = -1f;

        if (batteryManager != null) {
            try {
                int rawNow = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                if (rawNow != 0 && rawNow != Integer.MIN_VALUE && rawNow != Integer.MAX_VALUE) {
                    float ma = normalizeCurrentMa(rawNow);
                    currentNowMa = applyChargeSign(ma, status, plugged);
                }
            } catch (Throwable ignored) {
            }

            try {
                int rawAvg = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE);
                if (rawAvg != 0 && rawAvg != Integer.MIN_VALUE && rawAvg != Integer.MAX_VALUE) {
                    float ma = normalizeCurrentMa(rawAvg);
                    currentAvgMa = applyChargeSign(ma, status, plugged);
                }
            } catch (Throwable ignored) {
            }

            try {
                int rawCc = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
                chargeCounterMah = normalizeCapacityMah(rawCc);
            } catch (Throwable ignored) {
            }

            try {
                long rawEnergyNwh = batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER);
                if (rawEnergyNwh > 0 && rawEnergyNwh != Long.MAX_VALUE) {
                    energyWh = (float) (rawEnergyNwh / 1_000_000_000.0);
                }
            } catch (Throwable ignored) {
            }
        }

        // Fallback current from sysfs if BatteryManager returned 0/unsupported
        if (Float.isNaN(currentNowMa)) {
            long sysCurr = readSysfsLong("/sys/class/power_supply/battery/current_now");
            if (sysCurr != 0 && sysCurr != Long.MIN_VALUE) {
                float ma = normalizeCurrentMa(sysCurr);
                currentNowMa = applyChargeSign(ma, status, plugged);
            }
        }

        // Power in Watts
        float powerWatts = Float.NaN;
        if (!Float.isNaN(currentNowMa) && voltageMv > 0) {
            powerWatts = Math.abs((voltageMv / 1000f) * (currentNowMa / 1000f));
        }

        // If design capacity still unknown, derive from charge_counter / level (when level >= 15%)
        float effDesignMah = designCapacityMah;
        String effDesignSource = designCapSource;
        if (effDesignMah <= 0f && chargeCounterMah > 0f && level >= 15) {
            float est = chargeCounterMah / (level / 100f);
            if (est >= 1000f && est <= 25000f) {
                effDesignMah = est;
                effDesignSource = "estimated";
            }
        }

        // Refresh charge_full if available
        if (fullCapacityMah <= 0f) {
            float cf = readSysfsCapacityMah("/sys/class/power_supply/battery/charge_full");
            if (cf > 0f) fullCapacityMah = cf;
        }

        // Battery health % (when both full & design exist and are sane)
        float healthPct = -1f;
        if (fullCapacityMah > 0f && effDesignMah > 0f) {
            float pct = (fullCapacityMah * 100f) / effDesignMah;
            if (pct >= 20f && pct <= 125f) {
                healthPct = Math.min(100f, pct);
            }
        }

        // Reference full capacity for remaining / used-since-100% math
        float fullRefMah = fullCapacityMah > 0f ? fullCapacityMah : effDesignMah;

        float remainingMah = -1f;
        boolean remainingEstimated = false;
        if (chargeCounterMah > 0f) {
            remainingMah = chargeCounterMah;
            remainingEstimated = false;
        } else if (fullRefMah > 0f && level >= 0) {
            remainingMah = fullRefMah * (level / 100f);
            remainingEstimated = true;
        }

        float usedSinceFullMah = -1f;
        if (fullRefMah > 0f && remainingMah >= 0f) {
            usedSinceFullMah = Math.max(0f, fullRefMah - remainingMah);
        } else if (fullRefMah > 0f && level >= 0) {
            usedSinceFullMah = Math.max(0f, fullRefMah * ((100 - level) / 100f));
        }

        // Session mAh tracking (prefers fuel-gauge charge_counter delta, falls back to current integration)
        long nowElapsed = SystemClock.elapsedRealtime();
        if (!sessionInitialized) {
            sessionInitialized = true;
            sessionStartElapsedMs = nowElapsed;
            sessionStartLevel = level;
            lastSampleElapsedMs = nowElapsed;
            lastCounterMah = chargeCounterMah;
            sessionSource = chargeCounterMah > 0f ? "charge_counter" : (!Float.isNaN(currentNowMa) ? "current_int" : "");
        } else {
            long dtMs = Math.max(0L, nowElapsed - lastSampleElapsedMs);
            if (chargeCounterMah > 0f && lastCounterMah > 0f) {
                float delta = lastCounterMah - chargeCounterMah;
                if (Math.abs(delta) >= 0.01f && Math.abs(delta) < 10000f) {
                    if (delta > 0f) sessionUsedMah += delta;
                    else sessionChargedMah += (-delta);
                }
                sessionSource = "charge_counter";
                lastCounterMah = chargeCounterMah;
            } else if (!Float.isNaN(currentNowMa) && dtMs > 0L && dtMs <= 10_000L) {
                // Clamp dt <= 10s so deep sleep gaps don't invent inaccurate integrated mAh
                float deltaMah = Math.abs(currentNowMa) * (dtMs / 3_600_000f);
                if (currentNowMa < 0f) sessionUsedMah += deltaMah;
                else if (currentNowMa > 0f) sessionChargedMah += deltaMah;
                sessionSource = "current_int";
            }
            lastSampleElapsedMs = nowElapsed;
        }
        long sessionDurationMs = Math.max(0L, nowElapsed - sessionStartElapsedMs);

        // ETA to full (API 28+) or estimated time remaining to empty
        long etaMs = -1L;
        boolean etaIsCharging = false;
        boolean etaIsSystem = false;
        if (status == BatteryManager.BATTERY_STATUS_CHARGING && Build.VERSION.SDK_INT >= 28 && batteryManager != null) {
            long t = Api28Battery.computeChargeTimeRemaining(batteryManager);
            if (t > 0L) {
                etaMs = t;
                etaIsCharging = true;
                etaIsSystem = true;
            }
        } else if (!charging && remainingMah > 0f) {
            float drawMa = !Float.isNaN(currentAvgMa) && Math.abs(currentAvgMa) > 30f
                ? Math.abs(currentAvgMa)
                : (!Float.isNaN(currentNowMa) && Math.abs(currentNowMa) > 30f ? Math.abs(currentNowMa) : -1f);
            if (drawMa > 0f) {
                float hrs = remainingMah / drawMa;
                if (hrs > 0f && hrs < 120f) {
                    etaMs = Math.round(hrs * 3_600_000f);
                    etaIsCharging = false;
                    etaIsSystem = false;
                }
            }
        }

        float mult = dualCellEnabled ? 2f : 1f;
        int outVoltageMv = voltageMv > 0 ? Math.round(voltageMv * mult) : -1;
        float outPowerWatts = powerWatts;
        if (!Float.isNaN(currentNowMa) && outVoltageMv > 0) {
            outPowerWatts = Math.abs((outVoltageMv / 1000f) * (currentNowMa / 1000f));
        }

        return new BatterySnapshot(
            level,
            charging,
            powerSave,
            status,
            health,
            plugged,
            technology,
            tempC,
            outVoltageMv,
            currentNowMa,
            currentAvgMa,
            outPowerWatts,
            effDesignMah > 0f ? effDesignMah * mult : -1f,
            effDesignSource,
            fullCapacityMah > 0f ? fullCapacityMah * mult : -1f,
            healthPct,
            remainingMah >= 0f ? remainingMah * mult : -1f,
            remainingEstimated,
            usedSinceFullMah >= 0f ? usedSinceFullMah * mult : -1f,
            sessionUsedMah * mult,
            sessionChargedMah * mult,
            sessionStartLevel,
            sessionDurationMs,
            sessionSource,
            cycleCount,
            etaMs,
            etaIsCharging,
            etaIsSystem,
            energyWh
        );
    }

    private void probeStaticCapacities() {
        // 1. Try sysfs charge_full_design first (often exact hardware value when readable)
        float sysDesign = readSysfsCapacityMah("/sys/class/power_supply/battery/charge_full_design");
        if (sysDesign <= 0f) {
            sysDesign = readSysfsCapacityMah("/sys/class/power_supply/bms/charge_full_design");
        }
        if (sysDesign > 0f) {
            designCapacityMah = sysDesign;
            designCapSource = "sysfs";
        }

        // 2. Try hidden PowerProfile reflection (works on many OEM ROMs)
        if (designCapacityMah <= 0f) {
            float ppCap = readPowerProfileCapacityMah();
            if (ppCap > 0f) {
                designCapacityMah = ppCap;
                designCapSource = "power_profile";
            }
        }

        // 3. Try sysfs charge_full (current maximum capacity)
        float sysFull = readSysfsCapacityMah("/sys/class/power_supply/battery/charge_full");
        if (sysFull <= 0f) {
            sysFull = readSysfsCapacityMah("/sys/class/power_supply/bms/charge_full");
        }
        if (sysFull > 0f) {
            fullCapacityMah = sysFull;
        }

        int cc = readSysfsInt("/sys/class/power_supply/battery/cycle_count");
        if (cc > 0 && cc < 20000) {
            sysfsCycleCount = cc;
        }
    }

    private float readPowerProfileCapacityMah() {
        try {
            Class<?> ppClass = Class.forName("com.android.internal.os.PowerProfile");
            Constructor<?> ctor = ppClass.getConstructor(Context.class);
            Object instance = ctor.newInstance(context);
            try {
                Method m = ppClass.getMethod("getBatteryCapacity");
                Object res = m.invoke(instance);
                if (res instanceof Double) {
                    float v = ((Double) res).floatValue();
                    if (v >= 1000f && v <= 25000f) return v;
                }
            } catch (Throwable ignored) {
            }
            Method avg = ppClass.getMethod("getAveragePower", String.class);
            Object res = avg.invoke(instance, "battery.capacity");
            if (res instanceof Double) {
                float v = ((Double) res).floatValue();
                if (v >= 1000f && v <= 25000f) return v;
            }
        } catch (Throwable ignored) {
        }
        return -1f;
    }

    private static float normalizeCurrentMa(long raw) {
        double abs = Math.abs((double) raw);
        if (abs >= 15_000.0) {
            return (float) (raw / 1000.0);
        }
        return (float) raw;
    }

    private static float applyChargeSign(float ma, int status, int plugged) {
        float abs = Math.abs(ma);
        if (status == BatteryManager.BATTERY_STATUS_CHARGING) {
            return abs;
        }
        if (status == BatteryManager.BATTERY_STATUS_DISCHARGING
            || (plugged == 0 && status != BatteryManager.BATTERY_STATUS_FULL)) {
            return -abs;
        }
        return ma;
    }

    private static float normalizeCapacityMah(long raw) {
        if (raw <= 0 || raw == Long.MAX_VALUE || raw == Integer.MAX_VALUE) return -1f;
        if (raw > 100_000L) {
            float mah = raw / 1000f;
            return (mah >= 50f && mah <= 25000f) ? mah : -1f;
        }
        if (raw >= 50L && raw <= 25000L) {
            return (float) raw;
        }
        return -1f;
    }

    private static float readSysfsCapacityMah(String path) {
        long val = readSysfsLong(path);
        return normalizeCapacityMah(val);
    }

    private static int readSysfsInt(String path) {
        long v = readSysfsLong(path);
        return (v == Long.MIN_VALUE || v > Integer.MAX_VALUE || v < Integer.MIN_VALUE) ? -1 : (int) v;
    }

    private static long readSysfsLong(String path) {
        BufferedReader br = null;
        try {
            br = new BufferedReader(new FileReader(path), 128);
            String line = br.readLine();
            if (line == null) return Long.MIN_VALUE;
            return Long.parseLong(line.trim());
        } catch (Throwable ignored) {
            return Long.MIN_VALUE;
        } finally {
            if (br != null) {
                try { br.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static final class Api28Battery {
        static long computeChargeTimeRemaining(BatteryManager bm) {
            try {
                return bm.computeChargeTimeRemaining();
            } catch (Throwable ignored) {
                return -1L;
            }
        }
    }
}
