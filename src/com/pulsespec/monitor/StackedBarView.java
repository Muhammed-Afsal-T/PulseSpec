package com.pulsespec.monitor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Rounded horizontal stacked segment bar for physical RAM breakdown or ZRAM swap.
 */
final class StackedBarView extends View {

    private final float dp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private float seg1Fraction = 0f;
    private float seg2Fraction = 0f;
    private int seg1Color = 0xFF34D399;
    private int seg2Color = 0xFF60A5FA;
    private int trackColor = 0xFF1E293B;

    StackedBarView(Context context) {
        super(context);
        this.dp = context.getResources().getDisplayMetrics().density;
    }

    void setData(float seg1, int color1, float seg2, int color2, int track) {
        this.seg1Fraction = Math.max(0f, Math.min(1f, seg1));
        this.seg2Fraction = Math.max(0f, Math.min(1f - this.seg1Fraction, seg2));
        this.seg1Color = color1;
        this.seg2Color = color2;
        this.trackColor = track;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int h = resolveSize(Math.round(12f * dp), heightMeasureSpec);
        int w = resolveSize(Math.round(200f * dp), widthMeasureSpec);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float r = h * 0.5f;

        paint.setColor(trackColor);
        rect.set(0f, 0f, w, h);
        canvas.drawRoundRect(rect, r, r, paint);

        float gap = 2f * dp;
        float w1 = w * seg1Fraction;
        float w2 = w * seg2Fraction;

        if (w1 > 1f) {
            paint.setColor(seg1Color);
            float right1 = w2 > 1f ? Math.max(r, w1 - gap * 0.5f) : w1;
            rect.set(0f, 0f, Math.min(w, right1), h);
            canvas.drawRoundRect(rect, r, r, paint);
        }

        if (w2 > 1f) {
            paint.setColor(seg2Color);
            float left2 = w1 > 1f ? w1 + gap * 0.5f : 0f;
            float right2 = Math.min(w, w1 + w2);
            if (right2 > left2 + 1f) {
                rect.set(left2, 0f, right2, h);
                canvas.drawRoundRect(rect, r, r, paint);
            }
        }
    }
}
