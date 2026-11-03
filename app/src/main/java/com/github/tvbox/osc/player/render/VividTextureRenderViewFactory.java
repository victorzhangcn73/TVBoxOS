package com.github.tvbox.osc.player.render;

import android.content.Context;

import xyz.doikki.videoplayer.render.IRenderView;
import xyz.doikki.videoplayer.render.RenderViewFactory;

public class VividTextureRenderViewFactory extends RenderViewFactory {

    public static VividTextureRenderViewFactory create() {
        return new VividTextureRenderViewFactory();
    }

    @Override
    public IRenderView createRenderView(Context context) {
        return new VividTextureRenderView(context);
    }
}
