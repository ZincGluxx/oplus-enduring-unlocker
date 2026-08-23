package io.github.zincgluxx.oplusenduring;

import android.content.ContentResolver;
import android.util.Log;

import java.util.Collections;
import java.util.Set;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_LoadPackage.LoadPackageParam;
import de.robv.android.xposed.XSharedPreferences;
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
 * 启用集合来自模块 App 的 SharedPreferences，
 * 经 LSPosed XSharedPreferences 通道实时读取。
 */
public class MainHook implements IXposedHookLoadPackage {

    private volatile XSharedPreferences prefs;

    private static void log(String msg) {
        Log.i(Config.LOG_TAG, msg);
        XposedBridge.log("[" + Config.LOG_TAG + "] " + msg);
    }

    // ---------------------------------------------------------------- prefs

    /** 当前用户启用的应用集合；未初始化时回退到默认项。 */
    Set<String> enabledApps() {
        try {
            if (prefs == null) {
                synchronized (this) {
                    if (prefs == null) {
                        prefs = new XSharedPreferences(
                                Config.MODULE_PACKAGE, Config.PREF_FILE);
                        prefs.reload();
                    }
                }
            }
            prefs.reload();
            if (!prefs.getBoolean(Config.PREF_KEY_INITIALIZED, false)) {
                return Collections.singleton(Config.DEFAULT_ENABLED);
            }
            Set<String> set = prefs.getStringSet(Config.PREF_KEY_ENABLED, null);
            return set == null ? Collections.<String>emptySet() : set;
        } catch (Throwable t) {
            log("read prefs failed, fallback: " + t);
            return Collections.singleton(Config.DEFAULT_ENABLED);
        }
    }

    private static boolean missingAny(String value, Set<String> apps) {
        for (String p : apps) {
            if (!value.contains(p)) {
                return true;
            }
        }
        return false;
    }

    private static String merge(String value, Set<String> apps) {
        StringBuilder sb = new StringBuilder(value);
        for (String pkg : apps) {
            if (pkg != null && !pkg.isEmpty() && !value.contains(pkg)) {
                sb.append('-').append(pkg).append(":1");
            }
        }
        return sb.toString();
    }

    // --------------------------------------------------------------- entry

    @Override
    public void handleLoadPackage(LoadPackageParam lpp) {
        if (!Config.HOOKED_PACKAGE.equals(lpp.packageName)) {
            return;
        }
        log("attached to " + lpp.packageName);
        ClassLoader cl = lpp.classLoader;
        hookSettingsReadWrite(cl);
        hookStrategyAlias(cl);
        log("ready, enabled=" + enabledApps());
    }

    // ------------------------------------------------------- H0 / H1

    private void hookSettingsReadWrite(final ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod("android.provider.Settings$Global", cl,
                    "getString", ContentResolver.class, String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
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
