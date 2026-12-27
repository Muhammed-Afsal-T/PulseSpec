package com.pulsespec.monitor;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.ImageFormat;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaDrm;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.Size;
import android.util.SizeF;
import android.view.Display;
import android.view.WindowManager;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Zero-extra-permission inspector for Display modes/HDR, Camera metadata,
 * Widevine DRM level, Media Codecs, and external/SD storage volumes.
 */
public final class HardwareInspector {

    private static final UUID WIDEVINE_UUID = new UUID(0xEDEF8BA979D64ACEL, 0xA3C827DCD51D21EDL);

    public static final class DisplayDetails {
        public final String resolution;
        public final String density;
        public final String sizeInchesEst;
        public final String currentRate;
        public final String supportedRates;
        public final String hdrSupport;
        public final String wideGamut;
        public final String brightness;
        public final String orientation;

        DisplayDetails(String resolution, String density, String sizeInchesEst,
                       String currentRate, String supportedRates, String hdrSupport,
                       String wideGamut, String brightness, String orientation) {
            this.resolution = resolution;
            this.density = density;
            this.sizeInchesEst = sizeInchesEst;
            this.currentRate = currentRate;
            this.supportedRates = supportedRates;
            this.hdrSupport = hdrSupport;
            this.wideGamut = wideGamut;
            this.brightness = brightness;
            this.orientation = orientation;
        }
    }

    public static final class CameraSpec {
        public final String id;
        public final int facing; // LENS_FACING_BACK / FRONT / EXTERNAL
        public final String megapixels;
        public final String sensorRes;
        public final String aperture;
        public final String focalLength;
        public final String sensorSize;
        public final boolean hasOis;
        public final boolean hasFlash;
        public final boolean hasRaw;
        public final String maxVideo;

        CameraSpec(String id, int facing, String megapixels, String sensorRes,
                   String aperture, String focalLength, String sensorSize,
                   boolean hasOis, boolean hasFlash, boolean hasRaw, String maxVideo) {
            this.id = id;
            this.facing = facing;
            this.megapixels = megapixels;
            this.sensorRes = sensorRes;
            this.aperture = aperture;
            this.focalLength = focalLength;
            this.sensorSize = sensorSize;
            this.hasOis = hasOis;
            this.hasFlash = hasFlash;
            this.hasRaw = hasRaw;
            this.maxVideo = maxVideo;
        }
    }

    public static final class DrmCodecInfo {
        public final String widevineLevel;
        public final String widevineVendor;
        public final String widevineVersion;
        public final String maxHdcp;
        public final Map<String, String> videoDecoders; // label -> "Hardware" / "Software"
        public final Map<String, String> audioDecoders;

        DrmCodecInfo(String widevineLevel, String widevineVendor, String widevineVersion,
                     String maxHdcp, Map<String, String> videoDecoders,
                     Map<String, String> audioDecoders) {
            this.widevineLevel = widevineLevel;
            this.widevineVendor = widevineVendor;
            this.widevineVersion = widevineVersion;
            this.maxHdcp = maxHdcp;
            this.videoDecoders = videoDecoders;
            this.audioDecoders = audioDecoders;
        }
    }

    public static final class ExternalVolume {
        public final String name;
        public final long totalBytes;
        public final long freeBytes;

        ExternalVolume(String name, long totalBytes, long freeBytes) {
            this.name = name;
            this.totalBytes = totalBytes;
            this.freeBytes = freeBytes;
        }
    }

