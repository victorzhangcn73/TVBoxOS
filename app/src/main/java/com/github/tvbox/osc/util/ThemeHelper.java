package com.github.tvbox.osc.util;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;

import com.orhanobut.hawk.Hawk;

/**
 * 主题配色（最小可用方案）
 * 只替换"焦点/顶栏/分类"主色，不追求全局换色，避免改动大量 drawable。
 * 0=青绿(默认) 1=石墨蓝 2=暖橙
 */
public final class ThemeHelper {

    public static final int THEME_TEAL = 0;
    public static final int THEME_SLATE = 1;
    public static final int THEME_AMBER = 2;

    private ThemeHelper() {
    }

    public static int current(Context context) {
        return Hawk.get(HawkConfig.APP_THEME, THEME_TEAL);
    }

    /** 主强调色：源名按钮 / 当前分类胶囊 / 焦点框 */
    public static int accent(Context context) {
        switch (current(context)) {
            case THEME_SLATE:
                return Color.parseColor("#5B8DEF");
            case THEME_AMBER:
                return Color.parseColor("#D4762E");
            case THEME_TEAL:
            default:
                return Color.parseColor("#1D9E75");
        }
    }

    /** 强调色的浅色背景（分类选中态底色） */
    public static int accentSoft(Context context) {
        switch (current(context)) {
            case THEME_SLATE:
                return Color.parseColor("#2B3444");
            case THEME_AMBER:
                return Color.parseColor("#3D3025");
            case THEME_TEAL:
            default:
                return Color.parseColor("#264038");
        }
    }

    /** 强调色的浅色文字（分类选中态文字） */
    public static int accentText(Context context) {
        switch (current(context)) {
            case THEME_SLATE:
                return Color.parseColor("#A9C4F0");
            case THEME_AMBER:
                return Color.parseColor("#E0A878");
            case THEME_TEAL:
            default:
                return Color.parseColor("#A8D5C5");
        }
    }

    public static String name(Context context) {
        switch (current(context)) {
            case THEME_SLATE:
                return "石墨蓝";
            case THEME_AMBER:
                return "暖橙";
            case THEME_TEAL:
            default:
                return "青绿";
        }
    }

    public static String[] names() {
        return new String[]{"青绿", "石墨蓝", "暖橙"};
    }

    /** 圆角填充 drawable，用于分类胶囊/顶栏按钮 */
    public static Drawable pill(Context context, int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        float radius = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, radiusDp,
                context.getResources().getDisplayMetrics());
        d.setCornerRadius(radius);
        return d;
    }

    /** 焦点态 selector：聚焦=强调色填充+白描边，未聚焦=透明+白描边 */
    public static StateListDrawable focusPill(Context context, int radiusDp) {
        float radius = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, radiusDp,
                context.getResources().getDisplayMetrics());
        GradientDrawable focused = new GradientDrawable();
        focused.setShape(GradientDrawable.RECTANGLE);
        focused.setColor(accent(context));
        focused.setCornerRadius(radius);
        focused.setStroke(3, Color.WHITE);

        GradientDrawable normal = new GradientDrawable();
        normal.setShape(GradientDrawable.RECTANGLE);
        normal.setColor(Color.TRANSPARENT);
        normal.setCornerRadius(radius);
        normal.setStroke(2, Color.parseColor("#66FFFFFF"));

        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_focused}, focused);
        sl.addState(new int[]{}, normal);
        return sl;
    }
}
