package com.github.tvbox.osc.base;

import android.app.Activity;
import androidx.multidex.MultiDexApplication;

import com.github.tvbox.osc.bean.VodInfo;
import com.github.tvbox.osc.callback.EmptyCallback;
import com.github.tvbox.osc.callback.LoadingCallback;
import com.github.tvbox.osc.data.AppDataManager;
import com.github.tvbox.osc.server.ControlManager;
import com.github.tvbox.osc.util.AppManager;
import com.github.tvbox.osc.util.EpgUtil;
import com.github.tvbox.osc.util.FileUtils;
import com.github.tvbox.osc.util.HawkConfig;
import com.github.tvbox.osc.util.LOG;
import com.github.tvbox.osc.util.OkGoHelper;
import com.github.tvbox.osc.util.PlayerHelper;
import com.kingja.loadsir.core.LoadSir;
import com.orhanobut.hawk.Hawk;
import com.p2p.P2PClass;
import com.whl.quickjs.android.QuickJSLoader;
import com.github.catvod.crawler.JsLoader;

import me.jessyan.autosize.AutoSizeConfig;
import me.jessyan.autosize.unit.Subunits;

/**
 * @author pj567
 * @date :2020/12/17
 * @description:
 */
public class App extends MultiDexApplication {
    private static App instance;

    private static P2PClass p;
    public static String burl;
    private static String dashData;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        // PY 测试包专用：崩溃堆栈直接显示到屏幕，正式 java 版不安装
        if (com.github.tvbox.osc.BuildConfig.FLAVOR != null
                && com.github.tvbox.osc.BuildConfig.FLAVOR.contains("python")) {
            com.github.tvbox.osc.util.PyCrashHandler.install(this);
        }
        initParams();
        // OKGo
        OkGoHelper.init(); //台标获取
        EpgUtil.init();
        // 初始化Web服务器
        ControlManager.init(this);
        //初始化数据库
        AppDataManager.init();
        LoadSir.beginBuilder()
                .addCallback(new EmptyCallback())
                .addCallback(new LoadingCallback())
                .commit();
        AutoSizeConfig.getInstance().setCustomFragment(true).getUnitsManager()
                .setSupportDP(false)
                .setSupportSP(false)
                .setSupportSubunits(Subunits.MM);
        PlayerHelper.init();
        QuickJSLoader.init();
        FileUtils.cleanPlayerCache();
    }

    private void initParams() {
        // Hawk
        Hawk.init(this).build();
        Hawk.put(HawkConfig.DEBUG_OPEN, false);
        // 全局默认播放器出厂值改为 EXO(2)：体验优先（硬解、分片流 seek 快）。
        // 旧版本设备若已存过 PLAY_TYPE（原默认 1=IJK），一次性迁移到 EXO；
        // 迁移后用户仍可在 设置→播放器选择 随时改回 IJK，之后不再强制。
        if (!Hawk.contains(HawkConfig.PLAY_TYPE_EXO_MIGRATED)) {
            Hawk.put(HawkConfig.PLAY_TYPE, 2);
            Hawk.put(HawkConfig.PLAY_TYPE_EXO_MIGRATED, true);
        } else if (!Hawk.contains(HawkConfig.PLAY_TYPE)) {
            Hawk.put(HawkConfig.PLAY_TYPE, 2);
        }
        // 渲染视图默认 SurfaceView(1)：发白/色浅的显示端根因。
        // TextureView 让解码帧先进 SurfaceTexture 由 GPU 采样转 RGB，YUV buffer 的
        // 色彩范围/矩阵元数据易被误读 → 黑位抬升、对比度低、发白（电视 SoC 常见）；
        // SurfaceView 把 Surface 直通硬件合成层，YUV→RGB 由显示硬件按视频元数据执行，
        // 与系统播放器同一条通路，HDR 片源元数据也能正确交给电视做色调映射。
        // 老设备一次性迁移，之后可在 设置→渲染方式 改回 TextureView。
        if (!Hawk.contains(HawkConfig.PLAY_RENDER_SV_MIGRATED)) {
            Hawk.put(HawkConfig.PLAY_RENDER, 1);
            Hawk.put(HawkConfig.PLAY_RENDER_SV_MIGRATED, true);
        } else if (!Hawk.contains(HawkConfig.PLAY_RENDER)) {
            Hawk.put(HawkConfig.PLAY_RENDER, 1);
        }
    }

    public static App getInstance() {
        return instance;
    }

    @Override
    public void onTerminate() {
        super.onTerminate();
        JsLoader.destroy();
    }


    private VodInfo vodInfo;
    public void setVodInfo(VodInfo vodinfo){
        this.vodInfo = vodinfo;
    }
    public VodInfo getVodInfo(){
        return this.vodInfo;
    }

    public static P2PClass getp2p() {
        try {
            if (p == null) {
                p = new P2PClass(FileUtils.getExternalCachePath());
            }
            return p;
        } catch (Exception e) {
            LOG.e(e.toString());
            return null;
        }
    }

    public Activity getCurrentActivity() {
        return AppManager.getInstance().currentActivity();
    }

    public void setDashData(String data) {
        dashData = data;
    }
    public String getDashData() {
        return dashData;
    }
}