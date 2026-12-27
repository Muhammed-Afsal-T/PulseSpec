package com.pulsespec.monitor.theme;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.View;
import android.widget.TextView;

import com.pulsespec.monitor.R;

/**
 * Single source of truth for PulseSpec 2.0 visual tokens.
 * Colors are read directly from res/values/colors.xml and res/values-night/colors.xml
 * (zero hardcoded hex literals in screen code). Geist TTF fonts are loaded and cached once.
 */
public final class AppTheme {

    public static final int MODE_SYSTEM = 0;
    public static final int MODE_LIGHT = 1;
    public static final int MODE_DARK = 2;

    // Spacing scale (dp)
    public static final float S4 = 4f;
    public static final float S8 = 8f;
    public static final float S12 = 12f;
    public static final float S16 = 16f;
    public static final float S20 = 20f;
    public static final float S24 = 24f;
    public static final float S32 = 32f;

    // Corner radii (dp)
    public static final float R_HERO = 20f;
    public static final float R_GROUP = 14f;
    public static final float R_CONTROL = 10f;

    // Type scale (sp) — nothing below 12sp
    public static final float T_DISPLAY = 48f;
    public static final float T_TITLE = 24f;
    public static final float T_HEADLINE = 18f;
    public static final float T_BODY = 15f;
    public static final float T_CAPTION = 13f;
    public static final float T_MIN = 12f;

    // Minimum accessible touch target (dp)
    public static final float TOUCH_MIN = 48f;

    private static Typeface cachedRegular;
    private static Typeface cachedMedium;
    private static Typeface cachedSemiBold;
    private static boolean fontsLoaded = false;

    public final boolean isDark;
    public final float density;

    public final int background;
    public final int surface;
    public final int surfaceRaised;
    public final int hairline;
    public final int textPrimary;
    public final int textSecondary;
    public final int textTertiary;
    public final int accent;
    public final int onAccent;
    public final int warning;
    public final int critical;
    public final int rippleColor;

    public final Typeface fontRegular;
    public final Typeface fontMedium;
    public final Typeface fontSemiBold;

    private AppTheme(Context context, boolean dark) {
        this.isDark = dark;
        this.density = context.getResources().getDisplayMetrics().density;

        ensureFonts(context.getApplicationContext());
        this.fontRegular = cachedRegular;
        this.fontMedium = cachedMedium;
        this.fontSemiBold = cachedSemiBold;

        Resources res = createThemedResources(context, dark);
        this.background = getColorCompat(res, R.color.color_bg);
        this.surface = getColorCompat(res, R.color.color_surface);
        this.surfaceRaised = getColorCompat(res, R.color.color_surface_raised);
        this.hairline = getColorCompat(res, R.color.color_hairline);
        this.textPrimary = getColorCompat(res, R.color.color_text_primary);
        this.textSecondary = getColorCompat(res, R.color.color_text_secondary);
        this.textTertiary = getColorCompat(res, R.color.color_text_tertiary);
        this.accent = getColorCompat(res, R.color.color_accent);
        this.onAccent = getColorCompat(res, R.color.color_on_accent);
        this.warning = getColorCompat(res, R.color.color_warning);
        this.critical = getColorCompat(res, R.color.color_critical);
        this.rippleColor = withAlpha(textPrimary, dark ? 0x1E : 0x14);
    }

    public static AppTheme create(Context context, int themeMode) {
        boolean dark;
        if (themeMode == MODE_DARK) {
            dark = true;
        } else if (themeMode == MODE_LIGHT) {
            dark = false;
        } else {
            int nightMask = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            dark = (nightMask == Configuration.UI_MODE_NIGHT_YES);
        }
        return new AppTheme(context, dark);
    }

    private static Resources createThemedResources(Context context, boolean dark) {
        try {
            Configuration cfg = new Configuration(context.getResources().getConfiguration());
            int nightBit = dark ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
            cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | nightBit;
            Context themed = context.createConfigurationContext(cfg);
            return themed.getResources();
        } catch (Throwable ignored) {
            return context.getResources();
        }
    }

    @SuppressWarnings("deprecation")
    private static int getColorCompat(Resources res, int id) {
        return res.getColor(id);
    }

