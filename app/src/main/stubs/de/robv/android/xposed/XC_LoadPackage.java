package de.robv.android.xposed;

/** Compile-time stub (official outer layer). Provided by LSPosed at runtime. */
public class XC_LoadPackage extends de.robv.android.xposed.callbacks.XC_LoadPackage {

    public static class LoadPackageParam
            extends de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam {

        public LoadPackageParam() {}

        public LoadPackageParam(
                de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam lpp) {
            this.packageName = lpp.packageName;
            this.processName = lpp.processName;
            this.classLoader = lpp.classLoader;
            this.appInfo = lpp.appInfo;
            this.isFirstApplication = lpp.isFirstApplication;
        }
    }
}
