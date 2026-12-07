package com.github.tvbox.osc.util;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.github.tvbox.osc.ui.activity.CrashActivity;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * PY 测试包专用崩溃捕获：把未捕获异常 + logcat 写到文件，并弹出屏幕诊断页。
 * 仅在 python flavor 安装，正式 java 版不受影响。
 */
public class PyCrashHandler implements Thread.UncaughtExceptionHandler {
    private static final String TAG = "PyCrash";
    private final Context ctx;
    private final Thread.UncaughtExceptionHandler origin;

    public PyCrashHandler(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.origin = Thread.getDefaultUncaughtExceptionHandler();
    }

    public static void install(Context ctx) {
        try {
            Thread.setDefaultUncaughtExceptionHandler(new PyCrashHandler(ctx));
            Log.i(TAG, "installed");
        } catch (Throwable ignored) {
        }
    }

    /** 返回上次崩溃记录文件路径，没有则返回 null。 */
    public static File lastCrashFile(Context ctx) {
        try {
            File dir = new File(ctx.getCacheDir(), "pycrash");
            if (!dir.exists()) return null;
            File[] fs = dir.listFiles();
            if (fs == null || fs.length == 0) return null;
            File latest = null;
            for (File f : fs) {
                if (latest == null || f.lastModified() > latest.lastModified()) latest = f;
            }
            return latest;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 读取崩溃文件内容（供下次启动兜底弹页用） */
    public static String readCrashFile(java.io.File f) {
        StringBuilder sb = new StringBuilder();
        if (f == null) return "";
        try {
            BufferedReader br = new BufferedReader(new FileReader(f));
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
            br.close();
        } catch (Throwable ignored) {
            sb.append("读取失败: ").append(ignored);
        }
        return sb.toString();
    }

    @Override
    public void uncaughtException(final Thread t, final Throwable e) {
        String stackTmp = String.valueOf(e);
        try {
            stackTmp = Log.getStackTraceString(e);
        } catch (Throwable ignored) {
        }
        final String stack = stackTmp;
        final String logcat = readLogcat();
        final String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());
        final String text = "时间: " + time + "\n线程: " + t.getName() + " (id=" + t.getId() + ")\n"
                + "异常: " + e.getClass().getName() + "\n\n"
                + "=== Java 堆栈 ===\n" + stack + "\n"
                + "=== Logcat (最后 400 行) ===\n" + logcat;

        saveCrash(text);

        // 切主线程弹诊断页，并给主线程一点时间处理消息
        try {
            new Handler(Looper.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    try {
                        Intent i = new Intent(ctx, CrashActivity.class);
                        i.putExtra("text", text);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        ctx.startActivity(i);
                    } catch (Throwable ignored) {
                    }
                }
            });
        } catch (Throwable ignored) {
        }

        try {
            Thread.sleep(2500);
        } catch (InterruptedException ignored) {
        }

        if (origin != null) {
            origin.uncaughtException(t, e);
        } else {
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(10);
        }
    }

    private static String readLogcat() {
        StringBuilder sb = new StringBuilder();
        Process p = null;
        try {
            p = Runtime.getRuntime().exec("logcat -d -t 400");
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"), 8192);
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            br.close();
        } catch (Throwable ignored) {
            sb.append("(logcat 读取失败: ").append(ignored).append(")\n");
        } finally {
            if (p != null) {
                try {
                    p.destroy();
                } catch (Throwable ignored) {
                }
            }
        }
        return sb.toString();
    }

    private void saveCrash(String text) {
        try {
            File dir = new File(ctx.getCacheDir(), "pycrash");
            if (!dir.exists()) dir.mkdirs();
            String name = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault()).format(new Date()) + ".txt";
            File f = new File(dir, name);
            FileWriter fw = new FileWriter(f, false);
            fw.write(text);
            fw.flush();
            fw.close();
        } catch (Throwable ignored) {
        }
    }
}
