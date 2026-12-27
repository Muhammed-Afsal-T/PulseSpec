package com.pulsespec.monitor.screen;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.PorterDuff;
import android.net.Uri;
import android.os.Handler;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.pulsespec.monitor.AppsMonitor;
import com.pulsespec.monitor.HardwareModels.AppEntry;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.SystemTelemetry;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.BottomSheet;
import com.pulsespec.monitor.ui.RowItem;
import com.pulsespec.monitor.ui.SafeLog;
import com.pulsespec.monitor.ui.SectionGroup;
import com.pulsespec.monitor.ui.SegmentedControl;
import com.pulsespec.monitor.ui.UiFactory;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Apps screen: search field, segmented control (All, Installed, System), single sort menu
 * (Screen time & Data offered ONLY when usage access is granted), slim dismissible prompt,
 * 40dp icon rows with clean APK size label, loading/empty states, and framework Dialog bottom sheet.
 */
public final class AppsScreen implements Screen {

    private static final int SORT_NAME = 0;
    private static final int SORT_SIZE = 1;
    private static final int SORT_SCREEN_TIME = 2;
    private static final int SORT_DATA = 3;

    private final Context ctx;
    private final ScreenNavigator nav;
    private final AppsMonitor appsMonitor;
    private final Handler mainHandler;
    private final Handler workerHandler;
    private AppTheme theme;

    private final LinearLayout root;
    private final TextView titleView;
    private final ImageView sortBtn;
    private final LinearLayout searchWrap;
    private final ImageView searchIcon;
    private final EditText searchInput;
    private final ImageView clearBtn;
    private final SegmentedControl filterControl;

    private final LinearLayout usagePromptRow;
    private final TextView usagePromptText;
    private final TextView usageAllowBtn;
    private final ImageView usageDismissBtn;

    private final FrameLayout listFrame;
    private final ListView listView;
    private final LinearLayout loadingState;
    private final ProgressBar progressBar;
    private final TextView loadingText;
    private final TextView emptyState;

    private final List<AppEntry> allApps = new ArrayList<AppEntry>();
    private final List<AppEntry> visibleApps = new ArrayList<AppEntry>();
    private final AppAdapter adapter;

    private boolean loadedOnce = false;
    private boolean isLoading = false;
    private boolean usageGranted = false;
    private int filterMode = 0; // 0=All, 1=Installed, 2=System
    private int sortMode = SORT_NAME;
    private String query = "";
    private Dialog activeSheet;

