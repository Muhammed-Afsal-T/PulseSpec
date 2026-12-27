package com.pulsespec.monitor;

/**
 * Dark and light color tokens for PulseSpec's telemetry aesthetic.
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
    final int amber;
    final int coral;
    final int trackBg;
    final int badgeBg;
    final int chipActiveBg;
    final int chipActiveText;

    private ThemePalette(boolean dark, int bg, int surface, int surfaceAlt, int border,
                         int textPrimary, int textSecondary, int textMuted,
                         int cpuAccent, int cpuSoft, int ramAccent, int ramSoft,
                         int cacheAccent, int swapAccent, int amber, int coral,
                         int trackBg, int badgeBg, int chipActiveBg, int chipActiveText) {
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
        this.amber = amber;
        this.coral = coral;
        this.trackBg = trackBg;
        this.badgeBg = badgeBg;
        this.chipActiveBg = chipActiveBg;
        this.chipActiveText = chipActiveText;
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
            0xFFFBBF24, // amber
            0xFFF87171, // coral
            0xFF1E293B, // trackBg
            0xFF182433, // badgeBg
            0xFF1D3549, // chipActiveBg
            0xFF67E8F9  // chipActiveText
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
            0xFFD97706, // amber
            0xFFDC2626, // coral
            0xFFE2E8F0, // trackBg
            0xFFEFF4FA, // badgeBg
            0xFFE0F2FE, // chipActiveBg
            0xFF0369A1  // chipActiveText
        );
    }

    int usageColor(float pct, int baseColor) {
        if (pct >= 85f) return coral;
        if (pct >= 68f) return amber;
        return baseColor;
    }
}
