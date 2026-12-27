package com.pulsespec.monitor;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Verified ARM core part-ID decoder (MIDR PartNum) and SoC model marketing-name lookup.
 * Unknown codes are returned verbatim rather than guessed.
 */
final class SoCDatabase {

    private static final Map<String, String> ARM_PARTS = new HashMap<String, String>();
    private static final Map<String, String> SOC_NAMES = new HashMap<String, String>();

    static {
        // ARM Ltd. (implementer 0x41) — verified from AArch64 CPU cores table (Nov 2026)
        ARM_PARTS.put("0xd02", "Cortex-A34");
        ARM_PARTS.put("0xd03", "Cortex-A53");
        ARM_PARTS.put("0xd04", "Cortex-A35");
        ARM_PARTS.put("0xd05", "Cortex-A55");
        ARM_PARTS.put("0xd06", "Cortex-A65");
        ARM_PARTS.put("0xd07", "Cortex-A57");
        ARM_PARTS.put("0xd08", "Cortex-A72");
        ARM_PARTS.put("0xd09", "Cortex-A73");
        ARM_PARTS.put("0xd0a", "Cortex-A75");
        ARM_PARTS.put("0xd0b", "Cortex-A76");
        ARM_PARTS.put("0xd0c", "Neoverse-N1");
        ARM_PARTS.put("0xd0d", "Cortex-A77");
        ARM_PARTS.put("0xd0e", "Cortex-A76AE");
        ARM_PARTS.put("0xd40", "Neoverse-V1");
        ARM_PARTS.put("0xd41", "Cortex-A78");
        ARM_PARTS.put("0xd42", "Cortex-A78AE");
        ARM_PARTS.put("0xd43", "Cortex-A65AE");
        ARM_PARTS.put("0xd44", "Cortex-X1");
        ARM_PARTS.put("0xd46", "Cortex-A510");
        ARM_PARTS.put("0xd47", "Cortex-A710");
        ARM_PARTS.put("0xd48", "Cortex-X2");
        ARM_PARTS.put("0xd49", "Neoverse-N2");
        ARM_PARTS.put("0xd4a", "Neoverse-E1");
        ARM_PARTS.put("0xd4b", "Cortex-A78C");
        ARM_PARTS.put("0xd4c", "Cortex-X1C");
        ARM_PARTS.put("0xd4d", "Cortex-A715");
        ARM_PARTS.put("0xd4e", "Cortex-X3");
        ARM_PARTS.put("0xd4f", "Neoverse-V2");
        ARM_PARTS.put("0xd80", "Cortex-A520");
        ARM_PARTS.put("0xd81", "Cortex-A720");
        ARM_PARTS.put("0xd82", "Cortex-X4");
        ARM_PARTS.put("0xd83", "Neoverse-V3AE");
        ARM_PARTS.put("0xd84", "Neoverse-V3");
        ARM_PARTS.put("0xd85", "Cortex-X925");
        ARM_PARTS.put("0xd87", "Cortex-A725");
        ARM_PARTS.put("0xd89", "Cortex-A720AE");
        ARM_PARTS.put("0xd8a", "C1-Nano");
        ARM_PARTS.put("0xd8b", "C1-Pro");
        ARM_PARTS.put("0xd8c", "C1-Ultra");
        ARM_PARTS.put("0xd8e", "Neoverse-N3");
        ARM_PARTS.put("0xd8f", "Cortex-A320");
        ARM_PARTS.put("0xd90", "C1-Premium");
        ARM_PARTS.put("0xd96", "C2-Ultra");

        // Qualcomm Snapdragon (key lowercase, prefix-matched without suffix where safe)
        SOC_NAMES.put("sm8850", "Qualcomm Snapdragon 8 Elite Gen 5");
        SOC_NAMES.put("sm8750", "Qualcomm Snapdragon 8 Elite");
        SOC_NAMES.put("sm8650", "Qualcomm Snapdragon 8 Gen 3");
        SOC_NAMES.put("sm8635", "Qualcomm Snapdragon 8s Gen 3");
        SOC_NAMES.put("sm8550", "Qualcomm Snapdragon 8 Gen 2");
        SOC_NAMES.put("sm8475", "Qualcomm Snapdragon 8+ Gen 1");
        SOC_NAMES.put("sm8450", "Qualcomm Snapdragon 8 Gen 1");
        SOC_NAMES.put("sm8350", "Qualcomm Snapdragon 888");
        SOC_NAMES.put("sm8250-ac", "Qualcomm Snapdragon 870");
        SOC_NAMES.put("sm8250", "Qualcomm Snapdragon 865");
        SOC_NAMES.put("sm8150", "Qualcomm Snapdragon 855");
        SOC_NAMES.put("sm7750", "Qualcomm Snapdragon 7 Gen 4");
        SOC_NAMES.put("sm7675", "Qualcomm Snapdragon 7+ Gen 3");
        SOC_NAMES.put("sm7550", "Qualcomm Snapdragon 7 Gen 3");
        SOC_NAMES.put("sm7475", "Qualcomm Snapdragon 7+ Gen 2");
        SOC_NAMES.put("sm7450", "Qualcomm Snapdragon 7 Gen 1");
        SOC_NAMES.put("sm7435", "Qualcomm Snapdragon 7s Gen 2");
        SOC_NAMES.put("sm7325", "Qualcomm Snapdragon 778G");
        SOC_NAMES.put("sm7250", "Qualcomm Snapdragon 765G");
        SOC_NAMES.put("sm7150", "Qualcomm Snapdragon 730/732G");
        SOC_NAMES.put("sm7125", "Qualcomm Snapdragon 720G");
        SOC_NAMES.put("sm6450", "Qualcomm Snapdragon 6 Gen 1");
        SOC_NAMES.put("sm6375", "Qualcomm Snapdragon 695 5G");
        SOC_NAMES.put("sm6225-ad", "Qualcomm Snapdragon 685");
        SOC_NAMES.put("sm6225", "Qualcomm Snapdragon 680");
        SOC_NAMES.put("sm6150", "Qualcomm Snapdragon 675");
        SOC_NAMES.put("sm6115", "Qualcomm Snapdragon 662");
        SOC_NAMES.put("sm4450", "Qualcomm Snapdragon 4 Gen 2");
        SOC_NAMES.put("sm4375", "Qualcomm Snapdragon 4 Gen 1");
        SOC_NAMES.put("sm4350", "Qualcomm Snapdragon 480 5G");
        SOC_NAMES.put("qcs8550", "Qualcomm QCS8550 (SD 8 Gen 2)");

        // MediaTek Dimensity / Helio
        SOC_NAMES.put("mt6991", "MediaTek Dimensity 9400 / 9400+");
        SOC_NAMES.put("mt6989", "MediaTek Dimensity 9300");
        SOC_NAMES.put("mt6985", "MediaTek Dimensity 9200");
        SOC_NAMES.put("mt6983", "MediaTek Dimensity 9000");
        SOC_NAMES.put("mt6897", "MediaTek Dimensity 8300");
        SOC_NAMES.put("mt6895", "MediaTek Dimensity 8100 / 8200");
        SOC_NAMES.put("mt6893", "MediaTek Dimensity 1200");
        SOC_NAMES.put("mt6891", "MediaTek Dimensity 1100");
        SOC_NAMES.put("mt6878", "MediaTek Dimensity 7300 / 7400");
        SOC_NAMES.put("mt6877", "MediaTek Dimensity 900 / 1080");
        SOC_NAMES.put("mt6875", "MediaTek Dimensity 820");
        SOC_NAMES.put("mt6873", "MediaTek Dimensity 800");
        SOC_NAMES.put("mt6855", "MediaTek Dimensity 930 / 7020");
        SOC_NAMES.put("mt6853", "MediaTek Dimensity 720 / 800U");
        SOC_NAMES.put("mt6835t", "MediaTek Dimensity 6300");
        SOC_NAMES.put("mt6835", "MediaTek Dimensity 6100+ / 6300");
        SOC_NAMES.put("mt6833", "MediaTek Dimensity 700 / 6020");
        SOC_NAMES.put("mt6789", "MediaTek Helio G99 / G100 / G200");
        SOC_NAMES.put("mt6785", "MediaTek Helio G90T / G95");
        SOC_NAMES.put("mt6769", "MediaTek Helio G80 / G85 / G88");
        SOC_NAMES.put("mt6768", "MediaTek Helio G80 / P65");
        SOC_NAMES.put("mt6765", "MediaTek Helio G35 / G37 / P35");
        SOC_NAMES.put("mt6762", "MediaTek Helio P22 / G25");

        // Samsung Exynos
        SOC_NAMES.put("s5e9965", "Samsung Exynos 2600");
        SOC_NAMES.put("s5e9955", "Samsung Exynos 2500");
        SOC_NAMES.put("s5e9945", "Samsung Exynos 2400 / 2400e");
        SOC_NAMES.put("s5e9925", "Samsung Exynos 2200");
        SOC_NAMES.put("s5e8865", "Samsung Exynos 1680");
        SOC_NAMES.put("s5e8855", "Samsung Exynos 1580");
        SOC_NAMES.put("s5e8845", "Samsung Exynos 1480");
        SOC_NAMES.put("s5e8835", "Samsung Exynos 1380");
        SOC_NAMES.put("s5e8825", "Samsung Exynos 1280");
        SOC_NAMES.put("s5e8535", "Samsung Exynos 1330");
        SOC_NAMES.put("exynos2100", "Samsung Exynos 2100");
        SOC_NAMES.put("exynos990", "Samsung Exynos 990");
        SOC_NAMES.put("exynos9820", "Samsung Exynos 9820");
        SOC_NAMES.put("exynos9611", "Samsung Exynos 9611");

        // Google Tensor
        SOC_NAMES.put("gs101", "Google Tensor");
        SOC_NAMES.put("gs201", "Google Tensor G2");
        SOC_NAMES.put("cloudripper", "Google Tensor G2");
        SOC_NAMES.put("zuma pro", "Google Tensor G4");
        SOC_NAMES.put("zuma_pro", "Google Tensor G4");
        SOC_NAMES.put("gs401", "Google Tensor G4");
        SOC_NAMES.put("s5p9875", "Google Tensor G4");
        SOC_NAMES.put("zuma", "Google Tensor G3");
        SOC_NAMES.put("laguna", "Google Tensor G5");
        SOC_NAMES.put("malibu", "Google Tensor G6");
    }