    @SuppressWarnings("deprecation")
    public static DisplayDetails readDisplay(Context ctx) {
        String res = "";
        String dpi = "";
        String inches = "";
        String curRate = "";
        String supported = "";
        String hdr = "";
        String wideGamut = "";
        String brightness = "";
        String orient = "";

        try {
            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
            Display d = wm != null ? wm.getDefaultDisplay() : null;
            DisplayMetrics real = new DisplayMetrics();
            boolean gotReal = false;
            if (d != null) {
                try {
                    d.getRealMetrics(real);
                    gotReal = real.widthPixels > 0 && real.heightPixels > 0;
                } catch (Throwable ignored) {
                }
            }
            DisplayMetrics use = gotReal ? real : dm;
            res = use.widthPixels + " × " + use.heightPixels;
            dpi = use.densityDpi + " dpi (" + String.format(Locale.US, "%.2fx", use.density) + ")";

            if (use.xdpi > 40f && use.ydpi > 40f) {
                double wIn = use.widthPixels / (double) use.xdpi;
                double hIn = use.heightPixels / (double) use.ydpi;
                double diag = Math.hypot(wIn, hIn);
                if (diag >= 2.0 && diag <= 25.0) {
                    inches = String.format(Locale.US, "%.1f in", diag);
                }
            }

            if (d != null) {
                float hz = d.getRefreshRate();
                if (hz > 1f) curRate = String.format(Locale.US, "%.0f Hz", hz);

                try {
                    Display.Mode[] modes = d.getSupportedModes();
                    if (modes != null && modes.length > 0) {
                        Set<Integer> rates = new TreeSet<Integer>();
                        for (Display.Mode m : modes) {
                            rates.add(Math.round(m.getRefreshRate()));
                        }
                        List<String> list = new ArrayList<String>();
                        for (Integer r : rates) list.add(r + " Hz");
                        supported = TextUtils.join(", ", list);
                    }
                } catch (Throwable ignored) {
                }

                try {
                    Display.HdrCapabilities hc = d.getHdrCapabilities();
                    if (hc != null) {
                        int[] types = hc.getSupportedHdrTypes();
                        if (types != null && types.length > 0) {
                            List<String> names = new ArrayList<String>();
                            for (int t : types) {
                                if (t == Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION) names.add("Dolby Vision");
                                else if (t == Display.HdrCapabilities.HDR_TYPE_HDR10) names.add("HDR10");
                                else if (t == Display.HdrCapabilities.HDR_TYPE_HLG) names.add("HLG");
                                else if (t == 4) names.add("HDR10+");
                            }
                            hdr = TextUtils.join(", ", names);
                        } else {
                            hdr = "None";
                        }
                    }
                } catch (Throwable ignored) {
                }

                if (Build.VERSION.SDK_INT >= 26) {
                    wideGamut = Api26Display.isWideColorGamut(d) ? "Supported" : "Standard";
                }
            }

            try {
                int rawB = Settings.System.getInt(ctx.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS);
                int pct = Math.max(0, Math.min(100, Math.round((rawB * 100f) / 255f)));
                brightness = pct + "%";
            } catch (Throwable ignored) {
            }

            int ori = ctx.getResources().getConfiguration().orientation;
            orient = (ori == Configuration.ORIENTATION_LANDSCAPE) ? "Landscape" : "Portrait";
        } catch (Throwable ignored) {
        }

        return new DisplayDetails(res, dpi, inches, curRate, supported, hdr, wideGamut, brightness, orient);
    }

