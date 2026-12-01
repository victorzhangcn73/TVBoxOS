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
            // ★2026-12-01 对齐 myMusic：不在成功回调里结束进程。
            //   实测：杀掉源进程后部分 ROM 会把安装器"完成/打开"页一并收掉直接回桌面
            //   （用户对比 myMusic——它从不碰自己的界面/进程，安装页全程稳定）。
            //   装完后旧版本留在原地，用户按"完成"回到 App 或手工重开即为新版。
            Toast.makeText(context, "安装成功", Toast.LENGTH_SHORT).show();
        } else if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            gotPendingUserAction = true;
            // 部分系统由此回调拉起确认界面
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                // 拉起确认界面后什么都不做：实测 finish 自己会让安装界面保持不住。
                try { context.startActivity(confirm); } catch (Exception ignored) {}
            }
        } else {
            Toast.makeText(context, "安装失败(" + status + ")" + (msg == null ? "" : ": " + msg),
                    Toast.LENGTH_LONG).show();
        }
    }
}
