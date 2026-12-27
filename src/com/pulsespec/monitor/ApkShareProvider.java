package com.pulsespec.monitor;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Minimal read-only ContentProvider for sharing installed APKs without AndroidX FileProvider
 * or storage permissions. Only serves valid installed package base APKs in read-only mode.
 */
public final class ApkShareProvider extends ContentProvider {

    public static final String AUTHORITY = "com.pulsespec.monitor.apkshare";

    public static Uri uriForPackage(String packageName) {
        return Uri.parse("content://" + AUTHORITY + "/apk/" + Uri.encode(packageName));
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    private File resolveApk(Uri uri) {
        if (uri == null || getContext() == null) return null;
        String seg = uri.getLastPathSegment();
        if (seg == null || seg.isEmpty()) return null;
        String pkg = Uri.decode(seg);
        try {
            PackageManager pm = getContext().getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            if (ai == null || ai.sourceDir == null) return null;
            File f = new File(ai.sourceDir);
            return (f.exists() && f.isFile() && f.canRead()) ? f : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (mode == null || !"r".equals(mode)) {
            throw new SecurityException("Read-only provider");
        }
        File apk = resolveApk(uri);
        if (apk == null) {
            throw new FileNotFoundException("APK not accessible");
        }
        return ParcelFileDescriptor.open(apk, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        File apk = resolveApk(uri);
        if (apk == null) return null;
        String pkg = uri.getLastPathSegment() == null ? "app" : Uri.decode(uri.getLastPathSegment());
        String[] cols = projection != null ? projection : new String[] {
            OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE
        };
        MatrixCursor mc = new MatrixCursor(cols, 1);
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) {
                row[i] = pkg + ".apk";
            } else if (OpenableColumns.SIZE.equals(cols[i])) {
                row[i] = apk.length();
            }
        }
        mc.addRow(row);
        return mc;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }
    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}
