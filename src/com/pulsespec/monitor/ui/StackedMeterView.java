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
 * Full-radius stacked segment meter (used, cached, free) with 300ms tweening.
 */
public final class StackedMeterView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float dp;

    private float target1 = 0f, target2 = 0f;
    private float start1 = 0f, start2 = 0f;
    private float cur1 = 0f, cur2 = 0f;
    private int color1, color2, trackColor;
    private ValueAnimator animator;

    public StackedMeterView(Context ctx, AppTheme theme) {
        super(ctx);
        this.dp = theme.density;
        this.color1 = theme.accent;
        this.color2 = theme.textSecondary;
        this.trackColor = theme.hairline;
    }

    public void setColors(int c1, int c2, int track) {
        this.color1 = c1;
        this.color2 = c2;
        this.trackColor = track;
        invalidate();
    }

    public void setSegments(float seg1, float seg2, boolean animate) {
        float c1 = Math.max(0f, Math.min(1f, seg1));
        float c2 = Math.max(0f, Math.min(1f - c1, seg2));
        target1 = c1;
        target2 = c2;

        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        if (!animate || !AppTheme.animationsEnabled(getContext()) || !isShown()) {
            cur1 = c1;
            cur2 = c2;
            invalidate();
            return;
        }
        start1 = cur1;
        start2 = cur2;
        long dur = Math.max(60L, Math.round(300f * AppTheme.animatorScale(getContext())));
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(dur);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float t = (Float) animation.getAnimatedValue();
                cur1 = start1 + (target1 - start1) * t;
                cur2 = start2 + (target2 - start2) * t;
                invalidate();
            }
        });
        animator.start();
    }

    public void stopAnimation() {
        if (animator != null) {
            animator.cancel();
            animator = null;
            cur1 = target1;
            cur2 = target2;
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
        int h = resolveSize(Math.round(10f * dp), heightMeasureSpec);
        int w = resolveSize(Math.round(200f * dp), widthMeasureSpec);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 1f || h <= 1f) return;
        float r = h * 0.5f;
        float gap = 2f * dp;

        paint.setColor(trackColor);
        rect.set(0f, 0f, w, h);
        canvas.drawRoundRect(rect, r, r, paint);

        float w1 = w * cur1;
        float w2 = w * cur2;
        if (w1 > 1f) {
            paint.setColor(color1);
            float right1 = w2 > 1f ? Math.max(h, w1 - gap * 0.5f) : w1;
            rect.set(0f, 0f, Math.min(w, right1), h);
            canvas.drawRoundRect(rect, r, r, paint);
        }
        if (w2 > 1f) {
            paint.setColor(color2);
            float left2 = w1 > 1f ? w1 + gap * 0.5f : 0f;
            float right2 = Math.min(w, w1 + w2);
            if (right2 > left2 + 1f) {
                rect.set(left2, 0f, right2, h);
                canvas.drawRoundRect(rect, r, r, paint);
            }
        }
    }
}
