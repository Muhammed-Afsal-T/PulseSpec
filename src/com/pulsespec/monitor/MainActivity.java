package com.pulsespec.monitor;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.screen.AppsScreen;
import com.pulsespec.monitor.screen.BatteryScreen;
import com.pulsespec.monitor.screen.ButtonTestScreen;
import com.pulsespec.monitor.screen.CameraDetailScreen;
import com.pulsespec.monitor.screen.CpuDetailScreen;
import com.pulsespec.monitor.screen.DeviceDetailScreen;
import com.pulsespec.monitor.screen.DisplayDetailScreen;
import com.pulsespec.monitor.screen.DrmCodecsScreen;
import com.pulsespec.monitor.screen.MemoryDetailScreen;
import com.pulsespec.monitor.screen.NetworkScreen;
import com.pulsespec.monitor.screen.OverviewScreen;
import com.pulsespec.monitor.screen.Screen;
import com.pulsespec.monitor.screen.ScreenNavigator;
import com.pulsespec.monitor.screen.ScreenTestScreen;
import com.pulsespec.monitor.screen.SensorsScreen;
import com.pulsespec.monitor.screen.SettingsScreen;
import com.pulsespec.monitor.screen.SpeakerTestScreen;
import com.pulsespec.monitor.screen.StorageDetailScreen;
import com.pulsespec.monitor.screen.ToolsScreen;
import com.pulsespec.monitor.screen.TouchTestScreen;
import com.pulsespec.monitor.screen.VibrationTestScreen;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.SafeLog;
import com.pulsespec.monitor.ui.UiFactory;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * PulseSpec 2.1 host Activity: 5 calm tabs (Overview, Battery, Network, Tools, Apps),
 * lazy detail & diagnostic screens, back-stack handling, uiMode refresh, floating overlay,
 * SAF APK export, and background sampling updating only the visible screen.
 */
public final class MainActivity extends Activity implements ScreenNavigator {

    private static final String PREFS_NAME = "pulsespec_prefs";
    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_INTERVAL = "poll_interval_ms";
    private static final String KEY_NET_BITS = "net_as_bits";
    private static final String KEY_LIVE = "live_updates";
    private static final String KEY_DUAL_CELL = "dual_cell";
    private static final String KEY_USAGE_DISMISSED = "usage_prompt_dismissed";

    private static final int REQ_EXPORT_APK = 4001;

    private SharedPreferences prefs;
    private int themeMode = AppTheme.MODE_SYSTEM;
    private long refreshRateMs = 1000L;
    private boolean netAsBits = false;
    private boolean liveEnabled = true;
    private boolean dualCellEnabled = false;
    private boolean usagePromptDismissed = false;
    private boolean isForeground = false;
    private String appVersion = "2.1.0";
    private int lastNightMask = -1;
    private String pendingExportPackage = null;

    private AppTheme theme;
    private SystemTelemetry telemetry;
    private final TelemetryHistory history = new TelemetryHistory();
    private volatile TelemetrySnapshot lastSnapshot;

    private HandlerThread workerThread;
    private Handler workerHandler;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private LinearLayout root;
    private FrameLayout screenHost;
    private View navDivider;
    private LinearLayout bottomNav;
    private final LinearLayout[] navItems = new LinearLayout[5];
    private final ImageView[] navIcons = new ImageView[5];
    private final TextView[] navLabels = new TextView[5];

    private final Screen[] tabScreens = new Screen[5];
    private ToolsScreen toolsScreen;
    private AppsScreen appsScreen;

    private CpuDetailScreen cpuScreen;
    private MemoryDetailScreen memoryScreen;
    private StorageDetailScreen storageScreen;
    private DeviceDetailScreen deviceScreen;
    private SettingsScreen settingsScreen;
    private DisplayDetailScreen displayScreen;
    private CameraDetailScreen cameraScreen;
    private DrmCodecsScreen drmCodecsScreen;
    private SensorsScreen sensorsScreen;
    private ScreenTestScreen screenTestScreen;
    private TouchTestScreen touchTestScreen;
    private SpeakerTestScreen speakerTestScreen;
    private VibrationTestScreen vibrationTestScreen;
    private ButtonTestScreen buttonTestScreen;

