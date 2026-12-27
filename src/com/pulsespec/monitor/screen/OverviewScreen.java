package com.pulsespec.monitor.screen;

import android.content.Context;
import android.os.BatteryManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.pulsespec.monitor.HardwareModels.BatterySnapshot;
import com.pulsespec.monitor.HardwareModels.CpuSnapshot;
import com.pulsespec.monitor.HardwareModels.CpuSource;
import com.pulsespec.monitor.HardwareModels.DeviceSnapshot;
import com.pulsespec.monitor.HardwareModels.NetworkSnapshot;
import com.pulsespec.monitor.HardwareModels.RamSnapshot;
import com.pulsespec.monitor.NetworkMonitor;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.SystemTelemetry;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.LiveTraceView;
import com.pulsespec.monitor.ui.NumberTween;
import com.pulsespec.monitor.ui.RowItem;
import com.pulsespec.monitor.ui.SectionGroup;
import com.pulsespec.monitor.ui.UiFactory;

import java.util.Locale;

/**
 * PulseSpec 2.0 Overview screen: designed to fit on one 360 x 800dp screen.
 * Calm hero card with CPU + Memory figures and a single shared 60-second live trace,
 * followed by one quiet grouped navigation list.
 */
public final class OverviewScreen implements Screen {

    private final Context ctx;
    private final ScreenNavigator nav;
    private AppTheme theme;

    private final ScrollView scroll;
    private final LinearLayout content;
    private final TextView titleView;
    private final ImageView settingsBtn;
    private final TextView subtitleView;

    private final LinearLayout heroCard;
    private final LinearLayout cpuCol;
    private final LinearLayout memCol;
    private final TextView cpuLabel;
    private final TextView cpuValue;
    private final TextView memLabel;
    private final TextView memValue;
    private final LiveTraceView traceView;

    private final SectionGroup navGroup;
    private final RowItem rowMemory;
    private final RowItem rowStorage;
    private final RowItem rowBattery;
    private final RowItem rowNetwork;
    private final RowItem rowTemp;
    private final RowItem rowDevice;

    private final NumberTween cpuTween = new NumberTween();
    private final NumberTween memTween = new NumberTween();
    private TelemetrySnapshot lastSnap;
    private TelemetryHistory lastHistory;

    public OverviewScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;
        this.nav = nav;

        scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(false);

