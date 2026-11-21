package com.github.tvbox.osc.util;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 安装完成标记（2026-11-21）。
 *
 * 背景：系统安装器在装完 APK 后会**自动启动被安装的应用**——而我们装的正是自己，
 * 于是"升级完又自动弹回 App"，用户不希望这样。
 * 做法：安装成功回调写入时间戳；下次冷启动（LAUNCHER Activity 创建时）检测到
 * 短时间内的标记就立即 finish 退回桌面，等于"装完不自动打开"。
 */
public final class JustInstalledFlag {

    private static final String PREFS = "brotv_install_flag";
    private static final String KEY_AT = "installed_at";
    /** 标记有效期：安装完成后 30 秒内启动才算"系统自动拉起"。 */
    private static final long VALID_MS = 30_000L;

    private JustInstalledFlag() {}

    /** 安装成功时调用：打上标记。 */
    public static void markInstalled(Context context) {
        if (context == null) return;
        try {
            context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putLong(KEY_AT, System.currentTimeMillis()).apply();
        } catch (Exception ignored) {}
    }

    /**
     * 冷启动时调用：若判定为"系统安装后自动拉起"，消费掉标记并返回 true（应退出）。
     */
    public static boolean consumeIfAutoLaunched(Context context) {
        if (context == null) return false;
        try {
            SharedPreferences p = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            long at = p.getLong(KEY_AT, 0L);
            if (at <= 0L) return false;
            // 无论是否命中都先清掉，避免下次手动启动被误踢
            p.edit().remove(KEY_AT).apply();
            long delta = System.currentTimeMillis() - at;
            return delta >= 0 && delta < VALID_MS;
        } catch (Exception e) {
            return false;
        }
    }
}
