package com.pulsespec.monitor.screen;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.PowerManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.pulsespec.monitor.HardwareModels.BatterySnapshot;
import com.pulsespec.monitor.HardwareModels.CpuSnapshot;
import com.pulsespec.monitor.HardwareModels.CpuSource;
import com.pulsespec.monitor.HardwareModels.DeviceSnapshot;
import com.pulsespec.monitor.HardwareModels.RamSnapshot;
import com.pulsespec.monitor.HardwareModels.StaticCpuSpec;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.SystemTelemetry;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.RowItem;
import com.pulsespec.monitor.ui.SafeLog;
import com.pulsespec.monitor.ui.SectionGroup;
import com.pulsespec.monitor.ui.UiFactory;

import java.util.Locale;

/**
 * Device detail screen: model, Android version, security patch, kernel, display,
 * uptime, thermal status, chip, and Copy device report (using dynamic app version).
 */
public final class DeviceDetailScreen implements Screen {

    private final Context ctx;
    private final ScreenNavigator nav;
    private AppTheme theme;

    private final LinearLayout root;
    private final LinearLayout headerBar;
    private final TextView headerTitle;
    private final SectionGroup group;
    private final RowItem rowModel, rowAndroid, rowPatch, rowKernel, rowDisplay, rowUptime, rowThermal, rowChip;
    private final TextView copyBtn;

    private TelemetrySnapshot lastSnap;