    private static void ensureFonts(Context appCtx) {
        if (fontsLoaded) return;
        fontsLoaded = true;
        cachedRegular = loadAssetFont(appCtx, "fonts/Geist-Regular.ttf", Typeface.NORMAL);
        cachedMedium = loadAssetFont(appCtx, "fonts/Geist-Medium.ttf", Typeface.NORMAL);
        cachedSemiBold = loadAssetFont(appCtx, "fonts/Geist-SemiBold.ttf", Typeface.BOLD);
    }

    private static Typeface loadAssetFont(Context ctx, String path, int fallbackStyle) {
        try {
            Typeface tf = Typeface.createFromAsset(ctx.getAssets(), path);
            if (tf != null) return tf;
        } catch (Throwable ignored) {
        }
        return Typeface.create("sans-serif", fallbackStyle);
    }

    public int dp(float dpValue) {
        return Math.round(dpValue * density);
    }

    public static int withAlpha(int color, int alphaByte) {
        return (color & 0x00FFFFFF) | ((alphaByte & 0xFF) << 24);
    }

    public int statusColorForPercent(float pct) {
        if (pct >= 88f) return critical;
        if (pct >= 72f) return warning;
        return accent;
    }

    public GradientDrawable roundedSurface(float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(radiusDp));
        gd.setColor(surface);
        // No borders in dark theme; subtle 1dp hairline in light theme
        if (!isDark) {
            gd.setStroke(Math.max(1, dp(1f)), hairline);
        }
        return gd;
    }

    public GradientDrawable roundedFill(int fillColor, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(radiusDp));
        gd.setColor(fillColor);
        return gd;
    }

    public GradientDrawable roundedTopFill(int fillColor, float radiusDp) {
        float r = dp(radiusDp);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        gd.setCornerRadii(new float[] { r, r, r, r, 0f, 0f, 0f, 0f });
        return gd;
    }

    public RippleDrawable rippleSurface(float radiusDp) {
        GradientDrawable content = roundedSurface(radiusDp);
        GradientDrawable mask = roundedFill(surface, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    public RippleDrawable rippleFilled(int fillColor, float radiusDp) {
        GradientDrawable content = roundedFill(fillColor, radiusDp);
        GradientDrawable mask = roundedFill(fillColor, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    public RippleDrawable rippleRow(float radiusDp) {
        GradientDrawable mask = roundedFill(surface, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), null, mask);
    }

    public RippleDrawable rippleBorderless() {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), null, null);
    }

    public Drawable icon(Context ctx, int resId, int tint) {
        Drawable d = getDrawableCompat(ctx, resId);
        if (d == null) return null;
        Drawable mut = d.mutate();
        mut.setColorFilter(tint, PorterDuff.Mode.SRC_IN);
        return mut;
    }

    @SuppressWarnings("deprecation")
    private static Drawable getDrawableCompat(Context ctx, int resId) {
        try {
            return ctx.getResources().getDrawable(resId);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Avoids redundant layout/relayout work on live ticks when text has not changed.
     */
    public static void setTextIfChanged(TextView tv, CharSequence text) {
        if (tv == null) return;
        CharSequence safe = text == null ? "" : text;
        CharSequence cur = tv.getText();
        if (cur == null || !cur.toString().equals(safe.toString())) {
            tv.setText(safe);
        }
    }

    /**
     * Builds a hero or value readout with a smaller, secondary-colored unit.
     */
    public CharSequence valueWithUnit(String number, String unit, float unitScale) {
        if (unit == null || unit.isEmpty()) return number;
        String combined = number + unit;
        SpannableString ss = new SpannableString(combined);
        int start = number.length();
        ss.setSpan(new RelativeSizeSpan(unitScale), start, combined.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ss.setSpan(new ForegroundColorSpan(textSecondary), start, combined.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return ss;
    }

    public static void enableTabularNums(TextView tv) {
        if (Build.VERSION.SDK_INT >= 21) {
            tv.setFontFeatureSettings("tnum");
        }
    }

    public static float animatorScale(Context ctx) {
        try {
            return Settings.Global.getFloat(ctx.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        } catch (Throwable ignored) {
            return 1f;
        }
    }

    public static boolean animationsEnabled(Context ctx) {
        return animatorScale(ctx) > 0.01f;
    }

    public static void applyTouchTarget(View v, AppTheme t) {
        int min = t.dp(TOUCH_MIN);
        v.setMinimumHeight(min);
        v.setMinimumWidth(min);
    }
}