    /**
     * Reads Camera2 metadata without requesting CAMERA permission.
     */
    public static List<CameraSpec> readCameras(Context ctx) {
        List<CameraSpec> list = new ArrayList<CameraSpec>();
        try {
            CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return list;
            String[] ids = cm.getCameraIdList();
            if (ids == null) return list;
            for (String id : ids) {
                try {
                    CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                    Integer facingObj = cc.get(CameraCharacteristics.LENS_FACING);
                    int facing = facingObj != null ? facingObj : CameraCharacteristics.LENS_FACING_BACK;

                    String mp = "";
                    String sensorRes = "";
                    Size pixelArr = cc.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE);
                    if (pixelArr != null && pixelArr.getWidth() > 0 && pixelArr.getHeight() > 0) {
                        double m = (pixelArr.getWidth() * (double) pixelArr.getHeight()) / 1_000_000.0;
                        mp = String.format(Locale.US, "%.1f MP", m);
                        sensorRes = pixelArr.getWidth() + " × " + pixelArr.getHeight();
                    }

                    String aperture = "";
                    float[] aps = cc.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES);
                    if (aps != null && aps.length > 0 && aps[0] > 0f) {
                        aperture = String.format(Locale.US, "f/%.2f", aps[0]);
                    }

                    String focal = "";
                    float[] focals = cc.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
                    if (focals != null && focals.length > 0 && focals[0] > 0f) {
                        focal = String.format(Locale.US, "%.2f mm", focals[0]);
                    }

                    String sensorSize = "";
                    SizeF phys = cc.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
                    if (phys != null && phys.getWidth() > 0f && phys.getHeight() > 0f) {
                        sensorSize = String.format(Locale.US, "%.2f × %.2f mm", phys.getWidth(), phys.getHeight());
                    }

                    boolean ois = false;
                    int[] oisModes = cc.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION);
                    if (oisModes != null) {
                        for (int m : oisModes) {
                            if (m == CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON) {
                                ois = true;
                                break;
                            }
                        }
                    }

                    Boolean flashObj = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    boolean flash = flashObj != null && flashObj;

                    boolean raw = false;
                    int[] caps = cc.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES);
                    if (caps != null) {
                        for (int c : caps) {
                            if (c == CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW) {
                                raw = true;
                                break;
                            }
                        }
                    }

                    String maxVideo = "";
                    StreamConfigurationMap map = cc.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                    if (map != null) {
                        Size[] sizes = map.getOutputSizes(ImageFormat.PRIVATE);
                        if (sizes == null || sizes.length == 0) {
                            sizes = map.getOutputSizes(ImageFormat.YUV_420_888);
                        }
                        if (sizes != null) {
                            Size best = null;
                            long bestPx = 0L;
                            for (Size s : sizes) {
                                long px = s.getWidth() * (long) s.getHeight();
                                if (px > bestPx) {
                                    bestPx = px;
                                    best = s;
                                }
                            }
                            if (best != null) {
                                maxVideo = best.getWidth() + " × " + best.getHeight();
                            }
                        }
                    }

