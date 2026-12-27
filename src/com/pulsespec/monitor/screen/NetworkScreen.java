package com.pulsespec.monitor.screen;

import android.content.Context;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.pulsespec.monitor.HardwareModels.NetworkSnapshot;
import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.NetworkMonitor;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.SystemTelemetry;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.ExpandableSection;
import com.pulsespec.monitor.ui.LiveTraceView;
import com.pulsespec.monitor.ui.RowItem;
import com.pulsespec.monitor.ui.SectionGroup;
import com.pulsespec.monitor.ui.UiFactory;

/**
 * Network screen: download and upload large numbers, single shared auto-scale chart
 * (download accent + fill, upload textSecondary line with no fill), data usage, connection,
 * and collapsed Advanced technical details.
 */
public final class NetworkScreen implements Screen {

    private final Context ctx;
    private final ScreenNavigator nav;
    private AppTheme theme;

    private final ScrollView scroll;
    private final LinearLayout content;
    private final TextView titleView;

    private final LinearLayout heroCard;
    private final TextView downLabel, downValue;
    private final TextView upLabel, upValue;
    private final LiveTraceView chart;

    private final TextView usageHeading;
    private final SectionGroup usageGroup;
    private final RowItem rowSession, rowBoot, rowMobile, rowWifi;
    private final TextView resetBtn;

    private final TextView connHeading;
    private final SectionGroup connGroup;
    private final RowItem rowStatus, rowSignal, rowLinkSpeed, rowFreq, rowStd, rowMetered;

    private final ExpandableSection advanced;
    private final RowItem rowIface, rowIp, rowDns, rowMtu, rowPackets;

    private TelemetrySnapshot lastSnap;
    private TelemetryHistory lastHistory;

