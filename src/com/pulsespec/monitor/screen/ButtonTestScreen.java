package com.pulsespec.monitor.screen;

import android.content.Context;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.RowItem;
import com.pulsespec.monitor.ui.SectionGroup;
import com.pulsespec.monitor.ui.UiFactory;

/**
 * Hardware volume button test receiving key events forwarded from MainActivity.
 */
public final class ButtonTestScreen implements Screen {

    private final Context ctx;
    private AppTheme theme;
    private final LinearLayout root;
    private final LinearLayout headerBar;
    private final TextView headerTitle;
    private final TextView hint;
    private final SectionGroup group;
    private final RowItem rowVolUp, rowVolDown;

    public ButtonTestScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        headerBar = UiFactory.detailHeader(ctx, theme, ctx.getString(R.string.tools_button_test),
            new View.OnClickListener() {
                @Override public void onClick(View v) { nav.goBack(); }
            }, null);
        headerTitle = (TextView) headerBar.getChildAt(1);
        root.addView(headerBar);

        LinearLayout content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S8),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S32));

        hint = UiFactory.body(ctx, theme, ctx.getString(R.string.test_button_hint), theme.textSecondary);
        content.addView(hint);

        group = new SectionGroup(ctx, theme);
        rowVolUp = group.addRow(ctx, theme, ctx.getString(R.string.test_btn_vol_up), false);
        rowVolDown = group.addRow(ctx, theme, ctx.getString(R.string.test_btn_vol_down), false);
        rowVolUp.setValue(ctx.getString(R.string.test_btn_waiting));
        rowVolDown.setValue(ctx.getString(R.string.test_btn_waiting));
        group.refreshDividers();
        content.addView(group.container, UiFactory.blockTopMargin(theme, AppTheme.S16));

        root.addView(content, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    public boolean handleKeyDown(int keyCode) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            rowVolUp.setValue(ctx.getString(R.string.test_btn_pressed));
            rowVolUp.setValueColor(theme.accent);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            rowVolDown.setValue(ctx.getString(R.string.test_btn_pressed));
            rowVolDown.setValueColor(theme.accent);
            return true;
        }
        return false;
    }

    @Override public View getView() { return root; }

    @Override
    public void render(TelemetrySnapshot snapshot, TelemetryHistory history, boolean animate) {
        rowVolUp.setValue(ctx.getString(R.string.test_btn_waiting));
        rowVolUp.setValueColor(theme.textSecondary);
        rowVolDown.setValue(ctx.getString(R.string.test_btn_waiting));
        rowVolDown.setValueColor(theme.textSecondary);
    }

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        ((ImageView) headerBar.getChildAt(0)).setImageDrawable(theme.icon(ctx, R.drawable.ic_back, theme.textPrimary));
        headerBar.getChildAt(0).setBackground(theme.rippleBorderless());
        headerTitle.setTypeface(theme.fontSemiBold);
        headerTitle.setTextColor(theme.textPrimary);
        hint.setTextColor(theme.textSecondary);
        group.applyTheme(ctx, theme);
    }

    @Override public void stopAnimations() {}
}
