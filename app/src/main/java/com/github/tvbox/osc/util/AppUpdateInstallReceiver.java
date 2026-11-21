package com.github.tvbox.osc.util;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** 接收 PackageInstaller 会话安装结果（BroTV 在线升级）。 */
public class AppUpdateInstallReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        if (status == PackageInstaller.STATUS_SUCCESS) {
            // 打上"刚安装完成"标记：系统安装器会自动启动被装应用（正是我们自己），
            // 下次冷启动时据此立即退回桌面，实现"安装后不自动打开"（2026-11-21 用户要求）。
            JustInstalledFlag.markInstalled(context);
            Toast.makeText(context, "安装成功", Toast.LENGTH_SHORT).show();
        } else if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            // 部分系统由此回调拉起确认界面
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { context.startActivity(confirm); } catch (Exception ignored) {}
            }
        } else {
            Toast.makeText(context, "安装失败(" + status + ")" + (msg == null ? "" : ": " + msg),
                    Toast.LENGTH_LONG).show();
        }
    }
}
