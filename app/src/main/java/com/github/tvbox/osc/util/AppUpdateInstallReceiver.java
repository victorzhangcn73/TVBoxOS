package com.github.tvbox.osc.util;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** 接收 PackageInstaller 会话安装结果（BroTV 在线升级）。 */
public class AppUpdateInstallReceiver extends BroadcastReceiver {

    /**
     * 是否已收到"拉起安装确认界面"的回调（2026-11-21）。
     * 部分 ROM 根本不回这个回调 -> 会话提交成功但安装框永远不弹；
     * 用这个标志做超时兜底：没等到就改用 ACTION_VIEW 直接唤起系统安装器。
     */
    public static volatile boolean gotPendingUserAction = false;

    @Override
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        if (status == PackageInstaller.STATUS_SUCCESS) {
            // 回调已送达 -> 现在结束进程是安全的（不会再影响安装流程）。
            // 用户要求"更新后程序确实退出了"，这里在安装完成后真正结束进程。
            finishProcessQuietly();
            // 打上"刚安装完成"标记：系统安装器会自动启动被装应用（正是我们自己），
            // 下次冷启动时据此立即退回桌面，实现"安装后不自动打开"（2026-11-21 用户要求）。
            Toast.makeText(context, "安装成功", Toast.LENGTH_SHORT).show();
        } else if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            gotPendingUserAction = true;
            // 部分系统由此回调拉起确认界面
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { context.startActivity(confirm); } catch (Exception ignored) {}
                // 拉起安装器后立即 finish 自己的界面，消除确认后闪回（不做延迟/遮挡）
                try {
                    android.content.Context c = context;
                    while (c instanceof android.content.ContextWrapper) {
                        if (c instanceof android.app.Activity) {
                            if (!((android.app.Activity) c).isFinishing()) ((android.app.Activity) c).finish();
                            break;
                        }
                        c = ((android.content.ContextWrapper) c).getBaseContext();
                    }
                } catch (Throwable ignored) {}
            }
        } else {
            Toast.makeText(context, "安装失败(" + status + ")" + (msg == null ? "" : ": " + msg),
                    Toast.LENGTH_LONG).show();
        }
    }

    /** 安装结果到达后真正结束进程（延迟一点让 Toast 先显示）。 */
    static void finishProcessQuietly() {
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                try { android.os.Process.killProcess(android.os.Process.myPid()); } catch (Exception ignored) {}
            }
        }, 600);
    }
}
