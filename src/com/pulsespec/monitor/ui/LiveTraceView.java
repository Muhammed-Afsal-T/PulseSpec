package com.pulsespec.monitor.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;

/**
 * Calm, precision live trace chart with continuous smooth scrolling between samples.
 * Primary series uses accent line + ultra-subtle wash; optional secondary series uses
 * textSecondary as a clean stroke with no fill. Zero allocations in onDraw.
 */
public final class LiveTraceView extends View {

    private static final int CAP = TelemetryHistory.CAPACITY;

    private final float dp;
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint primaryLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint primaryFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint secondaryLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path fillPath = new Path();
    private final Path secPath = new Path();

    private final float[] primaryBuf = new float[CAP];
    private final float[] secondaryBuf = new float[CAP];
    private int primaryCount = 0;
    private int secondaryCount = 0;

    private int accentColor;
    private int secondColor;
    private int gridColor;
    private int lastGradH = -1;
    private int lastGradColor = 0;

    private boolean autoScale = false;
    private float minCeiling = 100f;
    private boolean showSecondary = false;
    private boolean continuousScroll = false;

    private long lastPushElapsedMs = 0L;
    private long sampleIntervalMs = 1000L;
    private boolean isTickRunning = false;

    private final Runnable frameTick = new Runnable() {
        @Override
        public void run() {
            if (!continuousScroll || !isShown() || getWindowVisibility() != VISIBLE
                || !AppTheme.animationsEnabled(getContext())) {
                isTickRunning = false;
                return;
            }
            invalidate();
            long elapsed = SystemClock.elapsedRealtime() - lastPushElapsedMs;
            if (elapsed < sampleIntervalMs * 1.4f) {
                postOnAnimation(this);
            } else {
                isTickRunning = false;
            }
        }
    };

    public LiveTraceView(Context ctx, AppTheme theme) {
        super(ctx);
        this.dp = theme.density;

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(Math.max(1f, 0.75f * dp));

        primaryLine.setStyle(Paint.Style.STROKE);
        primaryLine.setStrokeWidth(2f * dp);
        primaryLine.setStrokeCap(Paint.Cap.ROUND);
        primaryLine.setStrokeJoin(Paint.Join.ROUND);

        primaryFill.setStyle(Paint.Style.FILL);

        secondaryLine.setStyle(Paint.Style.STROKE);
        secondaryLine.setStrokeWidth(1.5f * dp);
        secondaryLine.setStrokeCap(Paint.Cap.ROUND);
        secondaryLine.setStrokeJoin(Paint.Join.ROUND);

        dotPaint.setStyle(Paint.Style.FILL);
        applyTheme(theme);
    }

    public void applyTheme(AppTheme theme) {
        this.accentColor = theme.accent;
        this.secondColor = theme.textSecondary;
        this.gridColor = AppTheme.withAlpha(theme.hairline, 0xCC);
        this.lastGradH = -1;
        invalidate();
    }

    public void configure(boolean autoScale, float minCeiling, boolean showSecondary) {
        this.autoScale = autoScale;
        this.minCeiling = Math.max(1f, minCeiling);
        this.showSecondary = showSecondary;
        invalidate();
    }

    public void setPrimaryColor(int color) {
        if (this.accentColor != color) {
            this.accentColor = color;
            this.lastGradH = -1;
            invalidate();
        }
    }

    public void setContinuousScrollEnabled(boolean enabled) {
        this.continuousScroll = enabled;
        if (!enabled) {
            stopTick();
        } else {
            maybeScheduleTick();
        }
    }

    public void updateFromHistory(TelemetryHistory.Series primary, TelemetryHistory.Series secondary,
                                  long lastSampleElapsedMs, long intervalMs) {
        this.primaryCount = primary != null ? primary.copyChronological(primaryBuf) : 0;
        this.secondaryCount = (showSecondary && secondary != null) ? secondary.copyChronological(secondaryBuf) : 0;
        this.lastPushElapsedMs = lastSampleElapsedMs;
        this.sampleIntervalMs = Math.max(250L, intervalMs);
        invalidate();
        maybeScheduleTick();
    }

    public void stopTick() {
        removeCallbacks(frameTick);
        isTickRunning = false;
    }

    private void maybeScheduleTick() {
        if (!continuousScroll || isTickRunning || primaryCount < 2) return;
        if (!isShown() || getWindowVisibility() != VISIBLE) return;
        if (!AppTheme.animationsEnabled(getContext())) return;
        isTickRunning = true;
        postOnAnimation(frameTick);
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility != VISIBLE) {
            stopTick();
        } else {
            maybeScheduleTick();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE) {
            stopTick();
        } else {
            maybeScheduleTick();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopTick();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int h = resolveSize(Math.round(112f * dp), heightMeasureSpec);
        int w = resolveSize(Math.round(240f * dp), widthMeasureSpec);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 12 || h <= 12) return;

