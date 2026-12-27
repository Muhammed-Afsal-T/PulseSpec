package com.pulsespec.monitor.ui;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.pulsespec.monitor.theme.AppTheme;

/**
 * Calm segmented control inside surfaceRaised (10dp outer radius, accessible 44-48dp targets).
 */
public final class SegmentedControl {

    public interface OnSelectListener {
        void onSelected(int index);
    }

    public final LinearLayout root;
    private final TextView[] items;
    private int selectedIndex = 0;

    public SegmentedControl(Context ctx, AppTheme theme, String[] labels, int initialIndex, final OnSelectListener listener) {
        this.selectedIndex = initialIndex;
        this.items = new TextView[labels.length];

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setPadding(theme.dp(3), theme.dp(3), theme.dp(3), theme.dp(3));
        root.setBackground(theme.roundedFill(theme.surfaceRaised, AppTheme.R_CONTROL));

        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView tv = new TextView(ctx);
            tv.setText(labels[i]);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_CAPTION);
            tv.setSingleLine(true);
            tv.setMinimumHeight(theme.dp(40));
            tv.setPadding(theme.dp(AppTheme.S8), theme.dp(AppTheme.S8), theme.dp(AppTheme.S8), theme.dp(AppTheme.S8));
            tv.setClickable(true);
            tv.setFocusable(true);
            tv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (selectedIndex != idx) {
                        selectedIndex = idx;
                        if (listener != null) listener.onSelected(idx);
                    }
                }
            });
            items[i] = tv;
            root.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        applyTheme(theme);
    }

    public void setSelectedIndex(int idx, AppTheme theme) {
        this.selectedIndex = idx;
        applyTheme(theme);
    }

    public int getSelectedIndex() {
        return selectedIndex;
    }

    public void applyTheme(AppTheme theme) {
        root.setBackground(theme.roundedFill(theme.surfaceRaised, AppTheme.R_CONTROL));
        for (int i = 0; i < items.length; i++) {
            boolean active = (i == selectedIndex);
            TextView tv = items[i];
            tv.setTypeface(active ? theme.fontMedium : theme.fontRegular);
            tv.setTextColor(active ? theme.textPrimary : theme.textSecondary);
            tv.setSelected(active);
            if (active) {
                tv.setBackground(theme.rippleFilled(theme.surface, AppTheme.R_CONTROL - 2f));
            } else {
                tv.setBackground(theme.rippleRow(AppTheme.R_CONTROL - 2f));
            }
        }
    }
}
