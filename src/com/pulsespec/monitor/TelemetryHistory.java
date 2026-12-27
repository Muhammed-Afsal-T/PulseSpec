package com.pulsespec.monitor;

import android.os.SystemClock;

import com.pulsespec.monitor.HardwareModels.CpuSource;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;

/**
 * Plain ring-buffer data store for 60-sample telemetry traces.
 * Updated continuously on the sampler path so charts stay populated while screens are hidden.
 */
public final class TelemetryHistory {

    public static final int CAPACITY = 60;

    public static final class Series {
        final float[] values = new float[CAPACITY];
        int count = 0;
        int head = 0;
        private boolean hasValid = false;

        public synchronized void push(float v) {
            float clean = (Float.isNaN(v) || Float.isInfinite(v)) ? 0f : Math.max(0f, v);
            values[head] = clean;
            head = (head + 1) % CAPACITY;
            if (count < CAPACITY) count++;
            hasValid = true;
        }

        public synchronized void clear() {
            count = 0;
            head = 0;
            hasValid = false;
        }

        public synchronized int size() {
            return count;
        }

        public synchronized boolean hasData() {
            return hasValid && count > 0;
        }

        public synchronized int copyChronological(float[] out) {
            int n = Math.min(count, out.length);
            int start = (head - n + CAPACITY) % CAPACITY;
            for (int i = 0; i < n; i++) {
                out[i] = values[(start + i) % CAPACITY];
            }
            return n;
        }

        public synchronized float min() {
            if (count == 0) return 0f;
            float m = Float.MAX_VALUE;
            int start = (head - count + CAPACITY) % CAPACITY;
            for (int i = 0; i < count; i++) {
                float v = values[(start + i) % CAPACITY];
                if (v < m) m = v;
            }
            return m == Float.MAX_VALUE ? 0f : m;
        }

        public synchronized float max() {
            if (count == 0) return 0f;
            float m = 0f;
            int start = (head - count + CAPACITY) % CAPACITY;
            for (int i = 0; i < count; i++) {
                float v = values[(start + i) % CAPACITY];
                if (v > m) m = v;
            }
            return m;
        }

        public synchronized float avg() {
            if (count == 0) return 0f;
            float s = 0f;
            int start = (head - count + CAPACITY) % CAPACITY;
            for (int i = 0; i < count; i++) {
                s += values[(start + i) % CAPACITY];
            }
            return s / count;
        }
    }

    public final Series cpu = new Series();
    public final Series ram = new Series();
    public final Series batteryCurrentMa = new Series();
    public final Series netDownBps = new Series();
    public final Series netUpBps = new Series();

    public volatile long lastSampleElapsedMs = 0L;
    public volatile long intervalMs = 1000L;

    public void record(TelemetrySnapshot snap, long pollIntervalMs) {
        if (snap == null) return;
        this.intervalMs = Math.max(250L, pollIntervalMs);
        this.lastSampleElapsedMs = SystemClock.elapsedRealtime();

        if (snap.cpu.source != CpuSource.APP_PROCESS) {
            cpu.push(Math.min(100f, snap.cpu.usagePercent));
        }
        if (snap.ram.totalBytes > 0) {
            ram.push(Math.min(100f, snap.ram.usedPercent));
        }
        if (!Float.isNaN(snap.battery.currentNowMa)) {
            batteryCurrentMa.push(Math.abs(snap.battery.currentNowMa));
        }
        netDownBps.push((float) Math.max(0.0, snap.network.downBps));
        netUpBps.push((float) Math.max(0.0, snap.network.upBps));
    }

    public void clearNetwork() {
        netDownBps.clear();
        netUpBps.clear();
    }
}
