package com.pulsespec.monitor;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.pulsespec.monitor.HardwareModels.AppEntry;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Smooth ViewHolder adapter for the Task Manager Apps tab.
 * Supports expandable inline details with Open, App Info / Force Stop, and Copy Pkg actions.
 */
final class AppsListAdapter extends BaseAdapter {

    private final Context context;
    private final float density;
    private final List<AppEntry> items = new ArrayList<AppEntry>();
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("dd MMM yyyy", Locale.US);

    private ThemePalette palette;
    private Strings strings;
    private boolean usageGranted = false;
    private String expandedPkg = null;

    AppsListAdapter(Context context, ThemePalette palette, Strings strings) {
        this.context = context;
        this.density = context.getResources().getDisplayMetrics().density;
        this.palette = palette;
        this.strings = strings;
    }

    void updateThemeAndStrings(ThemePalette palette, Strings strings) {
        this.palette = palette;
        this.strings = strings;
        notifyDataSetChanged();
    }

    void setData(List<AppEntry> newItems, boolean usageGranted) {
        this.items.clear();
        if (newItems != null) this.items.addAll(newItems);
        this.usageGranted = usageGranted;
        notifyDataSetChanged();
    }

    void toggleExpanded(String pkg) {
        if (pkg != null && pkg.equals(expandedPkg)) expandedPkg = null;
        else expandedPkg = pkg;
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public Object getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    private GradientDrawable roundRect(int fillColor, int radiusPx, int strokeColor, int strokePx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(radiusPx);
        gd.setColor(fillColor);
        if (strokePx > 0) gd.setStroke(strokePx, strokeColor);
        return gd;
    }

    private static final class Holder {
        LinearLayout card;
        ImageView icon;
        TextView name;
        TextView badge;
        TextView subtitle;
        TextView metricMain;
        TextView metricSub;
        LinearLayout expanded;
        TextView metaText;
        TextView btnOpen;
        TextView btnInfo;
        TextView btnCopy;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Holder h;
        if (convertView == null) {
            LinearLayout outer = new LinearLayout(context);
            outer.setOrientation(LinearLayout.VERTICAL);
            outer.setPadding(0, dp(3), 0, dp(3));

            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(11), dp(10), dp(11), dp(10));

            LinearLayout topRow = new LinearLayout(context);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            ImageView icon = new ImageView(context);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(38), dp(38));
            iconLp.rightMargin = dp(10);
            topRow.addView(icon, iconLp);

            LinearLayout mid = new LinearLayout(context);
            mid.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            midLp.rightMargin = dp(8);

            LinearLayout titleLine = new LinearLayout(context);
            titleLine.setOrientation(LinearLayout.HORIZONTAL);
            titleLine.setGravity(Gravity.CENTER_VERTICAL);

            TextView name = new TextView(context);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            name.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            titleLine.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView badge = new TextView(context);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f);
            badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            badge.setPadding(dp(5), dp(1), dp(5), dp(1));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bLp.leftMargin = dp(6);
            titleLine.addView(badge, bLp);
            mid.addView(titleLine);

            TextView subtitle = new TextView(context);
            subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            subtitle.setSingleLine(true);
            subtitle.setEllipsize(TextUtils.TruncateAt.END);
            mid.addView(subtitle);
            topRow.addView(mid, midLp);

            LinearLayout rightCol = new LinearLayout(context);
            rightCol.setOrientation(LinearLayout.VERTICAL);
            rightCol.setGravity(Gravity.END);

            TextView metricMain = new TextView(context);
            metricMain.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            metricMain.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            metricMain.setFontFeatureSettings("tnum");
            metricMain.setGravity(Gravity.END);
            rightCol.addView(metricMain);

            TextView metricSub = new TextView(context);
            metricSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
            metricSub.setFontFeatureSettings("tnum");
            metricSub.setGravity(Gravity.END);
            rightCol.addView(metricSub);
            topRow.addView(rightCol);

            card.addView(topRow);

            // Expandable detail drawer
            LinearLayout exp = new LinearLayout(context);
            exp.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams expLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            expLp.topMargin = dp(8);
            exp.setPadding(dp(8), dp(8), dp(8), dp(4));

            TextView metaText = new TextView(context);
            metaText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            metaText.setLineSpacing(dp(2), 1.0f);
            exp.addView(metaText);

            LinearLayout btnRow = new LinearLayout(context);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            brLp.topMargin = dp(8);

