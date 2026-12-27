package com.pulsespec.monitor;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.Locale;

/**
 * Smooth animated circular arc gauge for hero CPU% and RAM% readouts.
 * Pre-allocates all Paint and RectF objects to avoid per-frame GC churn.
 */
final class GaugeView extends View {

    private final float dp;
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint unitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcRect = new RectF();

    private float targetPercent = 0f;
    private float animatedPercent = 0f;
    private String label = "CPU";
    private int baseColor = 0xFF22D3EE;
    private ThemePalette palette = ThemePalette.dark();
    private ValueAnimator animator;

    GaugeView(Context context) {
        super(context);
        this.dp = context.getResources().getDisplayMetrics().density;

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);

        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeCap(Paint.Cap.ROUND);

        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        valuePaint.setFontFeatureSettings("tnum");

        unitPaint.setTextAlign(Paint.Align.CENTER);
        unitPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));

        titlePaint.setTextAlign(Paint.Align.CENTER);
        titlePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titlePaint.setLetterSpacing(0.08f);
    }

    void setStyle(ThemePalette palette, String label, int baseColor) {
        this.palette = palette;
        this.label = label;
        this.baseColor = baseColor;
        invalidate();
    }

    void setPercent(float percent, boolean animate) {
        float clamped = Math.max(0f, Math.min(100f, percent));
        targetPercent = clamped;
        if (animator != null) animator.cancel();

        if (!animate) {
            animatedPercent = clamped;
            invalidate();
            return;
        }
        animator = ValueAnimator.ofFloat(animatedPercent, clamped);
        animator.setDuration(380);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                animatedPercent = (Float) animation.getAnimatedValue();
                invalidate();
            }
        });
        animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desired = Math.round(132f * dp);
        int w = resolveSize(desired, widthMeasureSpec);
        int h = resolveSize(desired, heightMeasureSpec);
        int size = Math.min(w, h);
        if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY) {
            setMeasuredDimension(w, Math.round(Math.min(w, 146f * dp)));
        } else {
            setMeasuredDimension(size, size);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float diameter = Math.min(w, h) - 22f * dp;
        if (diameter <= 20f) return;

        float stroke = Math.max(9f * dp, diameter * 0.095f);
        float cx = w * 0.5f;
        float cy = h * 0.52f;
        float radius = diameter * 0.5f;
        arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius);

        trackPaint.setStrokeWidth(stroke);
        trackPaint.setColor(palette.trackBg);
        canvas.drawArc(arcRect, 135f, 270f, false, trackPaint);

        int activeColor = palette.usageColor(targetPercent, baseColor);
        float sweep = (animatedPercent / 100f) * 270f;
        if (sweep > 0.5f) {
            glowPaint.setStrokeWidth(stroke + 5f * dp);
            glowPaint.setColor((activeColor & 0x00FFFFFF) | 0x26000000);
            canvas.drawArc(arcRect, 135f, sweep, false, glowPaint);

            progressPaint.setStrokeWidth(stroke);
            progressPaint.setColor(activeColor);
            canvas.drawArc(arcRect, 135f, sweep, false, progressPaint);
        }

        // Numeric readout
        valuePaint.setColor(palette.textPrimary);
        valuePaint.setTextSize(diameter * 0.27f);
        String numText = String.format(Locale.US, "%.0f", animatedPercent);
        float valueY = cy + (diameter * 0.08f);
        float numCx = cx - 3f * dp;
        canvas.drawText(numText, numCx, valueY, valuePaint);

        unitPaint.setColor(activeColor);
        unitPaint.setTextSize(diameter * 0.115f);
        canvas.drawText("%", numCx + valuePaint.measureText(numText) * 0.5f + 7f * dp, valueY - diameter * 0.11f, unitPaint);

        // Label inside bottom gap
        titlePaint.setColor(palette.textSecondary);
        titlePaint.setTextSize(Math.max(10f * dp, diameter * 0.10f));
        canvas.drawText(label, cx, cy + radius * 0.72f, titlePaint);
    }
}
