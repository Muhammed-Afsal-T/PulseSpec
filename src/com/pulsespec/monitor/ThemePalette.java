package com.pulsespec.monitor;

/**
 * Dark and light color tokens for PulseSpec's Task Manager telemetry aesthetic.
 */
final class ThemePalette {
    final boolean dark;
    final int bg;
    final int surface;
    final int surfaceAlt;
    final int border;
    final int textPrimary;
    final int textSecondary;
    final int textMuted;
    final int cpuAccent;
    final int cpuSoft;
    final int ramAccent;
    final int ramSoft;
    final int cacheAccent;
    final int swapAccent;
    final int batteryAccent;
    final int batterySoft;
    final int netDownAccent;
    final int netDownSoft;
    final int netUpAccent;
    final int netUpSoft;
    final int amber;
    final int coral;
    final int trackBg;
    final int badgeBg;
    final int chipActiveBg;
    final int chipActiveText;
    final int navBg;
    final int navActiveBg;

    private ThemePalette(boolean dark, int bg, int surface, int surfaceAlt, int border,
                         int textPrimary, int textSecondary, int textMuted,
                         int cpuAccent, int cpuSoft, int ramAccent, int ramSoft,
                         int cacheAccent, int swapAccent,
                         int batteryAccent, int batterySoft,
                         int netDownAccent, int netDownSoft,
                         int netUpAccent, int netUpSoft,
                         int amber, int coral,
                         int trackBg, int badgeBg, int chipActiveBg, int chipActiveText,
                         int navBg, int navActiveBg) {
        this.dark = dark;
        this.bg = bg;
        this.surface = surface;
        this.surfaceAlt = surfaceAlt;
        this.border = border;
        this.textPrimary = textPrimary;
        this.textSecondary = textSecondary;
        this.textMuted = textMuted;
        this.cpuAccent = cpuAccent;
        this.cpuSoft = cpuSoft;
        this.ramAccent = ramAccent;
        this.ramSoft = ramSoft;
        this.cacheAccent = cacheAccent;
        this.swapAccent = swapAccent;
        this.batteryAccent = batteryAccent;
        this.batterySoft = batterySoft;
        this.netDownAccent = netDownAccent;
        this.netDownSoft = netDownSoft;
        this.netUpAccent = netUpAccent;
        this.netUpSoft = netUpSoft;
        this.amber = amber;
        this.coral = coral;
        this.trackBg = trackBg;
        this.badgeBg = badgeBg;
        this.chipActiveBg = chipActiveBg;
        this.chipActiveText = chipActiveText;
        this.navBg = navBg;
        this.navActiveBg = navActiveBg;
    }

    static ThemePalette dark() {
        return new ThemePalette(
            true,
            0xFF0B0F14, // bg
            0xFF131A24, // surface
            0xFF1A2431, // surfaceAlt
            0xFF233041, // border
            0xFFF1F5F9, // textPrimary
            0xFF9FB0C3, // textSecondary
            0xFF6B7F95, // textMuted
            0xFF22D3EE, // cpuAccent (cyan)
            0x3322D3EE, // cpuSoft
            0xFF34D399, // ramAccent (emerald)
            0x3334D399, // ramSoft
            0xFF60A5FA, // cacheAccent (sky blue)
            0xFFA78BFA, // swapAccent (violet)
            0xFFFBBF24, // batteryAccent (amber-gold)
            0x2CFBBF24, // batterySoft
            0xFF38BDF8, // netDownAccent (sky)
            0x2C38BDF8, // netDownSoft
            0xFFC084FC, // netUpAccent (purple)
            0x2CC084FC, // netUpSoft
            0xFFFBBF24, // amber
            0xFFF87171, // coral
            0xFF1E293B, // trackBg
            0xFF182433, // badgeBg
            0xFF1D3549, // chipActiveBg
            0xFF67E8F9, // chipActiveText
            0xFF0E141C, // navBg
            0xFF192838  // navActiveBg
        );
    }

    static ThemePalette light() {
        return new ThemePalette(
            false,
            0xFFF1F5F9, // bg
            0xFFFFFFFF, // surface
            0xFFF8FAFC, // surfaceAlt
            0xFFDCE4EE, // border
            0xFF0F172A, // textPrimary
            0xFF475569, // textSecondary
            0xFF7B8B9E, // textMuted
            0xFF0284C7, // cpuAccent (blue-cyan)
            0x220284C7, // cpuSoft
            0xFF059669, // ramAccent (emerald)
            0x22059669, // ramSoft
            0xFF2563EB, // cacheAccent (blue)
            0xFF7C3AED, // swapAccent (violet)
            0xFFD97706, // batteryAccent (amber)
            0x22D97706, // batterySoft
            0xFF0284C7, // netDownAccent (blue)
            0x220284C7, // netDownSoft
            0xFF7C3AED, // netUpAccent (violet)
            0x227C3AED, // netUpSoft
            0xFFD97706, // amber
            0xFFDC2626, // coral
            0xFFE2E8F0, // trackBg
            0xFFEFF4FA, // badgeBg
            0xFFE0F2FE, // chipActiveBg
            0xFF0369A1, // chipActiveText
            0xFFFFFFFF, // navBg
            0xFFE0F2FE  // navActiveBg
        );
    }

    int usageColor(float pct, int baseColor) {
        if (pct >= 85f) return coral;
        if (pct >= 68f) return amber;
        return baseColor;
    }

    int batteryLevelColor(int level, boolean charging) {
        if (charging) return ramAccent;
        if (level <= 15) return coral;
        if (level <= 30) return amber;
        return ramAccent;
    }
}
