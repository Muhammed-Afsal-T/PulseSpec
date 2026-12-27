package com.pulsespec.monitor.screen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.UiFactory;

import java.util.Locale;

/**
 * Multi-touch tracking and estimated touch sampling rate test.
 */
public final class TouchTestScreen implements Screen {

    private final Context ctx;
    private AppTheme theme;

    private final LinearLayout root;
    private final LinearLayout headerBar;
    private final TextView headerTitle;
    private final TextView statsView;
    private final TouchCanvas canvasView;

    public TouchTestScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        headerBar = UiFactory.detailHeader(ctx, theme, ctx.getString(R.string.tools_touch_test),
            new View.OnClickListener() {
                @Override public void onClick(View v) { nav.goBack(); }
            }, null);
        headerTitle = (TextView) headerBar.getChildAt(1);
        root.addView(headerBar);

        statsView = UiFactory.caption(ctx, theme, ctx.getString(R.string.test_touch_hint), theme.textSecondary);
        statsView.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S4),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S8));
        AppTheme.enableTabularNums(statsView);
        root.addView(statsView);

        canvasView = new TouchCanvas(ctx);
        root.addView(canvasView, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private final class TouchCanvas extends View {
        private static final int MAX_PTR = 12;
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] px = new float[MAX_PTR];
        private final float[] py = new float[MAX_PTR];
        private int count = 0;
        private int maxCount = 0;
        private long lastMoveNs = 0L;
        private float estHz = 0f;

        TouchCanvas(Context c) {
            super(c);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(theme.dp(2));
            fill.setStyle(Paint.Style.FILL);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(Math.max(1, theme.dp(1)));
            setBackgroundColor(theme.surface);
        }

        void refreshColors() {
            setBackgroundColor(theme.surface);
            ring.setColor(theme.accent);
            fill.setColor(AppTheme.withAlpha(theme.accent, 0x33));
            line.setColor(theme.hairline);
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_MOVE) {
                long nowNs = ev.getEventTime() * 1_000_000L;
                if (ev.getHistorySize() > 0 && ev.getEventTime() > 0) {
                    long span = ev.getEventTime() - ev.getHistoricalEventTime(0);
                    if (span > 0) {
                        float hz = (ev.getHistorySize() * 1000f) / span;
                        if (hz >= 30f && hz <= 1000f) estHz = hz;
                    }
                } else if (lastMoveNs > 0L && nowNs > lastMoveNs) {
                    float dtMs = (nowNs - lastMoveNs) / 1_000_000f;
                    if (dtMs >= 1f && dtMs <= 50f) {
                        float hz = 1000f / dtMs;
                        estHz = estHz == 0f ? hz : (estHz * 0.7f + hz * 0.3f);
                    }
                }
                lastMoveNs = nowNs;
            } else if (action == MotionEvent.ACTION_DOWN) {
                lastMoveNs = 0L;
            }

            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                count = 0;
            } else {
                count = Math.min(MAX_PTR, ev.getPointerCount());
                for (int i = 0; i < count; i++) {
                    px[i] = ev.getX(i);
                    py[i] = ev.getY(i);
                }
                if (count > maxCount) maxCount = count;
            }

            String summary = ctx.getString(R.string.test_touch_points) + ": " + count
                + " · " + ctx.getString(R.string.test_touch_max) + ": " + maxCount
                + (estHz > 0f ? String.format(Locale.US, " · %.0f Hz (est.)", estHz) : "");
            AppTheme.setTextIfChanged(statsView, summary);
            invalidate();
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            ring.setColor(theme.accent);
            fill.setColor(AppTheme.withAlpha(theme.accent, 0x33));
            line.setColor(theme.hairline);
            float r = theme.dp(34);
            for (int i = 0; i < count; i++) {
                canvas.drawLine(0f, py[i], getWidth(), py[i], line);
                canvas.drawLine(px[i], 0f, px[i], getHeight(), line);
                canvas.drawCircle(px[i], py[i], r, fill);
                canvas.drawCircle(px[i], py[i], r, ring);
            }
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
        statsView.setTextColor(theme.textSecondary);
        canvasView.refreshColors();
    }

    @Override public void stopAnimations() {}
}
