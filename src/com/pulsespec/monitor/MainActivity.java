package com.pulsespec.monitor;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.pulsespec.monitor.HardwareModels.AppEntry;
import com.pulsespec.monitor.HardwareModels.BatterySnapshot;
import com.pulsespec.monitor.HardwareModels.CoreInfo;
import com.pulsespec.monitor.HardwareModels.CpuSnapshot;
import com.pulsespec.monitor.HardwareModels.CpuSource;
import com.pulsespec.monitor.HardwareModels.DeviceSnapshot;
import com.pulsespec.monitor.HardwareModels.NetworkSnapshot;
import com.pulsespec.monitor.HardwareModels.ProcessSelfSnapshot;
import com.pulsespec.monitor.HardwareModels.RamSnapshot;
import com.pulsespec.monitor.HardwareModels.StaticCpuSpec;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.HardwareModels.ThermalSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * PulseSpec v1.1 — Offline Android Task & System Monitor.
 * 5-tab Windows Task Manager-style UI: Performance, Battery (mAh), Network, Apps, Device.
 * Zero INTERNET permission, lifecycle-aware background sampling, dark/light theme,
 * English & Malayalam instant toggle, Android 15 edge-to-edge ready.
 */
public final class MainActivity extends Activity {

    private static final String PREFS_NAME = "pulsespec_prefs";
    private static final String KEY_DARK = "dark_mode";
    private static final String KEY_ML = "lang_ml";
    private static final String KEY_INTERVAL = "poll_interval_ms";
    private static final String KEY_NET_BITS = "net_as_bits";

    private static final long[] INTERVAL_OPTIONS = { 1000L, 500L, 2000L };

    private static final int TAB_PERF = 0;
    private static final int TAB_BATTERY = 1;
    private static final int TAB_NETWORK = 2;
    private static final int TAB_APPS = 3;
    private static final int TAB_DEVICE = 4;

    private SharedPreferences prefs;
    private boolean darkMode = true;
    private boolean useMalayalam = false;
    private int intervalIndex = 0;
    private boolean netAsBits = false;
    private boolean paused = false;
    private boolean isForeground = false;
    private int activeTab = TAB_PERF;

    private ThemePalette palette;
    private Strings strings;

    private SystemTelemetry telemetry;
    private TelemetrySnapshot lastSnapshot;

    private HandlerThread workerThread;
    private Handler workerHandler;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Apps tab state
    private final List<AppEntry> allLoadedApps = new ArrayList<AppEntry>();
    private AppsListAdapter appsAdapter;
    private boolean appsLoading = false;
    private boolean appsLoadedOnce = false;
    private boolean usageAccessGranted = false;
    private int appFilter = 0; // 0=All, 1=User, 2=System
    private int appSort = 1;   // 0=Name, 1=Size, 2=Usage, 3=Data
    private String appQuery = "";

    // Root shell
    private LinearLayout rootContainer;
    private FrameLayout pageHost;
    private View[] tabPages = new View[5];
    private LinearLayout bottomNavBar;
    private View bottomNavDivider;
    private LinearLayout[] navItems = new LinearLayout[5];
    private TabIconView[] navIcons = new TabIconView[5];
    private TextView[] navLabels = new TextView[5];

    // Header
    private TextView appTitleView;
    private TextView appSubtitleView;
    private View liveDotView;
    private TextView liveBadgeText;
    private TextView pauseBtn;
    private TextView rateBtn;
    private TextView langBtn;
    private TextView themeBtn;

    // Tracked themed cards
    private final List<LinearLayout> allCards = new ArrayList<LinearLayout>();

    // --- Tab 0: Performance ---
    private LinearLayout perfContent;
    private LinearLayout[] sumTiles = new LinearLayout[4];
    private TextView[] sumTileTitles = new TextView[4];
    private TextView[] sumTileValues = new TextView[4];
    private TextView[] sumTileSubs = new TextView[4];
    private GaugeView cpuGauge, ramGauge;
    private TextView cpuSourcePill, cpuHeroMeta1, cpuHeroMeta2;
    private TextView ramTagPill, ramHeroMeta1, ramHeroMeta2;
    private TextView cpuHistTitle, cpuHistStats, ramHistTitle, ramHistStats;
    private SparklineView cpuSparkline, ramSparkline;
    private TextView taskStatsTitle;
    private final List<KeyValueRow> taskRows = new ArrayList<KeyValueRow>();
    private KeyValueRow rowTaskCores, rowTaskPeak, rowTaskApps, rowTaskThreads, rowTaskFds, rowTaskUptime, rowTaskDisplay;
    private TextView coresSectionTitle, coresHintView;
    private LinearLayout coresGridContainer;
    private final List<CoreTile> coreTiles = new ArrayList<CoreTile>();
    private TextView memSectionTitle;
    private StackedBarView ramStackedBar, zramBar;
    private View legendUsedDot, legendCacheDot, legendFreeDot, memDivider, appMemDivider;
    private TextView legendUsedText, legendCacheText, legendFreeText;
    private final List<KeyValueRow> memRows = new ArrayList<KeyValueRow>();
    private KeyValueRow rowMemUsable, rowMemTier, rowMemAvail, rowMemUsedActive,
        rowMemFree, rowMemCache, rowMemSlab, rowMemThreshold, rowMemStatus, rowAppJava, rowAppNative;
    private TextView zramHeaderTitle, zramHeaderValue, zramNoteView, appMemTitle;
    private TextView diskSectionTitle;
    private StackedBarView dataDiskBar, sysDiskBar;
    private TextView dataDiskLabel, dataDiskValue, sysDiskLabel, sysDiskValue;
    private TextView socSectionTitle, socMainTitle, socSubBadge, cpuMethodNoteView;
    private final List<KeyValueRow> socRows = new ArrayList<KeyValueRow>();
    private KeyValueRow rowSocRaw, rowSocVendor, rowSocArch, rowSocTopology, rowSocClockRange,
        rowSocPeak, rowSocOnline, rowSocBogo, rowSocGpu;

    // --- Tab 1: Battery & mAh ---
    private LinearLayout battContent;
    private GaugeView battGauge;
    private TextView battStatusPill, battHeroPower, battHeroSub;
    private TextView battMahSectionTitle, battResetBtn, battSessionNote;
    private LinearLayout[] battStatBoxes = new LinearLayout[4];
    private TextView[] battStatLabels = new TextView[4];
    private TextView[] battStatValues = new TextView[4];
    private final List<KeyValueRow> battMahRows = new ArrayList<KeyValueRow>();
    private KeyValueRow rowBattDesign, rowBattFullCap, rowBattHealthPct, rowBattEnergy, rowBattSessionInfo;
    private TextView battHistTitle, battHistStats;
    private SparklineView battCurrentSparkline;
    private TextView battDetailsTitle;
    private final List<KeyValueRow> battDetailRows = new ArrayList<KeyValueRow>();
    private KeyValueRow rowBattCurrentNow, rowBattCurrentAvg, rowBattPower, rowBattVoltage,
        rowBattTemp, rowBattStatus, rowBattPlugged, rowBattHealth, rowBattCycles,
        rowBattTech, rowBattEta, rowBattPowerSave;

    // --- Tab 2: Network ---
    private LinearLayout netContent;
    private TextView netLiveTitle, netTransportPill, netUnitBtn, netVpnPill;
    private TextView netDownTitle, netDownValue, netDownMeta;
    private TextView netUpTitle, netUpValue, netUpMeta;
    private LinearLayout netDownBox, netUpBox;
    private TextView netDownGraphTitle, netDownGraphStats, netUpGraphTitle, netUpGraphStats;
    private SparklineView netDownSparkline, netUpSparkline;
    private TextView netUsageTitle, netResetBtn;
    private final List<KeyValueRow> netUsageRows = new ArrayList<KeyValueRow>();
    private KeyValueRow rowNetSessRx, rowNetSessTx, rowNetBootTotal, rowNetMobile,
        rowNetWifiOther, rowNetPackets, rowNetOwnApp;
    private TextView netLinkTitle;
    private final List<KeyValueRow> netLinkRows = new ArrayList<KeyValueRow>();
    private KeyValueRow rowNetStatus, rowNetMetered, rowNetLinkCap, rowNetWifiSpeed,
        rowNetWifiFreq, rowNetWifiStd, rowNetSignal, rowNetIface, rowNetIp, rowNetDns, rowNetMtu;

    // --- Tab 3: Apps ---
    private LinearLayout appsPage;
    private LinearLayout appsSelfCard, appsBannerCard;
    private TextView appsSelfTitle, appsSelfLine1, appsSelfLine2;
    private TextView appsBannerTitle, appsBannerBody, appsGrantBtn, appsUsageStatusPill;
    private EditText appsSearchBox;
    private TextView appsRefreshBtn, appsStatusText, appsLimitNote;
    private TextView[] filterChips = new TextView[3];
    private TextView[] sortChips = new TextView[4];
    private ListView appsListView;

    // --- Tab 4: Device ---
    private LinearLayout devContent;
    private TextView deviceSectionTitle;
    private final List<KeyValueRow> deviceRows = new ArrayList<KeyValueRow>();
    private KeyValueRow rowDevThermalStatus, rowDevThermalHeadroom, rowDevCpuSensor,
        rowDevBattTemp, rowDevBattLevel, rowDevModel, rowDevAndroid, rowDevSecPatch,
        rowDevKernel, rowDevUptime, rowDevDisplay;
    private TextView devDiskTitle;
    private final List<KeyValueRow> devDiskRows = new ArrayList<KeyValueRow>();
    private KeyValueRow rowDevDataStorage, rowDevSysStorage;
    private TextView copyReportBtn, devPermNote, footerOfflineNote;

