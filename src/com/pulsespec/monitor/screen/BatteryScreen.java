package com.pulsespec.monitor.screen;

import android.content.Context;
import android.os.BatteryManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.pulsespec.monitor.HardwareModels.BatterySnapshot;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.SystemTelemetry;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.ExpandableSection;
import com.pulsespec.monitor.ui.LiveTraceView;
import com.pulsespec.monitor.ui.NumberTween;
import com.pulsespec.monitor.ui.RowItem;
import com.pulsespec.monitor.ui.SectionGroup;
import com.pulsespec.monitor.ui.UiFactory;

import java.util.Locale;

/**
 * Battery screen: calm hero with system-only ETA, current & power 60s trace,
 * mAh usage (with Reset session), health rows, and collapsed Advanced electrical details.
 */
public final class BatteryScreen implements Screen {

    private final Context ctx;
    private final ScreenNavigator nav;
    private AppTheme theme;

    private final ScrollView scroll;
    private final LinearLayout content;
    private final TextView titleView;

    private final LinearLayout heroCard;
    private final TextView levelValue;
    private final TextView statusLine;

    private final TextView curPowerHeading;
    private final LinearLayout chartCard;
    private final TextView currentReadout;
    private final TextView powerReadout;
    private final LiveTraceView chart;

    private final TextView usageHeading;
    private final SectionGroup usageGroup;
    private final RowItem rowRemaining, rowSinceFull, rowSessionUsed, rowSessionCharged;
    private final TextView resetBtn;

    private final TextView healthHeading;
    private final SectionGroup healthGroup;
    private final RowItem rowCapacity, rowFullCap, rowHealthPct, rowCycles, rowTemp;

    private final ExpandableSection advanced;
    private final RowItem rowVoltage, rowAvgCurrent, rowSource, rowHealthStatus,
        rowTech, rowEnergy, rowSaver, rowEstEta;

    private final NumberTween levelTween = new NumberTween();
    private TelemetrySnapshot lastSnap;
    private TelemetryHistory lastHistory;

