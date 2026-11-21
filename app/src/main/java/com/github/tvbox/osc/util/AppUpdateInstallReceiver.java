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
