package com.pulsespec.monitor;

/**
 * Bilingual UI string catalog (English and Malayalam).
 */
final class Strings {
    final boolean ml;

    Strings(boolean malayalam) {
        this.ml = malayalam;
    }

    String appTitle() { return "PulseSpec"; }
    String subtitle() { return ml ? "സിപിയു & റാം മോണിറ്റർ" : "CPU & RAM Monitor"; }

    String live() { return ml ? "ലൈവ്" : "LIVE"; }
    String paused() { return ml ? "പോസ്" : "PAUSED"; }
    String pauseAction() { return ml ? "താൽക്കാലികമായി നിർത്തുക" : "Pause"; }
    String resumeAction() { return ml ? "തുടരുക" : "Resume"; }
    String langToggle() { return ml ? "EN" : "മല"; }

    String chipOverview() { return ml ? "ഓവർവ്യൂ" : "Overview"; }
    String chipCpu() { return ml ? "സിപിയു കോറുകൾ" : "CPU Cores"; }
    String chipMemory() { return ml ? "റാം / മെമ്മറി" : "Memory"; }
    String chipDevice() { return ml ? "ഫോൺ വിവരങ്ങൾ" : "Device"; }

    String cpuTitle() { return ml ? "സിപിയു" : "CPU"; }
    String ramTitle() { return ml ? "റാം" : "RAM"; }
    String cpuSourceProcStat() { return ml ? "തത്സമയം · /proc/stat" : "Live · /proc/stat"; }
    String cpuSourceFreqEst() { return ml ? "ഏകദേശം · ക്ലോക്ക് സ്കെയിൽ" : "Est. · Clock Scaling"; }
    String cpuSourceAppOnly() { return ml ? "ആപ്പ് പ്രോസസ്സ് മാത്രം" : "App Process Only"; }

    String coresSuffix(int total) { return ml ? total + " കോർ" : total + " Cores"; }
    String usedOfTotal(String used, String total) { return used + " / " + total; }
    String freeLabel(String free) { return ml ? free + " ഫ്രീ" : free + " free"; }

    String processorSection() { return ml ? "പ്രോസസ്സർ (SoC) വിവരങ്ങൾ" : "PROCESSOR & SoC"; }
    String labelSoCModel() { return ml ? "മോഡൽ" : "SoC Model"; }
    String labelRawChip() { return ml ? "ചിപ്പ് കോഡ്" : "Chip ID"; }
    String labelVendor() { return ml ? "നിർമ്മാതാവ്" : "Manufacturer"; }
    String labelArch() { return ml ? "ആർക്കിടെക്ചർ" : "Architecture"; }
    String labelTopology() { return ml ? "കോർ ഘടന" : "Core Layout"; }
    String labelClockRange() { return ml ? "ക്ലോക്ക് റേഞ്ച്" : "Clock Range"; }
    String labelPeakClock() { return ml ? "ഇപ്പോഴത്തെ പീക്ക്" : "Current Peak"; }
    String labelBogoMips() { return "BogoMIPS"; }
    String labelGpu() { return ml ? "ഗ്രാഫിക്സ് (GPU)" : "GPU"; }
    String labelCoresOnline() { return ml ? "സജീവ കോറുകൾ" : "Active Cores"; }
    String labelUnknown() { return ml ? "ലഭ്യമല്ല" : "Unavailable"; }

    String cpuHistoryTitle() { return ml ? "സിപിയു ഉപയോഗം (60s)" : "CPU ACTIVITY (60s)"; }
    String ramHistoryTitle() { return ml ? "റാം ഉപയോഗം (60s)" : "RAM USAGE (60s)"; }
    String statMin() { return ml ? "കുറഞ്ഞത്" : "Min"; }
    String statAvg() { return ml ? "ശരാശരി" : "Avg"; }
    String statPeak() { return ml ? "കൂടിയത്" : "Peak"; }

    String perCoreSection() { return ml ? "ഓരോ കോറിന്റെയും സ്പീഡ്" : "PER-CORE FREQUENCIES"; }
    String perCoreHint() { return ml ? "തത്സമയ ക്ലോക്ക് വേഗത" : "Live clock speed & load"; }
    String coreLabel(int index) { return "CPU " + index; }
    String rolePrime() { return "PRIME"; }
    String roleBig() { return "BIG"; }
    String roleLittle() { return "LITTLE"; }
    String coreOffline() { return ml ? "ഓഫ്‌ലൈൻ" : "OFFLINE"; }
    String coreNoFreq() { return ml ? "പരിമിതപ്പെടുത്തി" : "RESTRICTED"; }

