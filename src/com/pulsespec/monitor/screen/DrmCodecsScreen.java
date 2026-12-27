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

import java.util.Map;

/**
 * Widevine DRM security level (L1/L3) and hardware/software media codec decoder list.
 */
public final class DrmCodecsScreen implements Screen {

    private final Context ctx;
    private AppTheme theme;

    private final LinearLayout root;
    private final LinearLayout headerBar;
    private final TextView headerTitle;
    private final LinearLayout content;

    public DrmCodecsScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        headerBar = UiFactory.detailHeader(ctx, theme, ctx.getString(R.string.tools_drm_codecs),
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
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        build();
    }

    private void build() {
        content.removeAllViews();
        HardwareInspector.DrmCodecInfo info = HardwareInspector.readDrmAndCodecs();

        // Widevine DRM
        TextView drmH = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.drm_section));
        content.addView(drmH);
        SectionGroup drmG = new SectionGroup(ctx, theme);
        RowItem lvl = drmG.addRow(ctx, theme, ctx.getString(R.string.drm_level), false);
        if (!info.widevineLevel.isEmpty()) {
            lvl.setValue(info.widevineLevel);
            if ("L1".equalsIgnoreCase(info.widevineLevel)) lvl.setValueColor(theme.accent);
            else if ("L3".equalsIgnoreCase(info.widevineLevel)) lvl.setValueColor(theme.warning);
        } else {
            lvl.setValue(ctx.getString(R.string.not_available_short));
        }
        addOpt(drmG, R.string.drm_vendor, info.widevineVendor);
        addOpt(drmG, R.string.drm_version, info.widevineVersion);
        addOpt(drmG, R.string.drm_hdcp, info.maxHdcp);
        drmG.refreshDividers();
        content.addView(drmG.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        // Video decoders
        if (!info.videoDecoders.isEmpty()) {
            TextView vh = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.codecs_video));
            content.addView(vh, UiFactory.sectionTopMargin(theme));
            SectionGroup vg = new SectionGroup(ctx, theme);
            for (Map.Entry<String, String> e : info.videoDecoders.entrySet()) {
                RowItem r = vg.addRow(ctx, theme, e.getKey(), false);
                r.setValue(e.getValue());
                if ("Hardware".equals(e.getValue())) r.setValueColor(theme.accent);
            }
            vg.refreshDividers();
            content.addView(vg.container, UiFactory.blockTopMargin(theme, AppTheme.S12));
        }

        // Audio decoders
        if (!info.audioDecoders.isEmpty()) {
            TextView ah = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.codecs_audio));
            content.addView(ah, UiFactory.sectionTopMargin(theme));
            SectionGroup ag = new SectionGroup(ctx, theme);
            for (Map.Entry<String, String> e : info.audioDecoders.entrySet()) {
                RowItem r = ag.addRow(ctx, theme, e.getKey(), false);
                r.setValue(e.getValue());
            }
            ag.refreshDividers();
            content.addView(ag.container, UiFactory.blockTopMargin(theme, AppTheme.S12));
        }
    }

    private void addOpt(SectionGroup g, int labelRes, String value) {
        if (value == null || value.isEmpty()) return;
        RowItem r = g.addRow(ctx, theme, ctx.getString(labelRes), false);
        r.setValue(value);
    }

    @Override public View getView() { return root; }
    @Override public void render(TelemetrySnapshot snapshot, TelemetryHistory history, boolean animate) {}

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        ((ImageView) headerBar.getChildAt(0)).setImageDrawable(theme.icon(ctx, R.drawable.ic_back, theme.textPrimary));
        headerBar.getChildAt(0).setBackground(theme.rippleBorderless());
        headerTitle.setTypeface(theme.fontSemiBold);
        headerTitle.setTextColor(theme.textPrimary);
        build();
    }

    @Override public void stopAnimations() {}
}
