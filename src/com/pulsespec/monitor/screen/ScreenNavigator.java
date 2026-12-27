package com.pulsespec.monitor.screen;

/**
 * Navigation and preferences bridge exposed by MainActivity to screens.
 */
public interface ScreenNavigator {
    int TAB_OVERVIEW = 0;
    int TAB_BATTERY = 1;
    int TAB_NETWORK = 2;
    int TAB_TOOLS = 3;
    int TAB_APPS = 4;

    int DETAIL_CPU = 10;
    int DETAIL_MEMORY = 11;
    int DETAIL_STORAGE = 12;
    int DETAIL_DEVICE = 13;
    int DETAIL_SETTINGS = 14;
    int DETAIL_DISPLAY = 15;
    int DETAIL_CAMERA = 16;
    int DETAIL_DRM_CODECS = 17;
    int DETAIL_SENSORS = 18;
    int DETAIL_SCREEN_TEST = 19;
    int DETAIL_TOUCH_TEST = 20;
    int DETAIL_SPEAKER_TEST = 21;
    int DETAIL_VIBRATION_TEST = 22;
    int DETAIL_BUTTON_TEST = 23;

    void switchTab(int tabIndex);
    void openDetail(int detailId);
    void goBack();

    void resetBatterySession();
    void resetNetworkSession();

    boolean isNetAsBits();
    void setNetAsBits(boolean asBits);

    int getThemeMode();
    void setThemeMode(int mode);

    boolean isLiveEnabled();
    void setLiveEnabled(boolean enabled);

    long getRefreshRateMs();
    void setRefreshRateMs(long intervalMs);

    boolean isDualCellEnabled();
    void setDualCellEnabled(boolean enabled);

    boolean isFloatingMonitorRunning();
    void toggleFloatingMonitor(boolean enable);

    boolean isUsagePromptDismissed();
    void dismissUsagePrompt();

    void requestExportApk(String packageName, String suggestedName);

    String getAppVersion();
}
