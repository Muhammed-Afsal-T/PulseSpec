package com.pulsespec.monitor.screen;

import android.content.Context;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.pulsespec.monitor.HardwareModels.DeviceSnapshot;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.SystemTelemetry;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.ExpandableSection;
import com.pulsespec.monitor.ui.RowItem;
import com.pulsespec.monitor.ui.SectionGroup;
import com.pulsespec.monitor.ui.ThinMeterView;
import com.pulsespec.monitor.ui.UiFactory;

/**
 * Storage detail screen: used/free with one thin bar, system partition under Advanced.
 */
public final class StorageDetailScreen implements Screen {

    private final Context ctx;
    private AppTheme theme;

    private final LinearLayout root;
    private final LinearLayout headerBar;
    private final TextView headerTitle;
    private final LinearLayout content;

    private final LinearLayout heroCard;
    private final TextView heroSummary;
    private final ThinMeterView bar;
    private final TextView freeCaption;

    private final SectionGroup group;
    private final RowItem rowUsed, rowFree, rowTotal;

    private final ExpandableSection advanced;
    private final RowItem rowSystemPart;

    private TelemetrySnapshot lastSnap;

    public StorageDetailScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        headerBar = UiFactory.detailHeader(ctx, theme, ctx.getString(R.string.storage_title),
            new View.OnClickListener() {
                @Override public void onClick(View v) { nav.goBack(); }
            }, null);
        headerTitle = (TextView) headerBar.getChildAt(1);
        root.addView(headerBar);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S8),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S32));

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

        bar = new ThinMeterView(ctx, theme);
        bar.setContentDescription(ctx.getString(R.string.storage_bar_desc));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, theme.dp(10));
        bLp.topMargin = theme.dp(AppTheme.S16);
        bLp.bottomMargin = theme.dp(AppTheme.S12);
        heroCard.addView(bar, bLp);

        freeCaption = UiFactory.caption(ctx, theme, "", theme.textSecondary);
        AppTheme.enableTabularNums(freeCaption);
        heroCard.addView(freeCaption);
        content.addView(heroCard);

        group = new SectionGroup(ctx, theme);
        rowUsed = group.addRow(ctx, theme, ctx.getString(R.string.storage_used), false);
        rowFree = group.addRow(ctx, theme, ctx.getString(R.string.storage_free), false);
        rowTotal = group.addRow(ctx, theme, ctx.getString(R.string.storage_total), false);
        content.addView(group.container, UiFactory.blockTopMargin(theme, AppTheme.S16));

        advanced = new ExpandableSection(ctx, theme, ctx.getString(R.string.advanced), content);
        rowSystemPart = advanced.body.addRow(ctx, theme, ctx.getString(R.string.storage_system_partition), false);
        content.addView(advanced.root, UiFactory.blockTopMargin(theme, AppTheme.S24));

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

        if (d.storageTotalBytes <= 0) {
            AppTheme.setTextIfChanged(heroSummary, ctx.getString(R.string.not_available));
            AppTheme.setTextIfChanged(freeCaption, "");
            bar.setFraction(0f, false);
            return;
        }

        long used = Math.max(0L, d.storageTotalBytes - d.storageFreeBytes);
        float frac = used / (float) d.storageTotalBytes;
        AppTheme.setTextIfChanged(heroSummary, ctx.getString(R.string.value_of_total,
            SystemTelemetry.formatShortGb(used), SystemTelemetry.formatShortGb(d.storageTotalBytes)));
        AppTheme.setTextIfChanged(freeCaption, SystemTelemetry.formatShortGb(d.storageFreeBytes) + " free");
        bar.setColors(theme.statusColorForPercent(frac * 100f), theme.hairline);
        bar.setFraction(frac, animate);

        rowUsed.setValue(SystemTelemetry.formatBytes(used));
        rowFree.setValue(SystemTelemetry.formatBytes(d.storageFreeBytes));
        rowTotal.setValue(SystemTelemetry.formatBytes(d.storageTotalBytes));
        group.refreshDividers();

        if (d.systemTotalBytes > 0) {
            advanced.root.setVisibility(View.VISIBLE);
            long sUsed = Math.max(0L, d.systemTotalBytes - d.systemFreeBytes);
            rowSystemPart.setVisible(true);
            rowSystemPart.setValue(ctx.getString(R.string.value_of_total,
                SystemTelemetry.formatShortGb(sUsed), SystemTelemetry.formatShortGb(d.systemTotalBytes)));
        } else {
            advanced.root.setVisibility(View.GONE);
        }
        advanced.body.refreshDividers();

        // Remove any previously injected external volume block before rebuilding
        View oldExt = content.findViewWithTag("ext_storage_wrap");
        if (oldExt != null) content.removeView(oldExt);
        java.util.List<com.pulsespec.monitor.HardwareInspector.ExternalVolume> vols =
            com.pulsespec.monitor.HardwareInspector.readExternalVolumes(ctx);
        if (!vols.isEmpty()) {
            LinearLayout extWrap = new LinearLayout(ctx);
            extWrap.setOrientation(LinearLayout.VERTICAL);
            extWrap.setTag("ext_storage_wrap");
            TextView eh = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.storage_external));
            extWrap.addView(eh, UiFactory.sectionTopMargin(theme));
            SectionGroup eg = new SectionGroup(ctx, theme);
            for (com.pulsespec.monitor.HardwareInspector.ExternalVolume ev : vols) {
                long eUsed = Math.max(0L, ev.totalBytes - ev.freeBytes);
                RowItem er = eg.addRow(ctx, theme, ev.name, false);
                er.setValue(ctx.getString(R.string.value_of_total,
                    SystemTelemetry.formatShortGb(eUsed), SystemTelemetry.formatShortGb(ev.totalBytes)));
            }
            eg.refreshDividers();
            extWrap.addView(eg.container, UiFactory.blockTopMargin(theme, AppTheme.S12));
            content.addView(extWrap);
        }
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
        freeCaption.setTextColor(theme.textSecondary);
        group.applyTheme(ctx, theme);
        advanced.applyTheme(ctx, theme);
        if (lastSnap != null) render(lastSnap, null, false);
    }

    @Override
    public void stopAnimations() {
        bar.stopAnimation();
    }
}