        float padTop = 8f * dp;
        float padBottom = 8f * dp;
        float padLeft = 0f;
        float padRight = 5f * dp;
        float chartW = w - padLeft - padRight;
        float chartH = h - padTop - padBottom;

        gridPaint.setColor(gridColor);
        canvas.drawLine(padLeft, padTop, w - padRight, padTop, gridPaint);
        canvas.drawLine(padLeft, padTop + chartH * 0.5f, w - padRight, padTop + chartH * 0.5f, gridPaint);
        canvas.drawLine(padLeft, padTop + chartH, w - padRight, padTop + chartH, gridPaint);

        if (primaryCount == 0 && secondaryCount == 0) return;

        float ceiling = 100f;
        if (autoScale) {
            float maxVal = 0f;
            for (int i = 0; i < primaryCount; i++) if (primaryBuf[i] > maxVal) maxVal = primaryBuf[i];
            if (showSecondary) {
                for (int i = 0; i < secondaryCount; i++) if (secondaryBuf[i] > maxVal) maxVal = secondaryBuf[i];
            }
            ceiling = Math.max(minCeiling, maxVal * 1.15f);
        }

        if (lastGradH != h || lastGradColor != accentColor) {
            int top = AppTheme.withAlpha(accentColor, 0x26);
            int bot = AppTheme.withAlpha(accentColor, 0x00);
            primaryFill.setShader(new LinearGradient(0f, padTop, 0f, h - padBottom, top, bot, Shader.TileMode.CLAMP));
            lastGradH = h;
            lastGradColor = accentColor;
        }

        float stepX = chartW / (float) (CAP - 1);
        float fracOffset = 0f;
        if (continuousScroll && AppTheme.animationsEnabled(getContext()) && primaryCount >= 2 && lastPushElapsedMs > 0L) {
            float t = (SystemClock.elapsedRealtime() - lastPushElapsedMs) / (float) sampleIntervalMs;
            if (t < 0f) t = 0f;
            if (t > 1f) t = 1f;
            // Slide smoothly left as the next sample approaches so the trace never jumps
            fracOffset = t * stepX;
        }

        // Secondary series first (quiet, no fill)
        if (showSecondary && secondaryCount >= 2) {
            secPath.reset();
            float startX = padLeft + chartW - (secondaryCount - 1) * stepX - fracOffset;
            for (int i = 0; i < secondaryCount; i++) {
                float x = startX + i * stepX;
                if (x < padLeft - stepX) continue;
                float frac = secondaryBuf[i] / ceiling;
                if (frac < 0f) frac = 0f; else if (frac > 1f) frac = 1f;
                float y = padTop + chartH * (1f - frac);
                if (secPath.isEmpty()) secPath.moveTo(Math.max(padLeft, x), y);
                else secPath.lineTo(x, y);
            }
            secondaryLine.setColor(secondColor);
            canvas.drawPath(secPath, secondaryLine);
        }

        // Primary series (accent line + subtle wash)
        if (primaryCount > 0) {
            linePath.reset();
            fillPath.reset();
            float startX = padLeft + chartW - (primaryCount - 1) * stepX - fracOffset;
            float lastX = startX;
            float lastY = padTop + chartH;
            boolean started = false;

            for (int i = 0; i < primaryCount; i++) {
                float x = startX + i * stepX;
                float frac = primaryBuf[i] / ceiling;
                if (frac < 0f) frac = 0f; else if (frac > 1f) frac = 1f;
                float y = padTop + chartH * (1f - frac);
                float cx = Math.max(padLeft, x);
                if (!started) {
                    linePath.moveTo(cx, y);
                    fillPath.moveTo(cx, h - padBottom);
                    fillPath.lineTo(cx, y);
                    started = true;
                } else if (i > 0) {
                    // Smooth midpoint curve without allocating Point objects
                    float prevX = Math.max(padLeft, startX + (i - 1) * stepX);
                    float pFrac = primaryBuf[i - 1] / ceiling;
                    if (pFrac < 0f) pFrac = 0f; else if (pFrac > 1f) pFrac = 1f;
                    float prevY = padTop + chartH * (1f - pFrac);
                    float midX = (prevX + cx) * 0.5f;
                    float midY = (prevY + y) * 0.5f;
                    linePath.quadTo(prevX, prevY, midX, midY);
                    fillPath.quadTo(prevX, prevY, midX, midY);
                }
                lastX = cx;
                lastY = y;
            }
            if (primaryCount == 1) {
                linePath.lineTo(lastX + 1f, lastY);
                fillPath.lineTo(lastX + 1f, lastY);
            } else {
                linePath.lineTo(lastX, lastY);
                fillPath.lineTo(lastX, lastY);
            }
            fillPath.lineTo(lastX, h - padBottom);
            fillPath.close();

            canvas.drawPath(fillPath, primaryFill);
            primaryLine.setColor(accentColor);
            canvas.drawPath(linePath, primaryLine);

            dotPaint.setColor(accentColor);
            canvas.drawCircle(lastX, lastY, 3f * dp, dotPaint);
        }
    }
}