    public AppsScreen(Context ctx, AppTheme theme, ScreenNavigator nav,
                      AppsMonitor appsMonitor, Handler mainHandler, Handler workerHandler) {
        this.ctx = ctx;
        this.theme = theme;
        this.nav = nav;
        this.appsMonitor = appsMonitor;
        this.mainHandler = mainHandler;
        this.workerHandler = workerHandler;
        this.usageGranted = appsMonitor.hasUsageAccess();

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        // Header
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S12),
            theme.dp(AppTheme.S8), theme.dp(AppTheme.S8));

        titleView = UiFactory.title(ctx, theme, ctx.getString(R.string.apps_title));
        header.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        sortBtn = UiFactory.iconButton(ctx, theme, R.drawable.ic_sort, theme.textSecondary,
            ctx.getString(R.string.apps_sort), new View.OnClickListener() {
                @Override public void onClick(View v) { showSortSheet(); }
            });
        header.addView(sortBtn);
        root.addView(header);

        LinearLayout controls = new LinearLayout(ctx);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(theme.dp(AppTheme.S20), 0, theme.dp(AppTheme.S20), theme.dp(AppTheme.S12));

        // Search box
        searchWrap = new LinearLayout(ctx);
        searchWrap.setOrientation(LinearLayout.HORIZONTAL);
        searchWrap.setGravity(Gravity.CENTER_VERTICAL);
        searchWrap.setMinimumHeight(theme.dp(AppTheme.TOUCH_MIN));
        searchWrap.setPadding(theme.dp(AppTheme.S12), 0, theme.dp(AppTheme.S4), 0);
        searchWrap.setBackground(theme.roundedFill(theme.surfaceRaised, AppTheme.R_CONTROL));

        searchIcon = new ImageView(ctx);
        searchIcon.setImageDrawable(theme.icon(ctx, R.drawable.ic_search, theme.textTertiary));
        searchIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        searchWrap.addView(searchIcon, new LinearLayout.LayoutParams(theme.dp(20), theme.dp(20)));

        searchInput = new EditText(ctx);
        searchInput.setSingleLine(true);
        searchInput.setBackground(null);
        searchInput.setHint(ctx.getString(R.string.apps_search_hint));
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_BODY);
        searchInput.setTypeface(theme.fontRegular);
        searchInput.setTextColor(theme.textPrimary);
        searchInput.setHintTextColor(theme.textTertiary);
        searchInput.setPadding(theme.dp(AppTheme.S8), theme.dp(AppTheme.S8),
            theme.dp(AppTheme.S8), theme.dp(AppTheme.S8));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                query = s == null ? "" : s.toString().trim().toLowerCase(Locale.US);
                clearBtn.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
                applyFilterAndSort();
            }
        });
        searchWrap.addView(searchInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        clearBtn = UiFactory.iconButton(ctx, theme, R.drawable.ic_close, theme.textTertiary,
            ctx.getString(R.string.close), new View.OnClickListener() {
                @Override public void onClick(View v) { searchInput.setText(""); }
            });
        clearBtn.setVisibility(View.GONE);
        searchWrap.addView(clearBtn);
        controls.addView(searchWrap);

        // Segmented control (All, Installed, System)
        String[] filters = {
            ctx.getString(R.string.apps_filter_all),
            ctx.getString(R.string.apps_filter_installed),
            ctx.getString(R.string.apps_filter_system)
        };
        filterControl = new SegmentedControl(ctx, theme, filters, filterMode,
            new SegmentedControl.OnSelectListener() {
                @Override
                public void onSelected(int index) {
                    filterMode = index;
                    filterControl.setSelectedIndex(index, AppsScreen.this.theme);
                    applyFilterAndSort();
                }
            });
        controls.addView(filterControl.root, UiFactory.blockTopMargin(theme, AppTheme.S12));

        // Slim dismissible Usage access row
        usagePromptRow = new LinearLayout(ctx);
        usagePromptRow.setOrientation(LinearLayout.HORIZONTAL);
        usagePromptRow.setGravity(Gravity.CENTER_VERTICAL);
        usagePromptRow.setBackground(theme.roundedFill(theme.surfaceRaised, AppTheme.R_CONTROL));
        usagePromptRow.setPadding(theme.dp(AppTheme.S12), theme.dp(AppTheme.S8),
            theme.dp(AppTheme.S4), theme.dp(AppTheme.S8));

        usagePromptText = UiFactory.caption(ctx, theme,
            ctx.getString(R.string.apps_usage_prompt), theme.textSecondary);
        usagePromptRow.addView(usagePromptText, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        usageAllowBtn = new TextView(ctx);
        usageAllowBtn.setText(ctx.getString(R.string.apps_usage_grant));
        usageAllowBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_CAPTION);
        usageAllowBtn.setTypeface(theme.fontMedium);
        usageAllowBtn.setTextColor(theme.accent);
        usageAllowBtn.setGravity(Gravity.CENTER);
        usageAllowBtn.setMinimumHeight(theme.dp(AppTheme.TOUCH_MIN));
        usageAllowBtn.setPadding(theme.dp(AppTheme.S12), 0, theme.dp(AppTheme.S8), 0);
        usageAllowBtn.setBackground(theme.rippleRow(AppTheme.R_CONTROL));
        usageAllowBtn.setClickable(true);
        usageAllowBtn.setFocusable(true);
        usageAllowBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    AppsScreen.this.ctx.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                } catch (Throwable t) {
                    SafeLog.warn("usageSettings", t);
                }
            }
        });
        usagePromptRow.addView(usageAllowBtn);

        usageDismissBtn = UiFactory.iconButton(ctx, theme, R.drawable.ic_close, theme.textTertiary,
            ctx.getString(R.string.dismiss), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    AppsScreen.this.nav.dismissUsagePrompt();
                    updateUsagePromptVisibility();
                }
            });
        usagePromptRow.addView(usageDismissBtn);
        controls.addView(usagePromptRow, UiFactory.blockTopMargin(theme, AppTheme.S12));

        root.addView(controls);

        // List / Loading / Empty frame
        listFrame = new FrameLayout(ctx);
        listView = new ListView(ctx);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setClipToPadding(false);
        listView.setPadding(theme.dp(AppTheme.S20), 0, theme.dp(AppTheme.S20), theme.dp(AppTheme.S16));
        listView.setVerticalScrollBarEnabled(false);

        adapter = new AppAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < visibleApps.size()) {
                    showAppSheet(visibleApps.get(position));
                }
            }
        });
        listFrame.addView(listView, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Loading state
        loadingState = new LinearLayout(ctx);
        loadingState.setOrientation(LinearLayout.VERTICAL);
        loadingState.setGravity(Gravity.CENTER);
        progressBar = new ProgressBar(ctx);
        progressBar.getIndeterminateDrawable().setColorFilter(theme.accent, PorterDuff.Mode.SRC_IN);
        loadingState.addView(progressBar, new LinearLayout.LayoutParams(theme.dp(28), theme.dp(28)));
        loadingText = UiFactory.caption(ctx, theme, ctx.getString(R.string.apps_loading), theme.textSecondary);
        loadingState.addView(loadingText, UiFactory.blockTopMargin(theme, AppTheme.S12));
        loadingState.setVisibility(View.GONE);
        listFrame.addView(loadingState, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Empty state
        emptyState = UiFactory.body(ctx, theme, ctx.getString(R.string.apps_empty), theme.textSecondary);
        emptyState.setGravity(Gravity.CENTER);
        emptyState.setVisibility(View.GONE);
        listFrame.addView(emptyState, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(listFrame, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        updateUsagePromptVisibility();
    }

    public void onTabShown() {
        boolean nowGranted = appsMonitor.hasUsageAccess();
        if (nowGranted != usageGranted) {
            usageGranted = nowGranted;
            if (!usageGranted && (sortMode == SORT_SCREEN_TIME || sortMode == SORT_DATA)) {
                sortMode = SORT_NAME;
            }
            updateUsagePromptVisibility();
            loadAsync();
            return;
        }
        updateUsagePromptVisibility();
        if (!loadedOnce) {
            loadAsync();
        }
    }

    public void onResumeCheck() {
        boolean nowGranted = appsMonitor.hasUsageAccess();
        if (nowGranted != usageGranted) {
            usageGranted = nowGranted;
            if (!usageGranted && (sortMode == SORT_SCREEN_TIME || sortMode == SORT_DATA)) {
                sortMode = SORT_NAME;
            }
            updateUsagePromptVisibility();
            if (loadedOnce) loadAsync();
        }
    }

    public boolean dismissSheetIfOpen() {
        if (activeSheet != null && activeSheet.isShowing()) {
            activeSheet.dismiss();
            activeSheet = null;
            return true;
        }
        return false;
    }

    private void updateUsagePromptVisibility() {
        boolean show = !usageGranted && !nav.isUsagePromptDismissed();
        usagePromptRow.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void loadAsync() {
        if (isLoading || workerHandler == null) return;
        isLoading = true;
        listView.setVisibility(View.GONE);
        emptyState.setVisibility(View.GONE);
        loadingState.setVisibility(View.VISIBLE);

        final boolean granted = usageGranted;
        workerHandler.post(new Runnable() {
            @Override
            public void run() {
                final List<AppEntry> loaded = new ArrayList<AppEntry>();
                try {
                    loaded.addAll(appsMonitor.loadApps(granted));
                } catch (Throwable t) {
                    SafeLog.warn("loadApps", t);
                }
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        isLoading = false;
                        loadedOnce = true;
                        allApps.clear();
                        allApps.addAll(loaded);
                        applyFilterAndSort();
                    }
                });
            }
        });
    }

    private void applyFilterAndSort() {
        visibleApps.clear();
        for (AppEntry e : allApps) {
            if (filterMode == 1 && e.systemApp) continue;
            if (filterMode == 2 && !e.systemApp) continue;
            if (!query.isEmpty()) {
                boolean matchName = e.label.toLowerCase(Locale.US).contains(query);
                boolean matchPkg = e.packageName.toLowerCase(Locale.US).contains(query);
                if (!matchName && !matchPkg) continue;
            }
            visibleApps.add(e);
        }

        final int mode = sortMode;
        Collections.sort(visibleApps, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                if (mode == SORT_SIZE) {
                    long sa = a.totalStorageBytes >= 0 ? a.totalStorageBytes : a.apkSizeBytes;
                    long sb = b.totalStorageBytes >= 0 ? b.totalStorageBytes : b.apkSizeBytes;
                    return Long.compare(sb, sa);
                } else if (mode == SORT_SCREEN_TIME && usageGranted) {
                    return Long.compare(b.foregroundTime24hMs, a.foregroundTime24hMs);
                } else if (mode == SORT_DATA && usageGranted) {
                    return Long.compare(b.netBytes24h, a.netBytes24h);
                }
                return a.label.compareToIgnoreCase(b.label);
            }
        });

        adapter.notifyDataSetChanged();
        if (isLoading) {
            loadingState.setVisibility(View.VISIBLE);
            listView.setVisibility(View.GONE);
            emptyState.setVisibility(View.GONE);
        } else if (visibleApps.isEmpty()) {
            loadingState.setVisibility(View.GONE);
            listView.setVisibility(View.GONE);
            emptyState.setVisibility(View.VISIBLE);
        } else {
            loadingState.setVisibility(View.GONE);
            emptyState.setVisibility(View.GONE);
            listView.setVisibility(View.VISIBLE);
        }
    }

    private void showSortSheet() {
        dismissSheetIfOpen();
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);

        TextView heading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.apps_sort));
        body.addView(heading);

        SectionGroup opts = new SectionGroup(ctx, theme);
        addSortRow(opts, R.string.apps_sort_name, SORT_NAME);
        addSortRow(opts, R.string.apps_sort_size, SORT_SIZE);
        // Only offer Screen time and Data when Usage access is granted
        if (usageGranted) {
            addSortRow(opts, R.string.apps_sort_screen_time, SORT_SCREEN_TIME);
            addSortRow(opts, R.string.apps_sort_data, SORT_DATA);
        }
        opts.refreshDividers();
        body.addView(opts.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        activeSheet = BottomSheet.create(ctx, theme, body);
        activeSheet.show();
    }

    private void addSortRow(SectionGroup group, int labelRes, final int mode) {
        RowItem r = group.addRow(ctx, theme, ctx.getString(labelRes), false);
        boolean active = (sortMode == mode);
        r.setValue(active ? "Selected" : "");
        r.setValueColor(active ? theme.accent : theme.textSecondary);
        r.setClickAction(theme, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sortMode = mode;
                applyFilterAndSort();
                dismissSheetIfOpen();
            }
        });
    }

    private void showAppSheet(final AppEntry app) {
        dismissSheetIfOpen();
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);

        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(ctx);
        icon.setImageDrawable(app.icon);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(theme.dp(44), theme.dp(44));
        iLp.rightMargin = theme.dp(AppTheme.S12);
        head.addView(icon, iLp);

        LinearLayout meta = new LinearLayout(ctx);
        meta.setOrientation(LinearLayout.VERTICAL);
        TextView name = UiFactory.sectionHeading(ctx, theme, app.label);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        meta.addView(name);
        TextView pkg = UiFactory.caption(ctx, theme, app.packageName, theme.textSecondary);
        pkg.setSingleLine(true);
        pkg.setEllipsize(TextUtils.TruncateAt.END);
        meta.addView(pkg);
        head.addView(meta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(head);

        SectionGroup infoGroup = new SectionGroup(ctx, theme);
        if (app.totalStorageBytes >= 0) {
            RowItem rStor = infoGroup.addRow(ctx, theme, ctx.getString(R.string.apps_total_size), false);
            rStor.setValue(SystemTelemetry.formatDataBytes(app.totalStorageBytes));
        } else {
            RowItem rApk = infoGroup.addRow(ctx, theme, ctx.getString(R.string.apps_apk_size), false);
            rApk.setValue(SystemTelemetry.formatDataBytes(app.apkSizeBytes));
        }
        if (usageGranted && app.foregroundTime24hMs >= 0) {
            RowItem rTime = infoGroup.addRow(ctx, theme, ctx.getString(R.string.apps_sort_screen_time), false);
            rTime.setValue(SystemTelemetry.formatDurationShort(app.foregroundTime24hMs));
        }
        if (usageGranted && app.netBytes24h >= 0) {
            RowItem rData = infoGroup.addRow(ctx, theme, ctx.getString(R.string.apps_sort_data), false);
            rData.setValue(SystemTelemetry.formatDataBytes(app.netBytes24h));
        }
        infoGroup.refreshDividers();
        body.addView(infoGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S16));

        SectionGroup actions = new SectionGroup(ctx, theme);
        RowItem openRow = actions.addRow(ctx, theme, ctx.getString(R.string.apps_open), true);
        openRow.setClickAction(theme, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissSheetIfOpen();
                try {
                    Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(app.packageName);
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ctx.startActivity(launch);
                    } else {
                        Toast.makeText(ctx, R.string.apps_cant_open, Toast.LENGTH_SHORT).show();
                    }
                } catch (Throwable t) {
                    SafeLog.warn("openApp", t);
                    Toast.makeText(ctx, R.string.apps_cant_open, Toast.LENGTH_SHORT).show();
                }
            }
        });

        RowItem infoRow = actions.addRow(ctx, theme, ctx.getString(R.string.apps_info), true);
        infoRow.setClickAction(theme, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissSheetIfOpen();
                try {
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    i.setData(Uri.parse("package:" + app.packageName));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i);
                } catch (Throwable t) {
                    SafeLog.warn("appInfo", t);
                }
            }
        });

        RowItem inspectRow = actions.addRow(ctx, theme, ctx.getString(R.string.apps_inspect), true);
        inspectRow.setClickAction(theme, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showInspectorSheet(app);
            }
        });

        RowItem shareRow = actions.addRow(ctx, theme, ctx.getString(R.string.apps_share_apk), false);
        shareRow.setClickAction(theme, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissSheetIfOpen();
                try {
                    Uri apkUri = com.pulsespec.monitor.ApkShareProvider.uriForPackage(app.packageName);
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("application/vnd.android.package-archive");
                    send.putExtra(Intent.EXTRA_STREAM, apkUri);
                    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    ctx.startActivity(Intent.createChooser(send, app.label));
                } catch (Throwable t) {
                    SafeLog.warn("shareApk", t);
                    Toast.makeText(ctx, R.string.apps_apk_error, Toast.LENGTH_SHORT).show();
                }
            }
        });

        RowItem saveRow = actions.addRow(ctx, theme, ctx.getString(R.string.apps_save_apk), false);
        saveRow.setClickAction(theme, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissSheetIfOpen();
                String clean = app.label.replaceAll("[^a-zA-Z0-9._-]+", "_");
                if (clean.isEmpty()) clean = app.packageName;
                nav.requestExportApk(app.packageName, clean + ".apk");
            }
        });

        RowItem copyRow = actions.addRow(ctx, theme, ctx.getString(R.string.apps_copy_package), false);
        copyRow.setClickAction(theme, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissSheetIfOpen();
                try {
                    ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("Package name", app.packageName));
                        Toast.makeText(ctx, R.string.apps_package_copied, Toast.LENGTH_SHORT).show();
                    }
                } catch (Throwable t) {
                    SafeLog.warn("copyPkg", t);
                }
            }
        });
        actions.refreshDividers();
        body.addView(actions.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        activeSheet = BottomSheet.create(ctx, theme, body);
        activeSheet.show();
    }

    private void showInspectorSheet(AppEntry app) {
        dismissSheetIfOpen();
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);

        TextView heading = UiFactory.sectionHeading(ctx, theme, app.label);
        body.addView(heading);
        TextView pkgLine = UiFactory.caption(ctx, theme, app.packageName, theme.textSecondary);
        body.addView(pkgLine);

        SectionGroup g = new SectionGroup(ctx, theme);
        try {
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            int flags = android.content.pm.PackageManager.GET_PERMISSIONS
                | android.content.pm.PackageManager.GET_ACTIVITIES
                | android.content.pm.PackageManager.GET_SERVICES
                | android.content.pm.PackageManager.GET_RECEIVERS;
            android.content.pm.PackageInfo pi = pm.getPackageInfo(app.packageName, flags);
            android.content.pm.ApplicationInfo ai = pi.applicationInfo;

            if (android.os.Build.VERSION.SDK_INT >= 24 && ai != null) {
                RowItem minR = g.addRow(ctx, theme, ctx.getString(R.string.apps_min_sdk), false);
                minR.setValue("API " + ai.minSdkVersion);
            }
            RowItem tgtR = g.addRow(ctx, theme, ctx.getString(R.string.apps_target_sdk), false);
            tgtR.setValue("API " + app.targetSdk);

            String installer = "";
            try {
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    installer = Api30Installer.getInstaller(pm, app.packageName);
                } else {
                    @SuppressWarnings("deprecation")
                    String s = pm.getInstallerPackageName(app.packageName);
                    installer = s == null ? "" : s;
                }
            } catch (Throwable ignored) {}
            if (!installer.isEmpty()) {
                RowItem instR = g.addRow(ctx, theme, ctx.getString(R.string.apps_installer), false);
                instR.setValue(installer.contains("vending") ? "Google Play" : installer);
            }

            if (ai != null && ai.nativeLibraryDir != null) {
                String abi = new java.io.File(ai.nativeLibraryDir).getName();
                if (!abi.isEmpty() && !abi.equals("lib")) {
                    RowItem abiR = g.addRow(ctx, theme, ctx.getString(R.string.apps_native_libs), false);
                    abiR.setValue(abi);
                }
            }

            int permCount = pi.requestedPermissions != null ? pi.requestedPermissions.length : 0;
            RowItem pR = g.addRow(ctx, theme, ctx.getString(R.string.apps_permissions), false);
            pR.setValue(String.valueOf(permCount));

            int acts = pi.activities != null ? pi.activities.length : 0;
            int srvs = pi.services != null ? pi.services.length : 0;
            int rcvs = pi.receivers != null ? pi.receivers.length : 0;
            RowItem cR = g.addRow(ctx, theme, ctx.getString(R.string.apps_components), false);
            cR.setValue(acts + " / " + srvs + " / " + rcvs);

            SimpleDateFormat fmt = new SimpleDateFormat("dd MMM yyyy", Locale.US);
            if (pi.firstInstallTime > 0) {
                RowItem fiR = g.addRow(ctx, theme, ctx.getString(R.string.apps_installed_on), false);
                fiR.setValue(fmt.format(new Date(pi.firstInstallTime)));
            }
            if (pi.lastUpdateTime > 0) {
                RowItem luR = g.addRow(ctx, theme, ctx.getString(R.string.apps_updated_on), false);
                luR.setValue(fmt.format(new Date(pi.lastUpdateTime)));
            }
        } catch (Throwable t) {
            SafeLog.warn("inspectApp", t);
            RowItem err = g.addRow(ctx, theme, ctx.getString(R.string.couldnt_read), false);
            err.setValue("");
        }
        g.refreshDividers();
        body.addView(g.container, UiFactory.blockTopMargin(theme, AppTheme.S16));

        TextView done = UiFactory.actionButton(ctx, theme, ctx.getString(R.string.done), false,
            new View.OnClickListener() {
                @Override public void onClick(View v) { dismissSheetIfOpen(); }
            });
        body.addView(done, UiFactory.blockTopMargin(theme, AppTheme.S16));

        activeSheet = BottomSheet.create(ctx, theme, body);
        activeSheet.show();
    }

    private static final class Api30Installer {
        static String getInstaller(android.content.pm.PackageManager pm, String pkg) {
            try {
                android.content.pm.InstallSourceInfo info = pm.getInstallSourceInfo(pkg);
                if (info == null) return "";
                String s = info.getInstallingPackageName();
                return s == null ? "" : s;
            } catch (Throwable ignored) {
                return "";
            }
        }
    }

    @Override
    public View getView() {
        return root;
    }

    @Override
    public void render(TelemetrySnapshot snapshot, TelemetryHistory history, boolean animate) {
        // Apps list refreshes on open / filter / resume rather than every 1s tick
    }

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        titleView.setTypeface(theme.fontSemiBold);
        titleView.setTextColor(theme.textPrimary);
        sortBtn.setImageDrawable(theme.icon(ctx, R.drawable.ic_sort, theme.textSecondary));
        sortBtn.setBackground(theme.rippleBorderless());
        searchWrap.setBackground(theme.roundedFill(theme.surfaceRaised, AppTheme.R_CONTROL));
        searchIcon.setImageDrawable(theme.icon(ctx, R.drawable.ic_search, theme.textTertiary));
        searchInput.setTypeface(theme.fontRegular);
        searchInput.setTextColor(theme.textPrimary);
        searchInput.setHintTextColor(theme.textTertiary);
        clearBtn.setImageDrawable(theme.icon(ctx, R.drawable.ic_close, theme.textTertiary));
        clearBtn.setBackground(theme.rippleBorderless());
        filterControl.applyTheme(theme);
        usagePromptRow.setBackground(theme.roundedFill(theme.surfaceRaised, AppTheme.R_CONTROL));
        usagePromptText.setTextColor(theme.textSecondary);
        usageAllowBtn.setTextColor(theme.accent);
        usageAllowBtn.setBackground(theme.rippleRow(AppTheme.R_CONTROL));
        usageDismissBtn.setImageDrawable(theme.icon(ctx, R.drawable.ic_close, theme.textTertiary));
        usageDismissBtn.setBackground(theme.rippleBorderless());
        progressBar.getIndeterminateDrawable().setColorFilter(theme.accent, PorterDuff.Mode.SRC_IN);
        loadingText.setTextColor(theme.textSecondary);
        emptyState.setTextColor(theme.textSecondary);
        adapter.notifyDataSetChanged();
    }

    @Override
    public void stopAnimations() {
        dismissSheetIfOpen();
    }

    private final class AppAdapter extends BaseAdapter {
        private final SimpleDateFormat dateFmt = new SimpleDateFormat("dd MMM", Locale.US);

        private final class Holder {
            LinearLayout row;
            ImageView icon;
            TextView name;
            TextView subtitle;
            TextView value;
            TextView valueLabel;
            View divider;
        }

        @Override public int getCount() { return visibleApps.size(); }
        @Override public Object getItem(int position) { return visibleApps.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Holder h;
            if (convertView == null) {
                LinearLayout outer = new LinearLayout(ctx);
                outer.setOrientation(LinearLayout.VERTICAL);

                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(theme.dp(64));
                row.setPadding(theme.dp(AppTheme.S4), theme.dp(AppTheme.S12),
                    theme.dp(AppTheme.S4), theme.dp(AppTheme.S12));

                ImageView icon = new ImageView(ctx);
                icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(theme.dp(40), theme.dp(40));
                iLp.rightMargin = theme.dp(AppTheme.S12);
                row.addView(icon, iLp);

                LinearLayout mid = new LinearLayout(ctx);
                mid.setOrientation(LinearLayout.VERTICAL);
                TextView name = new TextView(ctx);
                name.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_BODY);
                name.setTypeface(theme.fontMedium);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.END);
                mid.addView(name);

                TextView sub = new TextView(ctx);
                sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_CAPTION);
                sub.setTypeface(theme.fontRegular);
                sub.setSingleLine(true);
                sub.setEllipsize(TextUtils.TruncateAt.END);
                mid.addView(sub);
                row.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                LinearLayout right = new LinearLayout(ctx);
                right.setOrientation(LinearLayout.VERTICAL);
                right.setGravity(Gravity.END);
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rLp.leftMargin = theme.dp(AppTheme.S12);

                TextView val = new TextView(ctx);
                val.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_BODY);
                val.setTypeface(theme.fontMedium);
                val.setGravity(Gravity.END);
                AppTheme.enableTabularNums(val);
                right.addView(val);

                TextView valLbl = new TextView(ctx);
                valLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_MIN);
                valLbl.setTypeface(theme.fontRegular);
                valLbl.setGravity(Gravity.END);
                right.addView(valLbl);
                row.addView(right, rLp);

                View div = new View(ctx);
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, theme.dp(0.75f)));
                dLp.leftMargin = theme.dp(56);

                outer.addView(row);
                outer.addView(div, dLp);

                h = new Holder();
                h.row = row;
                h.icon = icon;
                h.name = name;
                h.subtitle = sub;
                h.value = val;
                h.valueLabel = valLbl;
                h.divider = div;
                outer.setTag(h);
                convertView = outer;
            } else {
                h = (Holder) convertView.getTag();
            }

            AppEntry item = visibleApps.get(position);
            h.row.setBackground(theme.rippleRow(AppTheme.R_CONTROL));
            h.icon.setImageDrawable(item.icon);
            h.name.setText(item.label);
            h.name.setTextColor(theme.textPrimary);
            h.name.setTypeface(theme.fontMedium);

            // One quiet supporting line
            StringBuilder sub = new StringBuilder();
            if (item.versionName != null && !item.versionName.isEmpty()) {
                sub.append(item.versionName);
            }
            if (usageGranted && item.foregroundTime24hMs > 0) {
                if (sub.length() > 0) sub.append(" · ");
                sub.append(SystemTelemetry.formatDurationShort(item.foregroundTime24hMs));
            } else if (item.systemApp) {
                if (sub.length() > 0) sub.append(" · ");
                sub.append(ctx.getString(R.string.apps_system_label));
            } else if (item.lastUpdateMs > 0) {
                if (sub.length() > 0) sub.append(" · ");
                sub.append(ctx.getString(R.string.apps_updated, dateFmt.format(new Date(item.lastUpdateMs))));
            }
            h.subtitle.setText(sub.toString());
            h.subtitle.setTextColor(theme.textTertiary);
            h.subtitle.setTypeface(theme.fontRegular);

            // Right value (label "APK size" when full storage size is unavailable)
            if (sortMode == SORT_SCREEN_TIME && usageGranted && item.foregroundTime24hMs >= 0) {
                h.value.setText(SystemTelemetry.formatDurationShort(item.foregroundTime24hMs));
                h.valueLabel.setText(ctx.getString(R.string.apps_sort_screen_time));
                h.valueLabel.setVisibility(View.VISIBLE);
            } else if (sortMode == SORT_DATA && usageGranted && item.netBytes24h >= 0) {
                h.value.setText(SystemTelemetry.formatDataBytes(item.netBytes24h));
                h.valueLabel.setText(ctx.getString(R.string.apps_sort_data));
                h.valueLabel.setVisibility(View.VISIBLE);
            } else if (item.totalStorageBytes >= 0) {
                h.value.setText(SystemTelemetry.formatDataBytes(item.totalStorageBytes));
                h.valueLabel.setVisibility(View.GONE);
            } else {
                h.value.setText(SystemTelemetry.formatDataBytes(item.apkSizeBytes));
                h.valueLabel.setText(ctx.getString(R.string.apps_apk_size));
                h.valueLabel.setVisibility(View.VISIBLE);
            }
            h.value.setTextColor(theme.textPrimary);
            h.value.setTypeface(theme.fontMedium);
            h.valueLabel.setTextColor(theme.textTertiary);

            h.divider.setBackgroundColor(theme.hairline);
            h.divider.setVisibility(position < visibleApps.size() - 1 ? View.VISIBLE : View.GONE);
            return convertView;
        }
    }
}
