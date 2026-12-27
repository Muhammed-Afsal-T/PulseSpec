package com.pulsespec.monitor.screen;

import android.content.Context;
import android.graphics.Color;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;

/**
 * Full-screen solid color cycle for spotting dead pixels, stuck pixels, and burn-in.
 * Tap advances color; double-tap or back exits.
 */
public final class ScreenTestScreen implements Screen {

    private static final int[] COLORS = {
        Color.RED, Color.GREEN, Color.BLUE, Color.WHITE, Color.BLACK, Color.GRAY
    };

    private final Context ctx;
    private final FrameLayout root;
    private final TextView hint;
    private int index = 0;
    private long lastTapMs = 0L;

    public ScreenTestScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        root = new FrameLayout(ctx);
        root.setBackgroundColor(COLORS[0]);
        root.setClickable(true);

        hint = new TextView(ctx);
        hint.setText(ctx.getString(R.string.test_tap_advance));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_CAPTION);
        hint.setTypeface(theme.fontMedium);
        hint.setTextColor(Color.WHITE);
        hint.setBackgroundColor(0x88000000);
        hint.setPadding(theme.dp(AppTheme.S16), theme.dp(AppTheme.S8),
            theme.dp(AppTheme.S16), theme.dp(AppTheme.S8));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = theme.dp(AppTheme.S32);
        root.addView(hint, lp);

        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                long now = SystemClock.elapsedRealtime();
                if (now - lastTapMs < 260L) {
                    nav.goBack();
                    return;
                }
                lastTapMs = now;
                index = (index + 1) % COLORS.length;
                root.setBackgroundColor(COLORS[index]);
                hint.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
            }
        });
    }

    public void reset() {
        index = 0;
        root.setBackgroundColor(COLORS[0]);
        hint.setVisibility(View.VISIBLE);
    }

    @Override public View getView() { return root; }
    @Override public void render(TelemetrySnapshot snapshot, TelemetryHistory history, boolean animate) { reset(); }
    @Override public void applyTheme(AppTheme theme) { hint.setTypeface(theme.fontMedium); }
    @Override public void stopAnimations() {}
}
