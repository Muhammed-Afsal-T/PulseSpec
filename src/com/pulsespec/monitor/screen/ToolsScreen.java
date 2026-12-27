package com.pulsespec.monitor.screen;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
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
import com.pulsespec.monitor.ui.UiFactory;

/**
 * Calm Tools tab grouping Hardware info (Display, Camera, DRM/Codecs, Sensors),
 * interactive Hardware tests (Screen, Touch, Speaker, Vibration, Buttons),
 * and the optional Floating monitor overlay toggle.
 */
public final class ToolsScreen implements Screen {

    private final Context ctx;
    private final ScreenNavigator nav;
    private AppTheme theme;

    private final ScrollView scroll;
    private final TextView titleView;
    private final TextView hwHeading, diagHeading, overlayHeading;
    private final SectionGroup hwGroup, diagGroup, overlayGroup;
    private final RowItem rowDisplay, rowCamera, rowDrm, rowSensors;
    private final RowItem rowScreen, rowTouch, rowSpeaker, rowVib, rowBtn;
    private final TextView overlayLabel, overlaySub;
    private final Switch overlaySwitch;
    private boolean updatingSwitch = false;

    public ToolsScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;
        this.nav = nav;

        scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S12),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S32));

        titleView = UiFactory.title(ctx, theme, ctx.getString(R.string.tools_title));
        content.addView(titleView);

        // Hardware info
        hwHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.tools_hardware));
        content.addView(hwHeading, UiFactory.blockTopMargin(theme, AppTheme.S24));

        hwGroup = new SectionGroup(ctx, theme);
        rowDisplay = hwGroup.addRow(ctx, theme, ctx.getString(R.string.tools_display), true);
        rowDisplay.setClickAction(theme, new View.OnClickListener() {
            @Override public void onClick(View v) { nav.openDetail(ScreenNavigator.DETAIL_DISPLAY); }
        });
        rowCamera = hwGroup.addRow(ctx, theme, ctx.getString(R.string.tools_camera), true);
        rowCamera.setClickAction(theme, new View.OnClickListener() {
            @Override public void onClick(View v) { nav.openDetail(ScreenNavigator.DETAIL_CAMERA); }
        });
        rowDrm = hwGroup.addRow(ctx, theme, ctx.getString(R.string.tools_drm_codecs), true);
        rowDrm.setClickAction(theme, new View.OnClickListener() {
            @Override public void onClick(View v) { nav.openDetail(ScreenNavigator.DETAIL_DRM_CODECS); }
        });
        rowSensors = hwGroup.addRow(ctx, theme, ctx.getString(R.string.tools_sensors), true);
        rowSensors.setClickAction(theme, new View.OnClickListener() {
            @Override public void onClick(View v) { nav.openDetail(ScreenNavigator.DETAIL_SENSORS); }
        });
        hwGroup.refreshDividers();
        content.addView(hwGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        // Hardware tests
        diagHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.tools_diagnostics));
        content.addView(diagHeading, UiFactory.sectionTopMargin(theme));

        diagGroup = new SectionGroup(ctx, theme);
        rowScreen = addTestRow(diagGroup, R.string.tools_screen_test, R.string.tools_screen_test_hint, ScreenNavigator.DETAIL_SCREEN_TEST);
        rowTouch = addTestRow(diagGroup, R.string.tools_touch_test, R.string.tools_touch_test_hint, ScreenNavigator.DETAIL_TOUCH_TEST);
        rowSpeaker = addTestRow(diagGroup, R.string.tools_speaker_test, R.string.tools_speaker_test_hint, ScreenNavigator.DETAIL_SPEAKER_TEST);
        rowVib = addTestRow(diagGroup, R.string.tools_vibration_test, R.string.tools_vibration_test_hint, ScreenNavigator.DETAIL_VIBRATION_TEST);
        rowBtn = addTestRow(diagGroup, R.string.tools_button_test, R.string.tools_button_test_hint, ScreenNavigator.DETAIL_BUTTON_TEST);
        diagGroup.refreshDividers();
        content.addView(diagGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        // Overlay
        overlayHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.tools_overlay));
        content.addView(overlayHeading, UiFactory.sectionTopMargin(theme));

        overlayGroup = new SectionGroup(ctx, theme);
        LinearLayout oRow = new LinearLayout(ctx);
        oRow.setOrientation(LinearLayout.HORIZONTAL);
        oRow.setGravity(Gravity.CENTER_VERTICAL);
        oRow.setMinimumHeight(theme.dp(56));
        oRow.setPadding(theme.dp(AppTheme.S16), theme.dp(AppTheme.S12),
            theme.dp(AppTheme.S16), theme.dp(AppTheme.S12));
        LinearLayout oLeft = new LinearLayout(ctx);
        oLeft.setOrientation(LinearLayout.VERTICAL);
        overlayLabel = UiFactory.body(ctx, theme, ctx.getString(R.string.tools_floating_monitor), theme.textPrimary);
        overlaySub = UiFactory.caption(ctx, theme, ctx.getString(R.string.tools_floating_hint), theme.textTertiary);
        oLeft.addView(overlayLabel);
        oLeft.addView(overlaySub);
        oRow.addView(oLeft, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        overlaySwitch = new Switch(ctx);
        overlaySwitch.setChecked(nav.isFloatingMonitorRunning());
        overlaySwitch.setContentDescription(ctx.getString(R.string.tools_floating_monitor));
        overlaySwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (updatingSwitch) return;
                nav.toggleFloatingMonitor(isChecked);
                buttonView.postDelayed(new Runnable() {
                    @Override public void run() { syncOverlaySwitch(); }
                }, 300L);
            }
        });
        oRow.addView(overlaySwitch);
        overlayGroup.addCustomView(oRow);
        content.addView(overlayGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        scroll.addView(content);
    }

    private RowItem addTestRow(SectionGroup g, int titleRes, int hintRes, final int detailId) {
        RowItem r = g.addRow(ctx, theme, ctx.getString(titleRes), true);
        r.setSubtitle(ctx.getString(hintRes));
        r.setClickAction(theme, new View.OnClickListener() {
            @Override public void onClick(View v) { nav.openDetail(detailId); }
        });
        return r;
    }

    public void syncOverlaySwitch() {
        updatingSwitch = true;
        overlaySwitch.setChecked(nav.isFloatingMonitorRunning());
        updatingSwitch = false;
    }

    @Override public View getView() { return scroll; }

    @Override
    public void render(TelemetrySnapshot snapshot, TelemetryHistory history, boolean animate) {
        syncOverlaySwitch();
        if (snapshot != null && snapshot.device.displayRes != null && !snapshot.device.displayRes.isEmpty()) {
            String d = snapshot.device.displayRes;
            if (snapshot.device.displayRefreshHz > 1f) {
                d += String.format(java.util.Locale.US, " · %.0f Hz", snapshot.device.displayRefreshHz);
            }
            rowDisplay.setValue(d);
        }
    }

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        titleView.setTypeface(theme.fontSemiBold);
        titleView.setTextColor(theme.textPrimary);
        hwHeading.setTypeface(theme.fontMedium);
        hwHeading.setTextColor(theme.textPrimary);
        hwGroup.applyTheme(ctx, theme);
        diagHeading.setTypeface(theme.fontMedium);
        diagHeading.setTextColor(theme.textPrimary);
        diagGroup.applyTheme(ctx, theme);
        overlayHeading.setTypeface(theme.fontMedium);
        overlayHeading.setTextColor(theme.textPrimary);
        overlayGroup.applyTheme(ctx, theme);
        overlayLabel.setTextColor(theme.textPrimary);
        overlaySub.setTextColor(theme.textTertiary);
    }

    @Override public void stopAnimations() {}
}
