package com.pulsespec.monitor.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import com.pulsespec.monitor.theme.AppTheme;

/**
 * Full-radius slim meter bar with 300ms tweening and zero per-frame allocations.
 */
public final class ThinMeterView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float dp;

    private float targetFraction = 0f;
    private float currentFraction = 0f;
    private int fillColor;
    private int trackColor;
    private ValueAnimator animator;

    public ThinMeterView(Context ctx, AppTheme theme) {
        super(ctx);
        this.dp = theme.density;
        this.fillColor = theme.accent;
        this.trackColor = theme.hairline;
    }

    public void setColors(int fill, int track) {
        if (this.fillColor != fill || this.trackColor != track) {
            this.fillColor = fill;
            this.trackColor = track;
            invalidate();
        }
    }

    public void setFraction(float fraction, boolean animate) {
        float clamped = Math.max(0f, Math.min(1f, fraction));
        if (Math.abs(clamped - targetFraction) < 0.002f && !animate) return;
        targetFraction = clamped;

        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        if (!animate || !AppTheme.animationsEnabled(getContext()) || !isShown()) {
            currentFraction = clamped;
            invalidate();
            return;
        }
        long dur = Math.max(60L, Math.round(300f * AppTheme.animatorScale(getContext())));
        animator = ValueAnimator.ofFloat(currentFraction, clamped);
        animator.setDuration(dur);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                currentFraction = (Float) animation.getAnimatedValue();
                invalidate();
            }
        });
        animator.start();
    }

    public void stopAnimation() {
        if (animator != null) {
            animator.cancel();
            animator = null;
            currentFraction = targetFraction;
            invalidate();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int h = resolveSize(Math.max(4, Math.round(6f * dp)), heightMeasureSpec);
        int w = resolveSize(Math.round(120f * dp), widthMeasureSpec);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 1f || h <= 1f) return;
        float r = h * 0.5f;
        paint.setColor(trackColor);
        rect.set(0f, 0f, w, h);
        canvas.drawRoundRect(rect, r, r, paint);

        float fw = w * currentFraction;
        if (fw > 1f) {
            paint.setColor(fillColor);
            rect.set(0f, 0f, Math.max(h, Math.min(w, fw)), h);
            canvas.drawRoundRect(rect, r, r, paint);
        }
    }
}
