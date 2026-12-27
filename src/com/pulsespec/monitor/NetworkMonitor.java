package com.pulsespec.monitor;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.TrafficStats;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Process;
import android.os.SystemClock;
import android.text.TextUtils;

import com.pulsespec.monitor.HardwareModels.NetworkSnapshot;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Offline network telemetry monitor using TrafficStats + ConnectivityManager.
 * Requires only normal install-time ACCESS_NETWORK_STATE / ACCESS_WIFI_STATE (NO INTERNET permission).
 */
public final class NetworkMonitor {

    private final Context context;
    private final ConnectivityManager connManager;
    private final WifiManager wifiManager;
    private final int myUid;

    private boolean initialized = false;
    private long lastElapsedMs = -1L;
    private long prevTotalRx = -1L;
    private long prevTotalTx = -1L;
    private long prevRxPackets = -1L;
    private long prevTxPackets = -1L;

    private long sessionRxBytes = 0L;
    private long sessionTxBytes = 0L;
    private double peakDownBps = 0.0;
    private double peakUpBps = 0.0;

    NetworkMonitor(Context context) {
        this.context = context.getApplicationContext();
        this.myUid = Process.myUid();
        ConnectivityManager cm = null;
        WifiManager wm = null;
        try {
            cm = (ConnectivityManager) this.context.getSystemService(Context.CONNECTIVITY_SERVICE);
        } catch (Throwable ignored) {
        }
        try {
            wm = (WifiManager) this.context.getSystemService(Context.WIFI_SERVICE);
        } catch (Throwable ignored) {
        }
        this.connManager = cm;
        this.wifiManager = wm;
    }

    synchronized void resetSession() {
        sessionRxBytes = 0L;
        sessionTxBytes = 0L;
        peakDownBps = 0.0;
        peakUpBps = 0.0;
        lastElapsedMs = -1L;
        initialized = false;
    }

    synchronized NetworkSnapshot sample() {
        long totalRx = safeTraffic(TrafficStats.getTotalRxBytes());
        long totalTx = safeTraffic(TrafficStats.getTotalTxBytes());
        long mobileRx = safeTraffic(TrafficStats.getMobileRxBytes());
        long mobileTx = safeTraffic(TrafficStats.getMobileTxBytes());
        long rxPkts = safeTraffic(TrafficStats.getTotalRxPackets());
        long txPkts = safeTraffic(TrafficStats.getTotalTxPackets());

        long ownRx = safeTraffic(TrafficStats.getUidRxBytes(myUid));
        long ownTx = safeTraffic(TrafficStats.getUidTxBytes(myUid));

        boolean supported = (totalRx >= 0L && totalTx >= 0L);

        long wifiOtherRx = (totalRx >= 0L && mobileRx >= 0L) ? Math.max(0L, totalRx - mobileRx) : -1L;
        long wifiOtherTx = (totalTx >= 0L && mobileTx >= 0L) ? Math.max(0L, totalTx - mobileTx) : -1L;

        double downBps = 0.0;
        double upBps = 0.0;
        double rxPps = 0.0;
        double txPps = 0.0;

        long now = SystemClock.elapsedRealtime();
        if (!initialized) {
            initialized = true;
            lastElapsedMs = now;
            prevTotalRx = totalRx;
            prevTotalTx = totalTx;
            prevRxPackets = rxPkts;
            prevTxPackets = txPkts;
        } else {
            long dtMs = Math.max(1L, now - lastElapsedMs);
            if (supported && prevTotalRx >= 0L && prevTotalTx >= 0L) {
                long dRx = totalRx - prevTotalRx;
                long dTx = totalTx - prevTotalTx;
                if (dRx >= 0L && dtMs <= 15_000L) {
                    downBps = (dRx * 1000.0) / dtMs;
                    sessionRxBytes += dRx;
                    if (downBps > peakDownBps) peakDownBps = downBps;
                }
                if (dTx >= 0L && dtMs <= 15_000L) {
                    upBps = (dTx * 1000.0) / dtMs;
                    sessionTxBytes += dTx;
                    if (upBps > peakUpBps) peakUpBps = upBps;
                }
            }
            if (rxPkts >= 0L && prevRxPackets >= 0L && rxPkts >= prevRxPackets && dtMs <= 15_000L) {
                rxPps = ((rxPkts - prevRxPackets) * 1000.0) / dtMs;
            }
            if (txPkts >= 0L && prevTxPackets >= 0L && txPkts >= prevTxPackets && dtMs <= 15_000L) {
                txPps = ((txPkts - prevTxPackets) * 1000.0) / dtMs;
            }
            lastElapsedMs = now;
            prevTotalRx = totalRx;
            prevTotalTx = totalTx;
            prevRxPackets = rxPkts;
            prevTxPackets = txPkts;
        }

        // Connectivity & link details
        boolean connected = false;
        boolean validated = false;
        boolean metered = false;
        boolean vpnActive = false;
        String transport = "Offline";
        int linkDownKbps = -1;
        int linkUpKbps = -1;
        int signalDbm = Integer.MIN_VALUE;
        int wifiLinkMbps = -1;
        int wifiRxMbps = -1;
        int wifiTxMbps = -1;
        int wifiFreqMhz = -1;
        String wifiStandard = "";
        String ifaceName = "";
        String localIps = "";
        String dnsList = "";
        int mtu = -1;

        if (connManager != null) {
            try {
                Network active = connManager.getActiveNetwork();
                if (active != null) {
                    NetworkCapabilities caps = connManager.getNetworkCapabilities(active);
                    if (caps != null) {
                        connected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
                        validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
                        metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
                        vpnActive = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN);

                        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                            transport = "Wi-Fi";
                        } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                            transport = "Mobile";
                        } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                            transport = "Ethernet";
                        } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) {
                            transport = "Bluetooth";
                        } else if (vpnActive) {
                            transport = "VPN";
                        } else {
                            transport = "Connected";
                            connected = true;
                        }