    String memorySection() { return ml ? "റാം & മെമ്മറി വിശദാംശങ്ങൾ" : "MEMORY & ZRAM BREAKDOWN"; }
    String legendUsed() { return ml ? "ഉപയോഗിച്ചത്" : "Used"; }
    String legendCache() { return ml ? "ക്യാഷ്" : "Cached"; }
    String legendFree() { return ml ? "ഒഴിവ്" : "Free"; }
    String labelTotalPhysical() { return ml ? "ആകെ റാം (ഉപയോഗയോഗ്യം)" : "Usable RAM"; }
    String labelMarketTier() { return ml ? "കണക്കാക്കിയ റാം" : "Est. Physical Tier"; }
    String labelAvailable() { return ml ? "ലഭ്യമായ റാം" : "Available RAM"; }
    String labelActiveUsed() { return ml ? "സജീവ ഉപയോഗം" : "Used (App + OS)"; }
    String labelMemFree() { return ml ? "പൂർണ്ണമായും ഒഴിവുള്ളത്" : "Completely Free"; }
    String labelCachedBuffers() { return ml ? "ക്യാഷ് & ബഫേഴ്സ്" : "Cached + Buffers"; }
    String labelReclaimable() { return ml ? "വീണ്ടെടുക്കാവുന്ന സ്ലാബ്" : "Reclaimable Slab"; }
    String labelLowMemThreshold() { return ml ? "ലോ-മെമ്മറി പരിധി" : "Low-Mem Threshold"; }
    String labelMemStatus() { return ml ? "മെമ്മറി അവസ്ഥ" : "Memory Pressure"; }
    String statusNormal() { return ml ? "സാധാരണം" : "Normal"; }
    String statusLow() { return ml ? "കുറവാണ്!" : "Low Memory!"; }
    String labelZramSwap() { return ml ? "ZRAM / സ്വാപ്പ്" : "ZRAM / Swap"; }
    String zramNote() {
        return ml
            ? "സ്വാപ്പ് മെമ്മറി ഫിസിക്കൽ റാമിനോട് ചേർക്കാതെ വേറെ കാണിച്ചിരിക്കുന്നു."
            : "Kept separate from physical RAM per Android memory best practices.";
    }
    String labelNoSwap() { return ml ? "സ്വാപ്പ് ഇല്ല / ലഭ്യമല്ല" : "None / Unavailable"; }
    String labelThisApp() { return ml ? "ഈ ആപ്പിന്റെ മെമ്മറി" : "PulseSpec App RAM"; }
    String labelJavaHeap() { return ml ? "Java ഹീപ്പ്" : "Java Heap"; }
    String labelNativeHeap() { return ml ? "Native ഹീപ്പ്" : "Native Heap"; }

    String deviceSection() { return ml ? "താപനില, സ്റ്റോറേജ് & ഫോൺ" : "THERMAL, STORAGE & DEVICE"; }
    String labelThermalStatus() { return ml ? "തെർമൽ അവസ്ഥ" : "Thermal Status"; }
    String labelThermalHeadroom() { return ml ? "തെർമൽ ഹെഡ്‌റൂം" : "Thermal Headroom"; }
    String labelCpuZoneTemp() { return ml ? "സിപിയു സെൻസർ" : "SoC Sensor Temp"; }
    String labelBatteryTemp() { return ml ? "ബാറ്ററി താപനില" : "Battery Temp"; }
    String labelBatteryLevel() { return ml ? "ബാറ്ററി ചാർജ്" : "Battery Level"; }
    String labelCharging() { return ml ? "ചാർജ്ജ് ചെയ്യുന്നു" : "Charging"; }
    String labelStorage() { return ml ? "ഇന്റേണൽ സ്റ്റോറേജ്" : "Internal Storage"; }
    String labelDeviceModel() { return ml ? "ഫോൺ മോഡൽ" : "Device Model"; }
    String labelAndroidVer() { return ml ? "ആൻഡ്രോയിഡ് വേർഷൻ" : "Android Version"; }
    String labelSecPatch() { return ml ? "സെക്യൂരിറ്റി പാച്ച്" : "Security Patch"; }
    String labelKernel() { return ml ? "കേർണൽ" : "Kernel"; }
    String labelUptime() { return ml ? "അപ്‌ടൈം" : "Uptime"; }

    String thermalNone() { return ml ? "തണുപ്പുള്ളത് (Normal)" : "Nominal"; }
    String thermalLight() { return ml ? "ചെറിയ ചൂട് (Light)" : "Light"; }
    String thermalModerate() { return ml ? "മിതമായ ചൂട് (Moderate)" : "Moderate"; }
    String thermalSevere() { return ml ? "കൂടിയ ചൂട് (Severe)" : "Severe"; }
    String thermalCritical() { return ml ? "അതീവ ചൂട് (Critical)" : "Critical"; }
    String thermalEmergency() { return ml ? "എമർജൻസി" : "Emergency"; }
    String thermalShutdown() { return ml ? "ഷട്ട്ഡൗൺ അപകടം" : "Shutdown"; }

    String cpuMethodNote() {
        return ml
            ? "Android 8+ സുരക്ഷാ നിയമം കാരണം സാധാരണ ആപ്പുകൾക്ക് /proc/stat അടച്ചിട്ടിരിക്കുകയാണ്. അതിനാൽ CPU % ക്ലോക്ക് സ്കെയിലിംഗിൽ നിന്നും കണക്കാക്കുന്നു (റൂട്ട് ആവശ്യമില്ല)."
            : "Android 8+ restricts /proc/stat for non-root apps via SELinux. When blocked, PulseSpec estimates CPU load from live core frequency scaling (no root needed).";
    }

    String copyReport() { return ml ? "റിപ്പോർട്ട് കോപ്പി ചെയ്യുക" : "Copy Specs Report"; }
    String copiedToast() { return ml ? "റിപ്പോർട്ട് ക്ലിപ്പ്ബോർഡിൽ കോപ്പി ചെയ്തു" : "Specs report copied to clipboard"; }
    String offlineBadge() { return ml ? "ഓഫ്‌ലൈൻ · 0 പെർമിഷൻ" : "Offline · 0 Permissions"; }
}
