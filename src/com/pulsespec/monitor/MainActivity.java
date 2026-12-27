package com.pulsespec.monitor;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.PowerManager;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.pulsespec.monitor.HardwareModels.CoreInfo;
import com.pulsespec.monitor.HardwareModels.CpuSnapshot;
import com.pulsespec.monitor.HardwareModels.CpuSource;
import com.pulsespec.monitor.HardwareModels.DeviceSnapshot;
import com.pulsespec.monitor.HardwareModels.RamSnapshot;
import com.pulsespec.monitor.HardwareModels.StaticCpuSpec;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.HardwareModels.ThermalSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * PulseSpec — Offline Android CPU & RAM Monitor.
 * Zero permissions, lifecycle-aware background sampling, dark/light theme,
 * English & Malayalam instant toggle, Android 15 edge-to-edge ready.
 */
public final class MainActivity extends Activity {

    private static final String PREFS_NAME = "pulsespec_prefs";
    private static final String KEY_DARK = "dark_mode";
    private static final String KEY_ML = "lang_ml";
    private static final String KEY_INTERVAL = "poll_interval_ms";

    private static final long[] INTERVAL_OPTIONS = { 1000L, 500L, 2000L };

    private SharedPreferences prefs;
    private boolean darkMode = true;
    private boolean useMalayalam = false;
    private int intervalIndex = 0;
    private boolean paused = false;
    private boolean isForeground = false;

    private ThemePalette palette;
    private Strings strings;

    private SystemTelemetry telemetry;
    private TelemetrySnapshot lastSnapshot;

    private HandlerThread workerThread;
    private Handler workerHandler;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Views (kept in references for zero-flicker live updates and theme/lang swaps)
    private LinearLayout rootContainer;
    private ScrollView scrollView;
    private LinearLayout contentColumn;

    // Header
    private TextView appTitleView;
    private TextView appSubtitleView;
    private View liveDotView;
    private TextView liveBadgeText;
    private TextView pauseBtn;
    private TextView rateBtn;
    private TextView langBtn;
    private TextView themeBtn;

    // Quick-jump chips
    private TextView[] navChips = new TextView[4];
    private int activeSection = 0;
    private View sectionOverviewAnchor;
    private View sectionCoresAnchor;
    private View sectionMemoryAnchor;
    private View sectionDeviceAnchor;

    // Hero cards
    private LinearLayout cpuHeroCard;
    private LinearLayout ramHeroCard;
    private GaugeView cpuGauge;
    private GaugeView ramGauge;
    private TextView cpuSourcePill;
    private TextView cpuHeroMeta1;
    private TextView cpuHeroMeta2;
    private TextView ramHeroMeta1;
    private TextView ramHeroMeta2;

    // SoC card
    private LinearLayout socCard;
    private TextView socSectionTitle;
    private TextView socMainTitle;
    private TextView socSubBadge;
    private final List<KeyValueRow> socRows = new ArrayList<KeyValueRow>();
    private KeyValueRow rowSocRaw, rowSocVendor, rowSocArch, rowSocTopology, rowSocClockRange,
        rowSocPeak, rowSocOnline, rowSocBogo, rowSocGpu;
    private TextView cpuMethodNoteView;

    // History cards
    private LinearLayout cpuHistCard;
    private LinearLayout ramHistCard;
    private TextView cpuHistTitle;
    private TextView ramHistTitle;
    private SparklineView cpuSparkline;
    private SparklineView ramSparkline;
    private TextView cpuHistStats;
    private TextView ramHistStats;

    // Per-core grid
    private LinearLayout coresCard;
    private TextView coresSectionTitle;
    private TextView coresHintView;
    private LinearLayout coresGridContainer;
    private final List<CoreTile> coreTiles = new ArrayList<CoreTile>();

    // Memory card
    private LinearLayout memCard;
    private TextView memSectionTitle;
    private StackedBarView ramStackedBar;
    private View legendUsedDot, legendCacheDot, legendFreeDot;
    private TextView legendUsedText, legendCacheText, legendFreeText;
    private final List<KeyValueRow> memRows = new ArrayList<KeyValueRow>();
    private KeyValueRow rowMemUsable, rowMemTier, rowMemAvail, rowMemUsedActive,
        rowMemFree, rowMemCache, rowMemSlab, rowMemThreshold, rowMemStatus;
    private View memDivider;
    private TextView zramHeaderTitle;
    private TextView zramHeaderValue;
    private StackedBarView zramBar;
    private TextView zramNoteView;
    private View appMemDivider;
    private TextView appMemTitle;
    private KeyValueRow rowAppJava, rowAppNative;

    // Device card
    private LinearLayout deviceCard;
    private TextView deviceSectionTitle;
    private final List<KeyValueRow> deviceRows = new ArrayList<KeyValueRow>();
    private KeyValueRow rowThermalStatus, rowThermalHeadroom, rowCpuSensor, rowBattTemp,
        rowBattLevel, rowStorage, rowDeviceModel, rowAndroidVer, rowSecPatch, rowKernel, rowUptime;
    private TextView copyReportBtn;
    private TextView footerOfflineNote;

