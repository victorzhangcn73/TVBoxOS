package com.github.tvbox.osc.util;

import android.content.ContentValues;
import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * 安装包导出到公共目录（2026-11-22）。
 *
 * 需求（用户明确）：签名校验失败不应该阻止下载 —— 下载到的包要留下来，
 * 用户可以卸载旧版后用文件管理器手动安装。
 *
 * 关键：应用私有目录（getExternalFilesDir）在 Android 11+ 下文件管理器访问不到，
 * 必须额外复制一份到公共 Download 目录：
 *  - API ≤ 28：直接写 Environment.DIRECTORY_DOWNLOADS/BroTV/
 *  - API ≥ 29：走 MediaStore.Downloads（scoped storage 下唯一合规路径）
 *
 * 全程避免 Java 8 API（本 App 面向 Android 4.4+，lambda/stream 会 NoSuchMethodError）。
 */
public final class ApkExporter {

    private ApkExporter() {}

    /** 导出结果：ok=false 表示没导出成功（不阻断主流程）。 */
    public static final class Result {
        public final boolean ok;
        public final String where;

        Result(boolean ok, String where) {
            this.ok = ok;
            this.where = where;
        }
    }

    public static Result exportToPublicDownloads(Context context, File src, String displayName) {
        if (src == null || !src.exists()) return new Result(false, "");
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                return exportViaMediaStore(context, src, displayName);
            }
            return exportViaFile(context, src, displayName);
        } catch (Throwable e) {
            android.util.Log.w("ApkExporter", "export failed: " + e.getMessage());
            return new Result(false, "");
        }
    }

    private static Result exportViaFile(Context context, File src, String displayName) throws Exception {
        File dir = new File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "BroTV");
        if (!dir.exists() && !dir.mkdirs()) return new Result(false, "");
        File dst = new File(dir, displayName);
        copy(src, dst);
        return new Result(true, "下载/BroTV/" + displayName);
    }

    private static Result exportViaMediaStore(Context context, File src, String displayName) {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME, displayName);
        values.put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive");
        values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BroTV");
        values.put(MediaStore.Downloads.IS_PENDING, 1);
        android.net.Uri uri = context.getContentResolver()
                .insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (uri == null) return new Result(false, "");
        try {
            OutputStream out = context.getContentResolver().openOutputStream(uri);
            if (out == null) return new Result(false, "");
            try {
                copy(src, out);
            } finally {
                out.close();
            }
            values.clear();
            values.put(MediaStore.Downloads.IS_PENDING, 0);
            context.getContentResolver().update(uri, values, null, null);
            return new Result(true, "下载/BroTV/" + displayName);
        } catch (Throwable e) {
            try { context.getContentResolver().delete(uri, null, null); } catch (Throwable ignored) {}
            return new Result(false, "");
        }
    }

    private static void copy(File src, File dst) throws Exception {
        InputStream in = new FileInputStream(src);
        FileOutputStream out = new FileOutputStream(dst);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
        } finally {
            try { out.close(); } catch (Throwable ignored) {}
            try { in.close(); } catch (Throwable ignored) {}
        }
    }

    private static void copy(File src, OutputStream out) throws Exception {
        InputStream in = new FileInputStream(src);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
        } finally {
            try { in.close(); } catch (Throwable ignored) {}
        }
    }
}