            TextView btnOpen = makeActionBtn();
            TextView btnInfo = makeActionBtn();
            TextView btnCopy = makeActionBtn();
            LinearLayout.LayoutParams actLp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            actLp1.rightMargin = dp(5);
            LinearLayout.LayoutParams actLp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f);
            actLp2.rightMargin = dp(5);
            LinearLayout.LayoutParams actLp3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);

            btnRow.addView(btnOpen, actLp1);
            btnRow.addView(btnInfo, actLp2);
            btnRow.addView(btnCopy, actLp3);
            exp.addView(btnRow, brLp);

            card.addView(exp, expLp);
            outer.addView(card);

            h = new Holder();
            h.card = card;
            h.icon = icon;
            h.name = name;
            h.badge = badge;
            h.subtitle = subtitle;
            h.metricMain = metricMain;
            h.metricSub = metricSub;
            h.expanded = exp;
            h.metaText = metaText;
            h.btnOpen = btnOpen;
            h.btnInfo = btnInfo;
            h.btnCopy = btnCopy;

            outer.setTag(h);
            convertView = outer;
        } else {
            h = (Holder) convertView.getTag();
        }

        final AppEntry item = items.get(position);
        boolean isExpanded = item.packageName.equals(expandedPkg);

        h.card.setBackground(roundRect(palette.surfaceAlt, dp(14),
            isExpanded ? palette.cpuAccent : palette.border, dp(1)));
        h.name.setText(item.label);
        h.name.setTextColor(palette.textPrimary);

        if (item.systemApp) {
            h.badge.setText(strings.labelSysTag());
            h.badge.setTextColor(palette.textMuted);
            h.badge.setBackground(roundRect(palette.trackBg, dp(5), 0, 0));
        } else {
            h.badge.setText(strings.labelUserTag());
            h.badge.setTextColor(palette.ramAccent);
            h.badge.setBackground(roundRect(palette.ramSoft, dp(5), 0, 0));
        }

        h.subtitle.setText(item.packageName + (item.versionName.isEmpty() ? "" : " · v" + item.versionName));
        h.subtitle.setTextColor(palette.textMuted);

        if (item.icon != null) {
            h.icon.setImageDrawable(item.icon);
        } else {
            h.icon.setImageDrawable(null);
        }

        // Right metrics
        long sizeToShow = item.totalStorageBytes >= 0 ? item.totalStorageBytes : item.apkSizeBytes;
        h.metricMain.setText(SystemTelemetry.formatDataBytes(sizeToShow));
        h.metricMain.setTextColor(palette.textPrimary);

        if (usageGranted && item.foregroundTime24hMs > 0) {
            h.metricSub.setText("24h: " + SystemTelemetry.formatDurationShort(item.foregroundTime24hMs));
            h.metricSub.setTextColor(palette.cpuAccent);
        } else if (usageGranted && item.netBytes24h > 0) {
            h.metricSub.setText(SystemTelemetry.formatDataBytes(item.netBytes24h));
            h.metricSub.setTextColor(palette.netDownAccent);
        } else {
            h.metricSub.setText("API " + item.targetSdk);
            h.metricSub.setTextColor(palette.textMuted);
        }

        if (isExpanded) {
            h.expanded.setVisibility(View.VISIBLE);
            h.expanded.setBackground(roundRect(palette.surface, dp(10), palette.border, dp(1)));
            StringBuilder sb = new StringBuilder();
            sb.append("UID: ").append(item.uid)
              .append("  ·  Target SDK: ").append(item.targetSdk)
              .append("  ·  APK: ").append(SystemTelemetry.formatDataBytes(item.apkSizeBytes));
            if (item.totalStorageBytes >= 0) {
                sb.append("\nStorage: ").append(SystemTelemetry.formatDataBytes(item.totalStorageBytes))
                  .append(" (Data ").append(SystemTelemetry.formatDataBytes(item.dataSizeBytes))
                  .append(" · Cache ").append(SystemTelemetry.formatDataBytes(item.cacheSizeBytes)).append(")");
            }
            if (usageGranted) {
                sb.append("\n24h Usage: ")
                  .append(item.foregroundTime24hMs >= 0 ? SystemTelemetry.formatDurationShort(item.foregroundTime24hMs) : "--")
                  .append("  ·  24h Data: ")
                  .append(item.netBytes24h >= 0 ? SystemTelemetry.formatDataBytes(item.netBytes24h) : "--");
                if (item.lastTimeUsedMs > 0) {
                    sb.append("\nLast Used: ").append(dateFmt.format(new Date(item.lastTimeUsedMs)));
                }
            } else if (item.lastUpdateMs > 0) {
                sb.append("\nUpdated: ").append(dateFmt.format(new Date(item.lastUpdateMs)));
            }
            h.metaText.setText(sb.toString());
            h.metaText.setTextColor(palette.textSecondary);

            styleActionBtn(h.btnOpen, palette.ramAccent, palette.ramSoft);
            styleActionBtn(h.btnInfo, palette.cpuAccent, palette.cpuSoft);
            styleActionBtn(h.btnCopy, palette.textSecondary, palette.trackBg);
            h.btnOpen.setText(strings.actionOpenApp());
            h.btnInfo.setText(strings.actionAppInfo());
            h.btnCopy.setText(strings.actionCopyPkg());

            h.btnOpen.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        Intent launch = context.getPackageManager().getLaunchIntentForPackage(item.packageName);
                        if (launch != null) {
                            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            context.startActivity(launch);
                        } else {
                            Toast.makeText(context, "Cannot launch", Toast.LENGTH_SHORT).show();
                        }
                    } catch (Throwable ignored) {
                    }
                }
            });
            h.btnInfo.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                        i.setData(Uri.parse("package:" + item.packageName));
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(i);
                    } catch (Throwable ignored) {
                    }
                }
            });
            h.btnCopy.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("Package", item.packageName));
                            Toast.makeText(context, strings.pkgCopiedToast(), Toast.LENGTH_SHORT).show();
                        }
                    } catch (Throwable ignored) {
                    }
                }
            });
        } else {
            h.expanded.setVisibility(View.GONE);
        }

        return convertView;
    }

    private TextView makeActionBtn() {
        TextView tv = new TextView(context);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(dp(8), dp(7), dp(8), dp(7));
        tv.setSingleLine(true);
        return tv;
    }

    private void styleActionBtn(TextView tv, int fg, int bg) {
        tv.setTextColor(fg);
        tv.setBackground(roundRect(bg, dp(8), 0, 0));
    }
}
