package com.github.tvbox.osc.player.render;

import android.content.Context;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;

import xyz.doikki.videoplayer.render.TextureRenderView;

/**
 * 鲜艳画面渲染视图（画面偏淡的确定性解法）。
 *
 * 背景：电视端画面偏淡（颜色不够浓郁）经多轮排查，应用侧直通路径（EXO/IJK 硬解直出、
 * SurfaceView、软解 YV12）与系统播放器已完全一致，剩余差异发生在"电视对 YUV→RGB
 * 转换的解释"环节（解码 DataSpace 元数据缺失/误读，同类内核 FongMi 也内置了
 * 饱和度/对比度效果系统作为同类问题的手段）。
 *
 * 原理：TextureView 支持 setPaint()，GPU 合成阶段用 ColorMatrixColorFilter 对
 * 视频帧做饱和度/对比度数学变换——这是专业播放器（FongMi 视频效果、MX Player
 * 画质调节）的标准后处理方式，效果由矩阵数学保证，不依赖显示端解释。
 *
 * 参数（鲜艳档）：饱和度 x1.25、对比度 x1.06（黑位下沉、色彩更浓）。
 * 代价：视频帧经 GPU 纹理采样（多一次全帧 GPU 转换），对 4K 高码率片源负载略增。
 */
public class VividTextureRenderView extends TextureRenderView {

    public VividTextureRenderView(Context context) {
        super(context);
        applyVividEffect();
    }

    private void applyVividEffect() {
        // 饱和度提升：1.0 为原样
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(1.25f);
        // 对比度提升：斜率 c，截距使中灰(128)保持不动 → off = 128*(1-c)
        float c = 1.06f;
        float off = 128f * (1f - c);
        ColorMatrix contrast = new ColorMatrix(new float[]{
                c, 0, 0, 0, off,
                0, c, 0, 0, off,
                0, 0, c, 0, off,
                0, 0, 0, 1, 0});
        cm.postConcat(contrast);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setColorFilter(new ColorMatrixColorFilter(cm));
        // TextureView 无 setPaint；色彩矩阵需挂硬件层 paint（合成阶段应用）
        setLayerType(LAYER_TYPE_HARDWARE, paint);
    }
}
