package io.github.zincgluxx.oplusenduring;

import android.content.ContentResolver;
import android.provider.Settings;
import android.util.Log;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * 让 ColorOS「视频长续航模式」支持用户自选应用的 Xposed 入口。
 *
 * 引擎（MediaTurbo）通过 Settings.Global 的
 *   {@link Config#SETTINGS_KEY_SUPPORT}  支持列表 pkg:1-pkg:0-...
 * 驱动省电逻辑；列表会被引擎在启动/云控更新/应用注册时重写。
 *
 * 本 Hook：
 *  H0/H1 读写双向把启用集合合并进支持列表，防止被引擎抹掉；
 *  H2    策略查询别名到已收录应用，继承其省电参数
 *        （PowerSwitch / SWITCH_USER / MB-HF-LB 门限等）。
 *
 * 启用集合存于 Settings.Global 的
 *   {@link Config#SETTINGS_KEY_PACKAGES}（CSV），
 * 由模块 App 写入、本进程直读——无跨应用文件访问，即时生效。
 */
public class MainHook implements IXposedHookLoadPackage {

    /** 首次 settings 调用时捕获，供无参调用链读取配置 */
    private static volatile ContentResolver sResolver;
    /** 变更检测，避免日志刷屏 */
    private static volatile String sLastRaw = "<init>";

    private static void log(String msg) {
        Log.i(Config.LOG_TAG, msg);
        XposedBridge.log("[" + Config.LOG_TAG + "] " + msg);
    }

    // ---------------------------------------------------------------- config

    /** 当前用户启用的应用集合；键不存在时回退到默认项。 */
    Set<String> enabledApps() {
        String raw = readPackages();
        if (raw == null) {
            return Collections.singleton(Config.DEFAULT_ENABLED);
        }
        if (raw.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> out = new LinkedHashSet<>();
        Collections.addAll(out, raw.split(","));
        return out;
    }

    private String readPackages() {
        ContentResolver cr = sResolver;
        if (cr == null) {
            return null; // 尚未捕获 resolver：按未初始化处理
        }
        try {
            String v = Settings.Global.getString(cr, Config.SETTINGS_KEY_PACKAGES);
            if (v != null && !v.equals(sLastRaw)) {
                sLastRaw = v;
                log("config -> " + v);
            }
            return v == null ? null : v.trim();
        } catch (Throwable t) {
            log("read config failed: " + t);
            return null;
        }
    }

    private void captureResolver(Object arg) {
        if (sResolver == null && arg instanceof ContentResolver) {
            sResolver = (ContentResolver) arg;
            log("resolver captured");
        }
    }

    // --------------------------------------------------------------- helpers

    private boolean missingAny(String value, Set<String> apps) {
        for (String p : apps) {
            if (!value.contains(p)) {
                return true;
            }
        }
        return false;
    }

    private String merge(String value, Set<String> apps) {
        StringBuilder sb = new StringBuilder(value);
        for (String pkg : apps) {
            if (pkg != null && !pkg.isEmpty() && !value.contains(pkg)) {
                sb.append('-').append(pkg).append(":1");
            }
        }
        return sb.toString();
    }

    // --------------------------------------------------------------- entry

    /** 官方 API 签名（外层 LoadPackageParam）。 */
    @Override
    public void handleLoadPackage(
            de.robv.android.xposed.XC_LoadPackage.LoadPackageParam lpp) {
        entry(lpp.packageName, lpp.classLoader);
    }

    /**
     * 兼容签名：部分 LSPosed 重构版的 IXposedHookLoadPackage
     * 直接以 callbacks 层参数类型回调（AbstractMethodError 防线）。
     */
    public void handleLoadPackage(
            de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam lpp) {
        entry(lpp.packageName, lpp.classLoader);
    }

    private void entry(String packageName, ClassLoader cl) {
        if (!Config.HOOKED_PACKAGE.equals(packageName)) {
            return;
        }
        log("attached to " + packageName);
        hookSettingsReadWrite(cl);
        hookStrategyAlias(cl);
    }

    // ------------------------------------------------------- H0 / H1

    private void hookSettingsReadWrite(final ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod("android.provider.Settings$Global", cl,
                    "getString", ContentResolver.class, String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            captureResolver(param.args[0]);
                            if (!Config.SETTINGS_KEY_SUPPORT.equals(param.args[1])) {
                                return;
                            }
                            Object r = param.getResult();
                            if (!(r instanceof String)) {
                                return; // null：交给原生初始化先生成基线
                            }
                            String v = (String) r;
                            Set<String> apps = enabledApps();
                            if (missingAny(v, apps)) {
                                param.setResult(merge(v, apps));
                            }
                        }
                    });
            log("hooked Settings$Global.getString");
        } catch (Throwable t) {
            log("hook getString failed: " + t);
        }

        try {
            XposedHelpers.findAndHookMethod("android.provider.Settings$Global", cl,
                    "putString", ContentResolver.class, String.class, String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            captureResolver(param.args[0]);
                            if (!Config.SETTINGS_KEY_SUPPORT.equals(param.args[1])) {
                                return;
                            }
                            Object r = param.args[2];
                            if (!(r instanceof String)) {
                                return;
                            }
                            String v = (String) r;
                            Set<String> apps = enabledApps();
                            if (missingAny(v, apps)) {
                                param.args[2] = merge(v, apps);
                            }
                        }
                    });
            log("hooked Settings$Global.putString");
        } catch (Throwable t) {
            log("hook putString failed: " + t);
        }
    }

    // ------------------------------------------------------------- H2

    /**
     * 把针对启用应用的策略查询别名成已收录应用。
     * y7.f = MediaTurboStrategyParser（混淆名随 ROM 可能变化，逐个容错）：
     *   m(String)                          getPowerSwitch
     *   l(String, PowerSwitchType)         getPowerSceneConfig
     *   k(PowerSaverType, String)          getPowerSaverPara
     *   c(String)                          getEffectConfig
     */
    private void hookStrategyAlias(ClassLoader cl) {
        XC_MethodHook aliasArg0 = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object a = param.args[0];
                if (a instanceof String && enabledApps().contains(a)
                        && !Config.STRATEGY_ALIAS_PACKAGE.equals(a)) {
                    param.args[0] = Config.STRATEGY_ALIAS_PACKAGE;
                }
            }
        };
        XC_MethodHook aliasArg1 = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Object a = param.args.length > 1 ? param.args[1] : null;
                if (a instanceof String && enabledApps().contains(a)
                        && !Config.STRATEGY_ALIAS_PACKAGE.equals(a)) {
                    param.args[1] = Config.STRATEGY_ALIAS_PACKAGE;
                }
            }
        };

        Class<?> powerSwitchType;
        Class<?> powerSaverType;
        try {
            powerSwitchType = XposedHelpers.findClass(
                    "com.oplus.mediaturbo.service.Constants$PowerSwitchType", cl);
            powerSaverType = XposedHelpers.findClass(
                    "com.oplus.mediaturbo.service.Constants$PowerSaverType", cl);
        } catch (Throwable t) {
            log("resolve Constants enums failed: " + t);
            return;
        }

        Object[][] hooks = {
                {"m", new Object[]{String.class, aliasArg0}},
                {"l", new Object[]{String.class, powerSwitchType, aliasArg0}},
                {"k", new Object[]{powerSaverType, String.class, aliasArg1}},
                {"c", new Object[]{String.class, aliasArg0}},
        };
        for (Object[] h : hooks) {
            safeHook(cl, "y7.f", (String) h[0], (Object[]) h[1]);
        }
    }

    private void safeHook(ClassLoader cl, String className, String method, Object[] params) {
        try {
            XposedHelpers.findAndHookMethod(className, cl, method, params);
            log("hooked " + className + "." + method);
        } catch (Throwable t) {
            log("hook " + method + " failed (non-fatal): " + t);
        }
    }
}