    static String decodeCoreName(String implementerHex, String partHex) {
        if (partHex == null || partHex.isEmpty()) return null;
        String impl = implementerHex == null ? "" : implementerHex.trim().toLowerCase(Locale.US);
        String part = partHex.trim().toLowerCase(Locale.US);
        if (!part.startsWith("0x")) part = "0x" + part;

        if ("0x41".equals(impl) || impl.isEmpty()) {
            String name = ARM_PARTS.get(part);
            if (name != null) return name;
        }
        if ("0x51".equals(impl)) {
            return "Qualcomm (" + part + ")";
        }
        if ("0x53".equals(impl)) {
            return "Samsung (" + part + ")";
        }
        if ("0x48".equals(impl)) {
            return "HiSilicon (" + part + ")";
        }
        return "Core " + part;
    }

    static String resolveSoCName(String socModel, String socManufacturer, String hardware, String board) {
        String[] candidates = { socModel, hardware, board };
        for (String raw : candidates) {
            String hit = lookupSoC(raw);
            if (hit != null) return hit;
        }
        String bestRaw = firstValid(socModel, hardware, board);
        String mfg = cleanManufacturer(socManufacturer);
        if (bestRaw != null && !bestRaw.isEmpty()) {
            if (!mfg.isEmpty() && !bestRaw.toLowerCase(Locale.US).contains(mfg.toLowerCase(Locale.US))) {
                return mfg + " " + bestRaw;
            }
            return bestRaw;
        }
        return mfg.isEmpty() ? "Unknown SoC" : mfg;
    }