    public DeviceDetailScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;
        this.nav = nav;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        headerBar = UiFactory.detailHeader(ctx, theme, ctx.getString(R.string.device_title),
            new View.OnClickListener() {
                @Override public void onClick(View v) { nav.goBack(); }
            }, null);
        headerTitle = (TextView) headerBar.getChildAt(1);
        root.addView(headerBar);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S8),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S32));

        group = new SectionGroup(ctx, theme);
        rowModel = group.addRow(ctx, theme, ctx.getString(R.string.device_model), false);
        rowAndroid = group.addRow(ctx, theme, ctx.getString(R.string.device_android), false);
        rowPatch = group.addRow(ctx, theme, ctx.getString(R.string.device_security_patch), false);
        rowKernel = group.addRow(ctx, theme, ctx.getString(R.string.device_kernel), false);
        rowDisplay = group.addRow(ctx, theme, ctx.getString(R.string.device_display), false);
        rowUptime = group.addRow(ctx, theme, ctx.getString(R.string.device_uptime), false);
        rowThermal = group.addRow(ctx, theme, ctx.getString(R.string.device_thermal), false);
        rowChip = group.addRow(ctx, theme, ctx.getString(R.string.device_chip), false);
        content.addView(group.container);

        copyBtn = UiFactory.actionButton(ctx, theme, ctx.getString(R.string.device_copy_report), false,
            new View.OnClickListener() {
                @Override public void onClick(View v) { copyReport(); }
            });
        content.addView(copyBtn, UiFactory.blockTopMargin(theme, AppTheme.S24));

        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    @Override
    public View getView() {
        return root;
    }

    @Override
    public void render(TelemetrySnapshot snap, TelemetryHistory history, boolean animate) {
        if (snap == null) return;
        this.lastSnap = snap;
        DeviceSnapshot d = snap.device;

        rowModel.setVisible(!d.deviceName.isEmpty());
        rowModel.setValue(d.deviceName);

        rowAndroid.setValue("Android " + d.androidVersion + " (API " + d.apiLevel + ")");

        boolean hasPatch = d.securityPatch != null && !d.securityPatch.isEmpty();
        rowPatch.setVisible(hasPatch);
        if (hasPatch) rowPatch.setValue(d.securityPatch);

        boolean hasKernel = d.kernelVersion != null && !d.kernelVersion.isEmpty();
        rowKernel.setVisible(hasKernel);
        if (hasKernel) rowKernel.setValue(d.kernelVersion);

        StringBuilder disp = new StringBuilder();
        if (d.displayRes != null && !d.displayRes.isEmpty()) disp.append(d.displayRes);
        if (d.displayRefreshHz > 1f) {
            if (disp.length() > 0) disp.append(" · ");
            disp.append(String.format(Locale.US, "%.0f Hz", d.displayRefreshHz));
        }
        rowDisplay.setVisible(disp.length() > 0);
        if (disp.length() > 0) rowDisplay.setValue(disp.toString());

        rowUptime.setValue(SystemTelemetry.formatUptime(d.uptimeMs));

        String thermal = thermalText(snap.thermal.thermalStatus);
        rowThermal.setVisible(!thermal.isEmpty());
        if (!thermal.isEmpty()) {
            rowThermal.setValue(thermal);
            int tc = snap.thermal.thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE ? theme.critical
                : (snap.thermal.thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE ? theme.warning : theme.textPrimary);
            rowThermal.setValueColor(tc);
        }

        String chip = snap.staticCpu.socDisplayName;
        rowChip.setVisible(chip != null && !chip.isEmpty());
        if (chip != null) rowChip.setValue(chip);

        group.refreshDividers();
    }

    private String thermalText(int status) {
        switch (status) {
            case PowerManager.THERMAL_STATUS_NONE: return ctx.getString(R.string.thermal_nominal);
            case PowerManager.THERMAL_STATUS_LIGHT: return ctx.getString(R.string.thermal_light);
            case PowerManager.THERMAL_STATUS_MODERATE: return ctx.getString(R.string.thermal_moderate);
            case PowerManager.THERMAL_STATUS_SEVERE: return ctx.getString(R.string.thermal_severe);
            case PowerManager.THERMAL_STATUS_CRITICAL: return ctx.getString(R.string.thermal_critical);
            case PowerManager.THERMAL_STATUS_EMERGENCY: return ctx.getString(R.string.thermal_emergency);
            case PowerManager.THERMAL_STATUS_SHUTDOWN: return ctx.getString(R.string.thermal_shutdown);
            default: return "";
        }
    }

    private void copyReport() {
        if (lastSnap == null) return;
        try {
            StaticCpuSpec s = lastSnap.staticCpu;
            CpuSnapshot c = lastSnap.cpu;
            RamSnapshot r = lastSnap.ram;
            BatterySnapshot b = lastSnap.battery;
            DeviceSnapshot d = lastSnap.device;

            StringBuilder sb = new StringBuilder();
            sb.append("PulseSpec ").append(nav.getAppVersion()).append(" device report\n");
            sb.append("Model: ").append(d.deviceName).append('\n');
            sb.append("Android: ").append(d.androidVersion).append(" (API ").append(d.apiLevel).append(")\n");
            if (d.securityPatch != null && !d.securityPatch.isEmpty()) {
                sb.append("Security patch: ").append(d.securityPatch).append('\n');
            }
            if (d.kernelVersion != null && !d.kernelVersion.isEmpty()) {
                sb.append("Kernel: ").append(d.kernelVersion).append('\n');
            }
            if (d.displayRes != null && !d.displayRes.isEmpty()) {
                sb.append("Display: ").append(d.displayRes);
                if (d.displayRefreshHz > 1f) sb.append(String.format(Locale.US, " @ %.0f Hz", d.displayRefreshHz));
                sb.append('\n');
            }
            sb.append("Chip: ").append(s.socDisplayName).append('\n');
            if (c.source == CpuSource.PROC_STAT) {
                sb.append(String.format(Locale.US, "CPU: %.0f%%\n", c.usagePercent));
            } else if (c.source == CpuSource.FREQ_SCALING) {
                sb.append(String.format(Locale.US, "CPU (estimated): %.0f%%\n", c.usagePercent));
            } else {
                sb.append("CPU: Not available\n");
            }
            if (r.totalBytes > 0) {
                sb.append("Memory: ").append(SystemTelemetry.formatShortGb(r.usedBytes))
                    .append(" of ").append(SystemTelemetry.formatShortGb(r.totalBytes)).append('\n');
            }
            if (d.storageTotalBytes > 0) {
                sb.append("Storage: ").append(SystemTelemetry.formatShortGb(Math.max(0L, d.storageTotalBytes - d.storageFreeBytes)))
                    .append(" of ").append(SystemTelemetry.formatShortGb(d.storageTotalBytes)).append('\n');
            }
            if (b.levelPercent >= 0) {
                sb.append("Battery: ").append(b.levelPercent).append('%');
                if (b.designCapacityMah > 0) sb.append(" · ").append(SystemTelemetry.formatMah(b.designCapacityMah));
                if (b.cycleCount > 0) sb.append(" · ").append(b.cycleCount).append(" cycles");
                sb.append('\n');
            }
            String th = thermalText(lastSnap.thermal.thermalStatus);
            if (!th.isEmpty()) sb.append("Thermal status: ").append(th).append('\n');
            sb.append("Uptime: ").append(SystemTelemetry.formatUptime(d.uptimeMs)).append('\n');

            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("PulseSpec device report", sb.toString()));
                Toast.makeText(ctx, R.string.device_report_copied, Toast.LENGTH_SHORT).show();
            }
        } catch (Throwable t) {
            SafeLog.warn("copyReport", t);
        }
    }

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        ((ImageView) headerBar.getChildAt(0)).setImageDrawable(theme.icon(ctx, R.drawable.ic_back, theme.textPrimary));
        headerBar.getChildAt(0).setBackground(theme.rippleBorderless());
        headerTitle.setTypeface(theme.fontSemiBold);
        headerTitle.setTextColor(theme.textPrimary);
        group.applyTheme(ctx, theme);
        copyBtn.setTypeface(theme.fontMedium);
        copyBtn.setTextColor(theme.accent);
        copyBtn.setBackground(theme.rippleFilled(theme.surfaceRaised, AppTheme.R_CONTROL));
        if (lastSnap != null) render(lastSnap, null, false);
    }

    @Override
    public void stopAnimations() {}
}
