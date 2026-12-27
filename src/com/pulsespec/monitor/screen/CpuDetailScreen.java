package com.pulsespec.monitor.screen;

import android.app.Dialog;
import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.pulsespec.monitor.HardwareModels.CoreInfo;
import com.pulsespec.monitor.HardwareModels.CpuSnapshot;
import com.pulsespec.monitor.HardwareModels.CpuSource;
import com.pulsespec.monitor.HardwareModels.StaticCpuSpec;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.SystemTelemetry;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.BottomSheet;
import com.pulsespec.monitor.ui.LiveTraceView;
import com.pulsespec.monitor.ui.NumberTween;
import com.pulsespec.monitor.ui.RowItem;
import com.pulsespec.monitor.ui.SectionGroup;
import com.pulsespec.monitor.ui.ThinMeterView;
import com.pulsespec.monitor.ui.UiFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * CPU detail screen obeying the honesty rule (PROC_STAT / FREQ_SCALING estimated / APP_PROCESS hidden).
 * Displays a 60s trace, min/avg/peak, compact cluster-grouped core rows with thin meters, and hardware specs.
 */
public final class CpuDetailScreen implements Screen {

    private static final class CoreRowHolder {
        final int coreIndex;
        final TextView nameView;
        final TextView freqView;
        final ThinMeterView meter;

        CoreRowHolder(int coreIndex, TextView nameView, TextView freqView, ThinMeterView meter) {
            this.coreIndex = coreIndex;
            this.nameView = nameView;
            this.freqView = freqView;
            this.meter = meter;
        }
    }

    private final Context ctx;
    private final ScreenNavigator nav;
    private AppTheme theme;

    private final LinearLayout root;
    private LinearLayout headerBar;
    private final TextView headerTitle;
    private final ImageView infoBtn;
    private final ScrollView scroll;
    private final LinearLayout content;

    private final LinearLayout heroCard;
    private final TextView heroValue;
    private final LiveTraceView chart;
    private final LinearLayout statsRow;
    private final TextView statMin, statAvg, statPeak;

    private final TextView clustersHeading;
    private final LinearLayout clustersContainer;
    private final List<CoreRowHolder> coreHolders = new ArrayList<CoreRowHolder>();
    private final List<SectionGroup> clusterGroups = new ArrayList<SectionGroup>();
    private final List<TextView> clusterLabels = new ArrayList<TextView>();
    private int builtCoreCount = -1;

    private final TextView hwHeading;
    private final SectionGroup hwGroup;
    private final RowItem rowChip, rowArch, rowClockRange, rowGpu;

    private final NumberTween cpuTween = new NumberTween();
    private TelemetrySnapshot lastSnap;
    private TelemetryHistory lastHistory;

