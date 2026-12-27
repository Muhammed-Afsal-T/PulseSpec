package com.pulsespec.monitor.screen;

import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Camera metadata detail screen using Camera2 characteristics without CAMERA permission.
 */
public final class CameraDetailScreen implements Screen {

    private final Context ctx;
    private AppTheme theme;

    private final LinearLayout root;
    private final LinearLayout headerBar;
    private final TextView headerTitle;
    private final LinearLayout content;
    private final List<SectionGroup> groups = new ArrayList<SectionGroup>();
    private final List<TextView> headings = new ArrayList<TextView>();

    public CameraDetailScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        headerBar = UiFactory.detailHeader(ctx, theme, ctx.getString(R.string.tools_camera),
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

        buildCameras();
    }

    private void buildCameras() {
        content.removeAllViews();
        groups.clear();
        headings.clear();

        List<HardwareInspector.CameraSpec> cams = HardwareInspector.readCameras(ctx);
        if (cams.isEmpty()) {
            TextView empty = UiFactory.body(ctx, theme, ctx.getString(R.string.camera_none), theme.textSecondary);
            content.addView(empty);
            return;
        }

        boolean first = true;
        for (HardwareInspector.CameraSpec c : cams) {
            String facing = c.facing == CameraCharacteristics.LENS_FACING_FRONT
                ? ctx.getString(R.string.camera_front)
                : (c.facing == CameraCharacteristics.LENS_FACING_EXTERNAL
                    ? ctx.getString(R.string.camera_external)
                    : ctx.getString(R.string.camera_rear));
            String headingText = facing + " · ID " + c.id;
            TextView h = UiFactory.sectionHeading(ctx, theme, headingText);
            LinearLayout.LayoutParams hLp = first
                ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                : UiFactory.sectionTopMargin(theme);
            content.addView(h, hLp);
            headings.add(h);
            first = false;

            SectionGroup g = new SectionGroup(ctx, theme);
            addOpt(g, R.string.camera_megapixels, c.megapixels);
            addOpt(g, R.string.camera_sensor_res, c.sensorRes);
            addOpt(g, R.string.camera_aperture, c.aperture);
            addOpt(g, R.string.camera_focal, c.focalLength);
            addOpt(g, R.string.camera_sensor_size, c.sensorSize);
            addOpt(g, R.string.camera_max_video, c.maxVideo);
            RowItem ois = g.addRow(ctx, theme, ctx.getString(R.string.camera_ois), false);
            ois.setValue(ctx.getString(c.hasOis ? R.string.yes : R.string.no));
            RowItem flash = g.addRow(ctx, theme, ctx.getString(R.string.camera_flash), false);
            flash.setValue(ctx.getString(c.hasFlash ? R.string.yes : R.string.no));
            RowItem raw = g.addRow(ctx, theme, ctx.getString(R.string.camera_raw), false);
            raw.setValue(ctx.getString(c.hasRaw ? R.string.yes : R.string.no));
            g.refreshDividers();
            content.addView(g.container, UiFactory.blockTopMargin(theme, AppTheme.S12));
            groups.add(g);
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
        buildCameras();
    }

    @Override public void stopAnimations() {}
}
