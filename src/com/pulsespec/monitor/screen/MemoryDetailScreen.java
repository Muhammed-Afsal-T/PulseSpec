package com.pulsespec.monitor.screen;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.pulsespec.monitor.HardwareModels.RamSnapshot;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.SystemTelemetry;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.ExpandableSection;
import com.pulsespec.monitor.ui.RowItem;
import com.pulsespec.monitor.ui.SectionGroup;
import com.pulsespec.monitor.ui.StackedMeterView;
import com.pulsespec.monitor.ui.ThinMeterView;
import com.pulsespec.monitor.ui.UiFactory;

import java.util.Locale;

/**
 * Memory detail screen: one stacked bar (used, cached, free), Available / In use / Total,
 * separate Swap section, and collapsed Advanced kernel details. No app heap rows.
 */
public final class MemoryDetailScreen implements Screen {

    private final Context ctx;
    private AppTheme theme;

    private final LinearLayout root;
    private final LinearLayout headerBar;
    private final TextView headerTitle;
    private final ScrollView scroll;
    private final LinearLayout content;

    private final LinearLayout heroCard;
    private final TextView heroSummary;
    private final StackedMeterView bar;
    private final View dotUsed, dotCached, dotFree;
    private final TextView legUsed, legCached, legFree;

    private final SectionGroup mainGroup;
    private final RowItem rowAvail, rowInUse, rowTotal;

    private final TextView swapHeading;
    private final SectionGroup swapGroup;
    private final RowItem rowSwap;
    private final LinearLayout swapBarWrap;
    private final ThinMeterView swapBar;

    private final ExpandableSection advanced;
    private final RowItem rowFreeKernel, rowCachedBuf, rowSlab, rowThreshold, rowPressure;

    private TelemetrySnapshot lastSnap;

    public MemoryDetailScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        headerBar = UiFactory.detailHeader(ctx, theme, ctx.getString(R.string.memory_title),
            new View.OnClickListener() {
                @Override public void onClick(View v) { nav.goBack(); }
            }, null);
        headerTitle = (TextView) headerBar.getChildAt(1);
        root.addView(headerBar);

        scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S8),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S32));

        // Hero card with single stacked bar
        heroCard = new LinearLayout(ctx);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setBackground(theme.roundedSurface(AppTheme.R_HERO));
        heroCard.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S20),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S20));

        heroSummary = new TextView(ctx);
        heroSummary.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_TITLE);
        heroSummary.setTypeface(theme.fontMedium);
        heroSummary.setTextColor(theme.textPrimary);
        AppTheme.enableTabularNums(heroSummary);
        heroCard.addView(heroSummary);

        bar = new StackedMeterView(ctx, theme);
        bar.setContentDescription(ctx.getString(R.string.memory_bar_desc));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, theme.dp(10));
        bLp.topMargin = theme.dp(AppTheme.S16);
        bLp.bottomMargin = theme.dp(AppTheme.S12);
        heroCard.addView(bar, bLp);

        LinearLayout legend = new LinearLayout(ctx);
        legend.setOrientation(LinearLayout.HORIZONTAL);
        legend.setGravity(Gravity.CENTER_VERTICAL);

        dotUsed = new View(ctx);
        legUsed = UiFactory.caption(ctx, theme, ctx.getString(R.string.memory_used_legend), theme.textSecondary);
        addLegend(legend, dotUsed, legUsed, theme.accent);

        dotCached = new View(ctx);
        legCached = UiFactory.caption(ctx, theme, ctx.getString(R.string.memory_cached_legend), theme.textSecondary);
        addLegend(legend, dotCached, legCached, theme.textSecondary);

        dotFree = new View(ctx);
        legFree = UiFactory.caption(ctx, theme, ctx.getString(R.string.memory_free_legend), theme.textSecondary);
        addLegend(legend, dotFree, legFree, theme.hairline);

        heroCard.addView(legend);
        content.addView(heroCard);

        // Main rows
        mainGroup = new SectionGroup(ctx, theme);
        rowAvail = mainGroup.addRow(ctx, theme, ctx.getString(R.string.memory_available), false);
        rowInUse = mainGroup.addRow(ctx, theme, ctx.getString(R.string.memory_in_use), false);
        rowTotal = mainGroup.addRow(ctx, theme, ctx.getString(R.string.memory_total), false);
        content.addView(mainGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S16));

        // Swap section
        swapHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.memory_swap));
        content.addView(swapHeading, UiFactory.sectionTopMargin(theme));

        swapGroup = new SectionGroup(ctx, theme);
        rowSwap = swapGroup.addRow(ctx, theme, ctx.getString(R.string.memory_in_use), false);
        swapBarWrap = new LinearLayout(ctx);
        swapBarWrap.setPadding(theme.dp(AppTheme.S16), 0, theme.dp(AppTheme.S16), theme.dp(AppTheme.S16));
        swapBar = new ThinMeterView(ctx, theme);
        swapBarWrap.addView(swapBar, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, theme.dp(6)));
        swapGroup.addCustomView(swapBarWrap);
        content.addView(swapGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        // Collapsed Advanced kernel details
        advanced = new ExpandableSection(ctx, theme, ctx.getString(R.string.advanced), content);
        rowFreeKernel = advanced.body.addRow(ctx, theme, ctx.getString(R.string.memory_free_kernel), false);
        rowCachedBuf = advanced.body.addRow(ctx, theme, ctx.getString(R.string.memory_cached_buffers), false);
        rowSlab = advanced.body.addRow(ctx, theme, ctx.getString(R.string.memory_reclaimable), false);
        rowThreshold = advanced.body.addRow(ctx, theme, ctx.getString(R.string.memory_threshold), false);
        rowPressure = advanced.body.addRow(ctx, theme, ctx.getString(R.string.memory_pressure), false);
        content.addView(advanced.root, UiFactory.blockTopMargin(theme, AppTheme.S24));

        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private void addLegend(LinearLayout parent, View dot, TextView label, int color) {
        dot.setBackground(theme.roundedFill(color, 99f));
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(theme.dp(8), theme.dp(8));
        dLp.rightMargin = theme.dp(6);
        parent.addView(dot, dLp);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lLp.rightMargin = theme.dp(AppTheme.S16);
        parent.addView(label, lLp);
    }

    @Override
    public View getView() {
        return root;
    }

    @Override
    public void render(TelemetrySnapshot snap, TelemetryHistory history, boolean animate) {
        if (snap == null) return;
        this.lastSnap = snap;
        RamSnapshot ram = snap.ram;

        if (ram.totalBytes <= 0) {
            AppTheme.setTextIfChanged(heroSummary, ctx.getString(R.string.not_available));
            bar.setSegments(0f, 0f, false);
            return;
        }

        String summary = ctx.getString(R.string.value_of_total,
            SystemTelemetry.formatShortGb(ram.usedBytes),
            SystemTelemetry.formatShortGb(ram.totalBytes));
        AppTheme.setTextIfChanged(heroSummary, summary);

        long total = Math.max(1L, ram.totalBytes);
        long cacheTotal = Math.max(0L, ram.cachedBytes) + Math.max(0L, ram.buffersBytes);
        float usedFrac, cacheFrac;
        if (ram.hasMemInfo && ram.memFreeBytes >= 0 && cacheTotal > 0) {
            long realUsed = Math.max(0L, ram.totalBytes - ram.memFreeBytes - cacheTotal);
            usedFrac = realUsed / (float) total;
            cacheFrac = cacheTotal / (float) total;
            dotCached.setVisibility(View.VISIBLE);
            legCached.setVisibility(View.VISIBLE);
            rowFreeKernel.setVisible(true);
            rowFreeKernel.setValue(SystemTelemetry.formatBytes(ram.memFreeBytes));
            rowCachedBuf.setVisible(true);
            rowCachedBuf.setValue(SystemTelemetry.formatBytes(cacheTotal));
        } else {
            usedFrac = ram.usedBytes / (float) total;
            cacheFrac = 0f;
            dotCached.setVisibility(View.GONE);
            legCached.setVisibility(View.GONE);
            rowFreeKernel.setVisible(false);
            rowCachedBuf.setVisible(false);
        }

        bar.setColors(theme.statusColorForPercent(ram.usedPercent), theme.textSecondary, theme.hairline);
        bar.setSegments(usedFrac, cacheFrac, animate);

        rowAvail.setValue(SystemTelemetry.formatBytes(ram.availBytes));
        rowInUse.setValue(SystemTelemetry.formatBytes(ram.usedBytes)
            + String.format(Locale.US, " (%.0f%%)", ram.usedPercent));
        rowTotal.setValue(SystemTelemetry.formatBytes(ram.totalBytes));
        mainGroup.refreshDividers();

        // Swap
        if (ram.swapTotalBytes > 0 && ram.swapFreeBytes >= 0) {
            long sUsed = Math.max(0L, ram.swapTotalBytes - ram.swapFreeBytes);
            float sFrac = sUsed / (float) ram.swapTotalBytes;
            rowSwap.setValue(ctx.getString(R.string.value_of_total,
                SystemTelemetry.formatShortGb(sUsed),
                SystemTelemetry.formatShortGb(ram.swapTotalBytes)));
            swapBarWrap.setVisibility(View.VISIBLE);
            swapBar.setColors(theme.textSecondary, theme.hairline);
            swapBar.setFraction(sFrac, animate);
        } else {
            rowSwap.setValue(ctx.getString(R.string.memory_swap_unavailable));
            swapBarWrap.setVisibility(View.GONE);
        }

        // Advanced
        rowSlab.setVisible(ram.sreclaimableBytes > 0);
        if (ram.sreclaimableBytes > 0) rowSlab.setValue(SystemTelemetry.formatBytes(ram.sreclaimableBytes));

        rowThreshold.setVisible(ram.thresholdBytes > 0);
        if (ram.thresholdBytes > 0) rowThreshold.setValue(SystemTelemetry.formatBytes(ram.thresholdBytes));

        rowPressure.setVisible(true);
        rowPressure.setValue(ctx.getString(ram.lowMemory
            ? R.string.memory_pressure_low : R.string.memory_pressure_normal));
        rowPressure.setValueColor(ram.lowMemory ? theme.critical : theme.textPrimary);
        advanced.body.refreshDividers();
    }

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        ((ImageView) headerBar.getChildAt(0)).setImageDrawable(theme.icon(ctx, R.drawable.ic_back, theme.textPrimary));
        headerBar.getChildAt(0).setBackground(theme.rippleBorderless());
        headerTitle.setTypeface(theme.fontSemiBold);
        headerTitle.setTextColor(theme.textPrimary);
        heroCard.setBackground(theme.roundedSurface(AppTheme.R_HERO));
        heroSummary.setTypeface(theme.fontMedium);
        heroSummary.setTextColor(theme.textPrimary);
        dotUsed.setBackground(theme.roundedFill(theme.accent, 99f));
        dotCached.setBackground(theme.roundedFill(theme.textSecondary, 99f));
        dotFree.setBackground(theme.roundedFill(theme.hairline, 99f));
        legUsed.setTextColor(theme.textSecondary);
        legCached.setTextColor(theme.textSecondary);
        legFree.setTextColor(theme.textSecondary);
        mainGroup.applyTheme(ctx, theme);
        swapHeading.setTypeface(theme.fontMedium);
        swapHeading.setTextColor(theme.textPrimary);
        swapGroup.applyTheme(ctx, theme);
        swapBar.setColors(theme.textSecondary, theme.hairline);
        advanced.applyTheme(ctx, theme);
        if (lastSnap != null) render(lastSnap, null, false);
    }

    @Override
    public void stopAnimations() {
        bar.stopAnimation();
        swapBar.stopAnimation();
    }
}
