package com.github.tvbox.osc.util;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/**
 * 升级重启标记与"系统自动拉起"判定（2026-11-21）。
 *
 * 用户诉求：
 * ① 升级时把 App **真正关掉**（不是只 finish 界面，进程还得在跑）——
 *    否则安装时程序仍在运行，用户会觉得"没重启、不知道更新没生效"；
 * ② 装完后**不要自动弹回 App**，但要能**手工点开看效果**——
 *    所以不能一刀切禁用启动，要能区分"系统自动拉起"与"用户手工启动"。
 *
 * 区分依据：系统安装器（PackageInstaller）安装完成后启动被装应用时用
 * ACTION_MAIN + **CATEGORY_INFO**；用户从桌面图标手工启动是
 * ACTION_MAIN + **CATEGORY_LAUNCHER**。据此精确判定，无需时间窗式禁用。
 */
public final class UpgradeRestartFlag {

    private static final String PREFS = "brotv_upgrade_flag";
    private static final String KEY_AT = "upgrade_at";
    /** 极短兜底窗口：仅用于个别 ROM 用 LAUNCHER 自动拉起的情况，10 秒几乎不会误伤手工打开。 */
    private static final long FALLBACK_WINDOW_MS = 10_000L;

    private UpgradeRestartFlag() {}

    /** 升级开始（提交安装会话之前）调用：打标记。 */
    public static void markUpgradeStart(Context context) {
        if (context == null) return;
        try {
            context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putLong(KEY_AT, System.currentTimeMillis()).apply();
        } catch (Exception ignored) {}
    }

    /** 清除标记。 */
    public static void clear(Context context) {
        if (context == null) return;
        try {
            context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().remove(KEY_AT).apply();
        } catch (Exception ignored) {}
    }

    /** 升级后是否处于"刚升级完"的极短窗口内。 */
    public static boolean inFreshUpgradeWindow(Context context) {
        if (context == null) return false;
        try {
            SharedPreferences p = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            long at = p.getLong(KEY_AT, 0L);
            if (at <= 0L) return false;
            long delta = System.currentTimeMillis() - at;
            return delta >= 0 && delta < FALLBACK_WINDOW_MS;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 是否为"系统安装器自动拉起"：
     * 启动 Intent 含 CATEGORY_INFO（系统安装器用）且不含 CATEGORY_LAUNCHER（用户手工点图标用）。
     */
    public static boolean isSystemAutoLaunch(Intent intent) {
        if (intent == null) return false;
        java.util.Set<String> cats = intent.getCategories();
        if (cats == null) return false;
        return cats.contains(Intent.CATEGORY_INFO) && !cats.contains(Intent.CATEGORY_LAUNCHER);
    }
}
