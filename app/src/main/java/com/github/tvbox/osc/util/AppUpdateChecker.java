package com.github.tvbox.osc.util;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import java.security.MessageDigest;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * BroTV 在线升级（2026-11-21）。
 * 版本源/APK 均托管在公网固定下载页的 brotv/ 子目录；手机与电视同网段的远程管理页无关。
 * 全程 Thread + Handler，避免 Java 8 API（本 App 面向 Android 4.4+/老电视，
 * CompletableFuture/java.util.function 等会 NoSuchMethodError 闪退）。
 * 安装用 PackageInstaller 会话（当贝市场同款，用户实测老电视可拉起安装界面）。
 */
public final class AppUpdateChecker {

    // 公网固定下载页（一个工作区一个站点，BroTV 走 brotv/ 子目录与 MusicFreeTV 区分）
    private static final String SITE = "https://wbapp-34niucpkbtdve6afvku9vt.app.workbuddy.host/brotv/";
    private static final String SHARE = "?sharecode=PDLUXSTO7G";
    private static final String VERSION_URL = SITE + "version.json" + SHARE;

    public static final class Version {
        public final int code;
        public final String name;
        public final String apk;
        public final String sha256;
        public final String note;

        Version(int code, String name, String apk, String sha256, String note) {
            this.code = code;
            this.name = name;
            this.apk = apk;
            this.sha256 = sha256;
            this.note = note;
        }
    }

    public interface CheckCallback {
        void onResult(Version version, String error); // 二者必有一空
    }

    private AppUpdateChecker() {}