    // All themed borders/cards tracked
    private final List<LinearLayout> allCards = new ArrayList<LinearLayout>();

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
        final TextView titleView;
        final TextView rolePill;
        final TextView archView;
        final TextView freqView;
        final TextView pctView;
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

            buildUi();
            applyThemeAndStrings();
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

    private void buildUi() {
        rootContainer = new LinearLayout(this);
        rootContainer.setOrientation(LinearLayout.VERTICAL);
        rootContainer.setLayoutParams(new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Edge-to-edge WindowInsets padding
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
                    if (contentColumn != null) {
                        contentColumn.setPadding(dp(14), dp(8), dp(14), dp(22) + pad[3]);
                    }
                } catch (Throwable ignored) {
                }
                return insets;
            }
        });

        // Header bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(14), dp(12), dp(14), dp(6));

        LinearLayout headerTop = new LinearLayout(this);
        headerTop.setOrientation(LinearLayout.HORIZONTAL);
        headerTop.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleWrap = new LinearLayout(this);
        titleWrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleWrap.setLayoutParams(titleLp);

        LinearLayout titleLine = new LinearLayout(this);
        titleLine.setOrientation(LinearLayout.HORIZONTAL);
        titleLine.setGravity(Gravity.CENTER_VERTICAL);

        appTitleView = new TextView(this);
        appTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f);
        appTitleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleLine.addView(appTitleView);

        // Live badge pill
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
        liveDotView.setLayoutParams(dotLp);
        livePill.addView(liveDotView);

        liveBadgeText = new TextView(this);
        liveBadgeText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        liveBadgeText.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        liveBadgeText.setLetterSpacing(0.06f);
        liveBadgeText.setSingleLine(true);
        livePill.addView(liveBadgeText);
        titleLine.addView(livePill);

        titleWrap.addView(titleLine);

        appSubtitleView = new TextView(this);
        appSubtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        appSubtitleView.setSingleLine(true);
        appSubtitleView.setEllipsize(TextUtils.TruncateAt.END);
        titleWrap.addView(appSubtitleView);
        headerTop.addView(titleWrap);

        // Compact control buttons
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
        headerTop.addView(controls);
        header.addView(headerTop);

        // Quick-jump anchor chip bar
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        csLp.topMargin = dp(10);
        chipScroll.setLayoutParams(csLp);

        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView chip = new TextView(this);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            chip.setPadding(dp(12), dp(6), dp(12), dp(6));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = dp(8);
            chip.setLayoutParams(clp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    scrollToSection(idx);
                }
            });
            navChips[i] = chip;
            chipRow.addView(chip);
        }
        chipScroll.addView(chipRow);
        header.addView(chipScroll);

        rootContainer.addView(header);

        // Main ScrollView
        scrollView = new ScrollView(this);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        contentColumn = new LinearLayout(this);
        contentColumn.setOrientation(LinearLayout.VERTICAL);
        contentColumn.setPadding(dp(14), dp(8), dp(14), dp(28));

        // 1. Hero Gauges Row
        LinearLayout heroRow = new LinearLayout(this);
        heroRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams hrLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hrLp.bottomMargin = dp(12);
        heroRow.setLayoutParams(hrLp);
        sectionOverviewAnchor = heroRow;

        cpuHeroCard = makeCard();
        cpuHeroCard.setGravity(Gravity.CENTER_HORIZONTAL);
        cpuHeroCard.setPadding(dp(10), dp(12), dp(10), dp(12));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cLp.rightMargin = dp(6);
        cpuHeroCard.setLayoutParams(cLp);

        cpuGauge = new GaugeView(this);
        cpuHeroCard.addView(cpuGauge, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(138)));

        cpuSourcePill = new TextView(this);
        cpuSourcePill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        cpuSourcePill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        cpuSourcePill.setPadding(dp(8), dp(3), dp(8), dp(3));
        cpuSourcePill.setGravity(Gravity.CENTER);
        cpuSourcePill.setSingleLine(true);
        cpuSourcePill.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        spLp.topMargin = dp(2);
        spLp.bottomMargin = dp(5);
        cpuHeroCard.addView(cpuSourcePill, spLp);

        cpuHeroMeta1 = makeCenteredMeta(12.5f, true);
        cpuHeroMeta2 = makeCenteredMeta(11f, false);
        cpuHeroCard.addView(cpuHeroMeta1);
        cpuHeroCard.addView(cpuHeroMeta2);

        ramHeroCard = makeCard();
        ramHeroCard.setGravity(Gravity.CENTER_HORIZONTAL);
        ramHeroCard.setPadding(dp(10), dp(12), dp(10), dp(12));
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rLp.leftMargin = dp(6);
        ramHeroCard.setLayoutParams(rLp);

        ramGauge = new GaugeView(this);
        ramHeroCard.addView(ramGauge, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(138)));

        // Spacer matching source pill height visually
        TextView ramTagSpacer = new TextView(this);
        ramTagSpacer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        ramTagSpacer.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        ramTagSpacer.setPadding(dp(8), dp(3), dp(8), dp(3));
        ramTagSpacer.setText("RAM");
        ramTagSpacer.setTag("ram_pill");
        LinearLayout.LayoutParams rpLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rpLp.topMargin = dp(2);
        rpLp.bottomMargin = dp(5);
        ramHeroCard.addView(ramTagSpacer, rpLp);

        ramHeroMeta1 = makeCenteredMeta(12.5f, true);
        ramHeroMeta2 = makeCenteredMeta(11f, false);
        ramHeroCard.addView(ramHeroMeta1);
        ramHeroCard.addView(ramHeroMeta2);

        heroRow.addView(cpuHeroCard);
        heroRow.addView(ramHeroCard);
        contentColumn.addView(heroRow);

        // 2. Processor / SoC Identity Card
        socCard = makeCardWithMargin();
        socSectionTitle = makeSectionTitle();
        socCard.addView(socSectionTitle);

        socMainTitle = new TextView(this);
        socMainTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        socMainTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        socMainTitle.setText("Loading...");
        LinearLayout.LayoutParams smLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        smLp.topMargin = dp(6);
        socCard.addView(socMainTitle, smLp);

        socSubBadge = new TextView(this);
        socSubBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        socSubBadge.setFontFeatureSettings("tnum");
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sbLp.topMargin = dp(2);
        sbLp.bottomMargin = dp(8);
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

        cpuMethodNoteView = new TextView(this);
        cpuMethodNoteView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        cpuMethodNoteView.setPadding(dp(10), dp(8), dp(10), dp(8));
        cpuMethodNoteView.setLineSpacing(dp(2), 1.0f);
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteLp.topMargin = dp(10);
        socCard.addView(cpuMethodNoteView, noteLp);

        contentColumn.addView(socCard);

        // 3. Live 60s History Sparklines
        cpuHistCard = makeCardWithMargin();
        LinearLayout cpuHistHead = new LinearLayout(this);
        cpuHistHead.setOrientation(LinearLayout.HORIZONTAL);
        cpuHistHead.setGravity(Gravity.CENTER_VERTICAL);
        cpuHistTitle = makeSectionTitle();
        cpuHistHead.addView(cpuHistTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        cpuHistStats = new TextView(this);
        cpuHistStats.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        cpuHistStats.setFontFeatureSettings("tnum");
        cpuHistHead.addView(cpuHistStats);
        cpuHistCard.addView(cpuHistHead);

        cpuSparkline = new SparklineView(this);
        LinearLayout.LayoutParams spkLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(76));
        spkLp.topMargin = dp(8);
        cpuHistCard.addView(cpuSparkline, spkLp);
        contentColumn.addView(cpuHistCard);

        ramHistCard = makeCardWithMargin();
        LinearLayout ramHistHead = new LinearLayout(this);
        ramHistHead.setOrientation(LinearLayout.HORIZONTAL);
        ramHistHead.setGravity(Gravity.CENTER_VERTICAL);
        ramHistTitle = makeSectionTitle();
        ramHistHead.addView(ramHistTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ramHistStats = new TextView(this);
        ramHistStats.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        ramHistStats.setFontFeatureSettings("tnum");
        ramHistHead.addView(ramHistStats);
        ramHistCard.addView(ramHistHead);

        ramSparkline = new SparklineView(this);
        LinearLayout.LayoutParams rspkLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(76));
        rspkLp.topMargin = dp(8);
        ramHistCard.addView(ramSparkline, rspkLp);
        contentColumn.addView(ramHistCard);

        // 4. Per-Core Frequencies Card
        coresCard = makeCardWithMargin();
        sectionCoresAnchor = coresCard;
        LinearLayout ch = new LinearLayout(this);
        ch.setOrientation(LinearLayout.HORIZONTAL);
        ch.setGravity(Gravity.CENTER_VERTICAL);
        coresSectionTitle = makeSectionTitle();
        ch.addView(coresSectionTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        coresHintView = new TextView(this);
        coresHintView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        ch.addView(coresHintView);
        coresCard.addView(ch);

        coresGridContainer = new LinearLayout(this);
        coresGridContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cgLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cgLp.topMargin = dp(10);
        coresCard.addView(coresGridContainer, cgLp);
        contentColumn.addView(coresCard);

        // 5. Memory & ZRAM Breakdown Card
        memCard = makeCardWithMargin();
        sectionMemoryAnchor = memCard;
        memSectionTitle = makeSectionTitle();
        memCard.addView(memSectionTitle);

        ramStackedBar = new StackedBarView(this);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(12));
        barLp.topMargin = dp(12);
        barLp.bottomMargin = dp(8);
        memCard.addView(ramStackedBar, barLp);

        LinearLayout legendRow = new LinearLayout(this);
        legendRow.setOrientation(LinearLayout.HORIZONTAL);
        legendRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams legLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        legLp.bottomMargin = dp(10);
        legendRow.setLayoutParams(legLp);

        legendUsedDot = new View(this);
        legendUsedText = makeLegendText();
        addLegendItem(legendRow, legendUsedDot, legendUsedText);

        legendCacheDot = new View(this);
        legendCacheText = makeLegendText();
        addLegendItem(legendRow, legendCacheDot, legendCacheText);

        legendFreeDot = new View(this);
        legendFreeText = makeLegendText();
        addLegendItem(legendRow, legendFreeDot, legendFreeText);
        memCard.addView(legendRow);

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
        LinearLayout.LayoutParams mdLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        mdLp.topMargin = dp(10);
        mdLp.bottomMargin = dp(10);
        memCard.addView(memDivider, mdLp);

        LinearLayout zramHead = new LinearLayout(this);
        zramHead.setOrientation(LinearLayout.HORIZONTAL);
        zramHead.setGravity(Gravity.CENTER_VERTICAL);
        zramHeaderTitle = new TextView(this);
        zramHeaderTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        zramHeaderTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        zramHead.addView(zramHeaderTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        zramHeaderValue = new TextView(this);
        zramHeaderValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        zramHeaderValue.setFontFeatureSettings("tnum");
        zramHead.addView(zramHeaderValue);
        memCard.addView(zramHead);

        zramBar = new StackedBarView(this);
        LinearLayout.LayoutParams zbLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(9));
        zbLp.topMargin = dp(6);
        zbLp.bottomMargin = dp(5);
        memCard.addView(zramBar, zbLp);

        zramNoteView = new TextView(this);
        zramNoteView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        memCard.addView(zramNoteView);

        appMemDivider = makeDivider();
        LinearLayout.LayoutParams adLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        adLp.topMargin = dp(10);
        adLp.bottomMargin = dp(8);
        memCard.addView(appMemDivider, adLp);

        appMemTitle = new TextView(this);
        appMemTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        appMemTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        memCard.addView(appMemTitle);

        rowAppJava = addKvRow(memCard, memRows, true);
        rowAppNative = addKvRow(memCard, memRows, false);
        contentColumn.addView(memCard);

        // 6. Thermal, Storage & Device Info Card
        deviceCard = makeCardWithMargin();
        sectionDeviceAnchor = deviceCard;
        deviceSectionTitle = makeSectionTitle();
        deviceCard.addView(deviceSectionTitle);

        rowThermalStatus = addKvRow(deviceCard, deviceRows, true);
        rowThermalHeadroom = addKvRow(deviceCard, deviceRows, true);
        rowCpuSensor = addKvRow(deviceCard, deviceRows, true);
        rowBattTemp = addKvRow(deviceCard, deviceRows, true);
        rowBattLevel = addKvRow(deviceCard, deviceRows, true);
        rowStorage = addKvRow(deviceCard, deviceRows, true);
        rowDeviceModel = addKvRow(deviceCard, deviceRows, true);
        rowAndroidVer = addKvRow(deviceCard, deviceRows, true);
        rowSecPatch = addKvRow(deviceCard, deviceRows, true);
        rowKernel = addKvRow(deviceCard, deviceRows, true);
        rowUptime = addKvRow(deviceCard, deviceRows, false);

        copyReportBtn = new TextView(this);
        copyReportBtn.setGravity(Gravity.CENTER);
        copyReportBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        copyReportBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        copyReportBtn.setPadding(dp(14), dp(11), dp(14), dp(11));
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = dp(12);
        copyReportBtn.setLayoutParams(btnLp);
        copyReportBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copySpecsToClipboard();
            }
        });
        deviceCard.addView(copyReportBtn);
        contentColumn.addView(deviceCard);

        footerOfflineNote = new TextView(this);
        footerOfflineNote.setGravity(Gravity.CENTER);
        footerOfflineNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fLp.topMargin = dp(4);
        fLp.bottomMargin = dp(8);
        contentColumn.addView(footerOfflineNote, fLp);

        scrollView.addView(contentColumn);
        rootContainer.addView(scrollView);
        setContentView(rootContainer);
    }

    private void scrollToSection(int index) {
        final View target;
        if (index == 1) target = sectionCoresAnchor;
        else if (index == 2) target = sectionMemoryAnchor;
        else if (index == 3) target = sectionDeviceAnchor;
        else target = sectionOverviewAnchor;

        if (target == null || scrollView == null) return;
        activeSection = index;
        for (int i = 0; i < navChips.length; i++) {
            boolean active = (i == index);
            navChips[i].setBackground(roundRect(
                active ? palette.chipActiveBg : palette.surface,
                dp(16),
                active ? 0 : palette.border,
                active ? 0 : dp(1)));
            navChips[i].setTextColor(active ? palette.chipActiveText : palette.textSecondary);
        }
        scrollView.post(new Runnable() {
            @Override
            public void run() {
                scrollView.smoothScrollTo(0, Math.max(0, target.getTop() - dp(6)));
            }
        });
    }

    private void ensureCoreTiles(int coreCount) {
        if (coreTiles.size() == coreCount) return;
        coresGridContainer.removeAllViews();
        coreTiles.clear();

        int cols = 2;
        for (int i = 0; i < coreCount; i += cols) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(8);
            row.setLayoutParams(rLp);

            for (int c = 0; c < cols; c++) {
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
            coresGridContainer.addView(row);
        }
        styleCoreTiles();
    }

    private CoreTile makeCoreTile(int index) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(10), dp(9), dp(10), dp(9));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(strings.coreLabel(index));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setFontFeatureSettings("tnum");
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView role = new TextView(this);
        role.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f);
        role.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        role.setPadding(dp(5), dp(1), dp(5), dp(1));
        role.setLetterSpacing(0.05f);
        top.addView(role);
        box.addView(top);

        TextView arch = new TextView(this);
        arch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        arch.setSingleLine(true);
        arch.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams archLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        archLp.topMargin = dp(1);
        archLp.bottomMargin = dp(6);
        box.addView(arch, archLp);

        CoreBarView bar = new CoreBarView(this);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(7));
        barLp.bottomMargin = dp(5);
        box.addView(bar, barLp);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);

        TextView freq = new TextView(this);
        freq.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        freq.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        freq.setFontFeatureSettings("tnum");
        bottom.addView(freq, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView pct = new TextView(this);
        pct.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        pct.setFontFeatureSettings("tnum");
        bottom.addView(pct);

        box.addView(bottom);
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

    private void applyThemeAndStrings() {
        rootContainer.setBackgroundColor(palette.bg);
        for (LinearLayout card : allCards) {
            card.setBackground(roundRect(palette.surface, dp(18), palette.border, dp(1)));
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

        String[] chipLabels = {
            strings.chipOverview(), strings.chipCpu(), strings.chipMemory(), strings.chipDevice()
        };
        for (int i = 0; i < navChips.length; i++) {
            navChips[i].setText(chipLabels[i]);
            boolean active = (i == activeSection);
            navChips[i].setBackground(roundRect(
                active ? palette.chipActiveBg : palette.surface,
                dp(16),
                active ? 0 : palette.border,
                active ? 0 : dp(1)));
            navChips[i].setTextColor(active ? palette.chipActiveText : palette.textSecondary);
        }

        cpuGauge.setStyle(palette, strings.cpuTitle(), palette.cpuAccent);
        ramGauge.setStyle(palette, strings.ramTitle(), palette.ramAccent);

        cpuHeroMeta1.setTextColor(palette.textPrimary);
        cpuHeroMeta2.setTextColor(palette.textSecondary);
        ramHeroMeta1.setTextColor(palette.textPrimary);
        ramHeroMeta2.setTextColor(palette.textSecondary);

        View ramPill = rootContainer.findViewWithTag("ram_pill");
        if (ramPill instanceof TextView) {
            TextView tv = (TextView) ramPill;
            tv.setTextColor(palette.ramAccent);
            tv.setBackground(roundRect(palette.ramSoft, dp(10), 0, 0));
            tv.setText("ActivityManager");
        }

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
        cpuMethodNoteView.setTextColor(palette.textSecondary);
        cpuMethodNoteView.setBackground(roundRect(palette.badgeBg, dp(10), palette.border, dp(1)));

        cpuHistTitle.setText(strings.cpuHistoryTitle());
        cpuHistTitle.setTextColor(palette.cpuAccent);
        cpuHistStats.setTextColor(palette.textSecondary);
        cpuSparkline.setStyle(palette, palette.cpuAccent);

        ramHistTitle.setText(strings.ramHistoryTitle());
        ramHistTitle.setTextColor(palette.ramAccent);
        ramHistStats.setTextColor(palette.textSecondary);
        ramSparkline.setStyle(palette, palette.ramAccent);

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

        deviceSectionTitle.setText(strings.deviceSection());
        deviceSectionTitle.setTextColor(palette.amber);
        rowThermalStatus.keyView.setText(strings.labelThermalStatus());
        rowThermalHeadroom.keyView.setText(strings.labelThermalHeadroom());
        rowCpuSensor.keyView.setText(strings.labelCpuZoneTemp());
        rowBattTemp.keyView.setText(strings.labelBatteryTemp());
        rowBattLevel.keyView.setText(strings.labelBatteryLevel());
        rowStorage.keyView.setText(strings.labelStorage());
        rowDeviceModel.keyView.setText(strings.labelDeviceModel());
        rowAndroidVer.keyView.setText(strings.labelAndroidVer());
        rowSecPatch.keyView.setText(strings.labelSecPatch());
        rowKernel.keyView.setText(strings.labelKernel());
        rowUptime.keyView.setText(strings.labelUptime());
        styleKvRows(deviceRows);

        copyReportBtn.setText(strings.copyReport());
        copyReportBtn.setTextColor(palette.cpuAccent);
        copyReportBtn.setBackground(roundRect(palette.cpuSoft, dp(12), palette.cpuAccent, dp(1)));

        footerOfflineNote.setText(strings.offlineBadge());
        footerOfflineNote.setTextColor(palette.textMuted);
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
        String text = (ms == 500L) ? "0.5s" : (ms == 2000L ? "2s" : "1s");
        rateBtn.setText(text);
    }

    private void renderSnapshot(TelemetrySnapshot snap, boolean recordHistory) {
        lastSnapshot = snap;
        StaticCpuSpec spec = snap.staticCpu;
        CpuSnapshot cpu = snap.cpu;
        RamSnapshot ram = snap.ram;
        ThermalSnapshot th = snap.thermal;
        DeviceSnapshot dev = snap.device;

        // 1. Hero Gauges
        cpuGauge.setPercent(cpu.usagePercent, recordHistory);
        ramGauge.setPercent(ram.usedPercent, recordHistory);

        String srcText;
        int srcColor;
        int srcBg;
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

        cpuHeroMeta1.setText(cpu.peakCurFreqKHz > 0
            ? SystemTelemetry.formatFreq(cpu.peakCurFreqKHz)
            : strings.coresSuffix(cpu.totalCores));
        cpuHeroMeta2.setText(cpu.onlineCores + "/" + cpu.totalCores + " " + (useMalayalam ? "ഓൺലൈൻ" : "online")
            + (cpu.avgCurFreqKHz > 0 ? " · avg " + SystemTelemetry.formatFreq(cpu.avgCurFreqKHz) : ""));

        ramHeroMeta1.setText(strings.usedOfTotal(
            SystemTelemetry.formatShortGb(ram.usedBytes),
            SystemTelemetry.formatShortGb(ram.totalBytes)));
        ramHeroMeta2.setText(strings.freeLabel(SystemTelemetry.formatShortGb(ram.availBytes)));

        // 2. SoC & Processor Identity
        socMainTitle.setText(spec.socDisplayName);
        String sub = spec.primaryAbi;
        if (!spec.socRawModel.isEmpty() && !spec.socDisplayName.contains(spec.socRawModel)) {
            sub = spec.socRawModel + "  ·  " + sub;
        }
        socSubBadge.setText(sub);

        setRow(rowSocRaw, spec.socRawModel.isEmpty() ? strings.labelUnknown() : spec.socRawModel);
        setRow(rowSocVendor, spec.socManufacturer.isEmpty() ? strings.labelUnknown() : spec.socManufacturer);
        setRow(rowSocArch, spec.allAbis.isEmpty() ? spec.primaryAbi : spec.allAbis);
        setRow(rowSocTopology, spec.topologySummary);
        if (spec.globalMaxFreqKHz > 0) {
            String range = (spec.globalMinFreqKHz > 0 ? SystemTelemetry.formatFreq(spec.globalMinFreqKHz) : "?")
                + " – " + SystemTelemetry.formatFreq(spec.globalMaxFreqKHz);
            setRow(rowSocClockRange, range);
        } else {
            setRow(rowSocClockRange, strings.labelUnknown());
        }
        setRow(rowSocPeak, cpu.peakCurFreqKHz > 0 ? SystemTelemetry.formatFreq(cpu.peakCurFreqKHz) : strings.labelUnknown());
        setRow(rowSocOnline, cpu.onlineCores + " / " + cpu.totalCores);
        cpuMethodNoteView.setVisibility(cpu.source == CpuSource.PROC_STAT ? View.GONE : View.VISIBLE);
        setRowOptional(rowSocBogo, spec.bogoMips);
        setRowOptional(rowSocGpu, spec.gpuRenderer);

        // 3. History Sparklines
        if (recordHistory) {
            cpuSparkline.push(cpu.usagePercent);
            ramSparkline.push(ram.usedPercent);
        }
        cpuHistStats.setText(String.format(Locale.US, "%s %.0f%% · %s %.0f%% · %s %.0f%%",
            strings.statMin(), cpuSparkline.getMin(),
            strings.statAvg(), cpuSparkline.getAvg(),
            strings.statPeak(), cpuSparkline.getMax()));
        ramHistStats.setText(String.format(Locale.US, "%s %.0f%% · %s %.0f%% · %s %.0f%%",
            strings.statMin(), ramSparkline.getMin(),
            strings.statAvg(), ramSparkline.getAvg(),
            strings.statPeak(), ramSparkline.getMax()));

        // 4. Per-Core Live Frequencies
        ensureCoreTiles(cpu.cores.size());
        for (int i = 0; i < cpu.cores.size(); i++) {
            CoreInfo c = cpu.cores.get(i);
            CoreTile t = coreTiles.get(i);
            t.titleView.setText(strings.coreLabel(c.index));

            int roleColor = palette.textSecondary;
            String roleText = c.role;
            if ("PRIME".equals(c.role)) {
                roleText = strings.rolePrime();
                roleColor = palette.coral;
            } else if ("BIG".equals(c.role)) {
                roleText = strings.roleBig();
                roleColor = palette.cpuAccent;
            } else if ("LITTLE".equals(c.role)) {
                roleText = strings.roleLittle();
                roleColor = palette.ramAccent;
            }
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
                int fillColor = palette.usageColor(c.loadPercent, palette.cpuAccent);
                t.freqView.setText(SystemTelemetry.formatFreq(c.curFreqKHz));
                t.freqView.setTextColor(palette.textPrimary);
                t.pctView.setText(String.format(Locale.US, "%.0f%%", c.loadPercent));
                t.barView.setProgress(c.loadPercent / 100f, fillColor, palette.trackBg);
            }
        }

        // 5. Memory & ZRAM Breakdown
        long total = Math.max(1L, ram.totalBytes);
        long cacheTotal = 0L;
        if (ram.cachedBytes > 0) cacheTotal += ram.cachedBytes;
        if (ram.buffersBytes > 0) cacheTotal += ram.buffersBytes;

        float usedFrac;
        float cacheFrac;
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

        int barColor = palette.usageColor(ram.usedPercent, palette.ramAccent);
        ramStackedBar.setData(usedFrac, barColor, cacheFrac, palette.cacheAccent, palette.trackBg);

        setRow(rowMemUsable, SystemTelemetry.formatBytes(ram.totalBytes));
        setRow(rowMemTier, SystemTelemetry.estimatePhysicalRamTier(ram.totalBytes));
        setRow(rowMemAvail, SystemTelemetry.formatBytes(ram.availBytes));
        setRow(rowMemUsedActive, SystemTelemetry.formatBytes(ram.usedBytes)
            + String.format(Locale.US, " (%.1f%%)", ram.usedPercent));
        setRow(rowMemThreshold, ram.thresholdBytes > 0 ? SystemTelemetry.formatBytes(ram.thresholdBytes) : strings.labelUnknown());
        setRow(rowMemStatus, ram.lowMemory ? strings.statusLow() : strings.statusNormal());
        rowMemStatus.valView.setTextColor(ram.lowMemory ? palette.coral : palette.ramAccent);

        if (ram.swapTotalBytes > 0 && ram.swapFreeBytes >= 0) {
            long swapUsed = Math.max(0L, ram.swapTotalBytes - ram.swapFreeBytes);
            float swapPct = (swapUsed * 100f) / (float) ram.swapTotalBytes;
            zramHeaderValue.setText(SystemTelemetry.formatBytes(swapUsed) + " / "
                + SystemTelemetry.formatBytes(ram.swapTotalBytes)
                + String.format(Locale.US, " (%.0f%%)", swapPct));
            zramBar.setData(swapUsed / (float) ram.swapTotalBytes, palette.swapAccent, 0f, 0, palette.trackBg);
        } else {
            zramHeaderValue.setText(strings.labelNoSwap());
            zramBar.setData(0f, palette.swapAccent, 0f, 0, palette.trackBg);
        }

        setRow(rowAppJava, SystemTelemetry.formatBytes(ram.appJavaUsedBytes) + " / " + SystemTelemetry.formatBytes(ram.appJavaMaxBytes));
        setRow(rowAppNative, SystemTelemetry.formatBytes(ram.appNativeAllocBytes));

        // 6. Thermal, Storage & Device
        setRowOptional(rowThermalStatus, thermalStatusText(th.thermalStatus));
        if (th.thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE) {
            rowThermalStatus.valView.setTextColor(palette.coral);
        } else if (th.thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE) {
            rowThermalStatus.valView.setTextColor(palette.amber);
        } else {
            rowThermalStatus.valView.setTextColor(palette.ramAccent);
        }

        setRowOptional(rowThermalHeadroom, Float.isNaN(th.thermalHeadroom)
            ? "" : String.format(Locale.US, "%.2f", th.thermalHeadroom));
        setRowOptional(rowCpuSensor, Float.isNaN(th.cpuZoneTempC)
            ? "" : String.format(Locale.US, "%.1f °C (%s)", th.cpuZoneTempC, th.cpuZoneName));
        setRowOptional(rowBattTemp, Float.isNaN(th.batteryTempC)
            ? "" : String.format(Locale.US, "%.1f °C", th.batteryTempC));
        if (th.batteryLevel >= 0) {
            setRow(rowBattLevel, th.batteryLevel + "%" + (th.charging ? " · " + strings.labelCharging() : ""));
        } else {
            rowBattLevel.row.setVisibility(View.GONE);
        }

        if (dev.storageTotalBytes > 0) {
            long sUsed = Math.max(0L, dev.storageTotalBytes - dev.storageFreeBytes);
            setRow(rowStorage, SystemTelemetry.formatShortGb(sUsed) + " / " + SystemTelemetry.formatShortGb(dev.storageTotalBytes)
                + " (" + strings.freeLabel(SystemTelemetry.formatShortGb(dev.storageFreeBytes)) + ")");
        } else {
            rowStorage.row.setVisibility(View.GONE);
        }
        setRow(rowDeviceModel, dev.deviceName);
        setRow(rowAndroidVer, "Android " + dev.androidVersion + " (API " + dev.apiLevel + ")");
        setRowOptional(rowSecPatch, dev.securityPatch);
        setRowOptional(rowKernel, dev.kernelVersion);
        setRow(rowUptime, SystemTelemetry.formatUptime(dev.uptimeMs));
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
        ThermalSnapshot t = lastSnapshot.thermal;
        DeviceSnapshot d = lastSnapshot.device;

        StringBuilder sb = new StringBuilder();
        sb.append("PulseSpec Device Report\n");
        sb.append("-----------------------\n");
        sb.append("Device: ").append(d.deviceName).append('\n');
        sb.append("OS: Android ").append(d.androidVersion).append(" (API ").append(d.apiLevel).append(")\n");
        sb.append("SoC: ").append(s.socDisplayName);
        if (!s.socRawModel.isEmpty()) sb.append(" (").append(s.socRawModel).append(")");
        sb.append('\n');
        sb.append("Arch: ").append(s.allAbis).append('\n');
        sb.append("Cores: ").append(c.onlineCores).append('/').append(c.totalCores).append(" (").append(s.topologySummary).append(")\n");
        sb.append("CPU Usage: ").append(String.format(Locale.US, "%.1f%%", c.usagePercent))
            .append(" [").append(c.source.name()).append("]\n");
        if (c.peakCurFreqKHz > 0) {
            sb.append("Peak Clock: ").append(SystemTelemetry.formatFreq(c.peakCurFreqKHz)).append('\n');
        }
        if (!s.gpuRenderer.isEmpty()) {
            sb.append("GPU: ").append(s.gpuRenderer).append('\n');
        }
        sb.append("RAM: ").append(SystemTelemetry.formatBytes(r.usedBytes))
            .append(" / ").append(SystemTelemetry.formatBytes(r.totalBytes))
            .append(String.format(Locale.US, " (%.1f%%)", r.usedPercent))
            .append(" — Est. ").append(SystemTelemetry.estimatePhysicalRamTier(r.totalBytes)).append('\n');
        if (r.swapTotalBytes > 0 && r.swapFreeBytes >= 0) {
            long su = Math.max(0L, r.swapTotalBytes - r.swapFreeBytes);
            sb.append("ZRAM/Swap: ").append(SystemTelemetry.formatBytes(su))
                .append(" / ").append(SystemTelemetry.formatBytes(r.swapTotalBytes)).append('\n');
        }
        if (!Float.isNaN(t.batteryTempC)) {
            sb.append("Battery Temp: ").append(String.format(Locale.US, "%.1f °C", t.batteryTempC)).append('\n');
        }
        if (!Float.isNaN(t.cpuZoneTempC)) {
            sb.append("SoC Sensor Temp: ").append(String.format(Locale.US, "%.1f °C (%s)", t.cpuZoneTempC, t.cpuZoneName)).append('\n');
        }
        sb.append("Kernel: ").append(d.kernelVersion).append('\n');
        sb.append("Uptime: ").append(SystemTelemetry.formatUptime(d.uptimeMs)).append('\n');

        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("PulseSpec Report", sb.toString()));
            Toast.makeText(this, strings.copiedToast(), Toast.LENGTH_SHORT).show();
        }
    }

    // --- UI Construction Helpers ---

    private TextView makeHeaderBtn(View.OnClickListener listener) {
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(6), dp(8), dp(6));
        tv.setMinWidth(dp(32));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(4);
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
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        allCards.add(card);
        return card;
    }

    private LinearLayout makeCardWithMargin() {
        LinearLayout card = makeCard();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);
        return card;
    }

    private TextView makeSectionTitle() {
        TextView tv = new TextView(this);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setLetterSpacing(0.08f);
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
        row.setPadding(0, dp(7), 0, dp(7));

        TextView k = new TextView(this);
        k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        LinearLayout.LayoutParams kLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.44f);
        row.addView(k, kLp);

        TextView v = new TextView(this);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setGravity(Gravity.END);
        v.setFontFeatureSettings("tnum");
        v.setText("--");
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.56f);
        row.addView(v, vLp);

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
        if (strokePx > 0) {
            gd.setStroke(strokePx, strokeColor);
        }
        return gd;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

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
            try {
                window.setNavigationBarContrastEnforced(enforced);
            } catch (Throwable ignored) {
            }
        }
    }

    private static final class Api30Ui {
        static void setDecorFitsSystemWindows(Window window, boolean fits) {
            try {
                window.setDecorFitsSystemWindows(fits);
            } catch (Throwable ignored) {
            }
        }

        static void setLightSystemBars(Window window, boolean light) {
            try {
                WindowInsetsController ctrl = window.getInsetsController();
                if (ctrl != null) {
                    int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    ctrl.setSystemBarsAppearance(light ? mask : 0, mask);
                }
            } catch (Throwable ignored) {
            }
        }

        static int[] getSafeInsets(WindowInsets insets) {
            Insets sys = insets.getInsets(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            return new int[] { sys.left, sys.top, sys.right, sys.bottom };
        }
    }
}
