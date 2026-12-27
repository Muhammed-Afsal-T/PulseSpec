package com.pulsespec.monitor.screen;

/**
 * Navigation and preferences bridge exposed by MainActivity to screens.
 */
public interface ScreenNavigator {
    int TAB_OVERVIEW = 0;
    int TAB_BATTERY = 1;
    int TAB_NETWORK = 2;
    int TAB_APPS = 3;

    int DETAIL_CPU = 10;
    int DETAIL_MEMORY = 11;
    int DETAIL_STORAGE = 12;
    int DETAIL_DEVICE = 13;
    int DETAIL_SETTINGS = 14;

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

    boolean isUsagePromptDismissed();
    void dismissUsagePrompt();

    String getAppVersion();
}
