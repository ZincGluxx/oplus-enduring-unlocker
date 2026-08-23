package io.github.zincgluxx.oplusenduring;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 集中配置：所有与目标 ROM / 引擎相关的常量。
 *
 * 移植到其他机型/版本时通常只需调整本文件
 * （混淆类名变化见 MainHook.STRATEGY_HOOKS）。
 */
public final class Config {

    private Config() {}

    // ---- 模块自身 ------------------------------------------------------
    /** 模块包名（= applicationId，XSharedPreferences 通道依赖它） */
    public static final String MODULE_PACKAGE = "io.github.zincgluxx.oplusenduring";
    public static final String LOG_TAG = "EnduringUnlock";

    public static final String PREF_FILE = "hg_config";
    public static final String PREF_KEY_ENABLED = "enabled_packages";
    public static final String PREF_KEY_INITIALIZED = "initialized";
    /** 首次运行（无配置）时的兜底启用项 */
    public static final String DEFAULT_ENABLED = "com.phoenix.read"; // 红果短剧

    // ---- 目标引擎（ColorOS MediaTurbo）---------------------------------
    /** 视频长续航引擎所在进程 */
    public static final String HOOKED_PACKAGE = "com.oplus.mediaturbo";
    /** Settings.Global 键名 */
    public static final String SETTINGS_KEY_SUPPORT = "video_enduring_support";
    /** 策略别名目标：继承其全部省电参数的已收录应用 */
    public static final String STRATEGY_ALIAS_PACKAGE = "com.ss.android.ugc.aweme"; // 抖音

    // ---- UI ------------------------------------------------------------
    /** 置顶展示的主流视频应用（保持展示顺序；未安装自动隐藏） */
    public static final List<String> CURATED;
    static {
        List<String> l = new ArrayList<>();
        Collections.addAll(l,
                "com.phoenix.read",                 // 红果短剧
                "com.ss.android.ugc.aweme",         // 抖音
                "com.smile.gifmaker",               // 快手
                "com.kuaishou.nebula",              // 快手极速版
                "com.xingin.xhs",                   // 小红书
                "com.ss.android.article.video",     // 西瓜视频
                "tv.danmaku.bili",                  // 哔哩哔哩
                "com.qiyi.video",                   // 爱奇艺
                "com.tencent.qqlive",               // 腾讯视频
                "com.youku.phone",                  // 优酷
                "com.hunantv.imgo.activity",        // 芒果TV
                "com.cmcc.cmvideo",                 // 咪咕视频
                "com.duowan.kiwi",                  // 虎牙直播
                "com.sup.android.superb",           // 皮皮虾
                "com.baidu.haokan",                 // 好看视频
                "com.netease.cloudmusic",           // 网易云音乐
                "com.tencent.qqmusic",              // QQ音乐
                "com.google.android.youtube",       // YouTube
                "com.netflix.mediaclient",          // Netflix
                "com.zhiliaoapp.musically"          // TikTok
        );
        CURATED = Collections.unmodifiableList(l);
    }
}
