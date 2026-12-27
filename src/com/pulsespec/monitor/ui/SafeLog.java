package com.pulsespec.monitor.ui;

import android.util.Log;

/**
 * Logs internal telemetry errors to logcat instead of leaking raw exception strings onto UI screens.
 */
public final class SafeLog {
    private static final String TAG = "PulseSpec";

    public static void warn(String area, Throwable t) {
        try {
            Log.w(TAG, area + ": " + (t != null ? t.getMessage() : "unknown"), t);
        } catch (Throwable ignored) {
        }
    }

    private SafeLog() {}
}
