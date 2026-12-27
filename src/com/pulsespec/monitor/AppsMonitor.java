package com.pulsespec.monitor;

import android.app.AppOpsManager;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.os.Build;
import android.os.Process;
import android.os.UserHandle;
import android.os.storage.StorageManager;

import com.pulsespec.monitor.HardwareModels.AppEntry;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Installed launcher-app inspector using <queries> (no QUERY_ALL_PACKAGES needed).
 * When the user optionally grants PACKAGE_USAGE_STATS in Settings, enriches each app
 * with 24h foreground usage time, last used time, total storage/data/cache size,
 * and 24h mobile + Wi-Fi network consumption.
 */
public final class AppsMonitor {

    private final Context context;
    private volatile int cachedLauncherCount = 0;

    AppsMonitor(Context context) {
        this.context = context.getApplicationContext();
    }

    int getCachedLauncherCount() {
        return cachedLauncherCount;
    }

    public boolean hasUsageAccess() {
        try {
            AppOpsManager appOps = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
            if (appOps == null) return false;
            int mode;
            if (Build.VERSION.SDK_INT >= 29) {
                mode = Api29AppOps.unsafeCheckOpNoThrow(appOps, AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), context.getPackageName());
            } else {
                @SuppressWarnings("deprecation")
                int m = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), context.getPackageName());
                mode = m;
            }
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Heavy call — run on a background thread only.
     */
    public List<AppEntry> loadApps(boolean usageGranted) {
        List<AppEntry> results = new ArrayList<AppEntry>();
        PackageManager pm = context.getPackageManager();
        if (pm == null) return results;

        long now = System.currentTimeMillis();
        long dayAgo = now - 24L * 3600L * 1000L;

        Map<String, UsageStats> usageMap = new HashMap<String, UsageStats>();
        Map<Integer, Long> netByUid = new HashMap<Integer, Long>();
        if (usageGranted) {
            usageMap = queryUsageMap24h(dayAgo, now);
            netByUid = queryNetworkBytesByUid24h(dayAgo, now);
        }

        Intent launcherIntent = new Intent(Intent.ACTION_MAIN);
        launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved = new ArrayList<ResolveInfo>();
        try {
            List<ResolveInfo> list = pm.queryIntentActivities(launcherIntent, 0);
            if (list != null) resolved.addAll(list);
        } catch (Throwable ignored) {
        }

        Set<String> seen = new HashSet<String>();
        StorageStatsManager ssm = null;
        UserHandle userHandle = null;
        UUID defaultUuid = null;
        if (usageGranted && Build.VERSION.SDK_INT >= 26) {
            try {
                ssm = (StorageStatsManager) context.getSystemService(Context.STORAGE_STATS_SERVICE);
                userHandle = Process.myUserHandle();
                defaultUuid = StorageManager.UUID_DEFAULT;
            } catch (Throwable ignored) {
                ssm = null;
            }
        }

        for (ResolveInfo ri : resolved) {
            if (ri == null || ri.activityInfo == null || ri.activityInfo.packageName == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (!seen.add(pkg)) continue;

            try {
                ApplicationInfo ai = ri.activityInfo.applicationInfo;
                if (ai == null) {
                    ai = pm.getApplicationInfo(pkg, 0);
                }
                PackageInfo pi = pm.getPackageInfo(pkg, 0);

                CharSequence lblCs = ri.loadLabel(pm);
                String label = lblCs != null ? lblCs.toString().trim() : pkg;
                if (label.isEmpty()) label = pkg;

                String ver = (pi != null && pi.versionName != null) ? pi.versionName : "";
                int uid = ai.uid;
                int targetSdk = ai.targetSdkVersion;
                boolean isSys = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;

                long apkBytes = 0L;
                if (ai.sourceDir != null) {
                    try {
                        File f = new File(ai.sourceDir);
                        if (f.exists()) apkBytes = f.length();
                    } catch (Throwable ignored) {
                    }
                }
                long firstInstall = pi != null ? pi.firstInstallTime : 0L;
                long lastUpdate = pi != null ? pi.lastUpdateTime : 0L;

                Drawable icon = null;
                try {
                    icon = ri.loadIcon(pm);
                } catch (Throwable ignored) {
                }

                long fgMs = -1L;
                long lastUsedMs = -1L;
                long totalStor = -1L;
                long dataStor = -1L;
                long cacheStor = -1L;
                long netBytes = -1L;

                if (usageGranted) {
                    UsageStats us = usageMap.get(pkg);
                    if (us != null) {
                        fgMs = us.getTotalTimeInForeground();
                        lastUsedMs = us.getLastTimeUsed();
                    } else {
                        fgMs = 0L;
                    }

                    Long nb = netByUid.get(uid);
                    netBytes = nb != null ? nb : 0L;

                    if (ssm != null && Build.VERSION.SDK_INT >= 26) {
                        long[] st = Api26Apps.queryStorage(ssm, defaultUuid, uid, userHandle);
                        if (st != null) {
                            totalStor = st[0];
                            dataStor = st[1];
                            cacheStor = st[2];
                        }
                    }
                }

                results.add(new AppEntry(
                    label, pkg, ver, uid, targetSdk, isSys, apkBytes,
                    firstInstall, lastUpdate, icon,
                    fgMs, lastUsedMs, totalStor, dataStor, cacheStor, netBytes
                ));
            } catch (Throwable ignored) {
            }
        }

        cachedLauncherCount = results.size();
        return results;
    }

    private Map<String, UsageStats> queryUsageMap24h(long startMs, long endMs) {
        Map<String, UsageStats> map = new HashMap<String, UsageStats>();
        try {
            UsageStatsManager usm = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return map;
            List<UsageStats> list = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs);
            if (list == null) return map;
            for (UsageStats us : list) {
                if (us == null || us.getPackageName() == null) continue;
                UsageStats prev = map.get(us.getPackageName());
                if (prev == null || us.getTotalTimeInForeground() > prev.getTotalTimeInForeground()) {
                    map.put(us.getPackageName(), us);
                }
            }
        } catch (Throwable ignored) {
        }
        return map;
    }

    private Map<Integer, Long> queryNetworkBytesByUid24h(long startMs, long endMs) {
        Map<Integer, Long> totals = new HashMap<Integer, Long>();
        try {
            NetworkStatsManager nsm = (NetworkStatsManager) context.getSystemService(Context.NETWORK_STATS_SERVICE);
            if (nsm == null) return totals;
            @SuppressWarnings("deprecation")
            int wifiType = ConnectivityManager.TYPE_WIFI;
            @SuppressWarnings("deprecation")
            int mobType = ConnectivityManager.TYPE_MOBILE;
            accumulateNetworkStats(nsm, wifiType, startMs, endMs, totals);
            accumulateNetworkStats(nsm, mobType, startMs, endMs, totals);
        } catch (Throwable ignored) {
        }
        return totals;
    }

    private static void accumulateNetworkStats(NetworkStatsManager nsm, int netType,
                                               long startMs, long endMs,
                                               Map<Integer, Long> out) {
        NetworkStats stats = null;
        try {
            stats = nsm.querySummary(netType, null, startMs, endMs);
            if (stats == null) return;
            NetworkStats.Bucket bucket = new NetworkStats.Bucket();
            while (stats.hasNextBucket()) {
                if (!stats.getNextBucket(bucket)) break;
                int uid = bucket.getUid();
                long bytes = Math.max(0L, bucket.getRxBytes()) + Math.max(0L, bucket.getTxBytes());
                if (uid >= 0 && bytes > 0L) {
                    Long prev = out.get(uid);
                    out.put(uid, (prev == null ? 0L : prev) + bytes);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (stats != null) {
                try { stats.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static final class Api26Apps {
        static long[] queryStorage(StorageStatsManager ssm, UUID uuid, int uid, UserHandle user) {
            try {
                StorageStats ss = ssm.queryStatsForUid(uuid, uid);
                if (ss == null) return null;
                long app = ss.getAppBytes();
                long data = ss.getDataBytes();
                long cache = ss.getCacheBytes();
                return new long[] { app + data, data, cache };
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    private static final class Api29AppOps {
        static int unsafeCheckOpNoThrow(AppOpsManager appOps, String op, int uid, String pkg) {
            try {
                return appOps.unsafeCheckOpNoThrow(op, uid, pkg);
            } catch (Throwable ignored) {
                return AppOpsManager.MODE_DEFAULT;
            }
        }
    }
}
