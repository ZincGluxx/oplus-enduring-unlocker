package io.github.zincgluxx.oplusenduring;

/** 应用条目（UI 数据模型）。 */
public class AppItem {
    public final String pkg;
    public final String label;
    public final android.graphics.drawable.Drawable icon;
    public final boolean curated;

    public AppItem(String pkg, String label, android.graphics.drawable.Drawable icon,
                   boolean curated) {
        this.pkg = pkg;
        this.label = label;
        this.icon = icon;
        this.curated = curated;
    }
}
