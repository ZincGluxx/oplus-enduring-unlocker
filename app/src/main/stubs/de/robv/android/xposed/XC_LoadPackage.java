package de.robv.android.xposed;

/** Compile-time stub. Provided by LSPosed at runtime. */
public class XC_LoadPackage extends XC_MethodHook {
    public XC_LoadPackage() {}

    public static class LoadPackageParam {
        public String packageName;
        public String processName;
        public ClassLoader classLoader;
        public Object appInfo;
        public boolean isFirstApplication;
    }
}
