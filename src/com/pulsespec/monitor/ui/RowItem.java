package com.pulsespec.monitor.ui;

import android.content.Context;
import android.text.TextUtils;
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
 * Reusable grouped list row (>= 48dp touch target) with label, optional subtitle,
 * tabular value, optional chevron, and an inset hairline divider owned by the row.
 */
public final class RowItem {

    public final LinearLayout root;
    public final LinearLayout content;
    public final TextView labelView;
    public final TextView subtitleView;
    public final TextView valueView;
    public final ImageView chevronView;
    public final View divider;

    private String lastValue = "";
    private String lastLabel = "";
    private String lastSubtitle = "";
    private int lastValueColor = 0;

    public RowItem(Context ctx, AppTheme theme, String label, boolean showChevron, boolean withDivider) {
        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setMinimumHeight(theme.dp(50));
        content.setPadding(theme.dp(AppTheme.S16), theme.dp(AppTheme.S12),
            theme.dp(showChevron ? AppTheme.S12 : AppTheme.S16), theme.dp(AppTheme.S12));

        LinearLayout left = new LinearLayout(ctx);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        labelView = new TextView(ctx);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_BODY);
        labelView.setTypeface(theme.fontRegular);
        labelView.setTextColor(theme.textPrimary);
        labelView.setText(label);
        lastLabel = label == null ? "" : label;
        left.addView(labelView);

        subtitleView = new TextView(ctx);
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_CAPTION);
        subtitleView.setTypeface(theme.fontRegular);
        subtitleView.setTextColor(theme.textTertiary);
        subtitleView.setVisibility(View.GONE);
        left.addView(subtitleView);

        content.addView(left);

        valueView = new TextView(ctx);
        valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_BODY);
        valueView.setTypeface(theme.fontMedium);
        valueView.setTextColor(theme.textPrimary);
        valueView.setGravity(Gravity.END);
        valueView.setMaxLines(2);
        valueView.setEllipsize(TextUtils.TruncateAt.END);
        AppTheme.enableTabularNums(valueView);
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vLp.leftMargin = theme.dp(AppTheme.S12);
        content.addView(valueView, vLp);

        if (showChevron) {
            chevronView = new ImageView(ctx);
            chevronView.setImageDrawable(theme.icon(ctx, R.drawable.ic_chevron_right, theme.textTertiary));
            chevronView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(theme.dp(18), theme.dp(18));
            cLp.leftMargin = theme.dp(AppTheme.S4);
            content.addView(chevronView, cLp);
        } else {
            chevronView = null;
        }

        root.addView(content, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (withDivider) {
            divider = new View(ctx);
            divider.setBackgroundColor(theme.hairline);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, theme.dp(0.75f)));
            dLp.leftMargin = theme.dp(AppTheme.S16);
            root.addView(divider, dLp);
        } else {
            divider = null;
        }
    }

    public void setClickAction(AppTheme theme, View.OnClickListener listener) {
        content.setClickable(true);
        content.setFocusable(true);
        content.setBackground(theme.rippleRow(0f));
        content.setOnClickListener(listener);
    }

    public void setLabel(String text) {
        String s = text == null ? "" : text;
        if (!s.equals(lastLabel)) {
            lastLabel = s;
            labelView.setText(s);
        }
    }

    public void setSubtitle(String text) {
        String s = text == null ? "" : text.trim();
        if (s.isEmpty()) {
            if (subtitleView.getVisibility() != View.GONE) subtitleView.setVisibility(View.GONE);
            lastSubtitle = "";
            return;
        }
        if (subtitleView.getVisibility() != View.VISIBLE) subtitleView.setVisibility(View.VISIBLE);
        if (!s.equals(lastSubtitle)) {
            lastSubtitle = s;
            subtitleView.setText(s);
        }
    }

    public void setValue(String text) {
        String s = text == null ? "" : text;
        if (!s.equals(lastValue)) {
            lastValue = s;
            valueView.setText(s);
        }
    }

    public void setValueColor(int color) {
        if (color != lastValueColor) {
            lastValueColor = color;
            valueView.setTextColor(color);
        }
    }

    public void setVisible(boolean visible) {
        int vis = visible ? View.VISIBLE : View.GONE;
        if (root.getVisibility() != vis) {
            root.setVisibility(vis);
        }
        // Divider always follows the row state — never left orphaned
        if (divider != null && divider.getVisibility() != vis) {
            divider.setVisibility(vis);
        }
    }

    public void applyTheme(Context ctx, AppTheme theme) {
        labelView.setTypeface(theme.fontRegular);
        labelView.setTextColor(theme.textPrimary);
        subtitleView.setTypeface(theme.fontRegular);
        subtitleView.setTextColor(theme.textTertiary);
        valueView.setTypeface(theme.fontMedium);
        lastValueColor = theme.textPrimary;
        valueView.setTextColor(theme.textPrimary);
        if (chevronView != null) {
            chevronView.setImageDrawable(theme.icon(ctx, R.drawable.ic_chevron_right, theme.textTertiary));
        }
        if (divider != null) {
            divider.setBackgroundColor(theme.hairline);
        }
        if (content.isClickable()) {
            content.setBackground(theme.rippleRow(0f));
        }
    }
}
