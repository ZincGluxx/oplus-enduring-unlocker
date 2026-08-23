package de.robv.android.xposed;

/** Compile-time stub. Provided by LSPosed at runtime. */
public abstract class XC_MethodHook {
    public XC_MethodHook() {}
    public XC_MethodHook(int priority) {}

    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {}
    protected void afterHookedMethod(MethodHookParam param) throws Throwable {}

    public static class MethodHookParam {
        public Object thisObject;
        public Object[] args;
        public Object result;
        public Throwable throwable;
        public boolean returnEarly;

        public Object getResult() { throw new RuntimeException("stub"); }
        public void setResult(Object result) { throw new RuntimeException("stub"); }
        public Throwable getThrowable() { throw new RuntimeException("stub"); }
        public void setThrowable(Throwable throwable) { throw new RuntimeException("stub"); }
        public boolean hasThrowable() { throw new RuntimeException("stub"); }
    }

    public Unhook unhook() { throw new RuntimeException("stub"); }

    public static final class Unhook {
        public void unhook() {}
    }
}
