package com.pulsespec.monitor;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.pulsespec.monitor.HardwareModels.CpuSource;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.SafeLog;

import java.util.Locale;

/**
 * Optional draggable Floating Monitor overlay showing live FPS, CPU%, temperature, and battery mA.
 * Runs only while explicitly enabled by the user with SYSTEM_ALERT_WINDOW granted.
 */
public final class FloatingMonitorService extends Service {

    private static volatile boolean running = false;

    public static boolean isRunning() {
        return running;
    }

    private WindowManager windowManager;
    private LinearLayout overlayView;
    private TextView readoutText;
    private WindowManager.LayoutParams params;
    private AppTheme theme;

    private SystemTelemetry telemetry;
    private HandlerThread workerThread;
    private Handler workerHandler;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private long lastFrameNs = 0L;
    private int frameCount = 0;
    private int currentFps = 0;

    private final Choreographer.FrameCallback fpsCallback = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long frameTimeNanos) {
            if (!running) return;
            if (lastFrameNs == 0L) {
                lastFrameNs = frameTimeNanos;
                frameCount = 0;
            } else {
                frameCount++;
                long diffNs = frameTimeNanos - lastFrameNs;
                if (diffNs >= 1_000_000_000L) {
                    currentFps = Math.round((frameCount * 1_000_000_000f) / diffNs);
                    frameCount = 0;
                    lastFrameNs = frameTimeNanos;
                }
            }
            try {
                Choreographer.getInstance().postFrameCallback(this);
            } catch (Throwable ignored) {
            }
        }
    };

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running || telemetry == null) return;
            try {
                final TelemetrySnapshot s = telemetry.sample();
                final int fps = currentFps;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!running || readoutText == null) return;
                        StringBuilder sb = new StringBuilder();
                        if (fps > 0) sb.append(fps).append(" fps");
                        if (s.cpu.source != CpuSource.APP_PROCESS) {
                            if (sb.length() > 0) sb.append(" · ");
                            sb.append(String.format(Locale.US, "CPU %.0f%%", s.cpu.usagePercent));
                        } else if (s.cpu.peakCurFreqKHz > 0) {
                            if (sb.length() > 0) sb.append(" · ");
                            sb.append(SystemTelemetry.formatFreq(s.cpu.peakCurFreqKHz));
                        }
                        float t = !Float.isNaN(s.thermal.cpuZoneTempC) ? s.thermal.cpuZoneTempC : s.battery.tempC;
                        if (!Float.isNaN(t)) {
                            if (sb.length() > 0) sb.append(" · ");
                            sb.append(String.format(Locale.US, "%.0f °C", t));
                        }
                        if (!Float.isNaN(s.battery.currentNowMa)) {
                            if (sb.length() > 0) sb.append(" · ");
                            sb.append(String.format(Locale.US, "%+.0f mA", s.battery.currentNowMa));
                        }
                        AppTheme.setTextIfChanged(readoutText, sb.length() > 0 ? sb.toString() : "PulseSpec");
                    }
                });
            } catch (Throwable t) {
                SafeLog.warn("floatingPoll", t);
            }
            if (running && workerHandler != null) {
                workerHandler.postDelayed(this, 1000L);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            SharedPreferences prefs = getSharedPreferences("pulsespec_prefs", Context.MODE_PRIVATE);
            int mode = prefs.getInt("theme_mode", AppTheme.MODE_SYSTEM);
            boolean dual = prefs.getBoolean("dual_cell", false);
            theme = AppTheme.create(this, mode);

            telemetry = new SystemTelemetry(this);
            telemetry.setDualCellEnabled(dual);

            windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            if (windowManager == null) {
                stopSelf();
                return;
            }

            overlayView = new LinearLayout(this);
            overlayView.setOrientation(LinearLayout.HORIZONTAL);
            overlayView.setGravity(Gravity.CENTER_VERTICAL);
            overlayView.setBackground(theme.roundedSurface(99f));
            overlayView.setPadding(theme.dp(AppTheme.S12), theme.dp(6), theme.dp(6), theme.dp(6));

            readoutText = new TextView(this);
            readoutText.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_MIN);
            readoutText.setTypeface(theme.fontMedium);
            readoutText.setTextColor(theme.textPrimary);
            readoutText.setText("PulseSpec");
            AppTheme.enableTabularNums(readoutText);
            overlayView.addView(readoutText);

            ImageView close = new ImageView(this);
            close.setImageDrawable(theme.icon(this, R.drawable.ic_close, theme.textTertiary));
            close.setContentDescription(getString(R.string.close));
            int cSize = theme.dp(28);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(cSize, cSize);
            cLp.leftMargin = theme.dp(6);
            close.setPadding(theme.dp(6), theme.dp(6), theme.dp(6), theme.dp(6));
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { stopSelf(); }
            });
            overlayView.addView(close, cLp);

            @SuppressWarnings("deprecation")
            int winType = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

            params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                winType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            );
            params.gravity = Gravity.TOP | Gravity.START;
            params.x = theme.dp(16);
            params.y = theme.dp(96);

            overlayView.setOnTouchListener(new View.OnTouchListener() {
                int initX, initY;
                float touchX, touchY;
                @Override
                public boolean onTouch(View v, MotionEvent ev) {
                    switch (ev.getAction()) {
                        case MotionEvent.ACTION_DOWN:
                            initX = params.x;
                            initY = params.y;
                            touchX = ev.getRawX();
                            touchY = ev.getRawY();
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            params.x = initX + Math.round(ev.getRawX() - touchX);
                            params.y = initY + Math.round(ev.getRawY() - touchY);
                            try {
                                windowManager.updateViewLayout(overlayView, params);
                            } catch (Throwable ignored) {}
                            return true;
                        default:
                            return false;
                    }
                }
            });

            windowManager.addView(overlayView, params);
            running = true;

            workerThread = new HandlerThread("pulsespec-overlay");
            workerThread.start();
            workerHandler = new Handler(workerThread.getLooper());
            workerHandler.post(pollRunnable);
            Choreographer.getInstance().postFrameCallback(fpsCallback);
        } catch (Throwable t) {
            SafeLog.warn("FloatingMonitorService", t);
            running = false;
            stopSelf();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        try {
            Choreographer.getInstance().removeFrameCallback(fpsCallback);
        } catch (Throwable ignored) {}
        mainHandler.removeCallbacksAndMessages(null);
        if (workerHandler != null) {
            workerHandler.removeCallbacksAndMessages(null);
            workerHandler = null;
        }
        if (workerThread != null) {
            workerThread.quitSafely();
            workerThread = null;
        }
        if (windowManager != null && overlayView != null) {
            try { windowManager.removeView(overlayView); } catch (Throwable ignored) {}
            overlayView = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
