package com.pulsespec.monitor.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;

import com.pulsespec.monitor.theme.AppTheme;

/**
 * Lightweight framework Dialog styled as a rounded (20dp top) bottom sheet.
 */
public final class BottomSheet {

    private BottomSheet() {}

    public static Dialog create(Context ctx, AppTheme theme, View content) {
        Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout wrapper = new LinearLayout(ctx);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setBackground(theme.roundedTopFill(theme.surfaceRaised, AppTheme.R_HERO));
        wrapper.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S12),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S24));

        // Drag handle pill
        View handle = new View(ctx);
        handle.setBackground(theme.roundedFill(theme.hairline, 99f));
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(theme.dp(36), theme.dp(4));
        hLp.gravity = Gravity.CENTER_HORIZONTAL;
        hLp.bottomMargin = theme.dp(AppTheme.S16);
        wrapper.addView(handle, hLp);

        wrapper.addView(content, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dialog.setContentView(wrapper);
        dialog.setCanceledOnTouchOutside(true);

        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(0x00000000));
            win.setGravity(Gravity.BOTTOM);
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            WindowManager.LayoutParams lp = win.getAttributes();
            lp.dimAmount = theme.isDark ? 0.55f : 0.35f;
            win.setAttributes(lp);
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        return dialog;
    }
}