    private static String lookupSoC(String raw) {
        if (!isUseful(raw)) return null;
        String norm = raw.trim().toLowerCase(Locale.US);
        // Strip leading vendor tags like "qti ", "qualcomm ", "mediatek "
        if (norm.startsWith("qti ")) norm = norm.substring(4).trim();
        else if (norm.startsWith("qualcomm ")) norm = norm.substring(9).trim();
        else if (norm.startsWith("mediatek ")) norm = norm.substring(9).trim();

        String exact = SOC_NAMES.get(norm);
        if (exact != null) return exact;

        // Match exact prefixes like "sm8650-ab" or "mt6878v/tza"
        for (Map.Entry<String, String> e : SOC_NAMES.entrySet()) {
            String key = e.getKey();
            if (norm.startsWith(key)) {
                int len = key.length();
                if (norm.length() == len) return e.getValue();
                char next = norm.charAt(len);
                if (next == '-' || next == '_' || next == ' ' || next == '/' || next == 'p' || next == 'v' || next == 'g' || next == 't') {
                    return e.getValue();
                }
            }
        }
        // Check if string contains Google Tensor name verbatim
        if (norm.contains("tensor")) return raw.trim();
        return null;
    }

    static String cleanManufacturer(String mfg) {
        if (!isUseful(mfg)) return "";
        String lower = mfg.trim().toLowerCase(Locale.US);
        if (lower.equals("qti") || lower.contains("qualcomm")) return "Qualcomm";
        if (lower.contains("mediatek") || lower.equals("mtk")) return "MediaTek";
        if (lower.contains("samsung")) return "Samsung";
        if (lower.contains("google")) return "Google";
        if (lower.contains("unisoc") || lower.contains("spreadtrum")) return "UNISOC";
        if (lower.contains("hisilicon") || lower.contains("kirin")) return "HiSilicon";
        return mfg.trim();
    }

    static boolean isUseful(String s) {
        if (s == null) return false;
        String t = s.trim();
        if (t.isEmpty()) return false;
        String low = t.toLowerCase(Locale.US);
        return !low.equals("unknown") && !low.equals("n/a") && !low.equals("none") && !low.equals("null");
    }

    static String firstValid(String... values) {
        for (String v : values) {
            if (isUseful(v)) return v.trim();
        }
        return null;
    }

    private SoCDatabase() {}
}
