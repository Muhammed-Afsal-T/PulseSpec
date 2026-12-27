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
    String subtitle() { return ml ? "ടാസ്ക് & സിസ്റ്റം മോണിറ്റർ" : "Task & System Monitor"; }

    String live() { return ml ? "ലൈവ്" : "LIVE"; }
    String paused() { return ml ? "പോസ്" : "PAUSED"; }
    String pauseAction() { return ml ? "താൽക്കാലികമായി നിർത്തുക" : "Pause"; }
    String resumeAction() { return ml ? "തുടരുക" : "Resume"; }
    String langToggle() { return ml ? "EN" : "മല"; }
    String resetAction() { return ml ? "റീസെറ്റ്" : "Reset"; }
    String refreshAction() { return ml ? "പുതുക്കുക" : "Refresh"; }

    // Bottom Navigation Tabs
    String tabPerf() { return ml ? "പെർഫ്" : "Perf"; }
    String tabBattery() { return ml ? "ബാറ്ററി" : "Battery"; }
    String tabNetwork() { return ml ? "നെറ്റ്‌വർക്ക്" : "Network"; }
    String tabApps() { return ml ? "ആപ്പുകൾ" : "Apps"; }
    String tabDevice() { return ml ? "ഫോൺ" : "Device"; }

    // Summary Tiles (Windows Task Manager style)
    String tileCpu() { return "CPU"; }
    String tileMemory() { return ml ? "മെമ്മറി" : "Memory"; }
    String tileNetwork() { return ml ? "നെറ്റ്‌വർക്ക്" : "Network"; }
    String tileBattery() { return ml ? "ബാറ്ററി" : "Battery"; }
    String taskStatsSection() { return ml ? "സിസ്റ്റം സ്റ്റാറ്റ്സ് (Task Manager)" : "SYSTEM OVERVIEW"; }
    String labelProcessesApps() { return ml ? "ഇൻസ്റ്റാൾഡ് ആപ്പുകൾ" : "Launcher Apps"; }
    String labelOwnThreads() { return ml ? "ത്രെഡുകൾ (ഈ ആപ്പ്)" : "Threads (This App)"; }
    String labelOwnFds() { return ml ? "ഹാൻഡിലുകൾ / FDs (ഈ ആപ്പ്)" : "Open FDs (This App)"; }
    String labelDisplayInfo() { return ml ? "ഡിസ്‌പ്ലേ" : "Display"; }

    // CPU & RAM
    String cpuTitle() { return ml ? "സിപിയു" : "CPU"; }
    String ramTitle() { return ml ? "റാം" : "RAM"; }
    String cpuSourceProcStat() { return ml ? "തത്സമയം · /proc/stat" : "Live · /proc/stat"; }
    String cpuSourceFreqEst() { return ml ? "ഏകദേശം · ക്ലോക്ക് സ്കെയിൽ" : "Est. · Clock Scaling"; }
    String cpuSourceAppOnly() { return ml ? "ആപ്പ് പ്രോസസ്സ് മാത്രം" : "App Process Only"; }

    String coresSuffix(int total) { return ml ? total + " കോർ" : total + " Cores"; }
    String usedOfTotal(String used, String total) { return used + " / " + total; }
    String freeLabel(String free) { return ml ? free + " ഫ്രീ" : free + " free"; }

    String processorSection() { return ml ? "പ്രോസസ്സർ (SoC) & GPU" : "PROCESSOR (SoC) & GPU"; }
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
    String labelActiveUsed() { return ml ? "സജീവ ഉപയോഗം" : "In Use (App + OS)"; }
    String labelMemFree() { return ml ? "പൂർണ്ണമായും ഒഴിവുള്ളത്" : "Completely Free"; }
    String labelCachedBuffers() { return ml ? "ക്യാഷ് & ബഫേഴ്സ്" : "Cached + Buffers"; }
    String labelReclaimable() { return ml ? "വീണ്ടെടുക്കാവുന്ന സ്ലാബ്" : "Reclaimable Slab"; }
    String labelLowMemThreshold() { return ml ? "ലോ-മെമ്മറി പരിധി" : "Low-Mem Threshold"; }
    String labelMemStatus() { return ml ? "മെമ്മറി അവസ്ഥ" : "Memory Pressure"; }
    String statusNormal() { return ml ? "സാധാരണം" : "Normal"; }
    String statusLow() { return ml ? "കുറവാണ്!" : "Low Memory!"; }
    String labelZramSwap() { return ml ? "ZRAM / സ്വാപ്പ് (Committed)" : "ZRAM / Swap"; }
    String zramNote() {
        return ml
            ? "സ്വാപ്പ് മെമ്മറി ഫിസിക്കൽ റാമിനോട് ചേർക്കാതെ വേറെ കാണിച്ചിരിക്കുന്നു."
            : "Kept separate from physical RAM per Android memory best practices.";
    }
    String labelNoSwap() { return ml ? "സ്വാപ്പ് ഇല്ല / ലഭ്യമല്ല" : "None / Unavailable"; }
    String labelThisApp() { return ml ? "ഈ ആപ്പിന്റെ മെമ്മറി" : "PulseSpec App RAM"; }
    String labelJavaHeap() { return ml ? "Java ഹീപ്പ്" : "Java Heap"; }
    String labelNativeHeap() { return ml ? "Native ഹീപ്പ്" : "Native Heap"; }

    // Storage / Disk (Task Manager style)
    String diskSection() { return ml ? "സ്റ്റോറേജ് / ഡിസ്ക്" : "DISK & STORAGE"; }
    String labelStorage() { return ml ? "ഇന്റേണൽ (/data)" : "Internal (/data)"; }
    String labelSystemPart() { return ml ? "സിസ്റ്റം പാർട്ടീഷൻ" : "System Partition"; }

    // Battery & mAh
    String battTitle() { return ml ? "ബാറ്ററി" : "BATTERY"; }
    String battMahSection() { return ml ? "mAh ഉപയോഗം & ശേഷി" : "mAh USAGE & CAPACITY"; }
    String battCurrentHistTitle() { return ml ? "കറന്റ് (mA) — 60s" : "LIVE CURRENT (mA) · 60s"; }
    String battDetailsSection() { return ml ? "ബാറ്ററി ആരോഗ്യ & ഇലക്ട്രിക്കൽ വിവരങ്ങൾ" : "ELECTRICAL & HEALTH"; }
    String labelMahRemaining() { return ml ? "ബാക്കിയുള്ളത്" : "Remaining"; }
    String labelMahUsedFull() { return ml ? "100%-ൽ നിന്നും ഉപയോഗിച്ചത്" : "Used since 100%"; }
    String labelMahSessionUsed() { return ml ? "ഈ സെഷനിൽ ഉപയോഗിച്ചത്" : "Session Used"; }
    String labelMahSessionCharged() { return ml ? "ഈ സെഷനിൽ ചാർജ് ചെയ്തത്" : "Session Charged"; }
    String labelDesignCap() { return ml ? "ഡിസൈൻ കപ്പാസിറ്റി" : "Design Capacity"; }
    String labelFullCap() { return ml ? "ഇപ്പോഴത്തെ ഫുൾ കപ്പാസിറ്റി" : "Current Full Cap."; }
    String labelBattHealthPct() { return ml ? "കണക്കാക്കിയ ആരോഗ്യം" : "Est. Capacity Health"; }
    String labelBattCurrentNow() { return ml ? "ഇപ്പോഴത്തെ കറന്റ്" : "Current (Now)"; }
    String labelBattCurrentAvg() { return ml ? "ശരാശരി കറന്റ്" : "Current (Avg)"; }
    String labelBattPower() { return ml ? "പവർ" : "Power Draw / Input"; }
    String labelBattVoltage() { return ml ? "വോൾട്ടേജ്" : "Voltage"; }
    String labelBattStatus() { return ml ? "സ്റ്റാറ്റസ്" : "Status"; }
    String labelBattPlugged() { return ml ? "ചാർജർ തരം" : "Power Source"; }
    String labelBattHealth() { return ml ? "ബാറ്ററി ഹെൽത്ത്" : "Health Status"; }
    String labelBattCycles() { return ml ? "ചാർജ് സൈക്കിളുകൾ" : "Cycle Count"; }
    String labelBattTech() { return ml ? "ടെക്നോളജി" : "Technology"; }
    String labelBattEtaFull() { return ml ? "ഫുൾ ആകാൻ ബാക്കി" : "Est. Time to Full"; }
    String labelBattEtaEmpty() { return ml ? "തീരാൻ ബാക്കി (ഏകദേശം)" : "Est. Time to Empty"; }
    String labelBattEnergy() { return ml ? "ബാക്കി എനർജി" : "Energy Remaining"; }
    String labelPowerSave() { return ml ? "ബാറ്ററി സേവർ" : "Power Saver"; }
    String battSessionNote() {
        return ml
            ? "ആപ്പ് തുറന്ന ശേഷം ഉപയോഗിച്ച / ചാർജ് ചെയ്ത mAh ആണ് ഇവിടെ ട്രാക്ക് ചെയ്യുന്നത്. Reset അമർത്തി പുതുക്കാം."
            : "Tracks live mAh consumed/charged while PulseSpec runs (fuel-gauge charge counter or current integration).";
    }
    String battStatusCharging() { return ml ? "ചാർജ്ജ് ചെയ്യുന്നു" : "Charging"; }
    String battStatusDischarging() { return ml ? "ഡിസ്ചാർജിംഗ്" : "Discharging"; }
    String battStatusFull() { return ml ? "ഫുൾ ചാർജ്" : "Full"; }
    String battStatusNotCharging() { return ml ? "ചാർജ്ജ് ആകുന്നില്ല" : "Not Charging"; }
    String plugNone() { return ml ? "ബാറ്ററിയിൽ" : "On Battery"; }
    String plugAc() { return ml ? "AC ചാർജർ" : "AC Adapter"; }
    String plugUsb() { return "USB"; }
    String plugWireless() { return ml ? "വയർലെസ്സ്" : "Wireless"; }
    String plugDock() { return ml ? "ഡോക്ക്" : "Dock"; }
    String healthGood() { return ml ? "നല്ലത് (Good)" : "Good"; }
    String healthOverheat() { return ml ? "അധിക ചൂട്" : "Overheat"; }
    String healthDead() { return ml ? "തകരാറ് (Dead)" : "Dead"; }
    String healthOverVolt() { return ml ? "ഓവർ വോൾട്ടേജ്" : "Over Voltage"; }
    String healthCold() { return ml ? "അധിക തണുപ്പ്" : "Cold"; }
    String healthFail() { return ml ? "പരാജയം" : "Failure"; }
    String onLabel() { return ml ? "ഓൺ" : "ON"; }
    String offLabel() { return ml ? "ഓഫ്" : "OFF"; }
    String sessionResetToast() { return ml ? "സെഷൻ റീസെറ്റ് ചെയ്തു" : "Session counters reset"; }

    // Network
    String netLiveSection() { return ml ? "തത്സമയ നെറ്റ്‌വർക്ക് വേഗത" : "LIVE NETWORK THROUGHPUT"; }
    String netDownLabel() { return ml ? "ഡൗൺലോഡ്" : "Download"; }
    String netUpLabel() { return ml ? "അപ്‌ലോഡ്" : "Upload"; }
    String netDownGraph() { return ml ? "ഡൗൺലോഡ് വേഗത (60s)" : "DOWNLOAD SPEED (60s)"; }
    String netUpGraph() { return ml ? "അപ്‌ലോഡ് വേഗത (60s)" : "UPLOAD SPEED (60s)"; }
    String netUsageSection() { return ml ? "ഡാറ്റ ഉപയോഗം (Session & Boot)" : "DATA USAGE"; }
    String netLinkSection() { return ml ? "കണക്ഷൻ വിശദാംശങ്ങൾ" : "CONNECTION DETAILS"; }
    String labelNetSessionRx() { return ml ? "സെഷൻ ഡൗൺലോഡ്" : "Session Received"; }
    String labelNetSessionTx() { return ml ? "സെഷൻ അപ്‌ലോഡ്" : "Session Sent"; }
    String labelNetBootTotal() { return ml ? "ബൂട്ട് മുതൽ ആകെ" : "Since Boot (Total)"; }
    String labelNetMobile() { return ml ? "മൊബൈൽ ഡാറ്റ (Boot)" : "Mobile Data (Boot)"; }
    String labelNetWifiOther() { return ml ? "Wi-Fi / മറ്റുള്ളവ (Boot)" : "Wi-Fi / Other (Boot)"; }
    String labelNetPackets() { return ml ? "പാക്കറ്റുകൾ (RX / TX)" : "Packets (RX / TX)"; }
    String labelNetOwnApp() { return ml ? "ഈ ആപ്പിന്റെ ഡാറ്റ" : "PulseSpec Data"; }
    String labelNetStatus() { return ml ? "കണക്ഷൻ അവസ്ഥ" : "Connection State"; }
    String labelNetMetered() { return ml ? "മീറ്റർഡ് നെറ്റ്‌വർക്ക്" : "Metered"; }
    String labelNetLinkCap() { return ml ? "ലിങ്ക് കപ്പാസിറ്റി (est.)" : "Est. Link Bandwidth"; }
    String labelNetWifiSpeed() { return ml ? "Wi-Fi ലിങ്ക് സ്പീഡ്" : "Wi-Fi Link Speed"; }
    String labelNetWifiFreq() { return ml ? "Wi-Fi ഫ്രീക്വൻസി" : "Wi-Fi Frequency"; }
    String labelNetWifiStd() { return ml ? "Wi-Fi സ്റ്റാൻഡേർഡ്" : "Wi-Fi Standard"; }
    String labelNetSignal() { return ml ? "സിഗ്നൽ ശക്തി" : "Signal Strength"; }
    String labelNetIface() { return ml ? "ഇന്റർഫേസ്" : "Interface"; }
    String labelNetIp() { return ml ? "ലോക്കൽ IP" : "Local IP"; }
    String labelNetDns() { return "DNS"; }
    String labelNetMtu() { return "MTU"; }
    String yesLabel() { return ml ? "അതെ" : "Yes"; }
    String noLabel() { return ml ? "അല്ല" : "No"; }
    String offlineLabel() { return ml ? "ഓഫ്‌ലൈൻ" : "Offline"; }
    String validatedLabel() { return ml ? "ഇന്റർനെറ്റ് സജീവം" : "Validated"; }
    String noInternetLabel() { return ml ? "കണക്ഷൻ മാത്രം" : "Limited / Unvalidated"; }
    String netVpnBadge() { return "VPN"; }

    // Apps / Processes
    String appsSelfTitle() { return ml ? "ഈ ആപ്പ് (Live Process)" : "THIS APP (LIVE PROCESS)"; }
    String appsUsageBannerTitle() {
        return ml ? "24h ഉപയോഗം, ഡാറ്റ & സ്റ്റോറേജ് കാണാൻ" : "Unlock 24h Usage, Data & Storage";
    }
    String appsUsageBannerBody() {
        return ml
            ? "Android-ൽ മറ്റ് ആപ്പുകളുടെ സ്ക്രീൻ ടൈം, ഡാറ്റ, ആപ്പ്+ഡാറ്റ സൈസ് എന്നിവ കാണാൻ Settings → Usage access ഓപ്ഷണലായി നൽകാം."
            : "Optional: grant Usage Access in Android Settings to show each app's 24h foreground time, total data/cache size, and network bytes.";
    }
    String appsGrantBtn() { return ml ? "അനുമതി നൽകുക" : "Grant Usage Access"; }
    String appsUsageEnabled() {
        return ml ? "Usage Access സജീവമാണ് (24h സ്ഥിതിവിവരക്കണക്ക്)" : "Usage Access active · showing 24h usage, storage & data";
    }
    String appsLimitNote() {
        return ml
            ? "Android 11–16 സുരക്ഷാ നിയമം കാരണം സാധാരണ ആപ്പുകൾക്ക് മറ്റ് ആപ്പുകളുടെ തത്സമയ RAM% കാണാനോ നേരിട്ട് Force Stop ചെയ്യാനോ കഴിയില്ല. ആപ്പ് ടാപ്പ് ചെയ്ത് App Info തുറന്ന് നിർത്താം."
            : "Android 11–16 blocks non-root apps from reading other apps' live RAM% or killing them directly. Tap any app to open App Info or launch it.";
    }
    String appsSearchHint() { return ml ? "ആപ്പുകൾ തിരയുക..." : "Search apps..."; }
    String filterAll() { return ml ? "എല്ലാം" : "All"; }
    String filterUser() { return ml ? "യൂസർ" : "User"; }
    String filterSystem() { return ml ? "സിസ്റ്റം" : "System"; }
    String sortName() { return ml ? "പേര്" : "Name"; }
    String sortSize() { return ml ? "സൈസ്" : "Size"; }
    String sortUsage() { return ml ? "ഉപയോഗം" : "Usage"; }
    String sortData() { return ml ? "ഡാറ്റ" : "Data"; }
    String appsLoading() { return ml ? "ആപ്പുകൾ ലോഡ് ചെയ്യുന്നു..." : "Loading apps..."; }
    String appsEmpty() { return ml ? "ആപ്പുകൾ കണ്ടെത്തിയില്ല" : "No matching apps"; }
    String actionOpenApp() { return ml ? "തുറക്കുക" : "Open"; }
    String actionAppInfo() { return ml ? "App Info / നിർത്തുക" : "App Info"; }
    String actionCopyPkg() { return ml ? "പാക്കേജ് കോപ്പി" : "Copy Pkg"; }
    String pkgCopiedToast() { return ml ? "പാക്കേജ് നെയിം കോപ്പി ചെയ്തു" : "Package name copied"; }
    String labelSysTag() { return ml ? "സിസ്റ്റം" : "SYS"; }
    String labelUserTag() { return ml ? "യൂസർ" : "USER"; }

    // Device / Thermal
    String deviceSection() { return ml ? "താപനില & ഫോൺ വിവരങ്ങൾ" : "THERMAL & DEVICE"; }
    String labelThermalStatus() { return ml ? "തെർമൽ അവസ്ഥ" : "Thermal Status"; }
    String labelThermalHeadroom() { return ml ? "തെർമൽ ഹെഡ്‌റൂം" : "Thermal Headroom"; }
    String labelCpuZoneTemp() { return ml ? "സിപിയു സെൻസർ" : "SoC Sensor Temp"; }
    String labelBatteryTemp() { return ml ? "ബാറ്ററി താപനില" : "Battery Temp"; }
    String labelBatteryLevel() { return ml ? "ബാറ്ററി ചാർജ്" : "Battery Level"; }
    String labelCharging() { return ml ? "ചാർജ്ജ് ചെയ്യുന്നു" : "Charging"; }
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

    String copyReport() { return ml ? "മുഴുവൻ റിപ്പോർട്ട് കോപ്പി ചെയ്യുക" : "Copy Full System Report"; }
    String copiedToast() { return ml ? "റിപ്പോർട്ട് ക്ലിപ്പ്ബോർഡിൽ കോപ്പി ചെയ്തു" : "System report copied to clipboard"; }
    String offlineBadge() {
        return ml
            ? "100% ഓഫ്‌ലൈൻ · INTERNET permission ഇല്ല · നിങ്ങളുടെ ഡാറ്റ ഫോണിൽ തന്നെ"
            : "100% Offline · No INTERNET permission · All data stays on-device";
    }
    String permissionsSummary() {
        return ml
            ? "അനുമതികൾ: ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE (സാധാരണ അനുമതികൾ മാത്രം), ഓപ്ഷണൽ PACKAGE_USAGE_STATS. INTERNET permission ഇല്ല."
            : "Permissions: ACCESS_NETWORK_STATE & ACCESS_WIFI_STATE (normal, no prompt), optional PACKAGE_USAGE_STATS (Settings). No INTERNET permission.";
    }
}
