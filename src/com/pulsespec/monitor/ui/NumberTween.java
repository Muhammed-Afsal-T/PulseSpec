package com.pulsespec.monitor.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

import com.pulsespec.monitor.theme.AppTheme;

import java.util.Locale;

/**
 * Smooth 300ms numeric tween helper for hero readouts.
 * Respects system animator scale and stops cleanly on pause.
 */
public final class NumberTween {

    private float currentValue = Float.NaN;
    private float targetValue = Float.NaN;
    private ValueAnimator animator;
    private String lastText = "";

    public void animateTo(final Context ctx, final AppTheme theme, final TextView view,
                          float nextValue, final String unit, final float unitScale,
                          final String format, boolean allowAnimate) {
        if (Float.isNaN(nextValue) || Float.isInfinite(nextValue)) {
            cancel();
            currentValue = Float.NaN;
            targetValue = Float.NaN;
            AppTheme.setTextIfChanged(view, "--");
            lastText = "--";
            return;
        }

        if (Float.isNaN(currentValue) || !allowAnimate
            || !AppTheme.animationsEnabled(ctx) || !view.isShown()) {
            cancel();
            currentValue = nextValue;
            targetValue = nextValue;
            render(theme, view, nextValue, unit, unitScale, format);
            return;
        }

        if (Math.abs(nextValue - targetValue) < 0.05f) return;
        targetValue = nextValue;
        cancel();

        long dur = Math.max(60L, Math.round(300f * AppTheme.animatorScale(ctx)));
        animator = ValueAnimator.ofFloat(currentValue, nextValue);
        animator.setDuration(dur);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                currentValue = (Float) animation.getAnimatedValue();
                render(theme, view, currentValue, unit, unitScale, format);
            }
        });
        animator.start();
    }

    private void render(AppTheme theme, TextView view, float val,
                        String unit, float unitScale, String format) {
        String num = String.format(Locale.US, format, val);
        String key = num + unit;
        if (!key.equals(lastText)) {
            lastText = key;
            view.setText(theme.valueWithUnit(num, unit, unitScale));
        }
    }

    public void cancel() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    public void resetTextCache() {
        lastText = "";
    }
}