    /** 后台线程请求版本信息，结果回主线程。 */
    public static void check(final Context context, final CheckCallback cb) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override public void run() {
                final Version[] out = new Version[1];
                final String[] err = new String[1];
                try {
                    OkHttpClient client = new OkHttpClient.Builder().build();
                    Request req = new Request.Builder().url(VERSION_URL).build();
                    Response resp = client.newCall(req).execute();
                    try {
                        if (!resp.isSuccessful()) throw new IllegalStateException("HTTP " + resp.code());
                        ResponseBody body = resp.body();
                        if (body == null) throw new IllegalStateException("空响应");
                        String json = body.string();
                        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
                        int code = o.has("versionCode") ? o.get("versionCode").getAsInt() : 0;
                        String name = str(o, "versionName");
                        String apk = str(o, "apk");
                        String sha = str(o, "sha256");
                        String note = str(o, "note");
                        if (code <= 0 || apk.isEmpty()) throw new IllegalStateException("版本信息不完整");
                        out[0] = new Version(code, name, apk, sha, note);
                    } finally {
                        resp.close();
                    }
                } catch (Exception e) {
                    err[0] = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                }
                final String finalErr = err[0];
                final Version finalVer = out[0];
                main.post(new Runnable() {
                    @Override public void run() { cb.onResult(finalVer, finalErr); }
                });
            }
        }, "brotv-update-check").start();
    }

    private static String str(JsonObject o, String key) {
        return (o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsString() : "";
    }

    /** 是否比当前版本新：versionCode 是 yyDDDHHmm 9 位数字，直接比大小。 */
    public static boolean isNewer(int remote, int local) {
        return remote > local;
    }

    /** 后台下载 APK + 校验 sha256 + PackageInstaller 会话安装。关键节点回主线程 Toast。 */
    public static void downloadAndInstall(final Context context, final Version v, final int localCode) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override public void run() {
                File apk = null;
                try {
                    String url = SITE + v.apk + SHARE;
                    OkHttpClient client = new OkHttpClient.Builder().build();
                    Request req = new Request.Builder().url(url).build();
                    Response resp = client.newCall(req).execute();
                    try {
                        if (!resp.isSuccessful()) throw new IllegalStateException("下载失败 HTTP " + resp.code());
                        ResponseBody body = resp.body();
                        if (body == null) throw new IllegalStateException("下载响应为空");
                        // ★存到公共 Download 目录（2026-11-22）：应用私有目录在 Android 11+
                        //   文件管理器访问不到，用户就无法手动安装；公共目录才能被看到。
                        //   写不进去时退回私有目录（功能仍可用，只是手动安装麻烦些）。
                        File dir = new File(
                                android.os.Environment.getExternalStoragePublicDirectory(
                                        android.os.Environment.DIRECTORY_DOWNLOADS), "BroTV");
                        try {
                            if (!dir.exists() && !dir.mkdirs()) throw new java.io.IOException("mkdirs failed");
                        } catch (Throwable e) {
                            dir = new File(context.getExternalFilesDir("update"), "apk");
                            if (!dir.exists()) dir.mkdirs();
                        }
                        // 清理旧包，避免占满存储
                        File[] olds = dir.listFiles();
                        if (olds != null) for (File f : olds) { if (f.isFile()) f.delete(); }
                        apk = new File(dir, "update-" + v.code + ".apk");
                        InputStream in = body.byteStream();
                        FileOutputStream out = new FileOutputStream(apk);
                        try {
                            byte[] buf = new byte[8192];
                            int n;
                            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                        } finally {
                            out.close();
                            in.close();
                        }
                    } finally {
                        resp.close();
                    }
                    // sha256 校验（可选，json 里提供则校验）
                    if (v.sha256 != null && v.sha256.length() == 64) {
                        String actual = sha256(apk);
                        if (actual == null || !actual.equalsIgnoreCase(v.sha256)) {
                            if (apk.exists()) apk.delete();
                            throw new IllegalStateException("安装包校验失败，已取消");
                        }
                    }
                    if (!signatureMatches(context, apk)) {
                        // Signature differs: do NOT block the download (2026-11-22 user request).
                        // Keep the package and export a copy to the public Download dir so the
                        // user can uninstall the current build and install it from a file manager.
                        android.util.Log.w("AppUpdateChecker", "downloaded apk signature mismatch, keep file");
                        ApkExporter.Result ex = ApkExporter.exportToPublicDownloads(
                                context, apk, "BroTV-update.apk");
                        final String where = ex.ok ? ex.where : apk.getAbsolutePath();
                        main.post(new Runnable() {
                            @Override public void run() {
                                Toast.makeText(context,
                                        "下载完成，但该安装包与当前版本签名不同（更新源可能提供了非官方签名的包）。"
                                        + "安装包已保存到：" + where
                                        + " 。请先卸载当前版本，再用文件管理器打开该文件安装。",
                                        Toast.LENGTH_LONG).show();
                            }
                        });
                        return;
                    }
                    // ★Throwable 保护（2026-12-01 对齐 myMusic 排查结论）：PackageInstaller 是
                    //   API 21 才加入的类，Android 4.4（API19）设备上 getPackageInstaller() 会抛
                    //   NoClassDefFoundError —— 它是 Error 不是 Exception，这里不拦住的话
                    //   下载线程直接死亡，用户看不到任何提示。拦住后 ok=false 走 intent 兜底。
                    final boolean[] okBox = new boolean[1];
                    try {
                        okBox[0] = installBySession(context, apk);
                    } catch (Throwable t) {
                        android.util.Log.w("AppUpdateChecker", "installBySession crashed: " + t);
                        okBox[0] = false;
                    }
                    final File apkFinal = apk;   // effectively final copy for the lambda below
                    main.post(new Runnable() {
                        @Override public void run() {
                            if (!okBox[0]) {
                                // Fallback: session install failed (e.g. ROM restriction) ->
                                // try the system installer directly instead of telling the
                                // user to install from a USB stick.
                                try { launchInstallerByIntent(context, apkFinal); } catch (Throwable ignored) {}
                                Toast.makeText(context, "安装未成功，已尝试唤起系统安装器", Toast.LENGTH_LONG).show();
                            }
                        }
                    });
                } catch (Exception e) {
                    final String msg = e.getMessage() == null ? "下载失败" : e.getMessage();
                    main.post(new Runnable() {
                        @Override public void run() { Toast.makeText(context, msg, Toast.LENGTH_LONG).show(); }
                    });
                }
            }
        }, "brotv-update-download").start();
    }

    /** PackageInstaller 会话安装，返回 true 表示已提交给系统（安装框会弹出）。 */
    private static boolean installBySession(Context context, File apk) {
        try {
            PackageInstaller pm = context.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            // Android 12+ (API 31) hard requirement: without this the session must be
            // configured with USER_ACTION_REQUIRED, otherwise commit() throws
            // IllegalStateException -> install silently fails on new Android 12+ TVs.
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
            }
            int sessionId = pm.createSession(params);
            PackageInstaller.Session session = pm.openSession(sessionId);
            try {
                java.io.OutputStream out = session.openWrite("base.apk", 0, apk.length());
                InputStream in = new java.io.FileInputStream(apk);
                try {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    out.flush();
                    // commit 内部会刷盘，无需显式 fsync（openWrite 返回 OutputStream，
                    // 强转 FileOutputStream 取 FD 在部分 API 会类型错误）
                } finally {
                    out.close();
                    in.close();
                }
                Intent callback = new Intent(context, AppUpdateInstallReceiver.class);
                int flags = PendingIntentFlag();
                android.app.PendingIntent pending = android.app.PendingIntent.getBroadcast(
                        context, sessionId, callback, flags);
                AppUpdateInstallReceiver.gotPendingUserAction = false;
                session.commit(pending.getIntentSender());
                UpgradeRestartFlag.markUpgradeStart(context);
                // Fallback (2026-11-21): some ROMs never send STATUS_PENDING_USER_ACTION,
                // so the session commits but no installer UI appears (user: 'cannot launch
                // the installer'). If nothing arrives within 2.5s, launch the system
                // installer directly via ACTION_VIEW / ACTION_INSTALL_PACKAGE.
                final Context appCtx = context;
                final File apkFile = apk;
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override public void run() {
                        if (!AppUpdateInstallReceiver.gotPendingUserAction) {
                            launchInstallerByIntent(appCtx, apkFile);
                            exitAppAfterUpgrade(appCtx);
                        }
                    }
                }, 2500);
            } finally {
                try { session.close(); } catch (Exception ignored) {}
            }
            return true;
        } catch (Exception e) {
            android.util.Log.w("AppUpdateChecker", "installBySession failed: " + e);
            return false;
        }
    }

    /** Upgrade: exit the app for real - close the UI and kill the process. */
    private static void exitAppAfterUpgrade(final Context context) {
        final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        main.post(new Runnable() {
            @Override public void run() {
                try {
                    android.content.Context ctx = context;
                    while (ctx instanceof android.content.ContextWrapper) {
                        if (ctx instanceof android.app.Activity) {
                            android.app.Activity act = (android.app.Activity) ctx;
                            if (!act.isFinishing()) act.finish();
                            break;
                        }
                        ctx = ((android.content.ContextWrapper) ctx).getBaseContext();
                    }
                } catch (Exception ignored) {}
                // NOTE: do NOT kill the process here.
                // The install result is delivered to our BroadcastReceiver via PendingIntent;
                // killing the process before that callback arrives makes some ROMs abort the
                // install and dismiss the system installer UI (user report: 'click install and
                // the screen is gone immediately'). The process is killed by
                // AppUpdateInstallReceiver after the callback arrives (see finishProcessQuietly).
            }
        });
    }

    /**
     * Verify the downloaded APK is signed with the same certificate as the installed app.
     * Prevents replacing the app with a differently-signed build (e.g. a third-party
     * mirror's package) — the system would refuse the update with a cryptic error.
     */
    /**
     * ★2026-11-24 修复在线升级"签名不同"隐患（与 MusicFreeTV 同源问题）：
     * 旧实现有两处硬伤：
     *  1) API28+ 查 APK 文件误用 pm.getPackageInfo(apk路径, ...)（该 API 只按**包名**查），
     *     必然抛异常 → 返回 false → API28+ 升级 100% 报签名错误。
     *  2) 直接比对 Signature.toByteArray() 原始字节——同一张证书的 v1/v2/v3 签名块
     *     结构不同就会误判。
     * 新实现：用 getPackageArchiveInfo 查 APK 文件；把每条签名转 **SHA-256 摘要**
     * 再对比（跨签名块结构稳定），当前签名 + 历史签名 + 兜底 GET_SIGNATURES 全纳入，
     * 任一交集即通过。
     */
    private static boolean signatureMatches(Context context, File apk) {
        try {
            PackageManager pm = context.getPackageManager();
            java.util.Set<String> installed = signatureDigests(pm, context.getPackageName(), false);
            java.util.Set<String> target = signatureDigests(pm, apk.getAbsolutePath(), true);
            boolean matched = !installed.isEmpty() && !target.isEmpty()
                    && java.util.Collections.disjoint(installed, target) == false;
            android.util.Log.i("AppUpdateChecker", "sig check installed=" + installed
                    + " target=" + target + " matched=" + matched);
            return matched;
        } catch (Throwable e) {
            // 捕 Throwable：老电视 API<28 上 signingInfo 等反射字段可能抛 NoSuchFieldError（Error 非 Exception）
            android.util.Log.w("AppUpdateChecker", "signatureMatches failed: " + e);
            return false;
        }
    }

    /** key=包名(installed=false) 或 APK 路径(installed=true)；返回签名证书 SHA-256 摘要集合。 */
    private static java.util.Set<String> signatureDigests(PackageManager pm, String key, boolean isApkPath)
            throws android.content.pm.PackageManager.NameNotFoundException, java.security.NoSuchAlgorithmException {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            android.content.pm.PackageInfo pi = isApkPath
                    ? pm.getPackageArchiveInfo(key, PackageManager.GET_SIGNING_CERTIFICATES)
                    : pm.getPackageInfo(key, PackageManager.GET_SIGNING_CERTIFICATES);
            if (pi != null && pi.signingInfo != null) {
                addDigests(out, pi.signingInfo.getApkContentsSigners());
                addDigests(out, pi.signingInfo.getSigningCertificateHistory());
            }
        }
        // 老 API 路径 + API28+ 兜底：GET_SIGNATURES 所有版本可用，多取一条避免 signingInfo 空分支误判
        @SuppressWarnings("deprecation")
        android.content.pm.PackageInfo legacy = isApkPath
                ? pm.getPackageArchiveInfo(key, PackageManager.GET_SIGNATURES)
                : pm.getPackageInfo(key, PackageManager.GET_SIGNATURES);
        if (legacy != null) {
            @SuppressWarnings("deprecation")
            Signature[] sigs = legacy.signatures;
            addDigests(out, sigs);
        }
        return out;
    }

    private static void addDigests(java.util.Set<String> out, Signature[] sigs)
            throws java.security.NoSuchAlgorithmException {
        if (sigs == null) return;
        for (Signature sig : sigs) {
            if (sig == null) continue;
            byte[] bytes = sig.toByteArray();
            if (bytes == null || bytes.length == 0) continue;
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) sb.append(String.format("%02x", b & 0xff));
            out.add(sb.toString());
        }
    }

    /**
     * Launch the system installer directly via intent (fallback path).
     * ★2026-12-01 aligned with myMusic's strategy:
     *  ① ACTION_VIEW first (widest compatibility; some TV ROM installers only declare
     *     VIEW + file: scheme in their intent-filter);
     *  ② for file:// (API&lt;24) open read permission on the file and its parent dir —
     *     APKs in app-private dirs are unreadable by the installer process, which makes
     *     the launch "silently fail" (a main cause of swallowed ACTION_VIEW on old TVs);
     *  ③ attach the URI as intent.clipData — some ROMs only honor clipData for the
     *     GRANT_READ_URI_PERMISSION, not setData;
     *  ④ for content:// (FileProvider) still grant per-resolver (kept).
     * Tries file:// (API&lt;24, same shape as installing from USB) and
     * content:// (FileProvider), with both ACTION_VIEW and ACTION_INSTALL_PACKAGE.
     */
    private static void launchInstallerByIntent(final Context context, final File apk) {
        try {
            java.util.List<android.net.Uri> uris = new java.util.ArrayList<>();
            if (android.os.Build.VERSION.SDK_INT < 24) {
                // myMusic-style: make the file world-readable so the installer process
                // (different uid) can actually read it (handles app-private dirs).
                try {
                    java.io.File parent = apk.getParentFile();
                    if (parent != null) {
                        parent.setReadable(true, false);
                        parent.setExecutable(true, false);
                    }
                    apk.setReadable(true, false);
                } catch (Throwable ignored) {}
                uris.add(android.net.Uri.fromFile(apk));
            }
            android.net.Uri contentUri = null;
            try {
                contentUri = androidx.core.content.FileProvider.getUriForFile(
                        context, context.getPackageName() + ".fileprovider", apk);
            } catch (Throwable ignored) {}
            if (contentUri != null) uris.add(contentUri);
            if (uris.isEmpty()) return;
            final String[] actions = { Intent.ACTION_VIEW, Intent.ACTION_INSTALL_PACKAGE };
            // 2026-11-22 user request: launch immediately, hand focus to installer,
            // no delay/no masking actions (those interfere with the installer UI).
            new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                @Override public void run() {
                    for (android.net.Uri uri : uris) {
                        for (String action : actions) {
                            try {
                                Intent intent = new Intent(action)
                                        .setDataAndType(uri, "application/vnd.android.package-archive")
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                                | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                // Authorization double-cover: some ROMs only honor clipData (myMusic finding)
                                intent.setClipData(android.content.ClipData.newRawUri("", uri));
                                if (Intent.ACTION_INSTALL_PACKAGE.equals(action)) {
                                    intent.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true);
                                    intent.putExtra(Intent.EXTRA_ALLOW_REPLACE, true);
                                }
                                if ("content".equals(uri.getScheme())) {
                                    try {
                                        java.util.List<android.content.pm.ResolveInfo> ris =
                                                context.getPackageManager().queryIntentActivities(intent, 0);
                                        for (android.content.pm.ResolveInfo ri : ris) {
                                            context.grantUriPermission(ri.activityInfo.packageName, uri,
                                                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                        }
                                    } catch (Throwable ignored) {}
                                }
                                context.startActivity(intent);
                                // 拉起后什么都不做：实测 finish 自己会让安装界面保持不住。
                                return;
                            } catch (Throwable ignored) {
                                // try next combination
                            }
                        }
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    private static int PendingIntentFlag() {
        // Android 12+ (API 31): the PendingIntent handed to PackageInstaller MUST be
        // MUTABLE, because the system injects the confirmation Activity intent into it.
        // With FLAG_IMMUTABLE the install flow fails on Android 12+ devices.
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            return android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_MUTABLE;
        }
        if (Build.VERSION.SDK_INT >= 31) {
            return android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE;
        }
        return android.app.PendingIntent.FLAG_UPDATE_CURRENT;
    }

    private static String sha256(File f) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            InputStream in = new java.io.FileInputStream(f);
            try {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            } finally { in.close(); }
            byte[] d = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }
}
