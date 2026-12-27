package com.pulsespec.monitor.ui;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.pulsespec.monitor.R;
import com.pulsespec.monitor.theme.AppTheme;

/**
 * Factory helpers for consistent headers, typography, buttons, and accessible icon buttons.
 */
public final class UiFactory {

    public static TextView title(Context ctx, AppTheme theme, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_TITLE);
        tv.setTypeface(theme.fontSemiBold);
        tv.setTextColor(theme.textPrimary);
        return tv;
    }

    public static TextView sectionHeading(Context ctx, AppTheme theme, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_HEADLINE);
        tv.setTypeface(theme.fontMedium);
        tv.setTextColor(theme.textPrimary);
        return tv;
    }

    public static TextView body(Context ctx, AppTheme theme, String text, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_BODY);
        tv.setTypeface(theme.fontRegular);
        tv.setTextColor(color);
        return tv;
    }

    public static TextView caption(Context ctx, AppTheme theme, String text, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_CAPTION);
        tv.setTypeface(theme.fontRegular);
        tv.setTextColor(color);
        return tv;
    }

    public static TextView displayValue(Context ctx, AppTheme theme, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_DISPLAY);
        tv.setTypeface(theme.fontMedium);
        tv.setTextColor(theme.textPrimary);
        tv.setIncludeFontPadding(false);
        AppTheme.enableTabularNums(tv);
        return tv;
    }

    public static ImageView iconButton(Context ctx, AppTheme theme, int drawableRes, int tint,
                                       String contentDesc, View.OnClickListener listener) {
        ImageView iv = new ImageView(ctx);
        int size = theme.dp(AppTheme.TOUCH_MIN);
        int pad = theme.dp(AppTheme.S12);
        iv.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        iv.setPadding(pad, pad, pad, pad);
        iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        iv.setImageDrawable(theme.icon(ctx, drawableRes, tint));
        iv.setBackground(theme.rippleBorderless());
        iv.setContentDescription(contentDesc);
        iv.setClickable(true);
        iv.setFocusable(true);
        iv.setOnClickListener(listener);
        return iv;
    }

    public static TextView actionButton(Context ctx, AppTheme theme, String label,
                                        boolean primary, View.OnClickListener listener) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_BODY);
        tv.setTypeface(theme.fontMedium);
        tv.setMinimumHeight(theme.dp(AppTheme.TOUCH_MIN));
        tv.setPadding(theme.dp(AppTheme.S16), theme.dp(AppTheme.S12),
            theme.dp(AppTheme.S16), theme.dp(AppTheme.S12));
        tv.setClickable(true);
        tv.setFocusable(true);
        if (primary) {
            tv.setTextColor(theme.onAccent);
            tv.setBackground(theme.rippleFilled(theme.accent, AppTheme.R_CONTROL));
        } else {
            tv.setTextColor(theme.accent);
            tv.setBackground(theme.rippleFilled(theme.surfaceRaised, AppTheme.R_CONTROL));
        }
        tv.setOnClickListener(listener);
        return tv;
    }

    public static LinearLayout detailHeader(Context ctx, AppTheme theme, String titleText,
                                            View.OnClickListener onBack, View trailingView) {
        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(theme.dp(AppTheme.S8), theme.dp(AppTheme.S8),
            theme.dp(AppTheme.S12), theme.dp(AppTheme.S8));

        ImageView back = iconButton(ctx, theme, R.drawable.ic_back, theme.textPrimary,
            ctx.getString(R.string.back), onBack);
        bar.addView(back);

        TextView title = new TextView(ctx);
        title.setText(titleText);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_TITLE);
        title.setTypeface(theme.fontSemiBold);
        title.setTextColor(theme.textPrimary);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.leftMargin = theme.dp(AppTheme.S4);
        bar.addView(title, tLp);

        if (trailingView != null) {
            bar.addView(trailingView);
        }
        return bar;
    }

    public static LinearLayout.LayoutParams sectionTopMargin(AppTheme theme) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = theme.dp(AppTheme.S32);
        return lp;
    }

    public static LinearLayout.LayoutParams blockTopMargin(AppTheme theme, float dpVal) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = theme.dp(dpVal);
        return lp;
    }

    private UiFactory() {}
}
