package com.pulsespec.monitor.screen;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.RowItem;
import com.pulsespec.monitor.ui.SectionGroup;
import com.pulsespec.monitor.ui.SegmentedControl;
import com.pulsespec.monitor.ui.UiFactory;

/**
 * Settings screen: Theme (System/Light/Dark), Live updates switch, Refresh rate,
 * Network units, and About (version + the single no-internet statement).
 */
public final class SettingsScreen implements Screen {

    private final Context ctx;
    private final ScreenNavigator nav;
    private AppTheme theme;

    private final LinearLayout root;
    private final LinearLayout headerBar;
    private final TextView headerTitle;

    private final TextView appearanceHeading;
    private final SectionGroup appearanceGroup;
    private final TextView themeLabel;
    private final SegmentedControl themeControl;

    private final TextView monitoringHeading;
    private final SectionGroup monitoringGroup;
    private final Switch liveSwitch;
    private final TextView rateLabel;
    private final SegmentedControl rateControl;
    private final TextView unitsLabel;
    private final SegmentedControl unitsControl;

    private final TextView aboutHeading;
    private final SectionGroup aboutGroup;
    private final RowItem rowVersion;
    private final TextView noInternetLine;

    public SettingsScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;
        this.nav = nav;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        headerBar = UiFactory.detailHeader(ctx, theme, ctx.getString(R.string.settings_title),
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

        // Appearance
        appearanceHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.settings_appearance));
        content.addView(appearanceHeading);

        appearanceGroup = new SectionGroup(ctx, theme);
        LinearLayout themeWrap = makePaddedBlock();
        themeLabel = UiFactory.body(ctx, theme, ctx.getString(R.string.settings_theme), theme.textPrimary);
        themeWrap.addView(themeLabel);
        String[] themeLabels = {
            ctx.getString(R.string.settings_theme_system),
            ctx.getString(R.string.settings_theme_light),
            ctx.getString(R.string.settings_theme_dark)
        };
        themeControl = new SegmentedControl(ctx, theme, themeLabels, nav.getThemeMode(),
            new SegmentedControl.OnSelectListener() {
                @Override
                public void onSelected(int index) {
                    nav.setThemeMode(index);
                }
            });
        themeWrap.addView(themeControl.root, UiFactory.blockTopMargin(theme, AppTheme.S12));
        appearanceGroup.addCustomView(themeWrap);
        content.addView(appearanceGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        // Monitoring
        monitoringHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.settings_monitoring));
        content.addView(monitoringHeading, UiFactory.sectionTopMargin(theme));

        monitoringGroup = new SectionGroup(ctx, theme);

        // Live updates row with Switch
        LinearLayout liveRow = new LinearLayout(ctx);
        liveRow.setOrientation(LinearLayout.HORIZONTAL);
        liveRow.setGravity(Gravity.CENTER_VERTICAL);
        liveRow.setMinimumHeight(theme.dp(54));
        liveRow.setPadding(theme.dp(AppTheme.S16), theme.dp(AppTheme.S8),
            theme.dp(AppTheme.S16), theme.dp(AppTheme.S8));
        TextView liveLbl = UiFactory.body(ctx, theme, ctx.getString(R.string.settings_live_updates), theme.textPrimary);
        liveRow.addView(liveLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        liveSwitch = new Switch(ctx);
        liveSwitch.setChecked(nav.isLiveEnabled());
        liveSwitch.setContentDescription(ctx.getString(R.string.settings_live_updates));
        liveSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                nav.setLiveEnabled(isChecked);
            }
        });
        liveRow.addView(liveSwitch);
        monitoringGroup.addCustomView(liveRow);
        monitoringGroup.container.addView(makeInsetHairline());

        // Refresh rate
        LinearLayout rateWrap = makePaddedBlock();
        rateLabel = UiFactory.body(ctx, theme, ctx.getString(R.string.settings_refresh_rate), theme.textPrimary);
        rateWrap.addView(rateLabel);
        int rateIdx = rateToIdx(nav.getRefreshRateMs());
        String[] rateLabels = {
            ctx.getString(R.string.settings_rate_fast),
            ctx.getString(R.string.settings_rate_normal),
            ctx.getString(R.string.settings_rate_slow)
        };
        rateControl = new SegmentedControl(ctx, theme, rateLabels, rateIdx,
            new SegmentedControl.OnSelectListener() {
                @Override
                public void onSelected(int index) {
                    long ms = index == 0 ? 500L : (index == 2 ? 2000L : 1000L);
                    nav.setRefreshRateMs(ms);
                    rateControl.setSelectedIndex(index, SettingsScreen.this.theme);
                }
            });
        rateWrap.addView(rateControl.root, UiFactory.blockTopMargin(theme, AppTheme.S12));
        monitoringGroup.addCustomView(rateWrap);
        monitoringGroup.container.addView(makeInsetHairline());

        // Network units
        LinearLayout unitsWrap = makePaddedBlock();
        unitsLabel = UiFactory.body(ctx, theme, ctx.getString(R.string.settings_network_units), theme.textPrimary);
        unitsWrap.addView(unitsLabel);
        String[] unitLabels = {
            ctx.getString(R.string.settings_units_bytes),
            ctx.getString(R.string.settings_units_bits)
        };
        unitsControl = new SegmentedControl(ctx, theme, unitLabels, nav.isNetAsBits() ? 1 : 0,
            new SegmentedControl.OnSelectListener() {
                @Override
                public void onSelected(int index) {
                    nav.setNetAsBits(index == 1);
                    unitsControl.setSelectedIndex(index, SettingsScreen.this.theme);
                }
            });
        unitsWrap.addView(unitsControl.root, UiFactory.blockTopMargin(theme, AppTheme.S12));
        monitoringGroup.addCustomView(unitsWrap);
        monitoringGroup.container.addView(makeInsetHairline());

        // Dual-cell battery toggle
        LinearLayout dualRow = new LinearLayout(ctx);
        dualRow.setOrientation(LinearLayout.HORIZONTAL);
        dualRow.setGravity(Gravity.CENTER_VERTICAL);
        dualRow.setMinimumHeight(theme.dp(56));
        dualRow.setPadding(theme.dp(AppTheme.S16), theme.dp(AppTheme.S12),
            theme.dp(AppTheme.S16), theme.dp(AppTheme.S12));
        LinearLayout dualLeft = new LinearLayout(ctx);
        dualLeft.setOrientation(LinearLayout.VERTICAL);
        TextView dualLbl = UiFactory.body(ctx, theme, ctx.getString(R.string.settings_dual_cell), theme.textPrimary);
        TextView dualSub = UiFactory.caption(ctx, theme, ctx.getString(R.string.settings_dual_cell_hint), theme.textTertiary);
        dualLeft.addView(dualLbl);
        dualLeft.addView(dualSub);
        dualRow.addView(dualLeft, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch dualSwitch = new Switch(ctx);
        dualSwitch.setChecked(nav.isDualCellEnabled());
        dualSwitch.setContentDescription(ctx.getString(R.string.settings_dual_cell));
        dualSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                nav.setDualCellEnabled(isChecked);
            }
        });
        dualRow.addView(dualSwitch);
        monitoringGroup.addCustomView(dualRow);

        content.addView(monitoringGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        // About (single home for the "no internet permission" statement)
        aboutHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.settings_about));
        content.addView(aboutHeading, UiFactory.sectionTopMargin(theme));

        aboutGroup = new SectionGroup(ctx, theme);
        rowVersion = aboutGroup.addRow(ctx, theme, ctx.getString(R.string.settings_version), false);
        rowVersion.setValue(nav.getAppVersion());
        noInternetLine = UiFactory.body(ctx, theme,
            ctx.getString(R.string.settings_no_internet), theme.textSecondary);
        noInternetLine.setPadding(theme.dp(AppTheme.S16), theme.dp(AppTheme.S12),
            theme.dp(AppTheme.S16), theme.dp(AppTheme.S16));
        aboutGroup.addCustomView(noInternetLine);
        aboutGroup.refreshDividers();
        content.addView(aboutGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private LinearLayout makePaddedBlock() {
        LinearLayout ll = new LinearLayout(ctx);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(theme.dp(AppTheme.S16), theme.dp(AppTheme.S12),
            theme.dp(AppTheme.S16), theme.dp(AppTheme.S16));
        return ll;
    }

    private View makeInsetHairline() {
        View d = new View(ctx);
        d.setTag("hairline");
        d.setBackgroundColor(theme.hairline);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, theme.dp(0.75f)));
        lp.leftMargin = theme.dp(AppTheme.S16);
        d.setLayoutParams(lp);
        return d;
    }

    private static int rateToIdx(long ms) {
        if (ms <= 500L) return 0;
        if (ms >= 2000L) return 2;
        return 1;
    }

    @Override
    public View getView() {
        return root;
    }

    @Override
    public void render(TelemetrySnapshot snapshot, TelemetryHistory history, boolean animate) {
        // Controls reflect preferences directly
    }

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        ((ImageView) headerBar.getChildAt(0)).setImageDrawable(theme.icon(ctx, R.drawable.ic_back, theme.textPrimary));
        headerBar.getChildAt(0).setBackground(theme.rippleBorderless());
        headerTitle.setTypeface(theme.fontSemiBold);
        headerTitle.setTextColor(theme.textPrimary);
        appearanceHeading.setTypeface(theme.fontMedium);
        appearanceHeading.setTextColor(theme.textPrimary);
        appearanceGroup.applyTheme(ctx, theme);
        themeLabel.setTextColor(theme.textPrimary);
        themeControl.setSelectedIndex(nav.getThemeMode(), theme);
        monitoringHeading.setTypeface(theme.fontMedium);
        monitoringHeading.setTextColor(theme.textPrimary);
        monitoringGroup.applyTheme(ctx, theme);
        // Refresh embedded custom hairlines & label inside monitoringGroup
        for (int i = 0; i < monitoringGroup.container.getChildCount(); i++) {
            View child = monitoringGroup.container.getChildAt(i);
            if ("hairline".equals(child.getTag())) {
                child.setBackgroundColor(theme.hairline);
            } else if (child instanceof LinearLayout && ((LinearLayout) child).getChildCount() > 0) {
                View first = ((LinearLayout) child).getChildAt(0);
                if (first instanceof TextView) {
                    ((TextView) first).setTextColor(theme.textPrimary);
                } else if (first instanceof LinearLayout && ((LinearLayout) first).getChildCount() >= 2) {
                    View t1 = ((LinearLayout) first).getChildAt(0);
                    View t2 = ((LinearLayout) first).getChildAt(1);
                    if (t1 instanceof TextView) ((TextView) t1).setTextColor(theme.textPrimary);
                    if (t2 instanceof TextView) ((TextView) t2).setTextColor(theme.textTertiary);
                }
            }
        }
        rateLabel.setTextColor(theme.textPrimary);
        rateControl.applyTheme(theme);
        unitsLabel.setTextColor(theme.textPrimary);
        unitsControl.applyTheme(theme);
        aboutHeading.setTypeface(theme.fontMedium);
        aboutHeading.setTextColor(theme.textPrimary);
        aboutGroup.applyTheme(ctx, theme);
        noInternetLine.setTextColor(theme.textSecondary);
    }

    @Override
    public void stopAnimations() {}
}
