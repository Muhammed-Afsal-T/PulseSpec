package com.pulsespec.monitor.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.pulsespec.monitor.theme.AppTheme;

import java.util.ArrayList;
import java.util.List;

/**
 * Quiet grouped surface container (14dp radius, inset hairlines, zero dark borders, no shadow).
 * Automatically hides the divider below the last visible row so no orphaned hairline ever remains.
 */
public final class SectionGroup {

    public final LinearLayout container;
    private final List<RowItem> rows = new ArrayList<RowItem>();

    public SectionGroup(Context ctx, AppTheme theme) {
        container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackground(theme.roundedSurface(AppTheme.R_GROUP));
        container.setClipToOutline(true);
    }

    public RowItem addRow(Context ctx, AppTheme theme, String label, boolean showChevron) {
        RowItem item = new RowItem(ctx, theme, label, showChevron, true);
        rows.add(item);
        container.addView(item.root, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        refreshDividers();
        return item;
    }

    public void addCustomView(View v) {
        container.addView(v, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public void refreshDividers() {
        int lastVisibleIdx = -1;
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).root.getVisibility() == View.VISIBLE) {
                lastVisibleIdx = i;
            }
        }
        for (int i = 0; i < rows.size(); i++) {
            RowItem r = rows.get(i);
            if (r.divider != null) {
                boolean show = (r.root.getVisibility() == View.VISIBLE) && (i < lastVisibleIdx);
                int vis = show ? View.VISIBLE : View.GONE;
                if (r.divider.getVisibility() != vis) {
                    r.divider.setVisibility(vis);
                }
            }
        }
    }

    public void applyTheme(Context ctx, AppTheme theme) {
        container.setBackground(theme.roundedSurface(AppTheme.R_GROUP));
        for (RowItem r : rows) {
            r.applyTheme(ctx, theme);
        }
        refreshDividers();
    }
}