    private final Runnable sampleRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isForeground || paused) return;
            try {
                final TelemetrySnapshot snap = telemetry.sample();
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
                        try {
                            renderSnapshot(snap, true);
                        } catch (Throwable t) {
                            showInlineError(t);
                        }
                    }
                });
            } catch (final Throwable t) {
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
                        showInlineError(t);
                    }
                });
            }
            if (isForeground && !paused && workerHandler != null) {
                workerHandler.postDelayed(this, INTERVAL_OPTIONS[intervalIndex]);
            }
        }
    };

    private static final class KeyValueRow {
        final LinearLayout row;
        final TextView keyView;
        final TextView valView;
        final View divider;

        KeyValueRow(LinearLayout row, TextView keyView, TextView valView, View divider) {
            this.row = row;
            this.keyView = keyView;
            this.valView = valView;
            this.divider = divider;
        }
    }

    private static final class CoreTile {
        final LinearLayout container;
        final TextView titleView, rolePill, archView, freqView, pctView;
        final CoreBarView barView;

        CoreTile(LinearLayout container, TextView titleView, TextView rolePill,
                 TextView archView, TextView freqView, TextView pctView, CoreBarView barView) {
            this.container = container;
            this.titleView = titleView;
            this.rolePill = rolePill;
            this.archView = archView;
            this.freqView = freqView;
            this.pctView = pctView;
            this.barView = barView;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            darkMode = prefs.getBoolean(KEY_DARK, true);
            boolean defaultMl = "ml".equalsIgnoreCase(Locale.getDefault().getLanguage());
            useMalayalam = prefs.getBoolean(KEY_ML, defaultMl);
            netAsBits = prefs.getBoolean(KEY_NET_BITS, false);
            long savedInterval = prefs.getLong(KEY_INTERVAL, 1000L);
            for (int i = 0; i < INTERVAL_OPTIONS.length; i++) {
                if (INTERVAL_OPTIONS[i] == savedInterval) {
                    intervalIndex = i;
                    break;
                }
            }

            palette = darkMode ? ThemePalette.dark() : ThemePalette.light();
            strings = new Strings(useMalayalam);
            telemetry = new SystemTelemetry(this);
            usageAccessGranted = telemetry.getAppsMonitor().hasUsageAccess();

            buildUi();
            applyThemeAndStrings();
            switchTab(TAB_PERF);
            configureEdgeToEdge();

            workerThread = new HandlerThread("telemetry-sampler");
            workerThread.start();
            workerHandler = new Handler(workerThread.getLooper());
        } catch (Throwable t) {
            showCrashScreen(t);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        isForeground = true;
        try {
            if (liveBadgeText != null) {
                updateLiveStatusBadge();
            }
            if (telemetry != null) {
                boolean nowGranted = telemetry.getAppsMonitor().hasUsageAccess();
                if (nowGranted != usageAccessGranted) {
                    usageAccessGranted = nowGranted;
                    updateAppsPermissionUi();
                    if (appsLoadedOnce) loadAppsAsync();
                } else if (activeTab == TAB_APPS && !appsLoadedOnce) {
                    loadAppsAsync();
                }
            }
            startSamplingImmediate();
        } catch (Throwable t) {
            showInlineError(t);
        }
    }

    @Override
    protected void onPause() {
        isForeground = false;
        if (workerHandler != null) {
            workerHandler.removeCallbacks(sampleRunnable);
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        isForeground = false;
        mainHandler.removeCallbacksAndMessages(null);
        if (workerHandler != null) {
            workerHandler.removeCallbacksAndMessages(null);
            workerHandler = null;
        }
        if (workerThread != null) {
            workerThread.quitSafely();
            workerThread = null;
        }
        super.onDestroy();
    }

    private void startSamplingImmediate() {
        if (workerHandler == null || paused || !isForeground) return;
        workerHandler.removeCallbacks(sampleRunnable);
        workerHandler.post(sampleRunnable);
    }

    private void configureEdgeToEdge() {
        final Window window = getWindow();
        if (window == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                Api30Ui.setDecorFitsSystemWindows(window, false);
            } else {
                int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
                window.getDecorView().setSystemUiVisibility(flags);
            }
            if (Build.VERSION.SDK_INT >= 29) {
                Api29Ui.setNavigationBarContrastEnforced(window, false);
            }
            if (rootContainer != null) {
                rootContainer.post(new Runnable() {
                    @Override
                    public void run() {
                        applySystemBarAppearance();
                    }
                });
            } else {
                applySystemBarAppearance();
            }
        } catch (Throwable ignored) {
        }
    }

    private void applySystemBarAppearance() {
        Window window = getWindow();
        if (window == null) return;
        try {
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
            if (Build.VERSION.SDK_INT >= 30) {
                Api30Ui.setLightSystemBars(window, !darkMode);
            } else {
                int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
                if (!darkMode) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (Build.VERSION.SDK_INT >= 26) {
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                }
                window.getDecorView().setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) {
        }
    }

    // --- UI Construction ---

    private void buildUi() {
        rootContainer = new LinearLayout(this);
        rootContainer.setOrientation(LinearLayout.VERTICAL);
        rootContainer.setLayoutParams(new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        rootContainer.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                try {
                    int[] pad;
                    if (Build.VERSION.SDK_INT >= 30) {
                        pad = Api30Ui.getSafeInsets(insets);
                    } else {
                        pad = new int[] {
                            insets.getSystemWindowInsetLeft(),
                            insets.getSystemWindowInsetTop(),
                            insets.getSystemWindowInsetRight(),
                            insets.getSystemWindowInsetBottom()
                        };
                    }
                    v.setPadding(pad[0], pad[1], pad[2], 0);
                    if (bottomNavBar != null) {
                        bottomNavBar.setPadding(dp(4), dp(6), dp(4), dp(6) + pad[3]);
                    }
                } catch (Throwable ignored) {
                }
                return insets;
            }
        });

        rootContainer.addView(buildHeader());

        pageHost = new FrameLayout(this);
        pageHost.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        tabPages[TAB_PERF] = buildPerfTab();
        tabPages[TAB_BATTERY] = buildBatteryTab();
        tabPages[TAB_NETWORK] = buildNetworkTab();
        tabPages[TAB_APPS] = buildAppsTab();
        tabPages[TAB_DEVICE] = buildDeviceTab();

        for (View p : tabPages) {
            pageHost.addView(p, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        rootContainer.addView(pageHost);

        bottomNavDivider = makeDivider();
        rootContainer.addView(bottomNavDivider);
        rootContainer.addView(buildBottomNav());

        setContentView(rootContainer);
    }

    private View buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(14), dp(10), dp(14), dp(8));

        LinearLayout titleWrap = new LinearLayout(this);
        titleWrap.setOrientation(LinearLayout.VERTICAL);
        titleWrap.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout titleLine = new LinearLayout(this);
        titleLine.setOrientation(LinearLayout.HORIZONTAL);
        titleLine.setGravity(Gravity.CENTER_VERTICAL);

        appTitleView = new TextView(this);
        appTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        appTitleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleLine.addView(appTitleView);

        LinearLayout livePill = new LinearLayout(this);
        livePill.setOrientation(LinearLayout.HORIZONTAL);
        livePill.setGravity(Gravity.CENTER_VERTICAL);
        livePill.setPadding(dp(7), dp(2), dp(7), dp(2));
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.leftMargin = dp(8);
        livePill.setLayoutParams(pillLp);
        livePill.setTag("live_pill");

        liveDotView = new View(this);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(6), dp(6));
        dotLp.rightMargin = dp(5);
        livePill.addView(liveDotView, dotLp);

        liveBadgeText = new TextView(this);
        liveBadgeText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
        liveBadgeText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        liveBadgeText.setLetterSpacing(0.06f);
        liveBadgeText.setSingleLine(true);
        livePill.addView(liveBadgeText);
        titleLine.addView(livePill);
        titleWrap.addView(titleLine);

        appSubtitleView = new TextView(this);
        appSubtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        appSubtitleView.setSingleLine(true);
        appSubtitleView.setEllipsize(TextUtils.TruncateAt.END);
        titleWrap.addView(appSubtitleView);
        header.addView(titleWrap);

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER_VERTICAL);

        pauseBtn = makeHeaderBtn(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                paused = !paused;
                updateLiveStatusBadge();
                if (!paused) startSamplingImmediate();
            }
        });
        rateBtn = makeHeaderBtn(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                intervalIndex = (intervalIndex + 1) % INTERVAL_OPTIONS.length;
                prefs.edit().putLong(KEY_INTERVAL, INTERVAL_OPTIONS[intervalIndex]).apply();
                updateRateBtnText();
                if (!paused) startSamplingImmediate();
            }
        });
        langBtn = makeHeaderBtn(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                useMalayalam = !useMalayalam;
                prefs.edit().putBoolean(KEY_ML, useMalayalam).apply();
                strings = new Strings(useMalayalam);
                applyThemeAndStrings();
                if (lastSnapshot != null) renderSnapshot(lastSnapshot, false);
            }
        });
        themeBtn = makeHeaderBtn(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                darkMode = !darkMode;
                prefs.edit().putBoolean(KEY_DARK, darkMode).apply();
                palette = darkMode ? ThemePalette.dark() : ThemePalette.light();
                applySystemBarAppearance();
                applyThemeAndStrings();
                if (lastSnapshot != null) renderSnapshot(lastSnapshot, false);
            }
        });

        controls.addView(pauseBtn);
        controls.addView(rateBtn);
        controls.addView(langBtn);
        controls.addView(themeBtn);
        header.addView(controls);
        return header;
    }

    private View buildBottomNav() {
        bottomNavBar = new LinearLayout(this);
        bottomNavBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomNavBar.setPadding(dp(4), dp(6), dp(4), dp(8));

        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(2), dp(5), dp(2), dp(5));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.leftMargin = dp(2);
            lp.rightMargin = dp(2);
            item.setLayoutParams(lp);
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    switchTab(idx);
                }
            });

            TabIconView icon = new TabIconView(this, i);
            item.addView(icon);

            TextView lbl = new TextView(this);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            lbl.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            lbl.setSingleLine(true);
            lbl.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lLp.topMargin = dp(2);
            item.addView(lbl, lLp);

            navItems[i] = item;
            navIcons[i] = icon;
            navLabels[i] = lbl;
            bottomNavBar.addView(item);
        }
        return bottomNavBar;
    }

    private void switchTab(int index) {
        activeTab = index;
        for (int i = 0; i < 5; i++) {
            tabPages[i].setVisibility(i == index ? View.VISIBLE : View.GONE);
        }
        styleBottomNav();
        if (index == TAB_APPS && !appsLoadedOnce && telemetry != null) {
            loadAppsAsync();
        }
    }

    private void styleBottomNav() {
        if (bottomNavBar == null) return;
        bottomNavBar.setBackgroundColor(palette.navBg);
        bottomNavDivider.setBackgroundColor(palette.border);
        String[] labels = {
            strings.tabPerf(), strings.tabBattery(), strings.tabNetwork(),
            strings.tabApps(), strings.tabDevice()
        };
        int[] accents = {
            palette.cpuAccent, palette.batteryAccent, palette.netDownAccent,
            palette.ramAccent, palette.amber
        };
        for (int i = 0; i < 5; i++) {
            boolean active = (i == activeTab);
            navLabels[i].setText(labels[i]);
            int fg = active ? accents[i] : palette.textMuted;
            navIcons[i].setColor(fg);
            navLabels[i].setTextColor(fg);
            navItems[i].setBackground(active
                ? roundRect(palette.navActiveBg, dp(12), 0, 0)
                : null);
        }
    }

    private ScrollView makeScrollPage(LinearLayout content) {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(4), dp(14), dp(20));
        sv.addView(content);
        return sv;
    }

    // --- Tab 0: Performance ---

    private View buildPerfTab() {
        perfContent = new LinearLayout(this);

        // 2x2 Task Manager Quick Summary Tiles
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(8);
            row.setLayoutParams(rLp);

            for (int c = 0; c < 2; c++) {
                final int idx = r * 2 + c;
                LinearLayout tile = new LinearLayout(this);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setPadding(dp(11), dp(9), dp(11), dp(9));
                LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (c == 0) tLp.rightMargin = dp(4);
                else tLp.leftMargin = dp(4);
                tile.setLayoutParams(tLp);
                tile.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (idx == 2) switchTab(TAB_NETWORK);
                        else if (idx == 3) switchTab(TAB_BATTERY);
                    }
                });

                TextView tTitle = new TextView(this);
                tTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
                tTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                tTitle.setLetterSpacing(0.06f);
                tile.addView(tTitle);

                TextView tVal = new TextView(this);
                tVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
                tVal.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                tVal.setFontFeatureSettings("tnum");
                tVal.setText("--");
                tile.addView(tVal);

                TextView tSub = new TextView(this);
                tSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
                tSub.setFontFeatureSettings("tnum");
                tSub.setSingleLine(true);
                tSub.setEllipsize(TextUtils.TruncateAt.END);
                tSub.setText("--");
                tile.addView(tSub);

                sumTiles[idx] = tile;
                sumTileTitles[idx] = tTitle;
                sumTileValues[idx] = tVal;
                sumTileSubs[idx] = tSub;
                row.addView(tile);
            }
            perfContent.addView(row);
        }

        // Hero Gauges Row
        LinearLayout heroRow = new LinearLayout(this);
        heroRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams hrLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hrLp.bottomMargin = dp(12);
        heroRow.setLayoutParams(hrLp);

        LinearLayout cpuHeroCard = makeCard();
        cpuHeroCard.setGravity(Gravity.CENTER_HORIZONTAL);
        cpuHeroCard.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cLp.rightMargin = dp(5);
        cpuHeroCard.setLayoutParams(cLp);

        cpuGauge = new GaugeView(this);
        cpuHeroCard.addView(cpuGauge, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(132)));

        cpuSourcePill = makeBadgePill();
        cpuHeroCard.addView(cpuSourcePill, pillMargins());
        cpuHeroMeta1 = makeCenteredMeta(12f, true);
        cpuHeroMeta2 = makeCenteredMeta(10.5f, false);
        cpuHeroCard.addView(cpuHeroMeta1);
        cpuHeroCard.addView(cpuHeroMeta2);

        LinearLayout ramHeroCard = makeCard();
        ramHeroCard.setGravity(Gravity.CENTER_HORIZONTAL);
        ramHeroCard.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rLp.leftMargin = dp(5);
        ramHeroCard.setLayoutParams(rLp);

        ramGauge = new GaugeView(this);
        ramHeroCard.addView(ramGauge, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(132)));

        ramTagPill = makeBadgePill();
        ramTagPill.setText("ActivityManager");
        ramHeroCard.addView(ramTagPill, pillMargins());
        ramHeroMeta1 = makeCenteredMeta(12f, true);
        ramHeroMeta2 = makeCenteredMeta(10.5f, false);
        ramHeroCard.addView(ramHeroMeta1);
        ramHeroCard.addView(ramHeroMeta2);

        heroRow.addView(cpuHeroCard);
        heroRow.addView(ramHeroCard);
        perfContent.addView(heroRow);

        // Sparklines
        LinearLayout cpuHistCard = makeCardWithMargin();
        LinearLayout cpuHh = makeHeadRow();
        cpuHistTitle = makeSectionTitle();
        cpuHh.addView(cpuHistTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        cpuHistStats = makeTinyStats();
        cpuHh.addView(cpuHistStats);
        cpuHistCard.addView(cpuHh);
        cpuSparkline = new SparklineView(this);
        cpuHistCard.addView(cpuSparkline, graphLp(72));
        perfContent.addView(cpuHistCard);

        LinearLayout ramHistCard = makeCardWithMargin();
        LinearLayout ramHh = makeHeadRow();
        ramHistTitle = makeSectionTitle();
        ramHh.addView(ramHistTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ramHistStats = makeTinyStats();
        ramHh.addView(ramHistStats);
        ramHistCard.addView(ramHh);
        ramSparkline = new SparklineView(this);
        ramHistCard.addView(ramSparkline, graphLp(72));
        perfContent.addView(ramHistCard);

        // Task Manager System Overview Card
        LinearLayout taskCard = makeCardWithMargin();
        taskStatsTitle = makeSectionTitle();
        taskCard.addView(taskStatsTitle);
        rowTaskCores = addKvRow(taskCard, taskRows, true);
        rowTaskPeak = addKvRow(taskCard, taskRows, true);
        rowTaskApps = addKvRow(taskCard, taskRows, true);
        rowTaskThreads = addKvRow(taskCard, taskRows, true);
        rowTaskFds = addKvRow(taskCard, taskRows, true);
        rowTaskDisplay = addKvRow(taskCard, taskRows, true);
        rowTaskUptime = addKvRow(taskCard, taskRows, false);
        perfContent.addView(taskCard);

        // Per-Core Grid
        LinearLayout coresCard = makeCardWithMargin();
        LinearLayout ch = makeHeadRow();
        coresSectionTitle = makeSectionTitle();
        ch.addView(coresSectionTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        coresHintView = new TextView(this);
        coresHintView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        ch.addView(coresHintView);
        coresCard.addView(ch);
        coresGridContainer = new LinearLayout(this);
        coresGridContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cgLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cgLp.topMargin = dp(10);
        coresCard.addView(coresGridContainer, cgLp);
        perfContent.addView(coresCard);

        // Memory Card
        LinearLayout memCard = makeCardWithMargin();
        memSectionTitle = makeSectionTitle();
        memCard.addView(memSectionTitle);
        ramStackedBar = new StackedBarView(this);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(11));
        barLp.topMargin = dp(10);
        barLp.bottomMargin = dp(8);
        memCard.addView(ramStackedBar, barLp);

        LinearLayout legendRow = new LinearLayout(this);
        legendRow.setOrientation(LinearLayout.HORIZONTAL);
        legendRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams legLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        legLp.bottomMargin = dp(8);
        legendUsedDot = new View(this);
        legendUsedText = makeLegendText();
        addLegendItem(legendRow, legendUsedDot, legendUsedText);
        legendCacheDot = new View(this);
        legendCacheText = makeLegendText();
        addLegendItem(legendRow, legendCacheDot, legendCacheText);
        legendFreeDot = new View(this);
        legendFreeText = makeLegendText();
        addLegendItem(legendRow, legendFreeDot, legendFreeText);
        memCard.addView(legendRow, legLp);

        rowMemUsable = addKvRow(memCard, memRows, true);
        rowMemTier = addKvRow(memCard, memRows, true);
        rowMemAvail = addKvRow(memCard, memRows, true);
        rowMemUsedActive = addKvRow(memCard, memRows, true);
        rowMemFree = addKvRow(memCard, memRows, true);
        rowMemCache = addKvRow(memCard, memRows, true);
        rowMemSlab = addKvRow(memCard, memRows, true);
        rowMemThreshold = addKvRow(memCard, memRows, true);
        rowMemStatus = addKvRow(memCard, memRows, false);

        memDivider = makeDivider();
        LinearLayout.LayoutParams mdLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        mdLp.topMargin = dp(10);
        mdLp.bottomMargin = dp(10);
        memCard.addView(memDivider, mdLp);

        LinearLayout zh = makeHeadRow();
        zramHeaderTitle = new TextView(this);
        zramHeaderTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        zramHeaderTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        zh.addView(zramHeaderTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        zramHeaderValue = new TextView(this);
        zramHeaderValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        zramHeaderValue.setFontFeatureSettings("tnum");
        zh.addView(zramHeaderValue);
        memCard.addView(zh);

        zramBar = new StackedBarView(this);
        LinearLayout.LayoutParams zbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(9));
        zbLp.topMargin = dp(6);
        zbLp.bottomMargin = dp(5);
        memCard.addView(zramBar, zbLp);
        zramNoteView = new TextView(this);
        zramNoteView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        memCard.addView(zramNoteView);

        appMemDivider = makeDivider();
        LinearLayout.LayoutParams adLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        adLp.topMargin = dp(10);
        adLp.bottomMargin = dp(8);
        memCard.addView(appMemDivider, adLp);
        appMemTitle = new TextView(this);
        appMemTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        appMemTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        memCard.addView(appMemTitle);
        rowAppJava = addKvRow(memCard, memRows, true);
        rowAppNative = addKvRow(memCard, memRows, false);
        perfContent.addView(memCard);

        // Disk / Storage Card
        LinearLayout diskCard = makeCardWithMargin();
        diskSectionTitle = makeSectionTitle();
        diskCard.addView(diskSectionTitle);

        LinearLayout dRow1 = makeHeadRow();
        dRow1.setPadding(0, dp(8), 0, dp(4));
        dataDiskLabel = makeLegendText();
        dRow1.addView(dataDiskLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        dataDiskValue = makeTinyStats();
        dRow1.addView(dataDiskValue);
        diskCard.addView(dRow1);
        dataDiskBar = new StackedBarView(this);
        diskCard.addView(dataDiskBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(9)));

        LinearLayout dRow2 = makeHeadRow();
        dRow2.setPadding(0, dp(10), 0, dp(4));
        sysDiskLabel = makeLegendText();
        dRow2.addView(sysDiskLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sysDiskValue = makeTinyStats();
        dRow2.addView(sysDiskValue);
        diskCard.addView(dRow2);
        sysDiskBar = new StackedBarView(this);
        diskCard.addView(sysDiskBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(9)));
        perfContent.addView(diskCard);

        // SoC & GPU Card
        LinearLayout socCard = makeCardWithMargin();
        socSectionTitle = makeSectionTitle();
        socCard.addView(socSectionTitle);
        socMainTitle = new TextView(this);
        socMainTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
        socMainTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        socMainTitle.setText("Loading...");
        LinearLayout.LayoutParams smLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        smLp.topMargin = dp(5);
        socCard.addView(socMainTitle, smLp);
        socSubBadge = new TextView(this);
        socSubBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        socSubBadge.setFontFeatureSettings("tnum");
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sbLp.topMargin = dp(2);
        sbLp.bottomMargin = dp(6);
        socCard.addView(socSubBadge, sbLp);

        rowSocRaw = addKvRow(socCard, socRows, true);
        rowSocVendor = addKvRow(socCard, socRows, true);
        rowSocArch = addKvRow(socCard, socRows, true);
        rowSocTopology = addKvRow(socCard, socRows, true);
        rowSocClockRange = addKvRow(socCard, socRows, true);
        rowSocPeak = addKvRow(socCard, socRows, true);
        rowSocOnline = addKvRow(socCard, socRows, true);
        rowSocBogo = addKvRow(socCard, socRows, true);
        rowSocGpu = addKvRow(socCard, socRows, false);

        cpuMethodNoteView = makeNoteBox();
        socCard.addView(cpuMethodNoteView, noteLp());
        perfContent.addView(socCard);

        return makeScrollPage(perfContent);
    }

    // --- Tab 1: Battery & mAh ---

    private View buildBatteryTab() {
        battContent = new LinearLayout(this);

        LinearLayout heroCard = makeCardWithMargin();
        heroCard.setGravity(Gravity.CENTER_HORIZONTAL);
        battGauge = new GaugeView(this);
        heroCard.addView(battGauge, new LinearLayout.LayoutParams(dp(168), dp(154)));
        battStatusPill = makeBadgePill();
        heroCard.addView(battStatusPill, pillMargins());
        battHeroPower = makeCenteredMeta(15f, true);
        battHeroSub = makeCenteredMeta(11.5f, false);
        heroCard.addView(battHeroPower);
        heroCard.addView(battHeroSub);
        battContent.addView(heroCard);

        // mAh Usage & Capacity card
        LinearLayout mahCard = makeCardWithMargin();
        LinearLayout mh = makeHeadRow();
        battMahSectionTitle = makeSectionTitle();
        mh.addView(battMahSectionTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        battResetBtn = makeSmallActionBtn(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (telemetry != null) telemetry.resetBatterySession();
                Toast.makeText(MainActivity.this, strings.sessionResetToast(), Toast.LENGTH_SHORT).show();
                startSamplingImmediate();
            }
        });
        mh.addView(battResetBtn);
        mahCard.addView(mh);

        // 2x2 highlight boxes
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.topMargin = dp(8);
            for (int c = 0; c < 2; c++) {
                int idx = r * 2 + c;
                LinearLayout box = new LinearLayout(this);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setPadding(dp(10), dp(9), dp(10), dp(9));
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (c == 0) bLp.rightMargin = dp(4);
                else bLp.leftMargin = dp(4);

                TextView lbl = new TextView(this);
                lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
                box.addView(lbl);
                TextView val = new TextView(this);
                val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
                val.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                val.setFontFeatureSettings("tnum");
                val.setText("--");
                box.addView(val);

                battStatBoxes[idx] = box;
                battStatLabels[idx] = lbl;
                battStatValues[idx] = val;
                row.addView(box, bLp);
            }
            mahCard.addView(row, rLp);
        }

        rowBattDesign = addKvRow(mahCard, battMahRows, true);
        rowBattFullCap = addKvRow(mahCard, battMahRows, true);
        rowBattHealthPct = addKvRow(mahCard, battMahRows, true);
        rowBattEnergy = addKvRow(mahCard, battMahRows, true);
        rowBattSessionInfo = addKvRow(mahCard, battMahRows, false);
        battSessionNote = makeNoteBox();
        mahCard.addView(battSessionNote, noteLp());
        battContent.addView(mahCard);

        // Live Current (mA) Sparkline
        LinearLayout histCard = makeCardWithMargin();
        LinearLayout hh = makeHeadRow();
        battHistTitle = makeSectionTitle();
        hh.addView(battHistTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        battHistStats = makeTinyStats();
        hh.addView(battHistStats);
        histCard.addView(hh);
        battCurrentSparkline = new SparklineView(this);
        battCurrentSparkline.setAutoScale(true, 300f);
        histCard.addView(battCurrentSparkline, graphLp(84));
        battContent.addView(histCard);

        // Electrical & Health Details
        LinearLayout detCard = makeCardWithMargin();
        battDetailsTitle = makeSectionTitle();
        detCard.addView(battDetailsTitle);
        rowBattCurrentNow = addKvRow(detCard, battDetailRows, true);
        rowBattCurrentAvg = addKvRow(detCard, battDetailRows, true);
        rowBattPower = addKvRow(detCard, battDetailRows, true);
        rowBattVoltage = addKvRow(detCard, battDetailRows, true);
        rowBattTemp = addKvRow(detCard, battDetailRows, true);
        rowBattStatus = addKvRow(detCard, battDetailRows, true);
        rowBattPlugged = addKvRow(detCard, battDetailRows, true);
        rowBattHealth = addKvRow(detCard, battDetailRows, true);
        rowBattCycles = addKvRow(detCard, battDetailRows, true);
        rowBattTech = addKvRow(detCard, battDetailRows, true);
        rowBattEta = addKvRow(detCard, battDetailRows, true);
        rowBattPowerSave = addKvRow(detCard, battDetailRows, false);
        battContent.addView(detCard);

        return makeScrollPage(battContent);
    }

    // --- Tab 2: Network ---

    private View buildNetworkTab() {
        netContent = new LinearLayout(this);

        LinearLayout heroCard = makeCardWithMargin();
        LinearLayout hh = makeHeadRow();
        netLiveTitle = makeSectionTitle();
        hh.addView(netLiveTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        netTransportPill = makeBadgePill();
        hh.addView(netTransportPill);
        netVpnPill = makeBadgePill();
        LinearLayout.LayoutParams vpnLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vpnLp.leftMargin = dp(4);
        netVpnPill.setVisibility(View.GONE);
        hh.addView(netVpnPill, vpnLp);
        netUnitBtn = makeSmallActionBtn(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                netAsBits = !netAsBits;
                prefs.edit().putBoolean(KEY_NET_BITS, netAsBits).apply();
                netUnitBtn.setText(netAsBits ? "Mbps" : "KB/s");
                if (lastSnapshot != null) renderNetwork(lastSnapshot.network, false);
            }
        });
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        uLp.leftMargin = dp(6);
        hh.addView(netUnitBtn, uLp);
        heroCard.addView(hh);

        LinearLayout speedRow = new LinearLayout(this);
        speedRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams srLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srLp.topMargin = dp(10);

        netDownBox = new LinearLayout(this);
        netDownBox.setOrientation(LinearLayout.VERTICAL);
        netDownBox.setPadding(dp(12), dp(11), dp(12), dp(11));
        LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dbLp.rightMargin = dp(5);
        netDownTitle = new TextView(this);
        netDownTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        netDownTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        netDownBox.addView(netDownTitle);
        netDownValue = new TextView(this);
        netDownValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f);
        netDownValue.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        netDownValue.setFontFeatureSettings("tnum");
        netDownValue.setText("--");
        netDownBox.addView(netDownValue);
        netDownMeta = makeTinyStats();
        netDownBox.addView(netDownMeta);

        netUpBox = new LinearLayout(this);
        netUpBox.setOrientation(LinearLayout.VERTICAL);
        netUpBox.setPadding(dp(12), dp(11), dp(12), dp(11));
        LinearLayout.LayoutParams ubLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ubLp.leftMargin = dp(5);
        netUpTitle = new TextView(this);
        netUpTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        netUpTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        netUpBox.addView(netUpTitle);
        netUpValue = new TextView(this);
        netUpValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f);
        netUpValue.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        netUpValue.setFontFeatureSettings("tnum");
        netUpValue.setText("--");
        netUpBox.addView(netUpValue);
        netUpMeta = makeTinyStats();
        netUpBox.addView(netUpMeta);

        speedRow.addView(netDownBox, dbLp);
        speedRow.addView(netUpBox, ubLp);
        heroCard.addView(speedRow, srLp);
        netContent.addView(heroCard);

        // Down & Up Sparklines
        LinearLayout dCard = makeCardWithMargin();
        LinearLayout dh = makeHeadRow();
        netDownGraphTitle = makeSectionTitle();
        dh.addView(netDownGraphTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        netDownGraphStats = makeTinyStats();
        dh.addView(netDownGraphStats);
        dCard.addView(dh);
        netDownSparkline = new SparklineView(this);
        netDownSparkline.setAutoScale(true, 16384f);
        dCard.addView(netDownSparkline, graphLp(76));
        netContent.addView(dCard);

        LinearLayout uCard = makeCardWithMargin();
        LinearLayout uh = makeHeadRow();
        netUpGraphTitle = makeSectionTitle();
        uh.addView(netUpGraphTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        netUpGraphStats = makeTinyStats();
        uh.addView(netUpGraphStats);
        uCard.addView(uh);
        netUpSparkline = new SparklineView(this);
        netUpSparkline.setAutoScale(true, 16384f);
        uCard.addView(netUpSparkline, graphLp(76));
        netContent.addView(uCard);

        // Data Usage Card
        LinearLayout usageCard = makeCardWithMargin();
        LinearLayout ush = makeHeadRow();
        netUsageTitle = makeSectionTitle();
        ush.addView(netUsageTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        netResetBtn = makeSmallActionBtn(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (telemetry != null) telemetry.resetNetworkSession();
                netDownSparkline.clear();
                netUpSparkline.clear();
                Toast.makeText(MainActivity.this, strings.sessionResetToast(), Toast.LENGTH_SHORT).show();
                startSamplingImmediate();
            }
        });
        ush.addView(netResetBtn);
        usageCard.addView(ush);

        rowNetSessRx = addKvRow(usageCard, netUsageRows, true);
        rowNetSessTx = addKvRow(usageCard, netUsageRows, true);
        rowNetBootTotal = addKvRow(usageCard, netUsageRows, true);
        rowNetMobile = addKvRow(usageCard, netUsageRows, true);
        rowNetWifiOther = addKvRow(usageCard, netUsageRows, true);
        rowNetPackets = addKvRow(usageCard, netUsageRows, true);
        rowNetOwnApp = addKvRow(usageCard, netUsageRows, false);
        netContent.addView(usageCard);

        // Connection Details Card
        LinearLayout linkCard = makeCardWithMargin();
        netLinkTitle = makeSectionTitle();
        linkCard.addView(netLinkTitle);
        rowNetStatus = addKvRow(linkCard, netLinkRows, true);
        rowNetMetered = addKvRow(linkCard, netLinkRows, true);
        rowNetLinkCap = addKvRow(linkCard, netLinkRows, true);
        rowNetWifiSpeed = addKvRow(linkCard, netLinkRows, true);
        rowNetWifiFreq = addKvRow(linkCard, netLinkRows, true);
        rowNetWifiStd = addKvRow(linkCard, netLinkRows, true);
        rowNetSignal = addKvRow(linkCard, netLinkRows, true);
        rowNetIface = addKvRow(linkCard, netLinkRows, true);
        rowNetIp = addKvRow(linkCard, netLinkRows, true);
        rowNetDns = addKvRow(linkCard, netLinkRows, true);
        rowNetMtu = addKvRow(linkCard, netLinkRows, false);
        netContent.addView(linkCard);

        return makeScrollPage(netContent);
    }

    // --- Tab 3: Apps / Processes ---

    private View buildAppsTab() {
        appsPage = new LinearLayout(this);
        appsPage.setOrientation(LinearLayout.VERTICAL);
        appsPage.setPadding(dp(14), dp(4), dp(14), dp(4));

        // This App live process card
        appsSelfCard = makeCard();
        appsSelfCard.setPadding(dp(12), dp(9), dp(12), dp(9));
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scLp.bottomMargin = dp(8);
        appsSelfTitle = makeSectionTitle();
        appsSelfCard.addView(appsSelfTitle);
        appsSelfLine1 = new TextView(this);
        appsSelfLine1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        appsSelfLine1.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        appsSelfLine1.setFontFeatureSettings("tnum");
        appsSelfCard.addView(appsSelfLine1);
        appsSelfLine2 = new TextView(this);
        appsSelfLine2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        appsSelfLine2.setFontFeatureSettings("tnum");
        appsSelfCard.addView(appsSelfLine2);
        appsPage.addView(appsSelfCard, scLp);

        // Optional Usage Access Banner
        appsBannerCard = makeCard();
        appsBannerCard.setPadding(dp(12), dp(9), dp(12), dp(9));
        LinearLayout.LayoutParams bcLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bcLp.bottomMargin = dp(8);
        appsBannerTitle = new TextView(this);
        appsBannerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        appsBannerTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        appsBannerCard.addView(appsBannerTitle);
        appsBannerBody = new TextView(this);
        appsBannerBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        appsBannerBody.setLineSpacing(dp(1.5f), 1f);
        appsBannerCard.addView(appsBannerBody);
        appsGrantBtn = makeSmallActionBtn(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent i = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
                    startActivity(i);
                } catch (Throwable t) {
                    Toast.makeText(MainActivity.this, "Open Settings → Usage access", Toast.LENGTH_SHORT).show();
                }
            }
        });
        LinearLayout.LayoutParams gbLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gbLp.topMargin = dp(6);
        appsBannerCard.addView(appsGrantBtn, gbLp);
        appsPage.addView(appsBannerCard, bcLp);

        appsUsageStatusPill = makeBadgePill();
        LinearLayout.LayoutParams uspLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        uspLp.bottomMargin = dp(6);
        appsPage.addView(appsUsageStatusPill, uspLp);

        // Search + Refresh row
        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams srLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srLp.bottomMargin = dp(6);

        appsSearchBox = new EditText(this);
        appsSearchBox.setSingleLine(true);
        appsSearchBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        appsSearchBox.setPadding(dp(12), dp(8), dp(12), dp(8));
        appsSearchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                appQuery = s == null ? "" : s.toString().trim().toLowerCase(Locale.US);
                refreshFilteredApps();
            }
        });
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sbLp.rightMargin = dp(6);
        searchRow.addView(appsSearchBox, sbLp);

        appsRefreshBtn = makeSmallActionBtn(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                usageAccessGranted = telemetry.getAppsMonitor().hasUsageAccess();
                updateAppsPermissionUi();
                loadAppsAsync();
            }
        });
        searchRow.addView(appsRefreshBtn);
        appsPage.addView(searchRow, srLp);

        // Filter & Sort chips
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        csLp.bottomMargin = dp(4);
        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setGravity(Gravity.CENTER_VERTICAL);

        for (int i = 0; i < 3; i++) {
            final int fIdx = i;
            TextView c = makeChipView(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    appFilter = fIdx;
                    styleAppChips();
                    refreshFilteredApps();
                }
            });
            filterChips[i] = c;
            chipRow.addView(c);
        }
        View sep = new View(this);
        LinearLayout.LayoutParams sepLp = new LinearLayout.LayoutParams(dp(1), dp(18));
        sepLp.leftMargin = dp(4);
        sepLp.rightMargin = dp(8);
        sep.setTag("chip_sep");
        chipRow.addView(sep, sepLp);

        for (int i = 0; i < 4; i++) {
            final int sIdx = i;
            TextView c = makeChipView(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    appSort = sIdx;
                    styleAppChips();
                    refreshFilteredApps();
                }
            });
            sortChips[i] = c;
            chipRow.addView(c);
        }
        chipScroll.addView(chipRow);
        appsPage.addView(chipScroll, csLp);

        appsStatusText = makeTinyStats();
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.bottomMargin = dp(4);
        appsPage.addView(appsStatusText, stLp);

        appsListView = new ListView(this);
        appsListView.setDivider(null);
        appsListView.setDividerHeight(0);
        appsListView.setVerticalScrollBarEnabled(false);
        appsAdapter = new AppsListAdapter(this, palette, strings);
        appsListView.setAdapter(appsAdapter);
        appsListView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Object obj = appsAdapter.getItem(position);
                if (obj instanceof AppEntry) {
                    appsAdapter.toggleExpanded(((AppEntry) obj).packageName);
                }
            }
        });
        appsPage.addView(appsListView, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        appsLimitNote = new TextView(this);
        appsLimitNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        appsLimitNote.setPadding(dp(4), dp(4), dp(4), dp(4));
        appsPage.addView(appsLimitNote);

        return appsPage;
    }

    // --- Tab 4: Device ---

    private View buildDeviceTab() {
        devContent = new LinearLayout(this);

        LinearLayout deviceCard = makeCardWithMargin();
        deviceSectionTitle = makeSectionTitle();
        deviceCard.addView(deviceSectionTitle);
        rowDevThermalStatus = addKvRow(deviceCard, deviceRows, true);
        rowDevThermalHeadroom = addKvRow(deviceCard, deviceRows, true);
        rowDevCpuSensor = addKvRow(deviceCard, deviceRows, true);
        rowDevBattTemp = addKvRow(deviceCard, deviceRows, true);
        rowDevBattLevel = addKvRow(deviceCard, deviceRows, true);
        rowDevModel = addKvRow(deviceCard, deviceRows, true);
        rowDevAndroid = addKvRow(deviceCard, deviceRows, true);
        rowDevSecPatch = addKvRow(deviceCard, deviceRows, true);
        rowDevKernel = addKvRow(deviceCard, deviceRows, true);
        rowDevDisplay = addKvRow(deviceCard, deviceRows, true);
        rowDevUptime = addKvRow(deviceCard, deviceRows, false);
        devContent.addView(deviceCard);

        LinearLayout storageCard = makeCardWithMargin();
        devDiskTitle = makeSectionTitle();
        storageCard.addView(devDiskTitle);
        rowDevDataStorage = addKvRow(storageCard, devDiskRows, true);
        rowDevSysStorage = addKvRow(storageCard, devDiskRows, false);
        devContent.addView(storageCard);

        copyReportBtn = new TextView(this);
        copyReportBtn.setGravity(Gravity.CENTER);
        copyReportBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        copyReportBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        copyReportBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.bottomMargin = dp(10);
        copyReportBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copySpecsToClipboard();
            }
        });
        devContent.addView(copyReportBtn, btnLp);

        devPermNote = makeNoteBox();
        devContent.addView(devPermNote, noteLp());

        footerOfflineNote = new TextView(this);
        footerOfflineNote.setGravity(Gravity.CENTER);
        footerOfflineNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fLp.topMargin = dp(10);
        devContent.addView(footerOfflineNote, fLp);

        return makeScrollPage(devContent);
    }

    // --- Apps loading ---

    private void loadAppsAsync() {
        if (appsLoading || workerHandler == null) return;
        appsLoading = true;
        if (appsStatusText != null) appsStatusText.setText(strings.appsLoading());
        final boolean granted = usageAccessGranted;
        workerHandler.post(new Runnable() {
            @Override
            public void run() {
                final List<AppEntry> loaded = new ArrayList<AppEntry>();
                try {
                    loaded.addAll(telemetry.getAppsMonitor().loadApps(granted));
                } catch (Throwable ignored) {
                }
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        appsLoading = false;
                        appsLoadedOnce = true;
                        allLoadedApps.clear();
                        allLoadedApps.addAll(loaded);
                        refreshFilteredApps();
                    }
                });
            }
        });
    }

    private void refreshFilteredApps() {
        if (appsAdapter == null) return;
        List<AppEntry> filtered = new ArrayList<AppEntry>();
        for (AppEntry e : allLoadedApps) {
            if (appFilter == 1 && e.systemApp) continue;
            if (appFilter == 2 && !e.systemApp) continue;
            if (!appQuery.isEmpty()) {
                boolean matchName = e.label.toLowerCase(Locale.US).contains(appQuery);
                boolean matchPkg = e.packageName.toLowerCase(Locale.US).contains(appQuery);
                if (!matchName && !matchPkg) continue;
            }
            filtered.add(e);
        }

        final int sortMode = appSort;
        Collections.sort(filtered, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                if (sortMode == 1) {
                    long sa = a.totalStorageBytes >= 0 ? a.totalStorageBytes : a.apkSizeBytes;
                    long sb = b.totalStorageBytes >= 0 ? b.totalStorageBytes : b.apkSizeBytes;
                    return Long.compare(sb, sa);
                } else if (sortMode == 2) {
                    return Long.compare(b.foregroundTime24hMs, a.foregroundTime24hMs);
                } else if (sortMode == 3) {
                    return Long.compare(b.netBytes24h, a.netBytes24h);
                }
                return a.label.compareToIgnoreCase(b.label);
            }
        });

        appsAdapter.setData(filtered, usageAccessGranted);
        if (appsStatusText != null) {
            appsStatusText.setText(filtered.isEmpty()
                ? (appsLoading ? strings.appsLoading() : strings.appsEmpty())
                : (filtered.size() + " / " + allLoadedApps.size() + " apps"));
        }
    }

    // --- Styling & Language ---

    private void applyThemeAndStrings() {
        rootContainer.setBackgroundColor(palette.bg);
        for (LinearLayout card : allCards) {
            card.setBackground(roundRect(palette.surface, dp(16), palette.border, dp(1)));
        }

        appTitleView.setText(strings.appTitle());
        appTitleView.setTextColor(palette.textPrimary);
        appSubtitleView.setText(strings.subtitle());
        appSubtitleView.setTextColor(palette.textSecondary);

        View livePill = rootContainer.findViewWithTag("live_pill");
        if (livePill != null) {
            livePill.setBackground(roundRect(palette.badgeBg, dp(10), palette.border, dp(1)));
        }
        updateLiveStatusBadge();
        styleHeaderBtn(pauseBtn);
        styleHeaderBtn(rateBtn);
        styleHeaderBtn(langBtn);
        styleHeaderBtn(themeBtn);
        updateRateBtnText();
        langBtn.setText(strings.langToggle());
        themeBtn.setText(darkMode ? "\u2600" : "\u263E");

        styleBottomNav();

        // Perf summary tiles
        String[] stLabels = { strings.tileCpu(), strings.tileMemory(), strings.tileNetwork(), strings.tileBattery() };
        int[] stColors = { palette.cpuAccent, palette.ramAccent, palette.netDownAccent, palette.batteryAccent };
        for (int i = 0; i < 4; i++) {
            sumTiles[i].setBackground(roundRect(palette.surface, dp(14), palette.border, dp(1)));
            sumTileTitles[i].setText(stLabels[i].toUpperCase(Locale.US));
            sumTileTitles[i].setTextColor(stColors[i]);
            sumTileValues[i].setTextColor(palette.textPrimary);
            sumTileSubs[i].setTextColor(palette.textMuted);
        }

        cpuGauge.setStyle(palette, strings.cpuTitle(), palette.cpuAccent);
        ramGauge.setStyle(palette, strings.ramTitle(), palette.ramAccent);
        cpuHeroMeta1.setTextColor(palette.textPrimary);
        cpuHeroMeta2.setTextColor(palette.textSecondary);
        ramHeroMeta1.setTextColor(palette.textPrimary);
        ramHeroMeta2.setTextColor(palette.textSecondary);
        ramTagPill.setTextColor(palette.ramAccent);
        ramTagPill.setBackground(roundRect(palette.ramSoft, dp(10), 0, 0));

        cpuHistTitle.setText(strings.cpuHistoryTitle());
        cpuHistTitle.setTextColor(palette.cpuAccent);
        cpuHistStats.setTextColor(palette.textSecondary);
        cpuSparkline.setStyle(palette, palette.cpuAccent);
        ramHistTitle.setText(strings.ramHistoryTitle());
        ramHistTitle.setTextColor(palette.ramAccent);
        ramHistStats.setTextColor(palette.textSecondary);
        ramSparkline.setStyle(palette, palette.ramAccent);

        taskStatsTitle.setText(strings.taskStatsSection());
        taskStatsTitle.setTextColor(palette.cpuAccent);
        rowTaskCores.keyView.setText(strings.labelCoresOnline());
        rowTaskPeak.keyView.setText(strings.labelPeakClock());
        rowTaskApps.keyView.setText(strings.labelProcessesApps());
        rowTaskThreads.keyView.setText(strings.labelOwnThreads());
        rowTaskFds.keyView.setText(strings.labelOwnFds());
        rowTaskDisplay.keyView.setText(strings.labelDisplayInfo());
        rowTaskUptime.keyView.setText(strings.labelUptime());
        styleKvRows(taskRows);

        coresSectionTitle.setText(strings.perCoreSection());
        coresSectionTitle.setTextColor(palette.cpuAccent);
        coresHintView.setText(strings.perCoreHint());
        coresHintView.setTextColor(palette.textMuted);
        styleCoreTiles();

        memSectionTitle.setText(strings.memorySection());
        memSectionTitle.setTextColor(palette.ramAccent);
        legendUsedDot.setBackground(roundRect(palette.ramAccent, dp(4), 0, 0));
        legendCacheDot.setBackground(roundRect(palette.cacheAccent, dp(4), 0, 0));
        legendFreeDot.setBackground(roundRect(palette.trackBg, dp(4), palette.border, dp(1)));
        legendUsedText.setText(strings.legendUsed());
        legendCacheText.setText(strings.legendCache());
        legendFreeText.setText(strings.legendFree());
        legendUsedText.setTextColor(palette.textSecondary);
        legendCacheText.setTextColor(palette.textSecondary);
        legendFreeText.setTextColor(palette.textSecondary);
        rowMemUsable.keyView.setText(strings.labelTotalPhysical());
        rowMemTier.keyView.setText(strings.labelMarketTier());
        rowMemAvail.keyView.setText(strings.labelAvailable());
        rowMemUsedActive.keyView.setText(strings.labelActiveUsed());
        rowMemFree.keyView.setText(strings.labelMemFree());
        rowMemCache.keyView.setText(strings.labelCachedBuffers());
        rowMemSlab.keyView.setText(strings.labelReclaimable());
        rowMemThreshold.keyView.setText(strings.labelLowMemThreshold());
        rowMemStatus.keyView.setText(strings.labelMemStatus());
        memDivider.setBackgroundColor(palette.border);
        zramHeaderTitle.setText(strings.labelZramSwap());
        zramHeaderTitle.setTextColor(palette.textPrimary);
        zramHeaderValue.setTextColor(palette.swapAccent);
        zramNoteView.setText(strings.zramNote());
        zramNoteView.setTextColor(palette.textMuted);
        appMemDivider.setBackgroundColor(palette.border);
        appMemTitle.setText(strings.labelThisApp());
        appMemTitle.setTextColor(palette.textSecondary);
        rowAppJava.keyView.setText(strings.labelJavaHeap());
        rowAppNative.keyView.setText(strings.labelNativeHeap());
        styleKvRows(memRows);

        diskSectionTitle.setText(strings.diskSection());
        diskSectionTitle.setTextColor(palette.amber);
        dataDiskLabel.setText(strings.labelStorage());
        dataDiskLabel.setTextColor(palette.textPrimary);
        dataDiskValue.setTextColor(palette.textSecondary);
        sysDiskLabel.setText(strings.labelSystemPart());
        sysDiskLabel.setTextColor(palette.textPrimary);
        sysDiskValue.setTextColor(palette.textSecondary);

        socSectionTitle.setText(strings.processorSection());
        socSectionTitle.setTextColor(palette.cpuAccent);
        socMainTitle.setTextColor(palette.textPrimary);
        socSubBadge.setTextColor(palette.textSecondary);
        rowSocRaw.keyView.setText(strings.labelRawChip());
        rowSocVendor.keyView.setText(strings.labelVendor());
        rowSocArch.keyView.setText(strings.labelArch());
        rowSocTopology.keyView.setText(strings.labelTopology());
        rowSocClockRange.keyView.setText(strings.labelClockRange());
        rowSocPeak.keyView.setText(strings.labelPeakClock());
        rowSocOnline.keyView.setText(strings.labelCoresOnline());
        rowSocBogo.keyView.setText(strings.labelBogoMips());
        rowSocGpu.keyView.setText(strings.labelGpu());
        styleKvRows(socRows);
        cpuMethodNoteView.setText(strings.cpuMethodNote());
        styleNoteBox(cpuMethodNoteView);

        // Battery tab
        battGauge.setStyle(palette, strings.battTitle(), palette.batteryAccent);
        battHeroPower.setTextColor(palette.textPrimary);
        battHeroSub.setTextColor(palette.textSecondary);
        battMahSectionTitle.setText(strings.battMahSection());
        battMahSectionTitle.setTextColor(palette.batteryAccent);
        battResetBtn.setText(strings.resetAction());
        styleSmallActionBtn(battResetBtn, palette.batteryAccent, palette.batterySoft);
        String[] bLabels = {
            strings.labelMahRemaining(), strings.labelMahUsedFull(),
            strings.labelMahSessionUsed(), strings.labelMahSessionCharged()
        };
        for (int i = 0; i < 4; i++) {
            battStatBoxes[i].setBackground(roundRect(palette.surfaceAlt, dp(12), palette.border, dp(1)));
            battStatLabels[i].setText(bLabels[i]);
            battStatLabels[i].setTextColor(palette.textSecondary);
            battStatValues[i].setTextColor(i == 2 ? palette.coral : (i == 3 ? palette.ramAccent : palette.textPrimary));
        }
        rowBattDesign.keyView.setText(strings.labelDesignCap());
        rowBattFullCap.keyView.setText(strings.labelFullCap());
        rowBattHealthPct.keyView.setText(strings.labelBattHealthPct());
        rowBattEnergy.keyView.setText(strings.labelBattEnergy());
        rowBattSessionInfo.keyView.setText(strings.tabBattery() + " Session");
        styleKvRows(battMahRows);
        battSessionNote.setText(strings.battSessionNote());
        styleNoteBox(battSessionNote);
        battHistTitle.setText(strings.battCurrentHistTitle());
        battHistTitle.setTextColor(palette.batteryAccent);
        battHistStats.setTextColor(palette.textSecondary);
        battCurrentSparkline.setStyle(palette, palette.batteryAccent);
        battDetailsTitle.setText(strings.battDetailsSection());
        battDetailsTitle.setTextColor(palette.batteryAccent);
        rowBattCurrentNow.keyView.setText(strings.labelBattCurrentNow());
        rowBattCurrentAvg.keyView.setText(strings.labelBattCurrentAvg());
        rowBattPower.keyView.setText(strings.labelBattPower());
        rowBattVoltage.keyView.setText(strings.labelBattVoltage());
        rowBattTemp.keyView.setText(strings.labelBatteryTemp());
        rowBattStatus.keyView.setText(strings.labelBattStatus());
        rowBattPlugged.keyView.setText(strings.labelBattPlugged());
        rowBattHealth.keyView.setText(strings.labelBattHealth());
        rowBattCycles.keyView.setText(strings.labelBattCycles());
        rowBattTech.keyView.setText(strings.labelBattTech());
        rowBattEta.keyView.setText(strings.labelBattEtaEmpty());
        rowBattPowerSave.keyView.setText(strings.labelPowerSave());
        styleKvRows(battDetailRows);

        // Network tab
        netLiveTitle.setText(strings.netLiveSection());
        netLiveTitle.setTextColor(palette.netDownAccent);
        netUnitBtn.setText(netAsBits ? "Mbps" : "KB/s");
        styleSmallActionBtn(netUnitBtn, palette.netDownAccent, palette.netDownSoft);
        netVpnPill.setText(strings.netVpnBadge());
        netVpnPill.setTextColor(palette.amber);
        netVpnPill.setBackground(roundRect((palette.amber & 0x00FFFFFF) | 0x26000000, dp(8), 0, 0));
        netDownBox.setBackground(roundRect(palette.netDownSoft, dp(14), palette.border, dp(1)));
        netDownTitle.setText("↓ " + strings.netDownLabel());
        netDownTitle.setTextColor(palette.netDownAccent);
        netDownValue.setTextColor(palette.textPrimary);
        netDownMeta.setTextColor(palette.textSecondary);
        netUpBox.setBackground(roundRect(palette.netUpSoft, dp(14), palette.border, dp(1)));
        netUpTitle.setText("↑ " + strings.netUpLabel());
        netUpTitle.setTextColor(palette.netUpAccent);
        netUpValue.setTextColor(palette.textPrimary);
        netUpMeta.setTextColor(palette.textSecondary);
        netDownGraphTitle.setText(strings.netDownGraph());
        netDownGraphTitle.setTextColor(palette.netDownAccent);
        netDownGraphStats.setTextColor(palette.textSecondary);
        netDownSparkline.setStyle(palette, palette.netDownAccent);
        netUpGraphTitle.setText(strings.netUpGraph());
        netUpGraphTitle.setTextColor(palette.netUpAccent);
        netUpGraphStats.setTextColor(palette.textSecondary);
        netUpSparkline.setStyle(palette, palette.netUpAccent);
        netUsageTitle.setText(strings.netUsageSection());
        netUsageTitle.setTextColor(palette.netDownAccent);
        netResetBtn.setText(strings.resetAction());
        styleSmallActionBtn(netResetBtn, palette.netDownAccent, palette.netDownSoft);
        rowNetSessRx.keyView.setText(strings.labelNetSessionRx());
        rowNetSessTx.keyView.setText(strings.labelNetSessionTx());
        rowNetBootTotal.keyView.setText(strings.labelNetBootTotal());
        rowNetMobile.keyView.setText(strings.labelNetMobile());
        rowNetWifiOther.keyView.setText(strings.labelNetWifiOther());
        rowNetPackets.keyView.setText(strings.labelNetPackets());
        rowNetOwnApp.keyView.setText(strings.labelNetOwnApp());
        styleKvRows(netUsageRows);
        netLinkTitle.setText(strings.netLinkSection());
        netLinkTitle.setTextColor(palette.netUpAccent);
        rowNetStatus.keyView.setText(strings.labelNetStatus());
        rowNetMetered.keyView.setText(strings.labelNetMetered());
        rowNetLinkCap.keyView.setText(strings.labelNetLinkCap());
        rowNetWifiSpeed.keyView.setText(strings.labelNetWifiSpeed());
        rowNetWifiFreq.keyView.setText(strings.labelNetWifiFreq());
        rowNetWifiStd.keyView.setText(strings.labelNetWifiStd());
        rowNetSignal.keyView.setText(strings.labelNetSignal());
        rowNetIface.keyView.setText(strings.labelNetIface());
        rowNetIp.keyView.setText(strings.labelNetIp());
        rowNetDns.keyView.setText(strings.labelNetDns());
        rowNetMtu.keyView.setText(strings.labelNetMtu());
        styleKvRows(netLinkRows);

        // Apps tab
        appsSelfTitle.setText(strings.appsSelfTitle());
        appsSelfTitle.setTextColor(palette.ramAccent);
        appsSelfLine1.setTextColor(palette.textPrimary);
        appsSelfLine2.setTextColor(palette.textSecondary);
        appsBannerTitle.setText(strings.appsUsageBannerTitle());
        appsBannerTitle.setTextColor(palette.amber);
        appsBannerBody.setText(strings.appsUsageBannerBody());
        appsBannerBody.setTextColor(palette.textSecondary);
        appsGrantBtn.setText(strings.appsGrantBtn());
        styleSmallActionBtn(appsGrantBtn, palette.amber, (palette.amber & 0x00FFFFFF) | 0x26000000);
        appsUsageStatusPill.setText(strings.appsUsageEnabled());
        appsUsageStatusPill.setTextColor(palette.ramAccent);
        appsUsageStatusPill.setBackground(roundRect(palette.ramSoft, dp(10), 0, 0));
        updateAppsPermissionUi();

        appsSearchBox.setHint(strings.appsSearchHint());
        appsSearchBox.setTextColor(palette.textPrimary);
        appsSearchBox.setHintTextColor(palette.textMuted);
        appsSearchBox.setBackground(roundRect(palette.surface, dp(12), palette.border, dp(1)));
        appsRefreshBtn.setText(strings.refreshAction());
        styleSmallActionBtn(appsRefreshBtn, palette.cpuAccent, palette.cpuSoft);
        appsStatusText.setTextColor(palette.textMuted);
        appsLimitNote.setText(strings.appsLimitNote());
        appsLimitNote.setTextColor(palette.textMuted);
        View sep = appsPage.findViewWithTag("chip_sep");
        if (sep != null) sep.setBackgroundColor(palette.border);
        styleAppChips();
        if (appsAdapter != null) appsAdapter.updateThemeAndStrings(palette, strings);

        // Device tab
        deviceSectionTitle.setText(strings.deviceSection());
        deviceSectionTitle.setTextColor(palette.amber);
        rowDevThermalStatus.keyView.setText(strings.labelThermalStatus());
        rowDevThermalHeadroom.keyView.setText(strings.labelThermalHeadroom());
        rowDevCpuSensor.keyView.setText(strings.labelCpuZoneTemp());
        rowDevBattTemp.keyView.setText(strings.labelBatteryTemp());
        rowDevBattLevel.keyView.setText(strings.labelBatteryLevel());
        rowDevModel.keyView.setText(strings.labelDeviceModel());
        rowDevAndroid.keyView.setText(strings.labelAndroidVer());
        rowDevSecPatch.keyView.setText(strings.labelSecPatch());
        rowDevKernel.keyView.setText(strings.labelKernel());
        rowDevDisplay.keyView.setText(strings.labelDisplayInfo());
        rowDevUptime.keyView.setText(strings.labelUptime());
        styleKvRows(deviceRows);
        devDiskTitle.setText(strings.diskSection());
        devDiskTitle.setTextColor(palette.amber);
        rowDevDataStorage.keyView.setText(strings.labelStorage());
        rowDevSysStorage.keyView.setText(strings.labelSystemPart());
        styleKvRows(devDiskRows);
        copyReportBtn.setText(strings.copyReport());
        copyReportBtn.setTextColor(palette.cpuAccent);
        copyReportBtn.setBackground(roundRect(palette.cpuSoft, dp(12), palette.cpuAccent, dp(1)));
        devPermNote.setText(strings.permissionsSummary());
        styleNoteBox(devPermNote);
        footerOfflineNote.setText(strings.offlineBadge());
        footerOfflineNote.setTextColor(palette.textMuted);
    }

    private void updateAppsPermissionUi() {
        if (appsBannerCard == null || appsUsageStatusPill == null) return;
        appsBannerCard.setVisibility(usageAccessGranted ? View.GONE : View.VISIBLE);
        appsUsageStatusPill.setVisibility(usageAccessGranted ? View.VISIBLE : View.GONE);
    }

    private void styleAppChips() {
        String[] fLbls = { strings.filterAll(), strings.filterUser(), strings.filterSystem() };
        for (int i = 0; i < 3; i++) {
            boolean active = (appFilter == i);
            filterChips[i].setText(fLbls[i]);
            filterChips[i].setBackground(roundRect(
                active ? palette.chipActiveBg : palette.surface, dp(12),
                active ? 0 : palette.border, active ? 0 : dp(1)));
            filterChips[i].setTextColor(active ? palette.chipActiveText : palette.textSecondary);
        }
        String[] sLbls = { strings.sortName(), strings.sortSize(), strings.sortUsage(), strings.sortData() };
        for (int i = 0; i < 4; i++) {
            boolean active = (appSort == i);
            sortChips[i].setText(sLbls[i]);
            sortChips[i].setBackground(roundRect(
                active ? palette.ramSoft : palette.surface, dp(12),
                active ? palette.ramAccent : palette.border, dp(1)));
            sortChips[i].setTextColor(active ? palette.ramAccent : palette.textSecondary);
        }
    }

    private void updateLiveStatusBadge() {
        if (paused) {
            liveDotView.setBackground(roundRect(palette.amber, dp(4), 0, 0));
            liveBadgeText.setText(strings.paused());
            liveBadgeText.setTextColor(palette.amber);
            pauseBtn.setText("\u25B6");
        } else {
            liveDotView.setBackground(roundRect(palette.ramAccent, dp(4), 0, 0));
            liveBadgeText.setText(strings.live());
            liveBadgeText.setTextColor(palette.ramAccent);
            pauseBtn.setText("\u275A\u275A");
        }
    }

    private void updateRateBtnText() {
        long ms = INTERVAL_OPTIONS[intervalIndex];
        rateBtn.setText((ms == 500L) ? "0.5s" : (ms == 2000L ? "2s" : "1s"));
    }

    // --- Render ---

    private void renderSnapshot(TelemetrySnapshot snap, boolean recordHistory) {
        lastSnapshot = snap;
        renderPerf(snap, recordHistory);
        renderBattery(snap.battery, recordHistory);
        renderNetwork(snap.network, recordHistory);
        renderSelfProcess(snap.selfProcess);
        renderDevice(snap);
    }

    private void renderPerf(TelemetrySnapshot snap, boolean recordHistory) {
        StaticCpuSpec spec = snap.staticCpu;
        CpuSnapshot cpu = snap.cpu;
        RamSnapshot ram = snap.ram;
        BatterySnapshot b = snap.battery;
        NetworkSnapshot net = snap.network;
        ProcessSelfSnapshot self = snap.selfProcess;
        DeviceSnapshot dev = snap.device;

        // 2x2 Task Manager Summary Tiles
        sumTileValues[0].setText(String.format(Locale.US, "%.0f%%", cpu.usagePercent));
        sumTileSubs[0].setText(cpu.peakCurFreqKHz > 0 ? SystemTelemetry.formatFreq(cpu.peakCurFreqKHz) : strings.coresSuffix(cpu.totalCores));
        sumTileValues[1].setText(String.format(Locale.US, "%.0f%%", ram.usedPercent));
        sumTileSubs[1].setText(SystemTelemetry.formatShortGb(ram.usedBytes) + " / " + SystemTelemetry.formatShortGb(ram.totalBytes));
        sumTileValues[2].setText("↓ " + NetworkMonitor.formatSpeed(net.downBps, netAsBits));
        sumTileSubs[2].setText("↑ " + NetworkMonitor.formatSpeed(net.upBps, netAsBits) + " · " + net.transportType);
        sumTileValues[3].setText(b.levelPercent >= 0 ? (b.levelPercent + "%") : "--");
        String bSub = !Float.isNaN(b.currentNowMa)
            ? String.format(Locale.US, "%+.0f mA", b.currentNowMa)
            : (b.remainingMah >= 0 ? SystemTelemetry.formatMah(b.remainingMah) : (b.charging ? strings.battStatusCharging() : ""));
        if (!Float.isNaN(b.powerWatts)) bSub += String.format(Locale.US, " · %.1fW", b.powerWatts);
        sumTileSubs[3].setText(bSub);

        // Hero Gauges
        cpuGauge.setPercent(cpu.usagePercent, recordHistory);
        ramGauge.setPercent(ram.usedPercent, recordHistory);
        String srcText;
        int srcColor, srcBg;
        if (cpu.source == CpuSource.PROC_STAT) {
            srcText = strings.cpuSourceProcStat();
            srcColor = palette.ramAccent;
            srcBg = palette.ramSoft;
        } else if (cpu.source == CpuSource.FREQ_SCALING) {
            srcText = strings.cpuSourceFreqEst();
            srcColor = palette.cpuAccent;
            srcBg = palette.cpuSoft;
        } else {
            srcText = strings.cpuSourceAppOnly();
            srcColor = palette.amber;
            srcBg = (palette.amber & 0x00FFFFFF) | 0x22000000;
        }
        cpuSourcePill.setText(srcText);
        cpuSourcePill.setTextColor(srcColor);
        cpuSourcePill.setBackground(roundRect(srcBg, dp(10), 0, 0));

        cpuHeroMeta1.setText(cpu.peakCurFreqKHz > 0 ? SystemTelemetry.formatFreq(cpu.peakCurFreqKHz) : strings.coresSuffix(cpu.totalCores));
        cpuHeroMeta2.setText(cpu.onlineCores + "/" + cpu.totalCores + " " + (useMalayalam ? "ഓൺലൈൻ" : "online")
            + (cpu.avgCurFreqKHz > 0 ? " · avg " + SystemTelemetry.formatFreq(cpu.avgCurFreqKHz) : ""));
        ramHeroMeta1.setText(strings.usedOfTotal(SystemTelemetry.formatShortGb(ram.usedBytes), SystemTelemetry.formatShortGb(ram.totalBytes)));
        ramHeroMeta2.setText(strings.freeLabel(SystemTelemetry.formatShortGb(ram.availBytes)));

        // Sparklines
        if (recordHistory) {
            cpuSparkline.push(cpu.usagePercent);
            ramSparkline.push(ram.usedPercent);
        }
        cpuHistStats.setText(String.format(Locale.US, "%s %.0f%% · %s %.0f%% · %s %.0f%%",
            strings.statMin(), cpuSparkline.getMin(), strings.statAvg(), cpuSparkline.getAvg(), strings.statPeak(), cpuSparkline.getMax()));
        ramHistStats.setText(String.format(Locale.US, "%s %.0f%% · %s %.0f%% · %s %.0f%%",
            strings.statMin(), ramSparkline.getMin(), strings.statAvg(), ramSparkline.getAvg(), strings.statPeak(), ramSparkline.getMax()));

        // System Overview (Task Manager)
        setRow(rowTaskCores, cpu.onlineCores + " / " + cpu.totalCores);
        setRow(rowTaskPeak, cpu.peakCurFreqKHz > 0 ? SystemTelemetry.formatFreq(cpu.peakCurFreqKHz) : strings.labelUnknown());
        setRowOptional(rowTaskApps, dev.installedLauncherCount > 0 ? String.valueOf(dev.installedLauncherCount) : "");
        setRow(rowTaskThreads, String.valueOf(self.threadCount));
        setRowOptional(rowTaskFds, self.openFdCount >= 0 ? String.valueOf(self.openFdCount) : "");
        String disp = dev.displayRes;
        if (dev.displayRefreshHz > 1f) disp += String.format(Locale.US, " @ %.0f Hz", dev.displayRefreshHz);
        setRowOptional(rowTaskDisplay, disp);
        setRow(rowTaskUptime, SystemTelemetry.formatUptime(dev.uptimeMs));

        // Per-core tiles
        ensureCoreTiles(cpu.cores.size());
        for (int i = 0; i < cpu.cores.size(); i++) {
            CoreInfo c = cpu.cores.get(i);
            CoreTile t = coreTiles.get(i);
            t.titleView.setText(strings.coreLabel(c.index));
            int roleColor = palette.textSecondary;
            String roleText = c.role;
            if ("PRIME".equals(c.role)) { roleText = strings.rolePrime(); roleColor = palette.coral; }
            else if ("BIG".equals(c.role)) { roleText = strings.roleBig(); roleColor = palette.cpuAccent; }
            else if ("LITTLE".equals(c.role)) { roleText = strings.roleLittle(); roleColor = palette.ramAccent; }
            t.rolePill.setText(roleText);
            t.rolePill.setTextColor(roleColor);
            t.rolePill.setBackground(roundRect((roleColor & 0x00FFFFFF) | 0x22000000, dp(6), 0, 0));
            String archLabel = c.coreArchName.isEmpty()
                ? (c.maxFreqKHz > 0 ? "Max " + SystemTelemetry.formatFreq(c.maxFreqKHz) : "CPU Core")
                : c.coreArchName + (c.maxFreqKHz > 0 ? " · " + SystemTelemetry.formatFreq(c.maxFreqKHz) : "");
            t.archView.setText(archLabel);
            if (!c.online) {
                t.freqView.setText(strings.coreOffline());
                t.freqView.setTextColor(palette.textMuted);
                t.pctView.setText("0%");
                t.barView.setProgress(0f, palette.textMuted, palette.trackBg);
            } else if (c.curFreqKHz <= 0) {
                t.freqView.setText(strings.coreNoFreq());
                t.freqView.setTextColor(palette.textMuted);
                t.pctView.setText(String.format(Locale.US, "%.0f%%", c.loadPercent));
                t.barView.setProgress(c.loadPercent / 100f, palette.usageColor(c.loadPercent, palette.cpuAccent), palette.trackBg);
            } else {
                t.freqView.setText(SystemTelemetry.formatFreq(c.curFreqKHz));
                t.freqView.setTextColor(palette.textPrimary);
                t.pctView.setText(String.format(Locale.US, "%.0f%%", c.loadPercent));
                t.barView.setProgress(c.loadPercent / 100f, palette.usageColor(c.loadPercent, palette.cpuAccent), palette.trackBg);
            }
        }

        // Memory
        long total = Math.max(1L, ram.totalBytes);
        long cacheTotal = (ram.cachedBytes > 0 ? ram.cachedBytes : 0L) + (ram.buffersBytes > 0 ? ram.buffersBytes : 0L);
        float usedFrac, cacheFrac;
        if (ram.hasMemInfo && ram.memFreeBytes >= 0 && cacheTotal > 0) {
            long realActiveUsed = Math.max(0L, ram.totalBytes - ram.memFreeBytes - cacheTotal);
            usedFrac = realActiveUsed / (float) total;
            cacheFrac = cacheTotal / (float) total;
            setRow(rowMemFree, SystemTelemetry.formatBytes(ram.memFreeBytes));
            setRow(rowMemCache, SystemTelemetry.formatBytes(cacheTotal));
            setRowOptional(rowMemSlab, ram.sreclaimableBytes > 0 ? SystemTelemetry.formatBytes(ram.sreclaimableBytes) : "");
            legendCacheDot.setVisibility(View.VISIBLE);
            legendCacheText.setVisibility(View.VISIBLE);
        } else {
            usedFrac = ram.usedBytes / (float) total;
            cacheFrac = 0f;
            rowMemFree.row.setVisibility(View.GONE);
            rowMemCache.row.setVisibility(View.GONE);
            rowMemSlab.row.setVisibility(View.GONE);
            legendCacheDot.setVisibility(View.GONE);
            legendCacheText.setVisibility(View.GONE);
        }
        ramStackedBar.setData(usedFrac, palette.usageColor(ram.usedPercent, palette.ramAccent), cacheFrac, palette.cacheAccent, palette.trackBg);
        setRow(rowMemUsable, SystemTelemetry.formatBytes(ram.totalBytes));
        setRow(rowMemTier, SystemTelemetry.estimatePhysicalRamTier(ram.totalBytes));
        setRow(rowMemAvail, SystemTelemetry.formatBytes(ram.availBytes));
        setRow(rowMemUsedActive, SystemTelemetry.formatBytes(ram.usedBytes) + String.format(Locale.US, " (%.1f%%)", ram.usedPercent));
        setRow(rowMemThreshold, ram.thresholdBytes > 0 ? SystemTelemetry.formatBytes(ram.thresholdBytes) : strings.labelUnknown());
        setRow(rowMemStatus, ram.lowMemory ? strings.statusLow() : strings.statusNormal());
        rowMemStatus.valView.setTextColor(ram.lowMemory ? palette.coral : palette.ramAccent);
        if (ram.swapTotalBytes > 0 && ram.swapFreeBytes >= 0) {
            long swapUsed = Math.max(0L, ram.swapTotalBytes - ram.swapFreeBytes);
            zramHeaderValue.setText(SystemTelemetry.formatBytes(swapUsed) + " / " + SystemTelemetry.formatBytes(ram.swapTotalBytes)
                + String.format(Locale.US, " (%.0f%%)", (swapUsed * 100f) / ram.swapTotalBytes));
            zramBar.setData(swapUsed / (float) ram.swapTotalBytes, palette.swapAccent, 0f, 0, palette.trackBg);
        } else {
            zramHeaderValue.setText(strings.labelNoSwap());
            zramBar.setData(0f, palette.swapAccent, 0f, 0, palette.trackBg);
        }
        setRow(rowAppJava, SystemTelemetry.formatBytes(ram.appJavaUsedBytes) + " / " + SystemTelemetry.formatBytes(ram.appJavaMaxBytes));
        setRow(rowAppNative, SystemTelemetry.formatBytes(ram.appNativeAllocBytes));

        // Disk / Storage
        if (dev.storageTotalBytes > 0) {
            long used = Math.max(0L, dev.storageTotalBytes - dev.storageFreeBytes);
            float frac = used / (float) dev.storageTotalBytes;
            dataDiskValue.setText(SystemTelemetry.formatShortGb(used) + " / " + SystemTelemetry.formatShortGb(dev.storageTotalBytes)
                + " (" + strings.freeLabel(SystemTelemetry.formatShortGb(dev.storageFreeBytes)) + ")");
            dataDiskBar.setData(frac, palette.usageColor(frac * 100f, palette.amber), 0f, 0, palette.trackBg);
        }
        if (dev.systemTotalBytes > 0) {
            long used = Math.max(0L, dev.systemTotalBytes - dev.systemFreeBytes);
            float frac = used / (float) dev.systemTotalBytes;
            sysDiskValue.setText(SystemTelemetry.formatShortGb(used) + " / " + SystemTelemetry.formatShortGb(dev.systemTotalBytes));
            sysDiskBar.setData(frac, palette.cpuAccent, 0f, 0, palette.trackBg);
        }

        // SoC & GPU
        socMainTitle.setText(spec.socDisplayName);
        String sub = spec.primaryAbi;
        if (!spec.socRawModel.isEmpty() && !spec.socDisplayName.contains(spec.socRawModel)) sub = spec.socRawModel + "  ·  " + sub;
        socSubBadge.setText(sub);
        setRow(rowSocRaw, spec.socRawModel.isEmpty() ? strings.labelUnknown() : spec.socRawModel);
        setRow(rowSocVendor, spec.socManufacturer.isEmpty() ? strings.labelUnknown() : spec.socManufacturer);
        setRow(rowSocArch, spec.allAbis.isEmpty() ? spec.primaryAbi : spec.allAbis);
        setRow(rowSocTopology, spec.topologySummary);
        setRow(rowSocClockRange, spec.globalMaxFreqKHz > 0
            ? (spec.globalMinFreqKHz > 0 ? SystemTelemetry.formatFreq(spec.globalMinFreqKHz) : "?") + " – " + SystemTelemetry.formatFreq(spec.globalMaxFreqKHz)
            : strings.labelUnknown());
        setRow(rowSocPeak, cpu.peakCurFreqKHz > 0 ? SystemTelemetry.formatFreq(cpu.peakCurFreqKHz) : strings.labelUnknown());
        setRow(rowSocOnline, cpu.onlineCores + " / " + cpu.totalCores);
        setRowOptional(rowSocBogo, spec.bogoMips);
        setRowOptional(rowSocGpu, spec.gpuRenderer);
        cpuMethodNoteView.setVisibility(cpu.source == CpuSource.PROC_STAT ? View.GONE : View.VISIBLE);
    }

    private void renderBattery(BatterySnapshot b, boolean recordHistory) {
        int levelColor = palette.batteryLevelColor(Math.max(0, b.levelPercent), b.charging);
        battGauge.setStyle(palette, strings.battTitle(), levelColor);
        battGauge.setPercent(Math.max(0, b.levelPercent), recordHistory);

        String stText = batteryStatusText(b.statusCode);
        battStatusPill.setText(stText + " · " + pluggedText(b.pluggedCode));
        battStatusPill.setTextColor(levelColor);
        battStatusPill.setBackground(roundRect((levelColor & 0x00FFFFFF) | 0x24000000, dp(10), 0, 0));

        String pwrStr = Float.isNaN(b.powerWatts) ? "--" : String.format(Locale.US, "%s%.2f W", b.charging ? "+" : "", b.powerWatts);
        String curStr = Float.isNaN(b.currentNowMa) ? "--" : String.format(Locale.US, "%+.0f mA", b.currentNowMa);
        battHeroPower.setText(curStr + "  ·  " + pwrStr);
        String hSub = (b.voltageMv > 0 ? (b.voltageMv + " mV") : "")
            + (!Float.isNaN(b.tempC) ? String.format(Locale.US, "  ·  %.1f °C", b.tempC) : "");
        battHeroSub.setText(hSub.trim().isEmpty() ? "--" : hSub);

        // 2x2 mAh Boxes
        String remText = b.remainingMah >= 0 ? SystemTelemetry.formatMah(b.remainingMah) + (b.remainingEstimated ? " ~" : "") : "--";
        battStatValues[0].setText(remText);
        battStatValues[1].setText(b.usedSinceFullMah >= 0 ? SystemTelemetry.formatMah(b.usedSinceFullMah) : "--");
        battStatValues[2].setText(SystemTelemetry.formatMah(b.sessionUsedMah));
        battStatValues[3].setText(SystemTelemetry.formatMah(b.sessionChargedMah));

        String capStr = b.designCapacityMah > 0
            ? SystemTelemetry.formatMah(b.designCapacityMah) + (b.designCapSource.isEmpty() ? "" : " (" + b.designCapSource + ")")
            : strings.labelUnknown();
        setRow(rowBattDesign, capStr);
        setRowOptional(rowBattFullCap, b.fullCapacityMah > 0 ? SystemTelemetry.formatMah(b.fullCapacityMah) : "");
        setRowOptional(rowBattHealthPct, b.healthPercent > 0 ? String.format(Locale.US, "%.1f%%", b.healthPercent) : "");
        setRowOptional(rowBattEnergy, b.energyRemainingWh > 0 ? String.format(Locale.US, "%.2f Wh", b.energyRemainingWh) : "");
        String sessInfo = (b.sessionStartLevel >= 0 && b.levelPercent >= 0 ? (b.sessionStartLevel + "% → " + b.levelPercent + "% · ") : "")
            + SystemTelemetry.formatDurationShort(b.sessionDurationMs)
            + (b.sessionSource.isEmpty() ? "" : " [" + b.sessionSource + "]");
        setRow(rowBattSessionInfo, sessInfo);

        if (recordHistory && !Float.isNaN(b.currentNowMa)) {
            battCurrentSparkline.push(Math.abs(b.currentNowMa));
        }
        battHistStats.setText(String.format(Locale.US, "%s %.0f · %s %.0f · %s %.0f mA",
            strings.statMin(), battCurrentSparkline.getMin(),
            strings.statAvg(), battCurrentSparkline.getAvg(),
            strings.statPeak(), battCurrentSparkline.getMax()));

        setRow(rowBattCurrentNow, Float.isNaN(b.currentNowMa) ? strings.labelUnknown() : String.format(Locale.US, "%+.0f mA", b.currentNowMa));
        setRowOptional(rowBattCurrentAvg, Float.isNaN(b.currentAvgMa) ? "" : String.format(Locale.US, "%+.0f mA", b.currentAvgMa));
        setRow(rowBattPower, Float.isNaN(b.powerWatts) ? strings.labelUnknown() : String.format(Locale.US, "%.2f W", b.powerWatts));
        setRow(rowBattVoltage, b.voltageMv > 0 ? String.format(Locale.US, "%d mV (%.2f V)", b.voltageMv, b.voltageMv / 1000f) : strings.labelUnknown());
        setRowOptional(rowBattTemp, Float.isNaN(b.tempC) ? "" : String.format(Locale.US, "%.1f °C", b.tempC));
        setRow(rowBattStatus, stText);
        setRow(rowBattPlugged, pluggedText(b.pluggedCode));
        setRow(rowBattHealth, healthText(b.healthCode));
        setRowOptional(rowBattCycles, b.cycleCount > 0 ? String.valueOf(b.cycleCount) : "");
        setRowOptional(rowBattTech, b.technology);
        rowBattEta.keyView.setText(b.etaIsCharging ? strings.labelBattEtaFull() : strings.labelBattEtaEmpty());
        setRowOptional(rowBattEta, b.chargeTimeRemainingMs > 0 ? SystemTelemetry.formatDurationShort(b.chargeTimeRemainingMs) : "");
        setRow(rowBattPowerSave, b.powerSaveMode ? strings.onLabel() : strings.offLabel());
    }

    private void renderNetwork(NetworkSnapshot net, boolean recordHistory) {
        netTransportPill.setText(net.connected ? net.transportType : strings.offlineLabel());
        int tCol = net.connected ? ("Wi-Fi".equals(net.transportType) ? palette.ramAccent : palette.netDownAccent) : palette.textMuted;
        netTransportPill.setTextColor(tCol);
        netTransportPill.setBackground(roundRect((tCol & 0x00FFFFFF) | 0x24000000, dp(8), 0, 0));
        netVpnPill.setVisibility(net.vpnActive ? View.VISIBLE : View.GONE);

        netDownValue.setText(NetworkMonitor.formatSpeed(net.downBps, netAsBits));
        netDownMeta.setText(String.format(Locale.US, "%s %s · %.0f pkt/s",
            strings.statPeak(), NetworkMonitor.formatSpeed(net.peakDownBps, netAsBits), net.rxPacketsPerSec));
        netUpValue.setText(NetworkMonitor.formatSpeed(net.upBps, netAsBits));
        netUpMeta.setText(String.format(Locale.US, "%s %s · %.0f pkt/s",
            strings.statPeak(), NetworkMonitor.formatSpeed(net.peakUpBps, netAsBits), net.txPacketsPerSec));

        if (recordHistory) {
            netDownSparkline.push((float) net.downBps);
            netUpSparkline.push((float) net.upBps);
        }
        netDownGraphStats.setText(strings.statAvg() + " " + NetworkMonitor.formatSpeed(netDownSparkline.getAvg(), netAsBits)
            + " · " + strings.statPeak() + " " + NetworkMonitor.formatSpeed(netDownSparkline.getMax(), netAsBits));
        netUpGraphStats.setText(strings.statAvg() + " " + NetworkMonitor.formatSpeed(netUpSparkline.getAvg(), netAsBits)
            + " · " + strings.statPeak() + " " + NetworkMonitor.formatSpeed(netUpSparkline.getMax(), netAsBits));

        setRow(rowNetSessRx, SystemTelemetry.formatDataBytes(net.sessionRxBytes));
        setRow(rowNetSessTx, SystemTelemetry.formatDataBytes(net.sessionTxBytes));
        if (net.totalRxBytes >= 0 && net.totalTxBytes >= 0) {
            setRow(rowNetBootTotal, "↓ " + SystemTelemetry.formatDataBytes(net.totalRxBytes) + "  ↑ " + SystemTelemetry.formatDataBytes(net.totalTxBytes));
        } else {
            setRow(rowNetBootTotal, strings.labelUnknown());
        }
        if (net.mobileRxBytes >= 0 && net.mobileTxBytes >= 0) {
            setRow(rowNetMobile, "↓ " + SystemTelemetry.formatDataBytes(net.mobileRxBytes) + "  ↑ " + SystemTelemetry.formatDataBytes(net.mobileTxBytes));
        } else {
            rowNetMobile.row.setVisibility(View.GONE);
        }
        if (net.wifiOtherRxBytes >= 0 && net.wifiOtherTxBytes >= 0) {
            setRow(rowNetWifiOther, "↓ " + SystemTelemetry.formatDataBytes(net.wifiOtherRxBytes) + "  ↑ " + SystemTelemetry.formatDataBytes(net.wifiOtherTxBytes));
        } else {
            rowNetWifiOther.row.setVisibility(View.GONE);
        }
        setRowOptional(rowNetPackets, net.totalRxPackets >= 0
            ? (SystemTelemetry.formatCount(net.totalRxPackets) + " / " + SystemTelemetry.formatCount(net.totalTxPackets)) : "");
        setRowOptional(rowNetOwnApp, (net.ownAppRxBytes >= 0 && net.ownAppTxBytes >= 0)
            ? ("↓ " + SystemTelemetry.formatDataBytes(net.ownAppRxBytes) + " · ↑ " + SystemTelemetry.formatDataBytes(net.ownAppTxBytes)) : "");

        String stateStr = !net.connected ? strings.offlineLabel()
            : (net.validated ? strings.validatedLabel() : strings.noInternetLabel());
        setRow(rowNetStatus, stateStr);
        rowNetStatus.valView.setTextColor(!net.connected ? palette.textMuted : (net.validated ? palette.ramAccent : palette.amber));
        setRow(rowNetMetered, net.connected ? (net.metered ? strings.yesLabel() : strings.noLabel()) : "--");
        setRowOptional(rowNetLinkCap, (net.linkDownKbps > 0 || net.linkUpKbps > 0)
            ? String.format(Locale.US, "↓ %.1f · ↑ %.1f Mbps", Math.max(0, net.linkDownKbps) / 1000f, Math.max(0, net.linkUpKbps) / 1000f) : "");
        String wifiSpd = "";
        if (net.wifiRxSpeedMbps > 0 && net.wifiTxSpeedMbps > 0) wifiSpd = "↓ " + net.wifiRxSpeedMbps + " · ↑ " + net.wifiTxSpeedMbps + " Mbps";
        else if (net.wifiLinkSpeedMbps > 0) wifiSpd = net.wifiLinkSpeedMbps + " Mbps";
        setRowOptional(rowNetWifiSpeed, wifiSpd);
        String freq = "";
        if (net.wifiFreqMhz > 0) {
            String band = net.wifiFreqMhz >= 5900 ? "6 GHz" : (net.wifiFreqMhz >= 4900 ? "5 GHz" : "2.4 GHz");
            freq = net.wifiFreqMhz + " MHz (" + band + ")";
        }
        setRowOptional(rowNetWifiFreq, freq);
        setRowOptional(rowNetWifiStd, net.wifiStandard);
        setRowOptional(rowNetSignal, net.signalDbm != Integer.MIN_VALUE ? (net.signalDbm + " dBm") : "");
        setRowOptional(rowNetIface, net.interfaceName);
        setRowOptional(rowNetIp, net.localIpAddresses);
        setRowOptional(rowNetDns, net.dnsServers);
        setRowOptional(rowNetMtu, net.mtu > 0 ? String.valueOf(net.mtu) : "");
    }

    private void renderSelfProcess(ProcessSelfSnapshot s) {
        appsSelfLine1.setText("PulseSpec · PID " + s.pid + " · UID " + s.uid + " · "
            + s.threadCount + " threads" + (s.openFdCount >= 0 ? (" · " + s.openFdCount + " FDs") : ""));
        String line2 = "Java " + SystemTelemetry.formatBytes(s.javaUsedBytes) + " / " + SystemTelemetry.formatBytes(s.javaMaxBytes)
            + " · Native " + SystemTelemetry.formatBytes(s.nativeAllocBytes);
        if (s.rxBytes >= 0 || s.txBytes >= 0) {
            line2 += " · Net " + SystemTelemetry.formatDataBytes(Math.max(0, s.rxBytes) + Math.max(0, s.txBytes));
        }
        appsSelfLine2.setText(line2);
    }

    private void renderDevice(TelemetrySnapshot snap) {
        ThermalSnapshot th = snap.thermal;
        BatterySnapshot b = snap.battery;
        DeviceSnapshot dev = snap.device;

        setRowOptional(rowDevThermalStatus, thermalStatusText(th.thermalStatus));
        if (th.thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE) rowDevThermalStatus.valView.setTextColor(palette.coral);
        else if (th.thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE) rowDevThermalStatus.valView.setTextColor(palette.amber);
        else rowDevThermalStatus.valView.setTextColor(palette.ramAccent);

        setRowOptional(rowDevThermalHeadroom, Float.isNaN(th.thermalHeadroom) ? "" : String.format(Locale.US, "%.2f", th.thermalHeadroom));
        setRowOptional(rowDevCpuSensor, Float.isNaN(th.cpuZoneTempC) ? "" : String.format(Locale.US, "%.1f °C (%s)", th.cpuZoneTempC, th.cpuZoneName));
        setRowOptional(rowDevBattTemp, Float.isNaN(b.tempC) ? "" : String.format(Locale.US, "%.1f °C", b.tempC));
        if (b.levelPercent >= 0) {
            setRow(rowDevBattLevel, b.levelPercent + "%" + (b.charging ? " · " + strings.labelCharging() : ""));
        } else {
            rowDevBattLevel.row.setVisibility(View.GONE);
        }
        setRow(rowDevModel, dev.deviceName);
        setRow(rowDevAndroid, "Android " + dev.androidVersion + " (API " + dev.apiLevel + ")");
        setRowOptional(rowDevSecPatch, dev.securityPatch);
        setRowOptional(rowDevKernel, dev.kernelVersion);
        String disp = dev.displayRes;
        if (dev.displayDpi > 0) disp += " · " + dev.displayDpi + " dpi";
        if (dev.displayRefreshHz > 1f) disp += String.format(Locale.US, " · %.0f Hz", dev.displayRefreshHz);
        setRowOptional(rowDevDisplay, disp);
        setRow(rowDevUptime, SystemTelemetry.formatUptime(dev.uptimeMs));

        if (dev.storageTotalBytes > 0) {
            long sUsed = Math.max(0L, dev.storageTotalBytes - dev.storageFreeBytes);
            setRow(rowDevDataStorage, SystemTelemetry.formatShortGb(sUsed) + " / " + SystemTelemetry.formatShortGb(dev.storageTotalBytes)
                + " (" + strings.freeLabel(SystemTelemetry.formatShortGb(dev.storageFreeBytes)) + ")");
        } else rowDevDataStorage.row.setVisibility(View.GONE);
        if (dev.systemTotalBytes > 0) {
            long sUsed = Math.max(0L, dev.systemTotalBytes - dev.systemFreeBytes);
            setRow(rowDevSysStorage, SystemTelemetry.formatShortGb(sUsed) + " / " + SystemTelemetry.formatShortGb(dev.systemTotalBytes));
        } else rowDevSysStorage.row.setVisibility(View.GONE);
    }

    // --- Label helpers ---

    private String batteryStatusText(int status) {
        switch (status) {
            case BatteryManager.BATTERY_STATUS_CHARGING: return strings.battStatusCharging();
            case BatteryManager.BATTERY_STATUS_DISCHARGING: return strings.battStatusDischarging();
            case BatteryManager.BATTERY_STATUS_FULL: return strings.battStatusFull();
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: return strings.battStatusNotCharging();
            default: return strings.labelUnknown();
        }
    }

    private String pluggedText(int plugged) {
        if ((plugged & BatteryManager.BATTERY_PLUGGED_AC) != 0) return strings.plugAc();
        if ((plugged & BatteryManager.BATTERY_PLUGGED_USB) != 0) return strings.plugUsb();
        if ((plugged & BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0) return strings.plugWireless();
        if ((plugged & 8) != 0) return strings.plugDock();
        return strings.plugNone();
    }

    private String healthText(int health) {
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD: return strings.healthGood();
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: return strings.healthOverheat();
            case BatteryManager.BATTERY_HEALTH_DEAD: return strings.healthDead();
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return strings.healthOverVolt();
            case BatteryManager.BATTERY_HEALTH_COLD: return strings.healthCold();
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE: return strings.healthFail();
            default: return strings.labelUnknown();
        }
    }

    private String thermalStatusText(int status) {
        if (status < 0) return "";
        switch (status) {
            case PowerManager.THERMAL_STATUS_NONE: return strings.thermalNone();
            case PowerManager.THERMAL_STATUS_LIGHT: return strings.thermalLight();
            case PowerManager.THERMAL_STATUS_MODERATE: return strings.thermalModerate();
            case PowerManager.THERMAL_STATUS_SEVERE: return strings.thermalSevere();
            case PowerManager.THERMAL_STATUS_CRITICAL: return strings.thermalCritical();
            case PowerManager.THERMAL_STATUS_EMERGENCY: return strings.thermalEmergency();
            case PowerManager.THERMAL_STATUS_SHUTDOWN: return strings.thermalShutdown();
            default: return "";
        }
    }

    private void copySpecsToClipboard() {
        if (lastSnapshot == null) return;
        StaticCpuSpec s = lastSnapshot.staticCpu;
        CpuSnapshot c = lastSnapshot.cpu;
        RamSnapshot r = lastSnapshot.ram;
        BatterySnapshot b = lastSnapshot.battery;
        NetworkSnapshot n = lastSnapshot.network;
        ThermalSnapshot t = lastSnapshot.thermal;
        DeviceSnapshot d = lastSnapshot.device;

        StringBuilder sb = new StringBuilder();
        sb.append("PulseSpec v1.1 System Report\n");
        sb.append("----------------------------\n");
        sb.append("Device: ").append(d.deviceName).append('\n');
        sb.append("OS: Android ").append(d.androidVersion).append(" (API ").append(d.apiLevel).append(")\n");
        if (!d.displayRes.isEmpty()) {
            sb.append("Display: ").append(d.displayRes).append(" · ").append(d.displayDpi).append(" dpi");
            if (d.displayRefreshHz > 1f) sb.append(String.format(Locale.US, " · %.0f Hz", d.displayRefreshHz));
            sb.append('\n');
        }
        sb.append("SoC: ").append(s.socDisplayName);
        if (!s.socRawModel.isEmpty()) sb.append(" (").append(s.socRawModel).append(")");
        sb.append('\n');
        sb.append("Cores: ").append(c.onlineCores).append('/').append(c.totalCores).append(" (").append(s.topologySummary).append(")\n");
        sb.append("CPU: ").append(String.format(Locale.US, "%.1f%%", c.usagePercent)).append(" [").append(c.source.name()).append("]\n");
        if (!s.gpuRenderer.isEmpty()) sb.append("GPU: ").append(s.gpuRenderer).append('\n');
        sb.append("RAM: ").append(SystemTelemetry.formatBytes(r.usedBytes)).append(" / ").append(SystemTelemetry.formatBytes(r.totalBytes))
            .append(String.format(Locale.US, " (%.1f%%)\n", r.usedPercent));
        sb.append("Battery: ").append(b.levelPercent).append("% (").append(batteryStatusText(b.statusCode)).append(')');
        if (!Float.isNaN(b.currentNowMa)) sb.append(String.format(Locale.US, " · %+.0f mA", b.currentNowMa));
        if (!Float.isNaN(b.powerWatts)) sb.append(String.format(Locale.US, " · %.2f W", b.powerWatts));
        sb.append('\n');
        if (b.remainingMah >= 0) sb.append("Battery Remaining: ").append(SystemTelemetry.formatMah(b.remainingMah)).append('\n');
        if (b.usedSinceFullMah >= 0) sb.append("Battery Used (since 100%): ").append(SystemTelemetry.formatMah(b.usedSinceFullMah)).append('\n');
        if (b.designCapacityMah > 0) sb.append("Battery Design Cap: ").append(SystemTelemetry.formatMah(b.designCapacityMah)).append('\n');
        if (b.cycleCount > 0) sb.append("Battery Cycles: ").append(b.cycleCount).append('\n');
        sb.append("Network: ").append(n.connected ? n.transportType : "Offline")
            .append(" · ↓ ").append(NetworkMonitor.formatSpeed(n.downBps, false))
            .append(" · ↑ ").append(NetworkMonitor.formatSpeed(n.upBps, false)).append('\n');
        if (n.totalRxBytes >= 0) {
            sb.append("Data (Boot): ↓ ").append(SystemTelemetry.formatDataBytes(n.totalRxBytes))
                .append(" · ↑ ").append(SystemTelemetry.formatDataBytes(n.totalTxBytes)).append('\n');
        }
        if (d.storageTotalBytes > 0) {
            sb.append("Storage (/data): ").append(SystemTelemetry.formatShortGb(d.storageTotalBytes - d.storageFreeBytes))
                .append(" / ").append(SystemTelemetry.formatShortGb(d.storageTotalBytes)).append('\n');
        }
        if (!Float.isNaN(t.cpuZoneTempC)) sb.append(String.format(Locale.US, "SoC Temp: %.1f °C (%s)\n", t.cpuZoneTempC, t.cpuZoneName));
        sb.append("Kernel: ").append(d.kernelVersion).append('\n');
        sb.append("Uptime: ").append(SystemTelemetry.formatUptime(d.uptimeMs)).append('\n');

        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("PulseSpec Report", sb.toString()));
            Toast.makeText(this, strings.copiedToast(), Toast.LENGTH_SHORT).show();
        }
    }

    // --- Core Tiles ---

    private void ensureCoreTiles(int coreCount) {
        if (coreTiles.size() == coreCount) return;
        coresGridContainer.removeAllViews();
        coreTiles.clear();
        for (int i = 0; i < coreCount; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(8);
            for (int c = 0; c < 2; c++) {
                int idx = i + c;
                if (idx >= coreCount) {
                    View spacer = new View(this);
                    LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(0, 1, 1f);
                    spLp.leftMargin = dp(4);
                    row.addView(spacer, spLp);
                    continue;
                }
                CoreTile tile = makeCoreTile(idx);
                LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (c == 0) tLp.rightMargin = dp(4);
                else tLp.leftMargin = dp(4);
                row.addView(tile.container, tLp);
                coreTiles.add(tile);
            }
            coresGridContainer.addView(row, rLp);
        }
        styleCoreTiles();
    }

    private CoreTile makeCoreTile(int index) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout top = makeHeadRow();
        TextView title = new TextView(this);
        title.setText(strings.coreLabel(index));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setFontFeatureSettings("tnum");
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView role = new TextView(this);
        role.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8f);
        role.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        role.setPadding(dp(5), dp(1), dp(5), dp(1));
        top.addView(role);
        box.addView(top);
        TextView arch = new TextView(this);
        arch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        arch.setSingleLine(true);
        arch.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aLp.topMargin = dp(1);
        aLp.bottomMargin = dp(5);
        box.addView(arch, aLp);
        CoreBarView bar = new CoreBarView(this);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
        bLp.bottomMargin = dp(4);
        box.addView(bar, bLp);
        LinearLayout bot = makeHeadRow();
        TextView freq = new TextView(this);
        freq.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        freq.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        freq.setFontFeatureSettings("tnum");
        bot.addView(freq, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pct = new TextView(this);
        pct.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        pct.setFontFeatureSettings("tnum");
        bot.addView(pct);
        box.addView(bot);
        return new CoreTile(box, title, role, arch, freq, pct, bar);
    }

    private void styleCoreTiles() {
        for (CoreTile t : coreTiles) {
            t.container.setBackground(roundRect(palette.surfaceAlt, dp(12), palette.border, dp(1)));
            t.titleView.setTextColor(palette.textPrimary);
            t.archView.setTextColor(palette.textMuted);
            t.freqView.setTextColor(palette.textPrimary);
            t.pctView.setTextColor(palette.textSecondary);
        }
    }

    // --- UI Helpers ---

    private TextView makeHeaderBtn(View.OnClickListener listener) {
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(6), dp(8), dp(6));
        tv.setMinWidth(dp(30));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(4);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(listener);
        return tv;
    }

    private TextView makeSmallActionBtn(View.OnClickListener listener) {
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(10), dp(5), dp(10), dp(5));
        tv.setSingleLine(true);
        tv.setOnClickListener(listener);
        return tv;
    }

    private void styleSmallActionBtn(TextView tv, int fg, int bg) {
        tv.setTextColor(fg);
        tv.setBackground(roundRect(bg, dp(8), 0, 0));
    }

    private TextView makeChipView(View.OnClickListener listener) {
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(dp(10), dp(5), dp(10), dp(5));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(6);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(listener);
        return tv;
    }

    private void styleHeaderBtn(TextView tv) {
        tv.setTextColor(palette.textPrimary);
        tv.setBackground(roundRect(palette.surface, dp(10), palette.border, dp(1)));
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(13), dp(12), dp(13), dp(12));
        allCards.add(card);
        return card;
    }

    private LinearLayout makeCardWithMargin() {
        LinearLayout card = makeCard();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(11);
        card.setLayoutParams(lp);
        return card;
    }

    private LinearLayout makeHeadRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private TextView makeSectionTitle() {
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setLetterSpacing(0.07f);
        return tv;
    }

    private TextView makeBadgePill() {
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(dp(8), dp(3), dp(8), dp(3));
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        return tv;
    }

    private LinearLayout.LayoutParams pillMargins() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(2);
        lp.bottomMargin = dp(5);
        return lp;
    }

    private LinearLayout.LayoutParams graphLp(int heightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp));
        lp.topMargin = dp(8);
        return lp;
    }

    private TextView makeNoteBox() {
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setPadding(dp(10), dp(7), dp(10), dp(7));
        tv.setLineSpacing(dp(2), 1.0f);
        return tv;
    }

    private void styleNoteBox(TextView tv) {
        tv.setTextColor(palette.textSecondary);
        tv.setBackground(roundRect(palette.badgeBg, dp(10), palette.border, dp(1)));
    }

    private LinearLayout.LayoutParams noteLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        return lp;
    }

    private TextView makeTinyStats() {
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        tv.setFontFeatureSettings("tnum");
        return tv;
    }

    private TextView makeCenteredMeta(float sp, boolean bold) {
        TextView tv = new TextView(this);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTypeface(Typeface.create("sans-serif-medium", bold ? Typeface.BOLD : Typeface.NORMAL));
        tv.setFontFeatureSettings("tnum");
        tv.setText("--");
        return tv;
    }

    private TextView makeLegendText() {
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        return tv;
    }

    private void addLegendItem(LinearLayout parent, View dot, TextView text) {
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dLp.rightMargin = dp(5);
        parent.addView(dot, dLp);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.rightMargin = dp(14);
        parent.addView(text, tLp);
    }

    private KeyValueRow addKvRow(LinearLayout parent, List<KeyValueRow> bucket, boolean withDivider) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));

        TextView k = new TextView(this);
        k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        row.addView(k, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.45f));

        TextView v = new TextView(this);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setGravity(Gravity.END);
        v.setFontFeatureSettings("tnum");
        v.setText("--");
        row.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.55f));

        parent.addView(row);
        View div = null;
        if (withDivider) {
            div = makeDivider();
            parent.addView(div);
        }
        KeyValueRow kvr = new KeyValueRow(row, k, v, div);
        bucket.add(kvr);
        return kvr;
    }

    private View makeDivider() {
        View d = new View(this);
        d.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return d;
    }

    private void styleKvRows(List<KeyValueRow> rows) {
        for (KeyValueRow r : rows) {
            r.keyView.setTextColor(palette.textSecondary);
            r.valView.setTextColor(palette.textPrimary);
            if (r.divider != null) r.divider.setBackgroundColor(palette.border);
        }
    }

    private void setRow(KeyValueRow row, String value) {
        row.row.setVisibility(View.VISIBLE);
        if (row.divider != null) row.divider.setVisibility(View.VISIBLE);
        row.valView.setText(value);
        row.valView.setTextColor(palette.textPrimary);
    }

    private void setRowOptional(KeyValueRow row, String value) {
        if (value == null || value.trim().isEmpty()) {
            row.row.setVisibility(View.GONE);
            if (row.divider != null) row.divider.setVisibility(View.GONE);
        } else {
            setRow(row, value);
        }
    }

    private GradientDrawable roundRect(int fillColor, int radiusPx, int strokeColor, int strokePx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(radiusPx);
        gd.setColor(fillColor);
        if (strokePx > 0) gd.setStroke(strokePx, strokeColor);
        return gd;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // --- Diagnostic safety nets ---

    private void showInlineError(Throwable t) {
        try {
            if (cpuMethodNoteView != null) {
                cpuMethodNoteView.setVisibility(View.VISIBLE);
                cpuMethodNoteView.setText("Diagnostic: " + t.getClass().getSimpleName()
                    + (t.getMessage() != null ? " — " + t.getMessage() : ""));
            }
        } catch (Throwable ignored) {
        }
    }

    private void showCrashScreen(Throwable t) {
        final String trace;
        java.io.StringWriter sw = new java.io.StringWriter();
        t.printStackTrace(new java.io.PrintWriter(sw));
        trace = sw.toString();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0B0F14);
        int p = Math.round(20f * getResources().getDisplayMetrics().density);
        box.setPadding(p, p * 2, p, p);

        TextView heading = new TextView(this);
        heading.setText("PulseSpec Startup Error");
        heading.setTextColor(0xFFF87171);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        box.addView(heading);

        TextView info = new TextView(this);
        info.setText("Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ") · "
            + Build.MANUFACTURER + " " + Build.MODEL + "\n\n" + trace);
        info.setTextColor(0xFFE2E8F0);
        info.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        info.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.addView(info);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        svLp.topMargin = p / 2;
        svLp.bottomMargin = p / 2;
        box.addView(sv, svLp);

        TextView copyBtn = new TextView(this);
        copyBtn.setText("Copy Error Log");
        copyBtn.setGravity(Gravity.CENTER);
        copyBtn.setTextColor(0xFF22D3EE);
        copyBtn.setBackgroundColor(0xFF132230);
        copyBtn.setPadding(p, p / 2, p, p / 2);
        copyBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("PulseSpec Error", trace));
                    Toast.makeText(MainActivity.this, "Error log copied", Toast.LENGTH_SHORT).show();
                }
            }
        });
        box.addView(copyBtn);
        setContentView(box);
    }

    private static final class Api29Ui {
        static void setNavigationBarContrastEnforced(Window window, boolean enforced) {
            try { window.setNavigationBarContrastEnforced(enforced); } catch (Throwable ignored) {}
        }
    }

    private static final class Api30Ui {
        static void setDecorFitsSystemWindows(Window window, boolean fits) {
            try { window.setDecorFitsSystemWindows(fits); } catch (Throwable ignored) {}
        }

        static void setLightSystemBars(Window window, boolean light) {
            try {
                WindowInsetsController ctrl = window.getInsetsController();
                if (ctrl != null) {
                    int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    ctrl.setSystemBarsAppearance(light ? mask : 0, mask);
                }
            } catch (Throwable ignored) {}
        }

        static int[] getSafeInsets(WindowInsets insets) {
            Insets sys = insets.getInsets(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            return new int[] { sys.left, sys.top, sys.right, sys.bottom };
        }
    }
}
