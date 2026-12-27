package com.pulsespec.monitor.ui;

import android.content.Context;
import android.transition.TransitionManager;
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
 * Collapsible "Advanced" section using TransitionManager and rotating chevron.
 */
public final class ExpandableSection {

    public final LinearLayout root;
    private final LinearLayout headerRow;
    private final TextView titleView;
    private final ImageView chevron;
    public final SectionGroup body;

    private boolean expanded = false;
    private final ViewGroup transitionParent;

    public ExpandableSection(final Context ctx, AppTheme theme, String title, ViewGroup transitionParent) {
        this.transitionParent = transitionParent;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        headerRow = new LinearLayout(ctx);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setMinimumHeight(theme.dp(AppTheme.TOUCH_MIN));
        headerRow.setPadding(theme.dp(AppTheme.S4), theme.dp(AppTheme.S8), theme.dp(AppTheme.S4), theme.dp(AppTheme.S8));
        headerRow.setClickable(true);
        headerRow.setFocusable(true);
        headerRow.setBackground(theme.rippleRow(AppTheme.R_CONTROL));

        titleView = new TextView(ctx);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_BODY);
        titleView.setTypeface(theme.fontMedium);
        titleView.setTextColor(theme.textSecondary);
        headerRow.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        chevron = new ImageView(ctx);
        chevron.setImageDrawable(theme.icon(ctx, R.drawable.ic_chevron_down, theme.textTertiary));
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        headerRow.addView(chevron, new LinearLayout.LayoutParams(theme.dp(20), theme.dp(20)));

        body = new SectionGroup(ctx, theme);
        body.container.setVisibility(View.GONE);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.topMargin = theme.dp(AppTheme.S4);

        headerRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggle(ctx);
            }
        });

        root.addView(headerRow, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(body.container, bLp);
    }

    public boolean isExpanded() {
        return expanded;
    }

    private void toggle(Context ctx) {
        expanded = !expanded;
        if (AppTheme.animationsEnabled(ctx) && transitionParent != null) {
            try {
                TransitionManager.beginDelayedTransition(transitionParent);
            } catch (Throwable ignored) {
            }
        }
        body.container.setVisibility(expanded ? View.VISIBLE : View.GONE);
        if (AppTheme.animationsEnabled(ctx)) {
            chevron.animate().rotation(expanded ? 180f : 0f).setDuration(180).start();
        } else {
            chevron.setRotation(expanded ? 180f : 0f);
        }
    }

    public void applyTheme(Context ctx, AppTheme theme) {
        titleView.setTypeface(theme.fontMedium);
        titleView.setTextColor(theme.textSecondary);
        headerRow.setBackground(theme.rippleRow(AppTheme.R_CONTROL));
        chevron.setImageDrawable(theme.icon(ctx, R.drawable.ic_chevron_down, theme.textTertiary));
        body.applyTheme(ctx, theme);
    }
}
