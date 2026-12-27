package com.pulsespec.monitor.screen;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.pulsespec.monitor.HardwareModels.TelemetrySnapshot;
import com.pulsespec.monitor.R;
import com.pulsespec.monitor.TelemetryHistory;
import com.pulsespec.monitor.theme.AppTheme;
import com.pulsespec.monitor.ui.UiFactory;

/**
 * Zero-asset stereo speaker test using AudioTrack sine synthesis (left, right, stereo).
 */
public final class SpeakerTestScreen implements Screen {

    private final Context ctx;
    private AppTheme theme;
    private final LinearLayout root;
    private final LinearLayout headerBar;
    private final TextView headerTitle;
    private final TextView btnLeft, btnRight, btnStereo, btnStop;

    private volatile boolean playing = false;
    private Thread audioThread;

    public SpeakerTestScreen(Context ctx, AppTheme theme, final ScreenNavigator nav) {
        this.ctx = ctx;
        this.theme = theme;

        root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);

        headerBar = UiFactory.detailHeader(ctx, theme, ctx.getString(R.string.tools_speaker_test),
            new View.OnClickListener() {
                @Override public void onClick(View v) { stopTone(); nav.goBack(); }
            }, null);
        headerTitle = (TextView) headerBar.getChildAt(1);
        root.addView(headerBar);

        LinearLayout content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(theme.dp(AppTheme.S20), theme.dp(AppTheme.S16),
            theme.dp(AppTheme.S20), theme.dp(AppTheme.S32));

        btnLeft = UiFactory.actionButton(ctx, theme, ctx.getString(R.string.test_speaker_left), false,
            new View.OnClickListener() {
                @Override public void onClick(View v) { startTone(1f, 0f); }
            });
        btnRight = UiFactory.actionButton(ctx, theme, ctx.getString(R.string.test_speaker_right), false,
            new View.OnClickListener() {
                @Override public void onClick(View v) { startTone(0f, 1f); }
            });
        btnStereo = UiFactory.actionButton(ctx, theme, ctx.getString(R.string.test_speaker_both), true,
            new View.OnClickListener() {
                @Override public void onClick(View v) { startTone(1f, 1f); }
            });
        btnStop = UiFactory.actionButton(ctx, theme, ctx.getString(R.string.test_stop), false,
            new View.OnClickListener() {
                @Override public void onClick(View v) { stopTone(); }
            });

        content.addView(btnLeft);
        content.addView(btnRight, UiFactory.blockTopMargin(theme, AppTheme.S12));
        content.addView(btnStereo, UiFactory.blockTopMargin(theme, AppTheme.S12));
        content.addView(btnStop, UiFactory.blockTopMargin(theme, AppTheme.S24));
        root.addView(content, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private void startTone(final float leftGain, final float rightGain) {
        stopTone();
        playing = true;
        audioThread = new Thread(new Runnable() {
            @Override
            public void run() {
                AudioTrack track = null;
                try {
                    int sr = 44100;
                    int frames = sr / 2; // 0.5s buffer loop
                    short[] stereo = new short[frames * 2];
                    double freq = 440.0;
                    for (int i = 0; i < frames; i++) {
                        double env = 1.0;
                        if (i < 440) env = i / 440.0;
                        else if (i > frames - 440) env = (frames - i) / 440.0;
                        short sample = (short) (Math.sin(2.0 * Math.PI * freq * i / sr) * 14000.0 * env);
                        stereo[i * 2] = (short) (sample * leftGain);
                        stereo[i * 2 + 1] = (short) (sample * rightGain);
                    }
                    AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                    AudioFormat fmt = new AudioFormat.Builder()
                        .setSampleRate(sr)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build();
                    track = new AudioTrack(attrs, fmt, stereo.length * 2,
                        AudioTrack.MODE_STREAM, android.media.AudioManager.AUDIO_SESSION_ID_GENERATE);
                    track.play();
                    long deadline = System.currentTimeMillis() + 6000L;
                    while (playing && System.currentTimeMillis() < deadline) {
                        track.write(stereo, 0, stereo.length);
                    }
                } catch (Throwable ignored) {
                } finally {
                    playing = false;
                    if (track != null) {
                        try { track.stop(); } catch (Throwable ignored) {}
                        try { track.release(); } catch (Throwable ignored) {}
                    }
                }
            }
        });
        audioThread.start();
    }

    private void stopTone() {
        playing = false;
        if (audioThread != null) {
            try { audioThread.join(120L); } catch (Throwable ignored) {}
            audioThread = null;
        }
    }

    @Override public View getView() { return root; }
    @Override public void render(TelemetrySnapshot snapshot, TelemetryHistory history, boolean animate) {}

    @Override
    public void applyTheme(AppTheme newTheme) {
        this.theme = newTheme;
        ((ImageView) headerBar.getChildAt(0)).setImageDrawable(theme.icon(ctx, R.drawable.ic_back, theme.textPrimary));
        headerBar.getChildAt(0).setBackground(theme.rippleBorderless());
        headerTitle.setTypeface(theme.fontSemiBold);
        headerTitle.setTextColor(theme.textPrimary);
        btnLeft.setTextColor(theme.accent);
        btnLeft.setBackground(theme.rippleFilled(theme.surfaceRaised, AppTheme.R_CONTROL));
        btnRight.setTextColor(theme.accent);
        btnRight.setBackground(theme.rippleFilled(theme.surfaceRaised, AppTheme.R_CONTROL));
        btnStereo.setTextColor(theme.onAccent);
        btnStereo.setBackground(theme.rippleFilled(theme.accent, AppTheme.R_CONTROL));
        btnStop.setTextColor(theme.textSecondary);
        btnStop.setBackground(theme.rippleFilled(theme.surfaceRaised, AppTheme.R_CONTROL));
    }

    @Override public void stopAnimations() { stopTone(); }
}