    private int activeTab = TAB_OVERVIEW;
    private int activeDetail = -1;
    private Screen currentScreen;

    private int safeBottomInset = 0;

    private final Runnable sampleRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isForeground || !liveEnabled || telemetry == null) return;
            try {
                final TelemetrySnapshot snap = telemetry.sample();
                lastSnapshot = snap;
                history.record(snap, refreshRateMs);
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
                        if (currentScreen != null) {
                            try {
                                currentScreen.render(snap, history, true);
                            } catch (Throwable t) {
                                SafeLog.warn("render", t);
                            }
                        }
                    }
                });
            } catch (Throwable t) {
                SafeLog.warn("sample", t);
            }
            if (isForeground && liveEnabled && workerHandler != null) {
                workerHandler.postDelayed(this, refreshRateMs);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            themeMode = prefs.getInt(KEY_THEME_MODE, AppTheme.MODE_SYSTEM);
            refreshRateMs = prefs.getLong(KEY_INTERVAL, 1000L);
            netAsBits = prefs.getBoolean(KEY_NET_BITS, false);
            liveEnabled = prefs.getBoolean(KEY_LIVE, true);
            dualCellEnabled = prefs.getBoolean(KEY_DUAL_CELL, false);
            usagePromptDismissed = prefs.getBoolean(KEY_USAGE_DISMISSED, false);
            lastNightMask = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;

            try {
                PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
                if (pi != null && pi.versionName != null) appVersion = pi.versionName;
            } catch (Throwable ignored) {
            }

            theme = AppTheme.create(this, themeMode);
            telemetry = new SystemTelemetry(this);
            telemetry.setDualCellEnabled(dualCellEnabled);

            workerThread = new HandlerThread("pulsespec-sampler");
            workerThread.start();
            workerHandler = new Handler(workerThread.getLooper());

            buildUi();
            configureEdgeToEdge();
        } catch (Throwable t) {
            SafeLog.warn("onCreate", t);
            showMinimalFallbackError();
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        try {
            int newMask = newConfig.uiMode & Configuration.UI_MODE_NIGHT_MASK;
            if (themeMode == AppTheme.MODE_SYSTEM && newMask != lastNightMask) {
                lastNightMask = newMask;
                reapplyTheme();
            }
        } catch (Throwable t) {
            SafeLog.warn("onConfigurationChanged", t);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        isForeground = true;
        try {
            if (appsScreen != null) appsScreen.onResumeCheck();
            if (toolsScreen != null) toolsScreen.syncOverlaySwitch();
            if (activeDetail == DETAIL_SENSORS && sensorsScreen != null) sensorsScreen.startListening();
            startSamplingImmediate();
        } catch (Throwable t) {
            SafeLog.warn("onResume", t);
        }
    }

    @Override
    protected void onPause() {
        isForeground = false;
        if (workerHandler != null) workerHandler.removeCallbacks(sampleRunnable);
        stopAllScreenAnimations();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        isForeground = false;
        mainHandler.removeCallbacksAndMessages(null);
        stopAllScreenAnimations();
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

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (activeDetail == DETAIL_BUTTON_TEST && buttonTestScreen != null) {
            if (buttonTestScreen.handleKeyDown(keyCode)) {
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (appsScreen != null && appsScreen.dismissSheetIfOpen()) {
            return;
        }
        if (activeDetail != -1) {
            goBack();
            return;
        }
        if (activeTab != TAB_OVERVIEW) {
            switchTab(TAB_OVERVIEW);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_EXPORT_APK && resultCode == RESULT_OK
            && data != null && data.getData() != null && pendingExportPackage != null) {
            final Uri destUri = data.getData();
            final String pkg = pendingExportPackage;
            pendingExportPackage = null;
            if (workerHandler != null) {
                workerHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        boolean ok = copyApkToUri(pkg, destUri);
                        final int msg = ok ? R.string.apps_apk_saved : R.string.apps_apk_error;
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
                            }
                        });
                    }
                });
            }
        }
    }

    private boolean copyApkToUri(String pkg, Uri destUri) {
        InputStream in = null;
        OutputStream out = null;
        try {
            ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
            if (ai == null || ai.sourceDir == null) return false;
            File src = new File(ai.sourceDir);
            if (!src.exists()) return false;
            in = new FileInputStream(src);
            out = getContentResolver().openOutputStream(destUri);
            if (out == null) return false;
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            out.flush();
            return true;
        } catch (Throwable t) {
            SafeLog.warn("exportApk", t);
            return false;
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
            if (out != null) try { out.close(); } catch (Throwable ignored) {}
        }
    }

    private void buildUi() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.background);
        root.setLayoutParams(new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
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
                    safeBottomInset = pad[3];
                    v.setPadding(pad[0], pad[1], pad[2], 0);
                    applyBottomPadding();
                } catch (Throwable ignored) {
                }
                return insets;
            }
        });

        screenHost = new FrameLayout(this);
        screenHost.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        tabScreens[TAB_OVERVIEW] = new OverviewScreen(this, theme, this);
        tabScreens[TAB_BATTERY] = new BatteryScreen(this, theme, this);
        tabScreens[TAB_NETWORK] = new NetworkScreen(this, theme, this);
        toolsScreen = new ToolsScreen(this, theme, this);
        tabScreens[TAB_TOOLS] = toolsScreen;
        appsScreen = new AppsScreen(this, theme, this, telemetry.getAppsMonitor(), mainHandler, workerHandler);
        tabScreens[TAB_APPS] = appsScreen;

        for (int i = 0; i < tabScreens.length; i++) {
            View v = tabScreens[i].getView();
            v.setVisibility(i == TAB_OVERVIEW ? View.VISIBLE : View.GONE);
            screenHost.addView(v, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        currentScreen = tabScreens[TAB_OVERVIEW];
        root.addView(screenHost);

        navDivider = new View(this);
        navDivider.setBackgroundColor(theme.hairline);
        root.addView(navDivider, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, theme.dp(0.75f))));

        bottomNav = buildBottomNav();
        root.addView(bottomNav);

        styleBottomNav();
        setContentView(root);
    }

    private LinearLayout buildBottomNav() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(theme.background);
        bar.setPadding(theme.dp(AppTheme.S4), theme.dp(AppTheme.S8),
            theme.dp(AppTheme.S4), theme.dp(AppTheme.S8));

        int[] icons = {
            R.drawable.ic_nav_overview,
            R.drawable.ic_nav_battery,
            R.drawable.ic_nav_network,
            R.drawable.ic_nav_tools,
            R.drawable.ic_nav_apps
        };
        int[] labels = {
            R.string.nav_overview,
            R.string.nav_battery,
            R.string.nav_network,
            R.string.nav_tools,
            R.string.nav_apps
        };

        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setMinimumHeight(theme.dp(AppTheme.TOUCH_MIN));
            item.setPadding(theme.dp(2), theme.dp(AppTheme.S4), theme.dp(2), theme.dp(AppTheme.S4));
            item.setClickable(true);
            item.setFocusable(true);
            item.setBackground(theme.rippleRow(AppTheme.R_CONTROL));
            item.setContentDescription(getString(labels[i]));
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { switchTab(idx); }
            });

            ImageView iv = new ImageView(this);
            iv.setImageDrawable(theme.icon(this, icons[i], theme.textTertiary));
            iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            item.addView(iv, new LinearLayout.LayoutParams(theme.dp(22), theme.dp(22)));

            TextView tv = new TextView(this);
            tv.setText(getString(labels[i]));
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, AppTheme.T_MIN);
            tv.setSingleLine(true);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tLp.topMargin = theme.dp(2);
            item.addView(tv, tLp);

            navItems[i] = item;
            navIcons[i] = iv;
            navLabels[i] = tv;
            bar.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return bar;
    }

    private void applyBottomPadding() {
        if (bottomNav != null) {
            bottomNav.setPadding(theme.dp(AppTheme.S4), theme.dp(AppTheme.S8),
                theme.dp(AppTheme.S4), theme.dp(AppTheme.S8) + safeBottomInset);
        }
        if (activeDetail != -1 && activeDetail != DETAIL_SCREEN_TEST && screenHost != null) {
            screenHost.setPadding(0, 0, 0, safeBottomInset);
        } else if (screenHost != null) {
            screenHost.setPadding(0, 0, 0, 0);
        }
    }

    private void styleBottomNav() {
        if (bottomNav == null) return;
        bottomNav.setBackgroundColor(theme.background);
        navDivider.setBackgroundColor(theme.hairline);
        int[] icons = {
            R.drawable.ic_nav_overview,
            R.drawable.ic_nav_battery,
            R.drawable.ic_nav_network,
            R.drawable.ic_nav_tools,
            R.drawable.ic_nav_apps
        };
        for (int i = 0; i < 5; i++) {
            boolean active = (i == activeTab && activeDetail == -1);
            int color = active ? theme.accent : theme.textTertiary;
            navIcons[i].setImageDrawable(theme.icon(this, icons[i], color));
            navLabels[i].setTextColor(color);
            navLabels[i].setTypeface(active ? theme.fontMedium : theme.fontRegular);
            navItems[i].setSelected(active);
            navItems[i].setBackground(theme.rippleRow(AppTheme.R_CONTROL));
        }
    }

    private Screen getOrCreateDetail(int detailId) {
        switch (detailId) {
            case DETAIL_CPU:
                if (cpuScreen == null) { cpuScreen = new CpuDetailScreen(this, theme, this); addDetailView(cpuScreen.getView()); }
                return cpuScreen;
            case DETAIL_MEMORY:
                if (memoryScreen == null) { memoryScreen = new MemoryDetailScreen(this, theme, this); addDetailView(memoryScreen.getView()); }
                return memoryScreen;
            case DETAIL_STORAGE:
                if (storageScreen == null) { storageScreen = new StorageDetailScreen(this, theme, this); addDetailView(storageScreen.getView()); }
                return storageScreen;
            case DETAIL_DEVICE:
                if (deviceScreen == null) { deviceScreen = new DeviceDetailScreen(this, theme, this); addDetailView(deviceScreen.getView()); }
                return deviceScreen;
            case DETAIL_DISPLAY:
                if (displayScreen == null) { displayScreen = new DisplayDetailScreen(this, theme, this); addDetailView(displayScreen.getView()); }
                return displayScreen;
            case DETAIL_CAMERA:
                if (cameraScreen == null) { cameraScreen = new CameraDetailScreen(this, theme, this); addDetailView(cameraScreen.getView()); }
                return cameraScreen;
            case DETAIL_DRM_CODECS:
                if (drmCodecsScreen == null) { drmCodecsScreen = new DrmCodecsScreen(this, theme, this); addDetailView(drmCodecsScreen.getView()); }
                return drmCodecsScreen;
            case DETAIL_SENSORS:
                if (sensorsScreen == null) { sensorsScreen = new SensorsScreen(this, theme, this); addDetailView(sensorsScreen.getView()); }
                return sensorsScreen;
            case DETAIL_SCREEN_TEST:
                if (screenTestScreen == null) { screenTestScreen = new ScreenTestScreen(this, theme, this); addDetailView(screenTestScreen.getView()); }
                return screenTestScreen;
            case DETAIL_TOUCH_TEST:
                if (touchTestScreen == null) { touchTestScreen = new TouchTestScreen(this, theme, this); addDetailView(touchTestScreen.getView()); }
                return touchTestScreen;
            case DETAIL_SPEAKER_TEST:
                if (speakerTestScreen == null) { speakerTestScreen = new SpeakerTestScreen(this, theme, this); addDetailView(speakerTestScreen.getView()); }
                return speakerTestScreen;
            case DETAIL_VIBRATION_TEST:
                if (vibrationTestScreen == null) { vibrationTestScreen = new VibrationTestScreen(this, theme, this); addDetailView(vibrationTestScreen.getView()); }
                return vibrationTestScreen;
            case DETAIL_BUTTON_TEST:
                if (buttonTestScreen == null) { buttonTestScreen = new ButtonTestScreen(this, theme, this); addDetailView(buttonTestScreen.getView()); }
                return buttonTestScreen;
            case DETAIL_SETTINGS:
            default:
                if (settingsScreen == null) { settingsScreen = new SettingsScreen(this, theme, this); addDetailView(settingsScreen.getView()); }
                return settingsScreen;
        }
    }

    private void addDetailView(View v) {
        v.setVisibility(View.GONE);
        screenHost.addView(v, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    // --- ScreenNavigator ---

    @Override
    public void switchTab(int tabIndex) {
        if (tabIndex < 0 || tabIndex >= 5) return;
        if (activeDetail == -1 && activeTab == tabIndex) return;

        Screen outgoing = currentScreen;
        Screen incoming = tabScreens[tabIndex];
        activeDetail = -1;
        activeTab = tabIndex;
        currentScreen = incoming;

        bottomNav.setVisibility(View.VISIBLE);
        navDivider.setVisibility(View.VISIBLE);
        applyBottomPadding();
        styleBottomNav();

        if (outgoing != null) outgoing.stopAnimations();
        if (lastSnapshot != null) incoming.render(lastSnapshot, history, false);
        if (tabIndex == TAB_APPS && appsScreen != null) appsScreen.onTabShown();
        if (tabIndex == TAB_TOOLS && toolsScreen != null) toolsScreen.syncOverlaySwitch();
        animateCrossfade(outgoing != null ? outgoing.getView() : null, incoming.getView());
    }

    @Override
    public void openDetail(int detailId) {
        if (activeDetail == detailId) return;
        Screen outgoing = currentScreen;
        Screen incoming = getOrCreateDetail(detailId);
        activeDetail = detailId;
        currentScreen = incoming;

        bottomNav.setVisibility(View.GONE);
        navDivider.setVisibility(View.GONE);
        applyBottomPadding();

        if (outgoing != null) outgoing.stopAnimations();
        incoming.render(lastSnapshot, history, false);
        animateDetailTransition(outgoing != null ? outgoing.getView() : null, incoming.getView(), true);
    }

    @Override
    public void goBack() {
        if (activeDetail == -1) return;
        Screen outgoing = currentScreen;
        Screen incoming = tabScreens[activeTab];
        activeDetail = -1;
        currentScreen = incoming;

        bottomNav.setVisibility(View.VISIBLE);
        navDivider.setVisibility(View.VISIBLE);
        applyBottomPadding();
        styleBottomNav();

        if (outgoing != null) outgoing.stopAnimations();
        if (lastSnapshot != null) incoming.render(lastSnapshot, history, false);
        if (activeTab == TAB_TOOLS && toolsScreen != null) toolsScreen.syncOverlaySwitch();
        animateDetailTransition(outgoing != null ? outgoing.getView() : null, incoming.getView(), false);
    }

    private void animateCrossfade(final View out, final View in) {
        if (!AppTheme.animationsEnabled(this)) {
            if (out != null && out != in) { out.animate().cancel(); out.setAlpha(1f); out.setTranslationX(0f); out.setVisibility(View.GONE); }
            in.animate().cancel(); in.setAlpha(1f); in.setTranslationX(0f); in.setVisibility(View.VISIBLE);
            return;
        }
        long dur = Math.max(40L, Math.round(160f * AppTheme.animatorScale(this)));
        in.animate().cancel(); in.setTranslationX(0f); in.setAlpha(0f); in.setVisibility(View.VISIBLE);
        in.animate().alpha(1f).setDuration(dur).start();
        if (out != null && out != in) {
            out.animate().cancel();
            out.animate().alpha(0f).setDuration(dur).withEndAction(new Runnable() {
                @Override public void run() {
                    if (currentScreen == null || currentScreen.getView() != out) {
                        out.setVisibility(View.GONE); out.setAlpha(1f); out.setTranslationX(0f);
                    }
                }
            }).start();
        }
    }

    private void animateDetailTransition(final View out, final View in, boolean forward) {
        if (!AppTheme.animationsEnabled(this)) {
            if (out != null && out != in) { out.animate().cancel(); out.setAlpha(1f); out.setTranslationX(0f); out.setVisibility(View.GONE); }
            in.animate().cancel(); in.setAlpha(1f); in.setTranslationX(0f); in.setVisibility(View.VISIBLE);
            return;
        }
        long dur = Math.max(60L, Math.round(240f * AppTheme.animatorScale(this)));
        float slide = theme.dp(AppTheme.S24);
        in.animate().cancel(); in.setVisibility(View.VISIBLE);
        in.setTranslationX(forward ? slide : -slide * 0.4f);
        in.setAlpha(0f);
        in.animate().alpha(1f).translationX(0f).setDuration(dur).start();
        if (out != null && out != in) {
            out.animate().cancel();
            out.animate().alpha(0f).translationX(forward ? -slide * 0.4f : slide).setDuration(dur).withEndAction(new Runnable() {
                @Override public void run() {
                    if (currentScreen == null || currentScreen.getView() != out) {
                        out.setVisibility(View.GONE); out.setAlpha(1f); out.setTranslationX(0f);
                    }
                }
            }).start();
        }
    }

    private void reapplyTheme() {
        theme = AppTheme.create(this, themeMode);
        root.setBackgroundColor(theme.background);
        applySystemBarAppearance();
        styleBottomNav();
        for (Screen s : tabScreens) if (s != null) s.applyTheme(theme);
        Screen[] details = {
            cpuScreen, memoryScreen, storageScreen, deviceScreen, settingsScreen,
            displayScreen, cameraScreen, drmCodecsScreen, sensorsScreen,
            screenTestScreen, touchTestScreen, speakerTestScreen, vibrationTestScreen, buttonTestScreen
        };
        for (Screen s : details) if (s != null) s.applyTheme(theme);
    }

    private void stopAllScreenAnimations() {
        for (Screen s : tabScreens) if (s != null) s.stopAnimations();
        Screen[] details = {
            cpuScreen, memoryScreen, storageScreen, deviceScreen, settingsScreen,
            displayScreen, cameraScreen, drmCodecsScreen, sensorsScreen,
            screenTestScreen, touchTestScreen, speakerTestScreen, vibrationTestScreen, buttonTestScreen
        };
        for (Screen s : details) if (s != null) s.stopAnimations();
    }

    private void startSamplingImmediate() {
        if (workerHandler == null || !liveEnabled || !isForeground) return;
        workerHandler.removeCallbacks(sampleRunnable);
        workerHandler.post(sampleRunnable);
    }

    @Override public void resetBatterySession() {
        if (telemetry != null) telemetry.resetBatterySession();
        if (liveEnabled) startSamplingImmediate();
    }

    @Override public void resetNetworkSession() {
        if (telemetry != null) telemetry.resetNetworkSession();
        history.clearNetwork();
        if (liveEnabled) startSamplingImmediate();
    }

    @Override public boolean isNetAsBits() { return netAsBits; }
    @Override public void setNetAsBits(boolean asBits) {
        this.netAsBits = asBits;
        prefs.edit().putBoolean(KEY_NET_BITS, asBits).apply();
    }

    @Override public int getThemeMode() { return themeMode; }
    @Override public void setThemeMode(int mode) {
        this.themeMode = mode;
        prefs.edit().putInt(KEY_THEME_MODE, mode).apply();
        reapplyTheme();
    }

    @Override public boolean isLiveEnabled() { return liveEnabled; }
    @Override public void setLiveEnabled(boolean enabled) {
        this.liveEnabled = enabled;
        prefs.edit().putBoolean(KEY_LIVE, enabled).apply();
        if (enabled) startSamplingImmediate();
        else {
            if (workerHandler != null) workerHandler.removeCallbacks(sampleRunnable);
            stopAllScreenAnimations();
        }
    }

    @Override public long getRefreshRateMs() { return refreshRateMs; }
    @Override public void setRefreshRateMs(long intervalMs) {
        this.refreshRateMs = intervalMs;
        prefs.edit().putLong(KEY_INTERVAL, intervalMs).apply();
        if (liveEnabled) startSamplingImmediate();
    }

    @Override public boolean isDualCellEnabled() { return dualCellEnabled; }
    @Override public void setDualCellEnabled(boolean enabled) {
        this.dualCellEnabled = enabled;
        prefs.edit().putBoolean(KEY_DUAL_CELL, enabled).apply();
        if (telemetry != null) telemetry.setDualCellEnabled(enabled);
        if (liveEnabled) startSamplingImmediate();
    }

    @Override public boolean isFloatingMonitorRunning() {
        return FloatingMonitorService.isRunning();
    }

    @Override
    public void toggleFloatingMonitor(boolean enable) {
        if (!enable) {
            try { stopService(new Intent(this, FloatingMonitorService.class)); } catch (Throwable ignored) {}
            return;
        }
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, R.string.tools_floating_perm_toast, Toast.LENGTH_LONG).show();
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Throwable t) {
                SafeLog.warn("overlayPerm", t);
            }
            return;
        }
        try {
            startService(new Intent(this, FloatingMonitorService.class));
        } catch (Throwable t) {
            SafeLog.warn("startOverlay", t);
        }
    }

    @Override public boolean isUsagePromptDismissed() { return usagePromptDismissed; }
    @Override public void dismissUsagePrompt() {
        this.usagePromptDismissed = true;
        prefs.edit().putBoolean(KEY_USAGE_DISMISSED, true).apply();
    }

    @Override
    public void requestExportApk(String packageName, String suggestedName) {
        pendingExportPackage = packageName;
        try {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/vnd.android.package-archive");
            i.putExtra(Intent.EXTRA_TITLE, suggestedName);
            startActivityForResult(i, REQ_EXPORT_APK);
        } catch (Throwable t) {
            pendingExportPackage = null;
            SafeLog.warn("createDoc", t);
            Toast.makeText(this, R.string.apps_apk_error, Toast.LENGTH_SHORT).show();
        }
    }

    @Override public String getAppVersion() { return appVersion; }

    // --- Edge-to-edge system bars ---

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
            if (root != null) {
                root.post(new Runnable() {
                    @Override public void run() { applySystemBarAppearance(); }
                });
            }
        } catch (Throwable ignored) {}
    }

    private void applySystemBarAppearance() {
        Window window = getWindow();
        if (window == null || theme == null) return;
        try {
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
            boolean lightBars = !theme.isDark;
            if (Build.VERSION.SDK_INT >= 30) {
                Api30Ui.setLightSystemBars(window, lightBars);
            } else {
                int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
                if (lightBars) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (Build.VERSION.SDK_INT >= 26) {
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                }
                window.getDecorView().setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) {}
    }

    private void showMinimalFallbackError() {
        try {
            AppTheme fallbackTheme = AppTheme.create(this, AppTheme.MODE_SYSTEM);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setBackgroundColor(fallbackTheme.background);
            int p = fallbackTheme.dp(AppTheme.S24);
            box.setPadding(p, p, p, p);
            box.addView(UiFactory.body(this, fallbackTheme, getString(R.string.couldnt_read), fallbackTheme.textSecondary));
            setContentView(box);
        } catch (Throwable ignored) {}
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
