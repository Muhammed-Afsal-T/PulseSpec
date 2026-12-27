package com.pulsespec.monitor.screen;

import android.view.View;

import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;

/**
 * Contract for every top-level tab and detail screen.
 * Only the currently visible screen receives live render() calls.
 */
public interface Screen {
    View getView();
    void render(TelemetrySnapshot snapshot, TelemetryHistory history, boolean animate);
    void applyTheme(AppTheme theme);
    void stopAnimations();
}