        content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S12),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S24));

        // Header: PulseSpec + Settings icon
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleWrap = new LinearLayout(ctx);
        titleWrap.setOrientation(LinearLayout.VERTICAL);
        titleWrap.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        titleView = UiFactory.title(ctx, theme, ctx.getString(R.string.app_name));
        titleWrap.addView(titleView);

        subtitleView = UiFactory.caption(ctx, theme, "", theme.textSecondary);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = theme.dp(2);
        titleWrap.addView(subtitleView, subLp);
        header.addView(titleWrap);

        settingsBtn = UiFactory.iconButton(ctx, theme, R.drawable.ic_settings, theme.textSecondary,
            ctx.getString(R.string.settings), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    nav.openDetail(ScreenNavigator.DETAIL_SETTINGS);
                }
            });
        header.addView(settingsBtn);
        content.addView(header);

        // Hero Card: CPU + Memory + single shared 60s live trace
        heroCard = new LinearLayout(ctx);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setBackground(theme.roundedSurface(AppTheme.R_HERO));
        heroCard.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S20),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S16));
        LinearLayout.LayoutParams hcLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hcLp.topMargin = theme.dp(AppTheme.S16);

        LinearLayout numsRow = new LinearLayout(ctx);
        numsRow.setOrientation(LinearLayout.HORIZONTAL);

        cpuCol = new LinearLayout(ctx);
        cpuCol.setOrientation(LinearLayout.VERTICAL);
        cpuCol.setPadding(0, 0, theme.dp(AppTheme.S8), theme.dp(AppTheme.S4));
        cpuCol.setClickable(true);
        cpuCol.setFocusable(true);
        cpuCol.setBackground(theme.rippleRow(AppTheme.R_CONTROL));
        cpuCol.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                nav.openDetail(ScreenNavigator.DETAIL_CPU);
            }
        });
        cpuLabel = UiFactory.caption(ctx, theme, ctx.getString(R.string.overview_cpu), theme.textSecondary);
        cpuValue = UiFactory.displayValue(ctx, theme, "--");
        cpuCol.addView(cpuLabel);
        LinearLayout.LayoutParams cvLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cvLp.topMargin = theme.dp(AppTheme.S4);
        cpuCol.addView(cpuValue, cvLp);

        memCol = new LinearLayout(ctx);
        memCol.setOrientation(LinearLayout.VERTICAL);
        memCol.setPadding(theme.dp(AppTheme.S8), 0, 0, theme.dp(AppTheme.S4));
        memCol.setClickable(true);
        memCol.setFocusable(true);
        memCol.setBackground(theme.rippleRow(AppTheme.R_CONTROL));
        memCol.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                nav.openDetail(ScreenNavigator.DETAIL_MEMORY);
            }
        });
        memLabel = UiFactory.caption(ctx, theme, ctx.getString(R.string.overview_memory), theme.textSecondary);
        memValue = UiFactory.displayValue(ctx, theme, "--");
        memCol.addView(memLabel);
        LinearLayout.LayoutParams mvLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mvLp.topMargin = theme.dp(AppTheme.S4);
        memCol.addView(memValue, mvLp);

        numsRow.addView(cpuCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        numsRow.addView(memCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        heroCard.addView(numsRow);

        traceView = new LiveTraceView(ctx, theme);
        traceView.configure(false, 100f, true);
        traceView.setContentDescription(ctx.getString(R.string.overview_trace_desc));
        LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, theme.dp(106));
        tvLp.topMargin = theme.dp(AppTheme.S12);
        heroCard.addView(traceView, tvLp);
        content.addView(heroCard, hcLp);

        // Single quiet grouped list
        navGroup = new SectionGroup(ctx, theme);
        LinearLayout.LayoutParams ngLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ngLp.topMargin = theme.dp(AppTheme.S24);

        rowMemory = navGroup.addRow(ctx, theme, ctx.getString(R.string.overview_memory), true);
        rowMemory.setClickAction(theme, new View.OnClickListener() {
            @Override public void onClick(View v) { nav.openDetail(ScreenNavigator.DETAIL_MEMORY); }
        });

        rowStorage = navGroup.addRow(ctx, theme, ctx.getString(R.string.overview_storage), true);
        rowStorage.setClickAction(theme, new View.OnClickListener() {
            @Override public void onClick(View v) { nav.openDetail(ScreenNavigator.DETAIL_STORAGE); }
        });

        rowBattery = navGroup.addRow(ctx, theme, ctx.getString(R.string.overview_battery), true);
        rowBattery.setClickAction(theme, new View.OnClickListener() {
            @Override public void onClick(View v) { nav.switchTab(ScreenNavigator.TAB_BATTERY); }
        });

        rowNetwork = navGroup.addRow(ctx, theme, ctx.getString(R.string.overview_network), true);
        rowNetwork.setClickAction(theme, new View.OnClickListener() {
            @Override public void onClick(View v) { nav.switchTab(ScreenNavigator.TAB_NETWORK); }
        });

        rowTemp = navGroup.addRow(ctx, theme, ctx.getString(R.string.overview_temperature), true);
        rowTemp.setClickAction(theme, new View.OnClickListener() {
            @Override public void onClick(View v) { nav.openDetail(ScreenNavigator.DETAIL_DEVICE); }
        });

        rowDevice = navGroup.addRow(ctx, theme, ctx.getString(R.string.overview_device), true);
        rowDevice.setClickAction(theme, new View.OnClickListener() {
            @Override public void onClick(View v) { nav.openDetail(ScreenNavigator.DETAIL_DEVICE); }
        });

        content.addView(navGroup.container, ngLp);
        scroll.addView(content);
    }

    @Override
    public View getView() {
        return scroll;
    }

    @Override
    public void render(TelemetrySnapshot snap, TelemetryHistory history, boolean animate) {
        if (snap == null) return;
        this.lastSnap = snap;
        this.lastHistory = history;

        DeviceSnapshot dev = snap.device;
        CpuSnapshot cpu = snap.cpu;
        RamSnapshot ram = snap.ram;
        BatterySnapshot batt = snap.battery;
        NetworkSnapshot net = snap.network;

        String sub = dev.deviceName + " · Android " + dev.androidVersion;
        AppTheme.setTextIfChanged(subtitleView, sub);

        // CPU honesty rule
        if (cpu.source == CpuSource.APP_PROCESS) {
            AppTheme.setTextIfChanged(cpuLabel, ctx.getString(R.string.overview_cpu));
            cpuTween.cancel();
            cpuValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_HEADLINE);
            cpuValue.setTextColor(theme.textSecondary);
            AppTheme.setTextIfChanged(cpuValue, ctx.getString(R.string.not_available_short));
        } else {
            AppTheme.setTextIfChanged(cpuLabel, ctx.getString(
                cpu.source == CpuSource.FREQ_SCALING
                    ? R.string.overview_cpu_estimated
                    : R.string.overview_cpu));
            cpuValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_DISPLAY);
            cpuValue.setTextColor(theme.textPrimary);
            cpuTween.animateTo(ctx, theme, cpuValue, cpu.usagePercent, "%", 0.45f, "%.0f", animate);
        }

        // Memory hero %
        if (ram.totalBytes > 0) {
            memTween.animateTo(ctx, theme, memValue, ram.usedPercent, "%", 0.45f, "%.0f", animate);
        } else {
            memTween.cancel();
            AppTheme.setTextIfChanged(memValue, "--");
        }

        // Shared 60s live trace (CPU primary accent, Memory secondary textSecondary with no fill)
        traceView.setContinuousScrollEnabled(nav.isLiveEnabled() && animate);
        if (history != null) {
            traceView.updateFromHistory(
                cpu.source == CpuSource.APP_PROCESS ? null : history.cpu,
                history.ram,
                history.lastSampleElapsedMs,
                history.intervalMs
            );
        }

        // Quiet grouped list rows
        if (ram.totalBytes > 0) {
            rowMemory.setVisible(true);
            rowMemory.setValue(ctx.getString(R.string.value_of_total,
                SystemTelemetry.formatShortGb(ram.usedBytes),
                SystemTelemetry.formatShortGb(ram.totalBytes)));
        } else {
            rowMemory.setVisible(false);
        }

        if (dev.storageTotalBytes > 0) {
            rowStorage.setVisible(true);
            long used = Math.max(0L, dev.storageTotalBytes - dev.storageFreeBytes);
            rowStorage.setValue(ctx.getString(R.string.value_of_total,
                SystemTelemetry.formatShortGb(used),
                SystemTelemetry.formatShortGb(dev.storageTotalBytes)));
        } else {
            rowStorage.setVisible(false);
        }

        if (batt.levelPercent >= 0) {
            rowBattery.setVisible(true);
            String st = shortBattState(batt.statusCode);
            rowBattery.setValue(batt.levelPercent + "%, " + st);
            rowBattery.setValueColor(batt.levelPercent <= 15 && !batt.charging
                ? theme.critical : theme.textPrimary);
        } else {
            rowBattery.setVisible(false);
        }

        if (net.connected) {
            rowNetwork.setVisible(true);
            rowNetwork.setValue(ctx.getString(R.string.network_down_short,
                NetworkMonitor.formatSpeed(net.downBps, nav.isNetAsBits())));
        } else {
            rowNetwork.setVisible(true);
            rowNetwork.setValue(ctx.getString(R.string.network_offline));
        }

        float temp = !Float.isNaN(snap.thermal.cpuZoneTempC) ? snap.thermal.cpuZoneTempC : batt.tempC;
        if (!Float.isNaN(temp)) {
            rowTemp.setVisible(true);
            rowTemp.setValue(String.format(Locale.US, "%.0f °C", temp));
            rowTemp.setValueColor(temp >= 45f ? theme.critical : (temp >= 40f ? theme.warning : theme.textPrimary));
        } else {
            rowTemp.setVisible(false);
        }

        String chip = snap.staticCpu.socDisplayName;
        if (chip != null && !chip.isEmpty()) {
            rowDevice.setVisible(true);
            rowDevice.setValue(chip);
        } else {
            rowDevice.setVisible(false);
        }
        navGroup.refreshDividers();
    }

    private String shortBattState(int status) {
        switch (status) {
            case BatteryManager.BATTERY_STATUS_CHARGING: return "charging";
            case BatteryManager.BATTERY_STATUS_FULL: return "full";
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: return "not charging";
            default: return "discharging";
        }
    }

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        titleView.setTypeface(theme.fontSemiBold);
        titleView.setTextColor(theme.textPrimary);
        subtitleView.setTypeface(theme.fontRegular);
        subtitleView.setTextColor(theme.textSecondary);
        settingsBtn.setImageDrawable(theme.icon(ctx, R.drawable.ic_settings, theme.textSecondary));
        settingsBtn.setBackground(theme.rippleBorderless());
        heroCard.setBackground(theme.roundedSurface(AppTheme.R_HERO));
        cpuCol.setBackground(theme.rippleRow(AppTheme.R_CONTROL));
        memCol.setBackground(theme.rippleRow(AppTheme.R_CONTROL));
        cpuLabel.setTypeface(theme.fontRegular);
        cpuLabel.setTextColor(theme.textSecondary);
        cpuValue.setTypeface(theme.fontMedium);
        cpuValue.setTextColor(theme.textPrimary);
        memLabel.setTypeface(theme.fontRegular);
        memLabel.setTextColor(theme.textSecondary);
        memValue.setTypeface(theme.fontMedium);
        memValue.setTextColor(theme.textPrimary);
        traceView.applyTheme(theme);
        navGroup.applyTheme(ctx, theme);
        cpuTween.resetTextCache();
        memTween.resetTextCache();
        if (lastSnap != null) render(lastSnap, lastHistory, false);
    }

    @Override
    public void stopAnimations() {
        cpuTween.cancel();
        memTween.cancel();
        traceView.stopTick();
    }
}
