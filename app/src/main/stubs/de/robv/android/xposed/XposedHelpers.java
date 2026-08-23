package de.robv.android.xposed;

import java.lang.reflect.Member;

/** Compile-time stub. Provided by LSPosed at runtime. */
public final class XposedHelpers {
    private XposedHelpers() {}

    public static Class<?> findClass(String className, ClassLoader classLoader) {
        throw new RuntimeException("stub");
    }

    public static XC_MethodHook.Unhook findAndHookMethod(
            String className, ClassLoader classLoader, String methodName,
            Object... parameterTypesAndCallback) {
        throw new RuntimeException("stub");
    }

    public static XC_MethodHook.Unhook findAndHookMethod(
            Class<?> clazz, String methodName, Object... parameterTypesAndCallback) {
        throw new RuntimeException("stub");
    }

    public static void hookAllMethods(Class<?> clazz, String methodName, XC_MethodHook callback) {
        throw new RuntimeException("stub");
    }

    public static XC_MethodHook.Unhook hookMethod(Member method, XC_MethodHook callback) {
        throw new RuntimeException("stub");
    }
}