                    list.add(new CameraSpec(id, facing, mp, sensorRes, aperture, focal,
                        sensorSize, ois, flash, raw, maxVideo));
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return list;
    }

    public static DrmCodecInfo readDrmAndCodecs() {
        String level = "";
        String vendor = "";
        String version = "";
        String hdcp = "";

        MediaDrm drm = null;
        try {
            if (MediaDrm.isCryptoSchemeSupported(WIDEVINE_UUID)) {
                drm = new MediaDrm(WIDEVINE_UUID);
                level = safe(drm.getPropertyString("securityLevel"));
                vendor = safe(drm.getPropertyString(MediaDrm.PROPERTY_VENDOR));
                version = safe(drm.getPropertyString(MediaDrm.PROPERTY_VERSION));
                hdcp = safe(drm.getPropertyString("maxHdcpLevel"));
            }
        } catch (Throwable ignored) {
        } finally {
            if (drm != null) {
                try {
                    if (Build.VERSION.SDK_INT >= 28) {
                        Api28Drm.close(drm);
                    } else {
                        releaseLegacyDrm(drm);
                    }
                } catch (Throwable ignored) {
                }
            }
        }

        Map<String, String> video = new LinkedHashMap<String, String>();
        Map<String, String> audio = new LinkedHashMap<String, String>();
        String[][] wantedVideo = {
            { "video/av01", "AV1" },
            { "video/hevc", "HEVC (H.265)" },
            { "video/x-vnd.on2.vp9", "VP9" },
            { "video/avc", "AVC (H.264)" },
            { "video/dolby-vision", "Dolby Vision" },
            { "video/x-vnd.on2.vp8", "VP8" }
        };
        String[][] wantedAudio = {
            { "audio/mp4a-latm", "AAC" },
            { "audio/opus", "Opus" },
            { "audio/flac", "FLAC" },
            { "audio/mpeg", "MP3" },
            { "audio/eac3", "Dolby Digital Plus" },
            { "audio/vorbis", "Vorbis" }
        };

        try {
            MediaCodecList mcl = new MediaCodecList(MediaCodecList.REGULAR_CODECS);
            MediaCodecInfo[] infos = mcl.getCodecInfos();
            if (infos != null) {
                for (String[] pair : wantedVideo) {
                    String status = findDecoderType(infos, pair[0]);
                    if (!status.isEmpty()) video.put(pair[1], status);
                }
                for (String[] pair : wantedAudio) {
                    String status = findDecoderType(infos, pair[0]);
                    if (!status.isEmpty()) audio.put(pair[1], status);
                }
            }
        } catch (Throwable ignored) {
        }

        return new DrmCodecInfo(level, vendor, version, hdcp, video, audio);
    }

    private static String findDecoderType(MediaCodecInfo[] infos, String mime) {
        boolean hasHw = false;
        boolean hasSw = false;
        for (MediaCodecInfo info : infos) {
            if (info.isEncoder()) continue;
            String[] types = info.getSupportedTypes();
            if (types == null) continue;
            for (String t : types) {
                if (mime.equalsIgnoreCase(t)) {
                    boolean hw;
                    if (Build.VERSION.SDK_INT >= 29) {
                        hw = Api29Codec.isHardwareAccelerated(info);
                    } else {
                        String low = info.getName().toLowerCase(Locale.US);
                        hw = !low.startsWith("omx.google.") && !low.startsWith("c2.android.") && !low.contains(".sw.");
                    }
                    if (hw) hasHw = true;
                    else hasSw = true;
                }
            }
        }
        if (hasHw) return "Hardware";
        if (hasSw) return "Software";
        return "";
    }

    public static List<ExternalVolume> readExternalVolumes(Context ctx) {
        List<ExternalVolume> out = new ArrayList<ExternalVolume>();
        try {
            File[] dirs = ctx.getExternalFilesDirs(null);
            if (dirs == null) return out;
            for (int i = 1; i < dirs.length; i++) {
                File f = dirs[i];
                if (f == null) continue;
                try {
                    String state = Environment.getExternalStorageState(f);
                    if (!Environment.MEDIA_MOUNTED.equals(state) && !Environment.MEDIA_MOUNTED_READ_ONLY.equals(state)) {
                        continue;
                    }
                    StatFs sf = new StatFs(f.getPath());
                    long total = sf.getTotalBytes();
                    long free = sf.getAvailableBytes();
                    if (total > 0L) {
                        String name = "SD card " + i;
                        if (Build.VERSION.SDK_INT >= 24) {
                            try {
                                StorageManager sm = (StorageManager) ctx.getSystemService(Context.STORAGE_SERVICE);
                                if (sm != null) {
                                    StorageVolume sv = sm.getStorageVolume(f);
                                    if (sv != null) {
                                        String desc = sv.getDescription(ctx);
                                        if (desc != null && !desc.trim().isEmpty()) name = desc.trim();
                                    }
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                        out.add(new ExternalVolume(name, total, free));
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    @SuppressWarnings("deprecation")
    private static void releaseLegacyDrm(MediaDrm drm) {
        drm.release();
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private static final class Api26Display {
        static boolean isWideColorGamut(Display d) {
            try { return d.isWideColorGamut(); } catch (Throwable ignored) { return false; }
        }
    }

    private static final class Api28Drm {
        static void close(MediaDrm drm) {
            try { drm.close(); } catch (Throwable ignored) {}
        }
    }

    private static final class Api29Codec {
        static boolean isHardwareAccelerated(MediaCodecInfo info) {
            try { return info.isHardwareAccelerated(); } catch (Throwable ignored) { return false; }
        }
    }

    private HardwareInspector() {}
}