    public NetworkScreen(final Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;
        this.nav = nav;

        scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S12),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S32));

        titleView = UiFactory.title(ctx, theme, ctx.getString(R.string.network_title));
        content.addView(titleView);

        // Hero card: two large numbers + one shared auto-scale dual-line chart
        heroCard = new LinearLayout(ctx);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setBackground(theme.roundedSurface(AppTheme.R_HERO));
        heroCard.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S20),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S16));

        LinearLayout speedsRow = new LinearLayout(ctx);
        speedsRow.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout downCol = new LinearLayout(ctx);
        downCol.setOrientation(LinearLayout.VERTICAL);
        downLabel = UiFactory.caption(ctx, theme, ctx.getString(R.string.network_download), theme.accent);
        downValue = makeSpeedText();
        downCol.addView(downLabel);
        downCol.addView(downValue, UiFactory.blockTopMargin(theme, AppTheme.S4));

        LinearLayout upCol = new LinearLayout(ctx);
        upCol.setOrientation(LinearLayout.VERTICAL);
        upLabel = UiFactory.caption(ctx, theme, ctx.getString(R.string.network_upload), theme.textSecondary);
        upValue = makeSpeedText();
        upCol.addView(upLabel);
        upCol.addView(upValue, UiFactory.blockTopMargin(theme, AppTheme.S4));

        speedsRow.addView(downCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        speedsRow.addView(upCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        heroCard.addView(speedsRow);

        chart = new LiveTraceView(ctx, theme);
        chart.configure(true, 16384f, true);
        chart.setContentDescription(ctx.getString(R.string.network_chart_desc));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, theme.dp(124));
        cLp.topMargin = theme.dp(AppTheme.S16);
        heroCard.addView(chart, cLp);
        content.addView(heroCard, UiFactory.blockTopMargin(theme, AppTheme.S16));

        // Data usage
        usageHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.network_data_usage));
        content.addView(usageHeading, UiFactory.sectionTopMargin(theme));

        usageGroup = new SectionGroup(ctx, theme);
        rowSession = usageGroup.addRow(ctx, theme, ctx.getString(R.string.network_this_session), false);
        rowBoot = usageGroup.addRow(ctx, theme, ctx.getString(R.string.network_since_boot), false);
        rowMobile = usageGroup.addRow(ctx, theme, ctx.getString(R.string.network_mobile_boot), false);
        rowWifi = usageGroup.addRow(ctx, theme, ctx.getString(R.string.network_wifi_boot), false);
        content.addView(usageGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        resetBtn = UiFactory.actionButton(ctx, theme, ctx.getString(R.string.reset_session), false,
            new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    nav.resetNetworkSession();
                    Toast.makeText(ctx, R.string.session_reset_done, Toast.LENGTH_SHORT).show();
                }
            });
        content.addView(resetBtn, UiFactory.blockTopMargin(theme, AppTheme.S12));

        // Connection
        connHeading = UiFactory.sectionHeading(ctx, theme, ctx.getString(R.string.network_connection));
        content.addView(connHeading, UiFactory.sectionTopMargin(theme));

        connGroup = new SectionGroup(ctx, theme);
        rowStatus = connGroup.addRow(ctx, theme, ctx.getString(R.string.network_status), false);
        rowSignal = connGroup.addRow(ctx, theme, ctx.getString(R.string.network_signal), false);
        rowLinkSpeed = connGroup.addRow(ctx, theme, ctx.getString(R.string.network_link_speed), false);
        rowFreq = connGroup.addRow(ctx, theme, ctx.getString(R.string.network_frequency), false);
        rowStd = connGroup.addRow(ctx, theme, ctx.getString(R.string.network_standard), false);
        rowMetered = connGroup.addRow(ctx, theme, ctx.getString(R.string.network_metered), false);
        content.addView(connGroup.container, UiFactory.blockTopMargin(theme, AppTheme.S12));

        // Advanced
        advanced = new ExpandableSection(ctx, theme, ctx.getString(R.string.advanced), content);
        rowIface = advanced.body.addRow(ctx, theme, ctx.getString(R.string.network_interface), false);
        rowIp = advanced.body.addRow(ctx, theme, ctx.getString(R.string.network_local_ip), false);
        rowDns = advanced.body.addRow(ctx, theme, ctx.getString(R.string.network_dns), false);
        rowMtu = advanced.body.addRow(ctx, theme, ctx.getString(R.string.network_mtu), false);
        rowPackets = advanced.body.addRow(ctx, theme, ctx.getString(R.string.network_packets), false);
        content.addView(advanced.root, UiFactory.blockTopMargin(theme, AppTheme.S24));

        scroll.addView(content);
    }

    private TextView makeSpeedText() {
        TextView tv = new TextView(ctx);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f);
        tv.setTypeface(theme.fontMedium);
        tv.setTextColor(theme.textPrimary);
        tv.setIncludeFontPadding(false);
        AppTheme.enableTabularNums(tv);
        tv.setText("--");
        return tv;
    }

    private CharSequence splitSpeed(double bps, boolean asBits) {
        String full = NetworkMonitor.formatSpeed(bps, asBits);
        int sp = full.indexOf(' ');
        if (sp > 0) {
            return theme.valueWithUnit(full.substring(0, sp), full.substring(sp), 0.54f);
        }
        return full;
    }

    @Override
    public View getView() {
        return scroll;
    }

    @Override
    public void render(TelemetrySnapshot snap, TelemetryHistory history, boolean animate) {
        if (snap == null) return;
        this.lastSnap = snap;
        this.lastHistory = history;
        NetworkSnapshot n = snap.network;
        boolean bits = nav.isNetAsBits();

        downValue.setText(splitSpeed(n.downBps, bits));
        upValue.setText(splitSpeed(n.upBps, bits));

        chart.setContinuousScrollEnabled(nav.isLiveEnabled() && animate);
        if (history != null) {
            chart.updateFromHistory(history.netDownBps, history.netUpBps,
                history.lastSampleElapsedMs, history.intervalMs);
        }

        // Data usage
        rowSession.setValue(SystemTelemetry.formatDataBytes(n.sessionRxBytes)
            + " down · " + SystemTelemetry.formatDataBytes(n.sessionTxBytes) + " up");

        if (n.totalRxBytes >= 0 && n.totalTxBytes >= 0) {
            rowBoot.setVisible(true);
            rowBoot.setValue(SystemTelemetry.formatDataBytes(n.totalRxBytes)
                + " down · " + SystemTelemetry.formatDataBytes(n.totalTxBytes) + " up");
        } else {
            rowBoot.setVisible(false);
        }

        if (n.mobileRxBytes >= 0 && n.mobileTxBytes >= 0) {
            rowMobile.setVisible(true);
            rowMobile.setValue(SystemTelemetry.formatDataBytes(n.mobileRxBytes)
                + " · " + SystemTelemetry.formatDataBytes(n.mobileTxBytes));
        } else {
            rowMobile.setVisible(false);
        }

        if (n.wifiOtherRxBytes >= 0 && n.wifiOtherTxBytes >= 0) {
            rowWifi.setVisible(true);
            rowWifi.setValue(SystemTelemetry.formatDataBytes(n.wifiOtherRxBytes)
                + " · " + SystemTelemetry.formatDataBytes(n.wifiOtherTxBytes));
        } else {
            rowWifi.setVisible(false);
        }
        usageGroup.refreshDividers();

        // Connection
        String state;
        if (!n.connected) {
            state = ctx.getString(R.string.network_offline);
        } else {
            state = n.transportType + " · " + ctx.getString(
                n.validated ? R.string.network_connected : R.string.network_limited);
            if (n.vpnActive) state += " · VPN";
        }
        rowStatus.setValue(state);
        rowStatus.setValueColor(!n.connected ? theme.textSecondary
            : (n.validated ? theme.textPrimary : theme.warning));

        rowSignal.setVisible(n.signalDbm != Integer.MIN_VALUE);
        if (n.signalDbm != Integer.MIN_VALUE) rowSignal.setValue(n.signalDbm + " dBm");

        String speed = "";
        if (n.wifiRxSpeedMbps > 0 && n.wifiTxSpeedMbps > 0) {
            speed = n.wifiRxSpeedMbps + " / " + n.wifiTxSpeedMbps + " Mbps";
        } else if (n.wifiLinkSpeedMbps > 0) {
            speed = n.wifiLinkSpeedMbps + " Mbps";
        }
        rowLinkSpeed.setVisible(!speed.isEmpty());
        if (!speed.isEmpty()) rowLinkSpeed.setValue(speed);

        String freq = "";
        if (n.wifiFreqMhz > 0) {
            String band = n.wifiFreqMhz >= 5900 ? "6 GHz" : (n.wifiFreqMhz >= 4900 ? "5 GHz" : "2.4 GHz");
            freq = band + " (" + n.wifiFreqMhz + " MHz)";
        }
        rowFreq.setVisible(!freq.isEmpty());
        if (!freq.isEmpty()) rowFreq.setValue(freq);

        rowStd.setVisible(n.wifiStandard != null && !n.wifiStandard.isEmpty());
        if (n.wifiStandard != null) rowStd.setValue(n.wifiStandard);

        rowMetered.setVisible(n.connected);
        if (n.connected) rowMetered.setValue(ctx.getString(n.metered ? R.string.yes : R.string.no));
        connGroup.refreshDividers();

        // Advanced
        rowIface.setVisible(n.interfaceName != null && !n.interfaceName.isEmpty());
        if (n.interfaceName != null) rowIface.setValue(n.interfaceName);

        rowIp.setVisible(n.localIpAddresses != null && !n.localIpAddresses.isEmpty());
        if (n.localIpAddresses != null) rowIp.setValue(n.localIpAddresses);

        rowDns.setVisible(n.dnsServers != null && !n.dnsServers.isEmpty());
        if (n.dnsServers != null) rowDns.setValue(n.dnsServers);

        rowMtu.setVisible(n.mtu > 0);
        if (n.mtu > 0) rowMtu.setValue(String.valueOf(n.mtu));

        rowPackets.setVisible(n.totalRxPackets >= 0 && n.totalTxPackets >= 0);
        if (n.totalRxPackets >= 0) {
            rowPackets.setValue(SystemTelemetry.formatCount(n.totalRxPackets)
                + " / " + SystemTelemetry.formatCount(n.totalTxPackets));
        }
        advanced.body.refreshDividers();
    }

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        titleView.setTypeface(theme.fontSemiBold);
        titleView.setTextColor(theme.textPrimary);
        heroCard.setBackground(theme.roundedSurface(AppTheme.R_HERO));
        downLabel.setTextColor(theme.accent);
        downValue.setTypeface(theme.fontMedium);
        downValue.setTextColor(theme.textPrimary);
        upLabel.setTextColor(theme.textSecondary);
        upValue.setTypeface(theme.fontMedium);
        upValue.setTextColor(theme.textPrimary);
        chart.applyTheme(theme);
        usageHeading.setTypeface(theme.fontMedium);
        usageHeading.setTextColor(theme.textPrimary);
        usageGroup.applyTheme(ctx, theme);
        resetBtn.setTypeface(theme.fontMedium);
        resetBtn.setTextColor(theme.accent);
        resetBtn.setBackground(theme.rippleFilled(theme.surfaceRaised, AppTheme.R_CONTROL));
        connHeading.setTypeface(theme.fontMedium);
        connHeading.setTextColor(theme.textPrimary);
        connGroup.applyTheme(ctx, theme);
        advanced.applyTheme(ctx, theme);
        if (lastSnap != null) render(lastSnap, lastHistory, false);
    }

    @Override
    public void stopAnimations() {
        chart.stopTick();
    }
}
