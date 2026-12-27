package com.pulsespec.monitor.screen;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.RowItem;
import com.pulsespec.monitor.ui.SectionGroup;
import com.pulsespec.monitor.ui.UiFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Real-time sensor readout screen (Accelerometer, Gyroscope, Magnetometer, Light, Proximity, Barometer, etc.).
 * Automatically registers listeners only while visible and unregisters on back/pause to save battery.
 */
public final class SensorsScreen implements Screen, SensorEventListener {

    private final Context ctx;
    private AppTheme theme;
    private final SensorManager sensorManager;

    private final LinearLayout root;
    private final LinearLayout headerBar;
    private final TextView headerTitle;
    private final LinearLayout content;
    private final Map<Integer, RowItem> liveRows = new HashMap<Integer, RowItem>();
    private boolean registered = false;
    private long lastUiMs = 0L;

    public SensorsScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;
        this.sensorManager = (SensorManager) ctx.getSystemService(Context.SENSOR_SERVICE);

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        headerBar = UiFactory.detailHeader(ctx, theme, ctx.getString(R.string.tools_sensors),
            new View.OnClickListener() {
                @Override public void onClick(View v) {
                    stopListening();
                    nav.goBack();
                }
            }, null);
        headerTitle = (TextView) headerBar.getChildAt(1);
        root.addView(headerBar);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S8),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S32));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        buildSensorList();
    }

    private void buildSensorList() {
        content.removeAllViews();
        liveRows.clear();

        if (sensorManager == null) {
            content.addView(UiFactory.body(ctx, theme, ctx.getString(R.string.sensors_none), theme.textSecondary));
            return;
        }
        List<Sensor> all = sensorManager.getSensorList(Sensor.TYPE_ALL);
        if (all == null || all.isEmpty()) {
            content.addView(UiFactory.body(ctx, theme, ctx.getString(R.string.sensors_none), theme.textSecondary));
            return;
        }

        TextView countLabel = UiFactory.caption(ctx, theme,
            ctx.getString(R.string.sensors_count, all.size()), theme.textSecondary);
        content.addView(countLabel);

        SectionGroup group = new SectionGroup(ctx, theme);
        for (Sensor s : all) {
            RowItem r = group.addRow(ctx, theme, cleanName(s.getName()), false);
            r.setSubtitle(s.getVendor() + " · " + String.format(Locale.US, "%.2f mA", s.getPower()));
            r.setValue("--");
            if (!liveRows.containsKey(s.getType())) {
                liveRows.put(s.getType(), r);
            }
        }
        group.refreshDividers();
        content.addView(group.container, UiFactory.blockTopMargin(theme, AppTheme.S12));
    }

    private static String cleanName(String n) {
        return n == null ? "Sensor" : n.trim();
    }

    public void startListening() {
        if (registered || sensorManager == null) return;
        registered = true;
        int[] types = {
            Sensor.TYPE_ACCELEROMETER,
            Sensor.TYPE_GYROSCOPE,
            Sensor.TYPE_MAGNETIC_FIELD,
            Sensor.TYPE_LIGHT,
            Sensor.TYPE_PROXIMITY,
            Sensor.TYPE_PRESSURE,
            Sensor.TYPE_GRAVITY,
            Sensor.TYPE_LINEAR_ACCELERATION,
            Sensor.TYPE_STEP_COUNTER,
            Sensor.TYPE_AMBIENT_TEMPERATURE,
            Sensor.TYPE_RELATIVE_HUMIDITY
        };
        for (int t : types) {
            try {
                Sensor s = sensorManager.getDefaultSensor(t);
                if (s != null) {
                    sensorManager.registerListener(this, s, SensorManager.SENSOR_DELAY_UI);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    public void stopListening() {
        if (!registered || sensorManager == null) return;
        registered = false;
        try {
            sensorManager.unregisterListener(this);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event == null || event.sensor == null || event.values == null) return;
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastUiMs < 80L) return;
        lastUiMs = now;

        RowItem row = liveRows.get(event.sensor.getType());
        if (row == null) return;
        row.setValue(formatValues(event.sensor.getType(), event.values));
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private static String formatValues(int type, float[] v) {
        if (v.length == 0) return "--";
        switch (type) {
            case Sensor.TYPE_LIGHT:
                return String.format(Locale.US, "%.0f lx", v[0]);
            case Sensor.TYPE_PROXIMITY:
                return String.format(Locale.US, "%.1f cm", v[0]);
            case Sensor.TYPE_PRESSURE:
                return String.format(Locale.US, "%.1f hPa", v[0]);
            case Sensor.TYPE_STEP_COUNTER:
                return String.format(Locale.US, "%.0f", v[0]);
            case Sensor.TYPE_AMBIENT_TEMPERATURE:
                return String.format(Locale.US, "%.1f °C", v[0]);
            case Sensor.TYPE_RELATIVE_HUMIDITY:
                return String.format(Locale.US, "%.0f%%", v[0]);
            default:
                if (v.length >= 3) {
                    return String.format(Locale.US, "%.1f, %.1f, %.1f", v[0], v[1], v[2]);
                }
                return String.format(Locale.US, "%.2f", v[0]);
        }
    }

    @Override public View getView() { return root; }

    @Override
    public void render(TelemetrySnapshot snapshot, TelemetryHistory history, boolean animate) {
        startListening();
    }

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        ((ImageView) headerBar.getChildAt(0)).setImageDrawable(theme.icon(ctx, R.drawable.ic_back, theme.textPrimary));
        headerBar.getChildAt(0).setBackground(theme.rippleBorderless());
        headerTitle.setTypeface(theme.fontSemiBold);
        headerTitle.setTextColor(theme.textPrimary);
        buildSensorList();
    }

    @Override
    public void stopAnimations() {
        stopListening();
    }
}
