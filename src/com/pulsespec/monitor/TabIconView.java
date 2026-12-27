package com.pulsespec.monitor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Crisp minimal vector icons rendered on Canvas for the 5 Task Manager tabs.
 */
final class TabIconView extends View {

    static final int ICON_PERF = 0;
    static final int ICON_BATTERY = 1;
    static final int ICON_NETWORK = 2;
    static final int ICON_APPS = 3;
    static final int ICON_DEVICE = 4;

    private final int iconType;
    private final float dp;
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private int color = 0xFF9FB0C3;

    TabIconView(Context context, int iconType) {
        super(context);
        this.iconType = iconType;
        this.dp = context.getResources().getDisplayMetrics().density;
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        strokePaint.setStrokeWidth(1.8f * dp);
        fillPaint.setStyle(Paint.Style.FILL);
    }

    void setColor(int color) {
        this.color = color;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int size = Math.round(22f * dp);
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 4 || h <= 4) return;

        strokePaint.setColor(color);
        fillPaint.setColor(color);

        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float u = Math.min(w, h) / 24f;
        strokePaint.setStrokeWidth(1.9f * u);

        switch (iconType) {
            case ICON_PERF:
                rect.set(3f * u, 4f * u, 21f * u, 20f * u);
                canvas.drawRoundRect(rect, 3f * u, 3f * u, strokePaint);
                path.reset();
                path.moveTo(6f * u, 13f * u);
                path.lineTo(9.2f * u, 13f * u);
                path.lineTo(11.3f * u, 8.2f * u);
                path.lineTo(13.6f * u, 15.8f * u);
                path.lineTo(15.6f * u, 12f * u);
                path.lineTo(18f * u, 12f * u);
                canvas.drawPath(path, strokePaint);
                break;

            case ICON_BATTERY:
                rect.set(3f * u, 7f * u, 18.5f * u, 17f * u);
                canvas.drawRoundRect(rect, 2.2f * u, 2.2f * u, strokePaint);
                rect.set(19.5f * u, 10f * u, 21.5f * u, 14f * u);
                canvas.drawRoundRect(rect, 1f * u, 1f * u, fillPaint);
                rect.set(5.5f * u, 9.5f * u, 13.5f * u, 14.5f * u);
                canvas.drawRoundRect(rect, 1f * u, 1f * u, fillPaint);
                break;

            case ICON_NETWORK:
                // Up arrow (right) + down arrow (left)
                path.reset();
                path.moveTo(8f * u, 5f * u);
                path.lineTo(8f * u, 19f * u);
                path.moveTo(4.6f * u, 15.2f * u);
                path.lineTo(8f * u, 19f * u);
                path.lineTo(11.4f * u, 15.2f * u);
                canvas.drawPath(path, strokePaint);

                path.reset();
                path.moveTo(16f * u, 19f * u);
                path.lineTo(16f * u, 5f * u);
                path.moveTo(12.6f * u, 8.8f * u);
                path.lineTo(16f * u, 5f * u);
                path.lineTo(19.4f * u, 8.8f * u);
                canvas.drawPath(path, strokePaint);
                break;

            case ICON_APPS:
                float r = 1.6f * u;
                rect.set(4f * u, 4f * u, 10.5f * u, 10.5f * u);
                canvas.drawRoundRect(rect, r, r, strokePaint);
                rect.set(13.5f * u, 4f * u, 20f * u, 10.5f * u);
                canvas.drawRoundRect(rect, r, r, strokePaint);
                rect.set(4f * u, 13.5f * u, 10.5f * u, 20f * u);
                canvas.drawRoundRect(rect, r, r, strokePaint);
                rect.set(13.5f * u, 13.5f * u, 20f * u, 20f * u);
                canvas.drawRoundRect(rect, r, r, strokePaint);
                break;

            case ICON_DEVICE:
            default:
                rect.set(6.5f * u, 2.8f * u, 17.5f * u, 21.2f * u);
                canvas.drawRoundRect(rect, 2.4f * u, 2.4f * u, strokePaint);
                canvas.drawCircle(cx, 17.8f * u, 1.1f * u, fillPaint);
                canvas.drawLine(10f * u, 6.2f * u, 14f * u, 6.2f * u, strokePaint);
                break;
        }
    }
}
