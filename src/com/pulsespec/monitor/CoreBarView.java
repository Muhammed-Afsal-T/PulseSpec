package com.pulsespec.monitor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Slim rounded progress bar representing one CPU core's current scaling/load fraction.
 */
final class CoreBarView extends View {

    private final float dp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private float fraction = 0f;
    private int fillColor = 0xFF22D3EE;
    private int trackColor = 0xFF1E293B;

    CoreBarView(Context context) {
        super(context);
        this.dp = context.getResources().getDisplayMetrics().density;
    }

    void setProgress(float fraction, int fillColor, int trackColor) {
        this.fraction = Math.max(0f, Math.min(1f, fraction));
        this.fillColor = fillColor;
        this.trackColor = trackColor;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int h = resolveSize(Math.round(7f * dp), heightMeasureSpec);
        int w = resolveSize(Math.round(120f * dp), widthMeasureSpec);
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

        float fw = w * fraction;
        if (fw > 1f) {
            paint.setColor(fillColor);
            rect.set(0f, 0f, Math.max(h, Math.min(w, fw)), h);
            canvas.drawRoundRect(rect, r, r, paint);
        }
    }
}
