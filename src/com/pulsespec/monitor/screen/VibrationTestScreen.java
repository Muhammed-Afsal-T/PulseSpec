package com.pulsespec.monitor.screen;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.UiFactory;

/**
 * Hardware vibration motor test supporting API 26+ VibrationEffect and legacy fallback.
 */
public final class VibrationTestScreen implements Screen {

    private final Context ctx;
    private AppTheme theme;
    private final Vibrator vibrator;
    private final LinearLayout root;
    private final LinearLayout headerBar;
    private final TextView headerTitle;
    private final TextView btnShort, btnLong, btnPattern;

    @SuppressWarnings("deprecation")
    public VibrationTestScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;
        this.vibrator = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        headerBar = UiFactory.detailHeader(ctx, theme, ctx.getString(R.string.tools_vibration_test),
            new View.OnClickListener() {
                @Override public void onClick(View v) { nav.goBack(); }
            }, null);
        headerTitle = (TextView) headerBar.getChildAt(1);
        root.addView(headerBar);

        LinearLayout content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S16),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S32));

        btnShort = UiFactory.actionButton(ctx, theme, ctx.getString(R.string.test_vib_short), false,
            new View.OnClickListener() {
                @Override public void onClick(View v) { vibrateOnce(80L); }
            });
        btnLong = UiFactory.actionButton(ctx, theme, ctx.getString(R.string.test_vib_long), false,
            new View.OnClickListener() {
                @Override public void onClick(View v) { vibrateOnce(500L); }
            });
        btnPattern = UiFactory.actionButton(ctx, theme, ctx.getString(R.string.test_vib_pattern), true,
            new View.OnClickListener() {
                @Override public void onClick(View v) { vibratePattern(); }
            });

        content.addView(btnShort);
        content.addView(btnLong, UiFactory.blockTopMargin(theme, AppTheme.S12));
        content.addView(btnPattern, UiFactory.blockTopMargin(theme, AppTheme.S12));
        root.addView(content, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private boolean ready() {
        if (vibrator == null || !vibrator.hasVibrator()) {
            Toast.makeText(ctx, R.string.test_vib_unavailable, Toast.LENGTH_SHORT).show();
            return false;
        }
        return true;
    }

    @SuppressWarnings("deprecation")
    private void vibrateOnce(long ms) {
        if (!ready()) return;
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                Api26Vib.oneShot(vibrator, ms);
            } else {
                vibrator.vibrate(ms);
            }
        } catch (Throwable ignored) {
        }
    }

    @SuppressWarnings("deprecation")
    private void vibratePattern() {
        if (!ready()) return;
        long[] timings = { 0, 120, 120, 120 };
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                Api26Vib.waveform(vibrator, timings);
            } else {
                vibrator.vibrate(timings, -1);
            }
        } catch (Throwable ignored) {
        }
    }

    private static final class Api26Vib {
        static void oneShot(Vibrator v, long ms) {
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        }
        static void waveform(Vibrator v, long[] timings) {
            v.vibrate(VibrationEffect.createWaveform(timings, -1));
        }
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
        btnShort.setTextColor(theme.accent);
        btnShort.setBackground(theme.rippleFilled(theme.surfaceRaised, AppTheme.R_CONTROL));
        btnLong.setTextColor(theme.accent);
        btnLong.setBackground(theme.rippleFilled(theme.surfaceRaised, AppTheme.R_CONTROL));
        btnPattern.setTextColor(theme.onAccent);
        btnPattern.setBackground(theme.rippleFilled(theme.accent, AppTheme.R_CONTROL));
    }

    @Override public void stopAnimations() {}
}