                        linkDownKbps = caps.getLinkDownstreamBandwidthKbps();
                        linkUpKbps = caps.getLinkUpstreamBandwidthKbps();

                        if (Build.VERSION.SDK_INT >= 29) {
                            int sig = Api29Net.getSignalStrength(caps);
                            if (sig != Integer.MIN_VALUE && sig < 0 && sig > -160) {
                                signalDbm = sig;
                            }
                            Object ti = Api29Net.getTransportInfo(caps);
                            if (ti instanceof WifiInfo) {
                                WifiInfo wi = (WifiInfo) ti;
                                wifiLinkMbps = wi.getLinkSpeed();
                                wifiRxMbps = Api29Net.getRxLinkSpeedMbps(wi);
                                wifiTxMbps = Api29Net.getTxLinkSpeedMbps(wi);
                                wifiFreqMhz = wi.getFrequency();
                                if (wi.getRssi() < 0 && wi.getRssi() > -140) {
                                    signalDbm = wi.getRssi();
                                }
                                if (Build.VERSION.SDK_INT >= 30) {
                                    wifiStandard = formatWifiStandard(Api30Net.getWifiStandard(wi));
                                }
                            }
                        }
                    }

                    LinkProperties lp = connManager.getLinkProperties(active);
                    if (lp != null) {
                        if (lp.getInterfaceName() != null) ifaceName = lp.getInterfaceName();
                        List<String> ips = new ArrayList<String>();
                        for (LinkAddress la : lp.getLinkAddresses()) {
                            if (la != null && la.getAddress() != null) {
                                String host = la.getAddress().getHostAddress();
                                if (host != null && !host.isEmpty()) {
                                    int pct = host.indexOf('%');
                                    if (pct > 0) host = host.substring(0, pct);
                                    ips.add(host);
                                }
                            }
                        }
                        if (!ips.isEmpty()) localIps = TextUtils.join(", ", ips);

                        List<String> dns = new ArrayList<String>();
                        for (InetAddress addr : lp.getDnsServers()) {
                            if (addr != null) {
                                String h = addr.getHostAddress();
                                if (h != null && !h.isEmpty()) dns.add(h);
                            }
                        }
                        if (!dns.isEmpty()) dnsList = TextUtils.join(", ", dns);

                        if (Build.VERSION.SDK_INT >= 29) {
                            mtu = Api29Net.getMtu(lp);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        // Wi-Fi fallback via WifiManager if TransportInfo didn't provide it
        if ("Wi-Fi".equals(transport) && wifiLinkMbps <= 0 && wifiManager != null) {
            try {
                @SuppressWarnings("deprecation")
                WifiInfo wi = wifiManager.getConnectionInfo();
                if (wi != null) {
                    if (wi.getLinkSpeed() > 0) wifiLinkMbps = wi.getLinkSpeed();
                    if (wi.getFrequency() > 0) wifiFreqMhz = wi.getFrequency();
                    if (signalDbm == Integer.MIN_VALUE && wi.getRssi() < 0 && wi.getRssi() > -140) {
                        signalDbm = wi.getRssi();
                    }
                    if (Build.VERSION.SDK_INT >= 30 && wifiStandard.isEmpty()) {
                        wifiStandard = formatWifiStandard(Api30Net.getWifiStandard(wi));
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        return new NetworkSnapshot(
            supported,
            connected,
            validated,
            metered,
            vpnActive,
            transport,
            downBps,
            upBps,
            peakDownBps,
            peakUpBps,
            rxPps,
            txPps,
            sessionRxBytes,
            sessionTxBytes,
            totalRx,
            totalTx,
            mobileRx,
            mobileTx,
            wifiOtherRx,
            wifiOtherTx,
            rxPkts,
            txPkts,
            ownRx,
            ownTx,
            linkDownKbps,
            linkUpKbps,
            signalDbm,
            wifiLinkMbps,
            wifiRxMbps,
            wifiTxMbps,
            wifiFreqMhz,
            wifiStandard,
            ifaceName,
            localIps,
            dnsList,
            mtu
        );
    }

    public static String formatSpeed(double bytesPerSec, boolean asBits) {
        if (bytesPerSec < 0 || Double.isNaN(bytesPerSec)) return "0";
        if (asBits) {
            double bps = bytesPerSec * 8.0;
            if (bps >= 1_000_000_000.0) return String.format(Locale.US, "%.2f Gbps", bps / 1_000_000_000.0);
            if (bps >= 1_000_000.0) return String.format(Locale.US, "%.2f Mbps", bps / 1_000_000.0);
            if (bps >= 1_000.0) return String.format(Locale.US, "%.1f Kbps", bps / 1_000.0);
            return String.format(Locale.US, "%.0f bps", bps);
        } else {
            if (bytesPerSec >= 1024.0 * 1024.0 * 1024.0) return String.format(Locale.US, "%.2f GB/s", bytesPerSec / (1024.0 * 1024.0 * 1024.0));
            if (bytesPerSec >= 1024.0 * 1024.0) return String.format(Locale.US, "%.2f MB/s", bytesPerSec / (1024.0 * 1024.0));
            if (bytesPerSec >= 1024.0) return String.format(Locale.US, "%.1f KB/s", bytesPerSec / 1024.0);
            return String.format(Locale.US, "%.0f B/s", bytesPerSec);
        }
    }

    static String formatWifiStandard(int std) {
        switch (std) {
            case 1: return "Wi-Fi (802.11a/b/g)";
            case 4: return "Wi-Fi 4 (802.11n)";
            case 5: return "Wi-Fi 5 (802.11ac)";
            case 6: return "Wi-Fi 6 (802.11ax)";
            case 7: return "Wi-Fi (802.11ad 60 GHz)";
            case 8: return "Wi-Fi 7 (802.11be)";
            default: return "";
        }
    }

    private static long safeTraffic(long val) {
        return val >= 0L ? val : -1L;
    }

    private static final class Api29Net {
        static int getSignalStrength(NetworkCapabilities caps) {
            try { return caps.getSignalStrength(); } catch (Throwable ignored) { return Integer.MIN_VALUE; }
        }
        static Object getTransportInfo(NetworkCapabilities caps) {
            try { return caps.getTransportInfo(); } catch (Throwable ignored) { return null; }
        }
        static int getRxLinkSpeedMbps(WifiInfo wi) {
            try { return wi.getRxLinkSpeedMbps(); } catch (Throwable ignored) { return -1; }
        }
        static int getTxLinkSpeedMbps(WifiInfo wi) {
            try { return wi.getTxLinkSpeedMbps(); } catch (Throwable ignored) { return -1; }
        }
        static int getMtu(LinkProperties lp) {
            try { return lp.getMtu(); } catch (Throwable ignored) { return -1; }
        }
    }

    private static final class Api30Net {
        static int getWifiStandard(WifiInfo wi) {
            try { return wi.getWifiStandard(); } catch (Throwable ignored) { return 0; }
        }
    }
}
