package com.pulsespec.monitor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

/**
 * Zero-allocation 60-sample area sparkline chart for live CPU%, RAM%, Battery mA,
 * and Network throughput trends. Supports fixed 0..100% mode or auto-scaling mode.
 */
final class SparklineView extends View {

    static final int CAPACITY = 60;

    private final float dp;
    private final float[] buffer = new float[CAPACITY];
    private int count = 0;
    private int head = 0;

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path fillPath = new Path();

    private int lineColor = 0xFF22D3EE;
    private ThemePalette palette = ThemePalette.dark();
    private int lastGradientHeight = -1;
    private int lastGradientColor = 0;

    private boolean autoScale = false;
    private float minAutoCeiling = 100f;

    SparklineView(Context context) {
        super(context);
        this.dp = context.getResources().getDisplayMetrics().density;

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(1f * dp);

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(2.2f * dp);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setStrokeCap(Paint.Cap.ROUND);

        fillPaint.setStyle(Paint.Style.FILL);
        dotPaint.setStyle(Paint.Style.FILL);
        dotHaloPaint.setStyle(Paint.Style.FILL);
    }

    void setStyle(ThemePalette palette, int lineColor) {
        this.palette = palette;
        this.lineColor = lineColor;
        this.lastGradientHeight = -1;
        invalidate();
    }

    void setAutoScale(boolean autoScale, float minCeiling) {
        this.autoScale = autoScale;
        this.minAutoCeiling = Math.max(1f, minCeiling);
        invalidate();
    }

    void clear() {
        count = 0;
        head = 0;
        invalidate();
    }

    void push(float value) {
        float val;
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            val = 0f;
        } else if (autoScale) {
            val = Math.max(0f, value);
        } else {
            val = Math.max(0f, Math.min(100f, value));
        }
        buffer[head] = val;
        head = (head + 1) % CAPACITY;
        if (count < CAPACITY) count++;
        invalidate();
    }

    float getMin() {
        if (count == 0) return 0f;
        float m = Float.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            float v = valueAt(i);
            if (v < m) m = v;
        }
        return m == Float.MAX_VALUE ? 0f : m;
    }

    float getMax() {
        if (count == 0) return 0f;
        float m = 0f;
        for (int i = 0; i < count; i++) {
            float v = valueAt(i);
            if (v > m) m = v;
        }
        return m;
    }

    float getAvg() {
        if (count == 0) return 0f;
        float sum = 0f;
        for (int i = 0; i < count; i++) {
            sum += valueAt(i);
        }
        return sum / count;
    }

    private float valueAt(int chronologicalIndex) {
        int start = (head - count + CAPACITY) % CAPACITY;
        return buffer[(start + chronologicalIndex) % CAPACITY];
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int h = resolveSize(Math.round(76f * dp), heightMeasureSpec);
        int w = resolveSize(Math.round(240f * dp), widthMeasureSpec);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 10 || h <= 10) return;

        float padTop = 6f * dp;
        float padBottom = 6f * dp;
        float padLeft = 2f * dp;
        float padRight = 6f * dp;
        float chartW = w - padLeft - padRight;
        float chartH = h - padTop - padBottom;

        gridPaint.setColor((palette.border & 0x00FFFFFF) | 0x66000000);
        for (int g = 0; g <= 2; g++) {
            float gy = padTop + chartH * (g / 2f);
            canvas.drawLine(padLeft, gy, w - padRight, gy, gridPaint);
        }

        if (count == 0) return;

        float ceiling = 100f;
        if (autoScale) {
            float maxVal = getMax();
            ceiling = Math.max(minAutoCeiling, maxVal * 1.15f);
        }

        if (lastGradientHeight != h || lastGradientColor != lineColor) {
            int topAlpha = (lineColor & 0x00FFFFFF) | 0x55000000;
            int botAlpha = (lineColor & 0x00FFFFFF) | 0x04000000;
            fillPaint.setShader(new LinearGradient(0f, padTop, 0f, h - padBottom, topAlpha, botAlpha, Shader.TileMode.CLAMP));
            lastGradientHeight = h;
            lastGradientColor = lineColor;
        }

        linePath.reset();
        fillPath.reset();

        float stepX = chartW / (float) (CAPACITY - 1);
        float offsetX = padLeft + chartW - (count - 1) * stepX;
        float lastX = offsetX;
        float lastY = padTop + chartH;

        for (int i = 0; i < count; i++) {
            float v = valueAt(i);
            float frac = Math.max(0f, Math.min(1f, v / ceiling));
            float x = offsetX + i * stepX;
            float y = padTop + chartH * (1f - frac);
            if (i == 0) {
                linePath.moveTo(x, y);
                fillPath.moveTo(x, h - padBottom);
                fillPath.lineTo(x, y);
            } else {
                linePath.lineTo(x, y);
                fillPath.lineTo(x, y);
            }
            lastX = x;
            lastY = y;
        }

        if (count == 1) {
            linePath.lineTo(lastX + 1f, lastY);
            fillPath.lineTo(lastX + 1f, lastY);
        }
        fillPath.lineTo(lastX, h - padBottom);
        fillPath.close();

        canvas.drawPath(fillPath, fillPaint);
        linePaint.setColor(lineColor);
        canvas.drawPath(linePath, linePaint);

        dotHaloPaint.setColor((lineColor & 0x00FFFFFF) | 0x44000000);
        canvas.drawCircle(lastX, lastY, 5.5f * dp, dotHaloPaint);
        dotPaint.setColor(lineColor);
        canvas.drawCircle(lastX, lastY, 3f * dp, dotPaint);
    }
}
