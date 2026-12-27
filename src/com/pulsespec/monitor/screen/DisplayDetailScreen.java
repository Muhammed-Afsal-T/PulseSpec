package com.pulsespec.monitor.screen;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.pulsespec.monitor.HardwareInspector;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.RowItem;
import com.pulsespec.monitor.ui.SectionGroup;
import com.pulsespec.monitor.ui.UiFactory;

/**
 * Display detail screen: resolution, density, estimated inches, refresh rates, HDR, wide gamut, brightness.
 */
public final class DisplayDetailScreen implements Screen {

    private final Context ctx;
    private AppTheme theme;

    private final LinearLayout root;
    private final LinearLayout headerBar;
    private final TextView headerTitle;
    private final SectionGroup group;
    private final RowItem rowRes, rowDpi, rowSize, rowCurRate, rowRates, rowHdr, rowGamut, rowBright, rowOrient;

    public DisplayDetailScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        headerBar = UiFactory.detailHeader(ctx, theme, ctx.getString(R.string.tools_display),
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
        rowRes = group.addRow(ctx, theme, ctx.getString(R.string.display_resolution), false);
        rowDpi = group.addRow(ctx, theme, ctx.getString(R.string.display_density), false);
        rowSize = group.addRow(ctx, theme, ctx.getString(R.string.display_size_est), false);
        rowCurRate = group.addRow(ctx, theme, ctx.getString(R.string.display_refresh_rate), false);
        rowRates = group.addRow(ctx, theme, ctx.getString(R.string.display_supported_modes), false);
        rowHdr = group.addRow(ctx, theme, ctx.getString(R.string.display_hdr), false);
        rowGamut = group.addRow(ctx, theme, ctx.getString(R.string.display_wide_gamut), false);
        rowBright = group.addRow(ctx, theme, ctx.getString(R.string.display_brightness), false);
        rowOrient = group.addRow(ctx, theme, ctx.getString(R.string.display_orientation), false);
        content.addView(group.container);

        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        refresh();
    }

    public void refresh() {
        HardwareInspector.DisplayDetails d = HardwareInspector.readDisplay(ctx);
        setOpt(rowRes, d.resolution);
        setOpt(rowDpi, d.density);
        setOpt(rowSize, d.sizeInchesEst);
        setOpt(rowCurRate, d.currentRate);
        setOpt(rowRates, d.supportedRates);
        setOpt(rowHdr, d.hdrSupport);
        setOpt(rowGamut, d.wideGamut);
        setOpt(rowBright, d.brightness);
        setOpt(rowOrient, d.orientation);
        group.refreshDividers();
    }

    private void setOpt(RowItem r, String val) {
        boolean show = val != null && !val.isEmpty();
        r.setVisible(show);
        if (show) r.setValue(val);
    }

    @Override public View getView() { return root; }

    @Override
    public void render(TelemetrySnapshot snapshot, TelemetryHistory history, boolean animate) {
        refresh();
    }

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        ((ImageView) headerBar.getChildAt(0)).setImageDrawable(theme.icon(ctx, R.drawable.ic_back, theme.textPrimary));
        headerBar.getChildAt(0).setBackground(theme.rippleBorderless());
        headerTitle.setTypeface(theme.fontSemiBold);
        headerTitle.setTextColor(theme.textPrimary);
        group.applyTheme(ctx, theme);
        refresh();
    }

    @Override public void stopAnimations() {}
}