    public CpuDetailScreen(final Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;
        this.nav = nav;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        infoBtn = UiFactory.iconButton(ctx, theme, R.drawable.ic_info, theme.textSecondary,
            ctx.getString(R.string.cpu_est_info_title), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showEstimatedInfoSheet();
                }
            });
        infoBtn.setVisibility(View.GONE);

        headerBar = UiFactory.detailHeader(ctx, theme, ctx.getString(R.string.cpu_title),
            new View.OnClickListener() {
                @Override public void onClick(View v) { nav.goBack(); }
            }, infoBtn);
        headerTitle = (TextView) headerBar.getChildAt(1);
        root.addView(headerBar);

        scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S8),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S32));

        // Hero card
        heroCard = new LinearLayout(ctx);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setBackground(theme.roundedSurface(AppTheme.R_HERO));
        heroCard.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S20),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S16));

        heroValue = UiFactory.displayValue(ctx, theme, "--");
        heroCard.addView(heroValue);

        chart = new LiveTraceView(ctx, theme);
        chart.configure(false, 100f, false);
        chart.setContentDescription(ctx.getString(R.string.cpu_chart_desc));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, theme.dp(132));
        cLp.topMargin = theme.dp(AppTheme.S16);
        heroCard.addView(chart, cLp);

        statsRow = new LinearLayout(ctx);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = theme.dp(AppTheme.S12);
        statMin = makeStatView();
        statAvg = makeStatView();
        statAvg.setGravity(Gravity.CENTER_HORIZONTAL);
        statPeak = makeStatView();
        statPeak.setGravity(Gravity.END);
        statsRow.addView(statMin, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statsRow.addView(statAvg, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statsRow.addView(statPeak, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        heroCard.addView(statsRow, sLp);
        content.addView(heroCard);

        // Clusters section
        clustersHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.cpu_clusters));
        content.addView(clustersHeading, UiFactory.sectionTopMargin(theme));

        clustersContainer = new LinearLayout(ctx);
        clustersContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(clustersContainer, UiFactory.blockTopMargin(theme, AppTheme.S12));

        // Hardware section
        hwHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.cpu_hardware));
        content.addView(hwHeading, UiFactory.sectionTopMargin(theme));

        hwGroup = new SectionGroup(ctx, theme);
        rowChip = hwGroup.addRow(ctx, theme, ctx.getString(R.string.cpu_chip), false);
        rowArch = hwGroup.addRow(ctx, theme, ctx.getString(R.string.cpu_arch), false);
        rowClockRange = hwGroup.addRow(ctx, theme, ctx.getString(R.string.cpu_clock_range), false);
        rowGpu = hwGroup.addRow(ctx, theme, ctx.getString(R.string.cpu_gpu), false);
        content.addView(hwGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private TextView makeStatView() {
        TextView tv = UiFactory.caption(ctx, theme, "--", theme.textSecondary);
        AppTheme.enableTabularNums(tv);
        return tv;
    }

    private void showEstimatedInfoSheet() {
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        TextView t = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.cpu_est_info_title));
        body.addView(t);
        TextView msg = UiFactory.body(ctx, theme, ctx.getString(R.string.cpu_est_info_body), theme.textSecondary);
        msg.setLineSpacing(theme.dp(3), 1f);
        body.addView(msg, UiFactory.blockTopMargin(theme, AppTheme.S12));
        final Dialog sheet = BottomSheet.create(ctx, theme, body);
        TextView done = UiFactory.actionButton(ctx, theme, ctx.getString(R.string.done), false,
            new View.OnClickListener() {
                @Override public void onClick(View v) { sheet.dismiss(); }
            });
        body.addView(done, UiFactory.blockTopMargin(theme, AppTheme.S20));
        sheet.show();
    }

    private void rebuildClusters(List<CoreInfo> cores) {
        clustersContainer.removeAllViews();
        coreHolders.clear();
        clusterGroups.clear();
        clusterLabels.clear();
        builtCoreCount = cores.size();

        String[] roleOrder = { "PRIME", "BIG", "LITTLE", "CORE" };
        Map<String, List<CoreInfo>> grouped = new HashMap<String, List<CoreInfo>>();
        for (CoreInfo c : cores) {
            String key = c.role == null ? "CORE" : c.role;
            List<CoreInfo> list = grouped.get(key);
            if (list == null) {
                list = new ArrayList<CoreInfo>();
                grouped.put(key, list);
            }
            list.add(c);
        }

        boolean first = true;
        for (String role : roleOrder) {
            List<CoreInfo> list = grouped.get(role);
            if (list == null || list.isEmpty()) continue;

            String arch = "";
            for (CoreInfo c : list) {
                if (c.coreArchName != null && !c.coreArchName.isEmpty()) {
                    arch = c.coreArchName;
                    break;
                }
            }
            String clusterTitle = clusterName(role) + (arch.isEmpty() ? "" : " · " + arch);
            TextView lbl = UiFactory.caption(ctx, theme, clusterTitle, theme.textSecondary);
            lbl.setTypeface(theme.fontMedium);
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lLp.topMargin = first ? 0 : theme.dp(AppTheme.S16);
            lLp.bottomMargin = theme.dp(AppTheme.S8);
            clustersContainer.addView(lbl, lLp);
            clusterLabels.add(lbl);
            first = false;

            SectionGroup group = new SectionGroup(ctx, theme);
            for (int i = 0; i < list.size(); i++) {
                CoreInfo c = list.get(i);
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(theme.dp(46));
                row.setPadding(theme.dp(AppTheme.S16), theme.dp(AppTheme.S8),
                    theme.dp(AppTheme.S16), theme.dp(AppTheme.S8));

                TextView name = UiFactory.body(ctx, theme,
                    ctx.getString(R.string.core_label, c.index), theme.textPrimary);
                row.addView(name, new LinearLayout.LayoutParams(theme.dp(66), ViewGroup.LayoutParams.WRAP_CONTENT));

                ThinMeterView meter = new ThinMeterView(ctx, theme);
                LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(0, theme.dp(6), 1f);
                mLp.leftMargin = theme.dp(AppTheme.S8);
                mLp.rightMargin = theme.dp(AppTheme.S12);
                row.addView(meter, mLp);

                TextView freq = UiFactory.caption(ctx, theme, "--", theme.textSecondary);
                freq.setTypeface(theme.fontMedium);
                freq.setGravity(Gravity.END);
                AppTheme.enableTabularNums(freq);
                row.addView(freq, new LinearLayout.LayoutParams(theme.dp(78), ViewGroup.LayoutParams.WRAP_CONTENT));

                group.addCustomView(row);
                if (i < list.size() - 1) {
                    View div = new View(ctx);
                    div.setBackgroundColor(theme.hairline);
                    LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, theme.dp(0.75f)));
                    dLp.leftMargin = theme.dp(AppTheme.S16);
                    group.container.addView(div, dLp);
                }
                coreHolders.add(new CoreRowHolder(c.index, name, freq, meter));
            }
            clustersContainer.addView(group.container);
            clusterGroups.add(group);
        }
    }

    private String clusterName(String role) {
        if ("PRIME".equals(role)) return ctx.getString(R.string.cluster_prime);
        if ("BIG".equals(role)) return ctx.getString(R.string.cluster_performance);
        if ("LITTLE".equals(role)) return ctx.getString(R.string.cluster_efficiency);
        return ctx.getString(R.string.cluster_cores);
    }

    @Override
    public View getView() {
        return root;
    }

    @Override
    public void render(TelemetrySnapshot snap, TelemetryHistory history, boolean animate) {
        if (snap == null) return;
        this.lastSnap = snap;
        this.lastHistory = history;

        CpuSnapshot cpu = snap.cpu;
        StaticCpuSpec spec = snap.staticCpu;

        if (cpu.source == CpuSource.PROC_STAT) {
            AppTheme.setTextIfChanged(headerTitle, ctx.getString(R.string.cpu_title));
            infoBtn.setVisibility(View.GONE);
        } else if (cpu.source == CpuSource.FREQ_SCALING) {
            AppTheme.setTextIfChanged(headerTitle, ctx.getString(R.string.cpu_title_estimated));
            infoBtn.setVisibility(View.VISIBLE);
        } else {
            AppTheme.setTextIfChanged(headerTitle, ctx.getString(R.string.cpu_title));
            infoBtn.setVisibility(View.GONE);
        }

        if (cpu.source == CpuSource.APP_PROCESS) {
            cpuTween.cancel();
            heroValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_TITLE);
            heroValue.setTextColor(theme.textSecondary);
            AppTheme.setTextIfChanged(heroValue, ctx.getString(R.string.not_available));
            statsRow.setVisibility(View.GONE);
            chart.setContinuousScrollEnabled(false);
            chart.updateFromHistory(null, null, 0L, 1000L);
        } else {
            heroValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_DISPLAY);
            heroValue.setTextColor(theme.textPrimary);
            cpuTween.animateTo(ctx, theme, heroValue, cpu.usagePercent, "%", 0.45f, "%.0f", animate);
            statsRow.setVisibility(View.VISIBLE);
            chart.setContinuousScrollEnabled(nav.isLiveEnabled() && animate);
            if (history != null) {
                chart.updateFromHistory(history.cpu, null, history.lastSampleElapsedMs, history.intervalMs);
                AppTheme.setTextIfChanged(statMin, ctx.getString(R.string.cpu_stat_min)
                    + " " + String.format(Locale.US, "%.0f%%", history.cpu.min()));
                AppTheme.setTextIfChanged(statAvg, ctx.getString(R.string.cpu_stat_avg)
                    + " " + String.format(Locale.US, "%.0f%%", history.cpu.avg()));
                AppTheme.setTextIfChanged(statPeak, ctx.getString(R.string.cpu_stat_peak)
                    + " " + String.format(Locale.US, "%.0f%%", history.cpu.max()));
            }
        }

        // Cluster-grouped core list
        if (cpu.cores.size() != builtCoreCount) {
            rebuildClusters(cpu.cores);
        }
        for (CoreRowHolder h : coreHolders) {
            if (h.coreIndex >= cpu.cores.size()) continue;
            CoreInfo c = cpu.cores.get(h.coreIndex);
            if (!c.online) {
                AppTheme.setTextIfChanged(h.freqView, ctx.getString(R.string.core_offline));
                h.freqView.setTextColor(theme.textTertiary);
                h.meter.setColors(theme.textTertiary, theme.hairline);
                h.meter.setFraction(0f, animate);
            } else if (c.curFreqKHz <= 0) {
                AppTheme.setTextIfChanged(h.freqView, ctx.getString(R.string.core_restricted));
                h.freqView.setTextColor(theme.textTertiary);
                h.meter.setColors(theme.accent, theme.hairline);
                h.meter.setFraction(c.loadPercent / 100f, animate);
            } else {
                AppTheme.setTextIfChanged(h.freqView, SystemTelemetry.formatFreq(c.curFreqKHz));
                h.freqView.setTextColor(theme.textPrimary);
                h.meter.setColors(theme.statusColorForPercent(c.loadPercent), theme.hairline);
                h.meter.setFraction(c.loadPercent / 100f, animate);
            }
        }

        // Hardware rows
        boolean hasChip = spec.socDisplayName != null && !spec.socDisplayName.isEmpty();
        rowChip.setVisible(hasChip);
        if (hasChip) rowChip.setValue(spec.socDisplayName);

        String arch = (spec.allAbis != null && !spec.allAbis.isEmpty()) ? spec.allAbis : spec.primaryAbi;
        boolean hasArch = arch != null && !arch.isEmpty();
        rowArch.setVisible(hasArch);
        if (hasArch) rowArch.setValue(arch);

        if (spec.globalMaxFreqKHz > 0) {
            rowClockRange.setVisible(true);
            String range = (spec.globalMinFreqKHz > 0 ? SystemTelemetry.formatFreq(spec.globalMinFreqKHz) : "?")
                + " – " + SystemTelemetry.formatFreq(spec.globalMaxFreqKHz);
            rowClockRange.setValue(range);
        } else {
            rowClockRange.setVisible(false);
        }

        boolean hasGpu = spec.gpuRenderer != null && !spec.gpuRenderer.isEmpty();
        rowGpu.setVisible(hasGpu);
        if (hasGpu) rowGpu.setValue(spec.gpuRenderer);
        hwGroup.refreshDividers();
    }

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        ((ImageView) headerBar.getChildAt(0)).setImageDrawable(theme.icon(ctx, R.drawable.ic_back, theme.textPrimary));
        headerBar.getChildAt(0).setBackground(theme.rippleBorderless());
        headerTitle.setTypeface(theme.fontSemiBold);
        headerTitle.setTextColor(theme.textPrimary);
        infoBtn.setImageDrawable(theme.icon(ctx, R.drawable.ic_info, theme.textSecondary));
        infoBtn.setBackground(theme.rippleBorderless());
        heroCard.setBackground(theme.roundedSurface(AppTheme.R_HERO));
        heroValue.setTypeface(theme.fontMedium);
        heroValue.setTextColor(theme.textPrimary);
        chart.applyTheme(theme);
        statMin.setTextColor(theme.textSecondary);
        statAvg.setTextColor(theme.textSecondary);
        statPeak.setTextColor(theme.textSecondary);
        clustersHeading.setTypeface(theme.fontMedium);
        clustersHeading.setTextColor(theme.textPrimary);
        hwHeading.setTypeface(theme.fontMedium);
        hwHeading.setTextColor(theme.textPrimary);
        hwGroup.applyTheme(ctx, theme);
        builtCoreCount = -1; // rebuild cluster rows cleanly with new hairline colors
        cpuTween.resetTextCache();
        if (lastSnap != null) render(lastSnap, lastHistory, false);
    }

    @Override
    public void stopAnimations() {
        cpuTween.cancel();
        chart.stopTick();
        for (CoreRowHolder h : coreHolders) {
            h.meter.stopAnimation();
        }
    }
}