    public BatteryScreen(final Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;
        this.nav = nav;

        scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S12),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S32));

        titleView = UiFactory.title(ctx, theme, ctx.getString(R.string.battery_title));
        content.addView(titleView);

        // Hero card
        heroCard = new LinearLayout(ctx);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setBackground(theme.roundedSurface(AppTheme.R_HERO));
        heroCard.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S20),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S20));
        levelValue = UiFactory.displayValue(ctx, theme, "--");
        heroCard.addView(levelValue);
        statusLine = UiFactory.body(ctx, theme, "", theme.textSecondary);
        heroCard.addView(statusLine, UiFactory.blockTopMargin(theme, AppTheme.S4));
        content.addView(heroCard, UiFactory.blockTopMargin(theme, AppTheme.S16));

        // Current & power trace
        curPowerHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.battery_current_power));
        content.addView(curPowerHeading, UiFactory.sectionTopMargin(theme));

        chartCard = new LinearLayout(ctx);
        chartCard.setOrientation(LinearLayout.VERTICAL);
        chartCard.setBackground(theme.roundedSurface(AppTheme.R_GROUP));
        chartCard.setPadding(theme.dp(AppTheme.S16), theme.dp(AppTheme.S16),
            theme.dp(AppTheme.S16), theme.dp(AppTheme.S16));

        LinearLayout readouts = new LinearLayout(ctx);
        readouts.setOrientation(LinearLayout.HORIZONTAL);
        readouts.setGravity(Gravity.CENTER_VERTICAL);
        currentReadout = UiFactory.sectionHeading(ctx, theme, "--");
        AppTheme.enableTabularNums(currentReadout);
        powerReadout = UiFactory.sectionHeading(ctx, theme, "--");
        powerReadout.setGravity(Gravity.END);
        AppTheme.enableTabularNums(powerReadout);
        readouts.addView(currentReadout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        readouts.addView(powerReadout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        chartCard.addView(readouts);

        chart = new LiveTraceView(ctx, theme);
        chart.configure(true, 300f, false);
        chart.setContentDescription(ctx.getString(R.string.battery_chart_desc));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, theme.dp(116));
        cLp.topMargin = theme.dp(AppTheme.S12);
        chartCard.addView(chart, cLp);
        content.addView(chartCard, UiFactory.blockTopMargin(theme, AppTheme.S12));

        // Usage section
        usageHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.battery_usage));
        content.addView(usageHeading, UiFactory.sectionTopMargin(theme));

        usageGroup = new SectionGroup(ctx, theme);
        rowRemaining = usageGroup.addRow(ctx, theme, ctx.getString(R.string.battery_remaining), false);
        rowSinceFull = usageGroup.addRow(ctx, theme, ctx.getString(R.string.battery_since_full), false);
        rowSessionUsed = usageGroup.addRow(ctx, theme, ctx.getString(R.string.battery_this_session), false);
        rowSessionCharged = usageGroup.addRow(ctx, theme, ctx.getString(R.string.battery_charged_session), false);
        content.addView(usageGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        resetBtn = UiFactory.actionButton(ctx, theme, ctx.getString(R.string.reset_session), false,
            new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    nav.resetBatterySession();
                    Toast.makeText(ctx, R.string.session_reset_done, Toast.LENGTH_SHORT).show();
                }
            });
        content.addView(resetBtn, UiFactory.blockTopMargin(theme, AppTheme.S12));

        // Health section
        healthHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.battery_health_section));
        content.addView(healthHeading, UiFactory.sectionTopMargin(theme));

        healthGroup = new SectionGroup(ctx, theme);
        rowCapacity = healthGroup.addRow(ctx, theme, ctx.getString(R.string.battery_capacity), false);
        rowFullCap = healthGroup.addRow(ctx, theme, ctx.getString(R.string.battery_capacity_full), false);
        rowHealthPct = healthGroup.addRow(ctx, theme, ctx.getString(R.string.battery_health_estimated), false);
        rowCycles = healthGroup.addRow(ctx, theme, ctx.getString(R.string.battery_cycles), false);
        rowTemp = healthGroup.addRow(ctx, theme, ctx.getString(R.string.battery_temperature), false);
        content.addView(healthGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        // Collapsed Advanced electrical details
        advanced = new ExpandableSection(ctx, theme, ctx.getString(R.string.advanced), content);
        rowVoltage = advanced.body.addRow(ctx, theme, ctx.getString(R.string.battery_voltage), false);
        rowAvgCurrent = advanced.body.addRow(ctx, theme, ctx.getString(R.string.battery_current_avg), false);
        rowSource = advanced.body.addRow(ctx, theme, ctx.getString(R.string.battery_source), false);
        rowHealthStatus = advanced.body.addRow(ctx, theme, ctx.getString(R.string.battery_health_status), false);
        rowTech = advanced.body.addRow(ctx, theme, ctx.getString(R.string.battery_tech), false);
        rowEnergy = advanced.body.addRow(ctx, theme, ctx.getString(R.string.battery_energy), false);
        rowSaver = advanced.body.addRow(ctx, theme, ctx.getString(R.string.battery_power_saver), false);
        rowEstEta = advanced.body.addRow(ctx, theme, ctx.getString(R.string.battery_health_estimated), false);
        content.addView(advanced.root, UiFactory.blockTopMargin(theme, AppTheme.S24));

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
        BatterySnapshot b = snap.battery;

        if (b.levelPercent >= 0) {
            levelTween.animateTo(ctx, theme, levelValue, b.levelPercent, "%", 0.45f, "%.0f", animate);
        } else {
            levelTween.cancel();
            AppTheme.setTextIfChanged(levelValue, ctx.getString(R.string.not_available_short));
        }

        String st = statusText(b.statusCode);
        // Hero ETA only when provided directly by the Android system API
        if (b.etaIsSystem && b.chargeTimeRemainingMs > 0L) {
            st += " · " + ctx.getString(R.string.battery_eta_full,
                SystemTelemetry.formatDurationShort(b.chargeTimeRemainingMs));
        }
        AppTheme.setTextIfChanged(statusLine, st);
        statusLine.setTextColor(b.levelPercent <= 15 && !b.charging ? theme.critical : theme.textSecondary);

        // Current & power trace
        if (!Float.isNaN(b.currentNowMa)) {
            currentReadout.setText(theme.valueWithUnit(
                String.format(Locale.US, "%+.0f", b.currentNowMa), " mA", 0.72f));
        } else {
            AppTheme.setTextIfChanged(currentReadout, ctx.getString(R.string.not_available_short));
        }
        if (!Float.isNaN(b.powerWatts)) {
            powerReadout.setText(theme.valueWithUnit(
                String.format(Locale.US, "%.1f", b.powerWatts), " W", 0.72f));
        } else {
            AppTheme.setTextIfChanged(powerReadout, "--");
        }

        chart.setContinuousScrollEnabled(nav.isLiveEnabled() && animate);
        if (history != null) {
            chart.updateFromHistory(history.batteryCurrentMa, null, history.lastSampleElapsedMs, history.intervalMs);
        }

        // Usage (no raw source tags)
        boolean hasRem = b.remainingMah >= 0f;
        rowRemaining.setVisible(hasRem);
        if (hasRem) {
            rowRemaining.setValue(SystemTelemetry.formatMah(b.remainingMah)
                + (b.remainingEstimated ? " (" + ctx.getString(R.string.estimated_suffix) + ")" : ""));
        }
        rowSinceFull.setVisible(b.usedSinceFullMah >= 0f);
        if (b.usedSinceFullMah >= 0f) {
            rowSinceFull.setValue(SystemTelemetry.formatMah(b.usedSinceFullMah));
        }
        rowSessionUsed.setVisible(true);
        rowSessionUsed.setValue(SystemTelemetry.formatMah(b.sessionUsedMah));
        rowSessionCharged.setVisible(b.sessionChargedMah > 0.05f);
        if (b.sessionChargedMah > 0.05f) {
            rowSessionCharged.setValue(SystemTelemetry.formatMah(b.sessionChargedMah));
        }
        usageGroup.refreshDividers();

        // Health
        rowCapacity.setVisible(b.designCapacityMah > 0f);
        if (b.designCapacityMah > 0f) {
            String cap = SystemTelemetry.formatMah(b.designCapacityMah);
            if ("estimated".equals(b.designCapSource)) {
                cap += " (" + ctx.getString(R.string.estimated_suffix) + ")";
            }
            rowCapacity.setValue(cap);
        }
        rowFullCap.setVisible(b.fullCapacityMah > 0f);
        if (b.fullCapacityMah > 0f) {
            rowFullCap.setValue(SystemTelemetry.formatMah(b.fullCapacityMah));
        }
        rowHealthPct.setVisible(b.healthPercent > 0f);
        if (b.healthPercent > 0f) {
            rowHealthPct.setValue(String.format(Locale.US, "%.0f%%", b.healthPercent));
            rowHealthPct.setValueColor(b.healthPercent < 80f ? theme.warning : theme.textPrimary);
        }
        rowCycles.setVisible(b.cycleCount > 0);
        if (b.cycleCount > 0) rowCycles.setValue(String.valueOf(b.cycleCount));

        rowTemp.setVisible(!Float.isNaN(b.tempC));
        if (!Float.isNaN(b.tempC)) {
            rowTemp.setValue(String.format(Locale.US, "%.1f °C", b.tempC));
            rowTemp.setValueColor(b.tempC >= 45f ? theme.critical : (b.tempC >= 40f ? theme.warning : theme.textPrimary));
        }
        healthGroup.refreshDividers();

        // Advanced
        rowVoltage.setVisible(b.voltageMv > 0);
        if (b.voltageMv > 0) rowVoltage.setValue(String.format(Locale.US, "%.2f V", b.voltageMv / 1000f));

        rowAvgCurrent.setVisible(!Float.isNaN(b.currentAvgMa));
        if (!Float.isNaN(b.currentAvgMa)) rowAvgCurrent.setValue(String.format(Locale.US, "%+.0f mA", b.currentAvgMa));

        rowSource.setVisible(true);
        rowSource.setValue(pluggedText(b.pluggedCode));

        String ht = healthText(b.healthCode);
        rowHealthStatus.setVisible(!ht.isEmpty());
        if (!ht.isEmpty()) rowHealthStatus.setValue(ht);

        rowTech.setVisible(b.technology != null && !b.technology.isEmpty());
        if (b.technology != null) rowTech.setValue(b.technology);

        rowEnergy.setVisible(b.energyRemainingWh > 0f);
        if (b.energyRemainingWh > 0f) rowEnergy.setValue(String.format(Locale.US, "%.2f Wh", b.energyRemainingWh));

        rowSaver.setVisible(true);
        rowSaver.setValue(ctx.getString(b.powerSaveMode ? R.string.on : R.string.off));

        boolean showEstEta = !b.etaIsSystem && !b.etaIsCharging && b.chargeTimeRemainingMs > 0L;
        rowEstEta.setVisible(showEstEta);
        if (showEstEta) {
            rowEstEta.setLabel("Time left");
            rowEstEta.setValue(ctx.getString(R.string.battery_eta_empty,
                SystemTelemetry.formatDurationShort(b.chargeTimeRemainingMs)));
        }
        advanced.body.refreshDividers();
    }

    private String statusText(int status) {
        switch (status) {
            case BatteryManager.BATTERY_STATUS_CHARGING: return ctx.getString(R.string.battery_status_charging);
            case BatteryManager.BATTERY_STATUS_DISCHARGING: return ctx.getString(R.string.battery_status_discharging);
            case BatteryManager.BATTERY_STATUS_FULL: return ctx.getString(R.string.battery_status_full);
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: return ctx.getString(R.string.battery_status_not_charging);
            default: return ctx.getString(R.string.not_available_short);
        }
    }

    private String pluggedText(int plugged) {
        if ((plugged & BatteryManager.BATTERY_PLUGGED_AC) != 0) return ctx.getString(R.string.plug_ac);
        if ((plugged & BatteryManager.BATTERY_PLUGGED_USB) != 0) return ctx.getString(R.string.plug_usb);
        if ((plugged & BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0) return ctx.getString(R.string.plug_wireless);
        if ((plugged & 8) != 0) return ctx.getString(R.string.plug_dock);
        return ctx.getString(R.string.plug_battery);
    }

    private String healthText(int health) {
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD: return ctx.getString(R.string.health_good);
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: return ctx.getString(R.string.health_overheat);
            case BatteryManager.BATTERY_HEALTH_DEAD: return ctx.getString(R.string.health_dead);
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return ctx.getString(R.string.health_over_voltage);
            case BatteryManager.BATTERY_HEALTH_COLD: return ctx.getString(R.string.health_cold);
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE: return ctx.getString(R.string.health_failure);
            default: return "";
        }
    }

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        titleView.setTypeface(theme.fontSemiBold);
        titleView.setTextColor(theme.textPrimary);
        heroCard.setBackground(theme.roundedSurface(AppTheme.R_HERO));
        levelValue.setTypeface(theme.fontMedium);
        levelValue.setTextColor(theme.textPrimary);
        statusLine.setTypeface(theme.fontRegular);
        curPowerHeading.setTypeface(theme.fontMedium);
        curPowerHeading.setTextColor(theme.textPrimary);
        chartCard.setBackground(theme.roundedSurface(AppTheme.R_GROUP));
        currentReadout.setTypeface(theme.fontMedium);
        currentReadout.setTextColor(theme.textPrimary);
        powerReadout.setTypeface(theme.fontMedium);
        powerReadout.setTextColor(theme.textSecondary);
        chart.applyTheme(theme);
        usageHeading.setTypeface(theme.fontMedium);
        usageHeading.setTextColor(theme.textPrimary);
        usageGroup.applyTheme(ctx, theme);
        resetBtn.setTypeface(theme.fontMedium);
        resetBtn.setTextColor(theme.accent);
        resetBtn.setBackground(theme.rippleFilled(theme.surfaceRaised, AppTheme.R_CONTROL));
        healthHeading.setTypeface(theme.fontMedium);
        healthHeading.setTextColor(theme.textPrimary);
        healthGroup.applyTheme(ctx, theme);
        advanced.applyTheme(ctx, theme);
        levelTween.resetTextCache();
        if (lastSnap != null) render(lastSnap, lastHistory, false);
    }

    @Override
    public void stopAnimations() {
        levelTween.cancel();
        chart.stopTick();
    }
}
