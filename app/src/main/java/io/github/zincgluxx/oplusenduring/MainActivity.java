package io.github.zincgluxx.oplusenduring;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity
        implements AppListAdapter.OnToggleListener {

    private Set<String> enabled = new HashSet<>();

    private final List<AppItem> all = new ArrayList<>();
    private AppListAdapter adapter;
    private TextView statusView;
    private EditText search;
    private String query = "";

    // ------------------------------------------------------------------ ui

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        loadEnabled();
        seedIfNeeded();

        ListView list = findViewById(android.R.id.list);
        View header = LayoutInflater.from(this).inflate(R.layout.header_info, list, false);
        statusView = header.findViewById(R.id.status);
        search = header.findViewById(R.id.search);
        View restartBtn = header.findViewById(R.id.btn_restart);
        list.addHeaderView(header, null, false);

        adapter = new AppListAdapter(getLayoutInflater(), enabled, this);
        list.setAdapter(adapter);

        restartBtn.setOnClickListener(v -> confirmRestartEngine());
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void afterTextChanged(Editable s) {
                query = s.toString().trim().toLowerCase();
                rebuildAndNotify();
                updateStatus();
            }
        });

        updateStatus();
        loadApps();
    }

    // ------------------------------------------------------- config store

    private void loadEnabled() {
        String raw = Settings.Global.getString(
                getContentResolver(), Config.SETTINGS_KEY_PACKAGES);
        if (raw != null && !raw.trim().isEmpty()) {
            Collections.addAll(enabled, raw.trim().split(","));
        }
    }

    private void seedIfNeeded() {
        if (Settings.Global.getString(
                getContentResolver(), Config.SETTINGS_KEY_PACKAGES) == null
                && enabled.isEmpty()) {
            enabled.add(Config.DEFAULT_ENABLED);
            persist();
        }
    }

    /** 优先 WRITE_SECURE_SETTINGS，未授权时回退 root settings 命令。 */
    private boolean persist() {
        String csv = TextUtils.join(",", enabled);
        if (checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED) {
            Settings.Global.putString(
                    getContentResolver(), Config.SETTINGS_KEY_PACKAGES, csv);
            return true;
        }
        Shell.Result r =
                Shell.run("settings put global " + Config.SETTINGS_KEY_PACKAGES + " " + csv);
        return r.ok();
    }

    private void showGrantHint() {
        String cmd = "adb shell pm grant " + getPackageName()
                + " android.permission.WRITE_SECURE_SETTINGS";
        View dialog = getLayoutInflater().inflate(R.layout.dialog_grant_hint, null);
        TextView tv = dialog.findViewById(R.id.grant_cmd);
        tv.setText(cmd);
        new AlertDialog.Builder(this)
                .setTitle(R.string.grant_title)
                .setView(dialog)
                .setPositiveButton(R.string.copy, (d, w) -> {
                    ClipboardManager cm = getSystemService(ClipboardManager.class);
                    cm.setPrimaryClip(ClipData.newPlainText("cmd", cmd));
                    Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    // -------------------------------------------------------------- engine

    private void confirmRestartEngine() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.restart_engine)
                .setMessage(getString(R.string.restart_confirm, Config.HOOKED_PACKAGE))
                .setPositiveButton(android.R.string.ok, (d, w) -> restartEngine())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void restartEngine() {
        Toast.makeText(this, R.string.restarting, Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            final Shell.Result r =
                    Shell.run("am force-stop " + Config.HOOKED_PACKAGE);
            runOnUiThread(() -> {
                if (r.ok()) {
                    Toast.makeText(this, R.string.restart_done, Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this,
                            getString(R.string.restart_fail_detail, r.output), 
                            Toast.LENGTH_LONG).show();
                }
            });
        }, "restart-engine").start();
    }

    // ---------------------------------------------------------------- apps

    private void loadApps() {
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            List<AppItem> rows = new ArrayList<>();
            for (ApplicationInfo info
                    : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
                boolean curated = Config.CURATED.contains(info.packageName);
                boolean isSystem = (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                // 普通系统应用不展示；主流应用或已启用项始终展示
                if (isSystem && !curated && !enabled.contains(info.packageName)) {
                    continue;
                }
                Drawable icon = pm.getApplicationIcon(info);
                String label = String.valueOf(pm.getApplicationLabel(info));
                rows.add(new AppItem(info.packageName, label, icon, curated));
            }
            Collections.sort(rows, (a, b) -> a.label.compareToIgnoreCase(b.label));
            all.clear();
            all.addAll(rows);
            runOnUiThread(() -> {
                rebuildAndNotify();
                updateStatus();
            });
        }, "load-apps").start();
    }

    private List<Object> buildDisplay() {
        List<Object> out = new ArrayList<>();
        List<AppItem> pinnedOff = new ArrayList<>();
        List<AppItem> pinnedOn = new ArrayList<>();
        List<AppItem> others = new ArrayList<>();

        for (AppItem item : all) {
            if (!matches(item)) {
                continue;
            }
            if (!item.curated) {
                others.add(item);
            } else if (enabled.contains(item.pkg)) {
                pinnedOn.add(item);
            } else {
                pinnedOff.add(item);
            }
        }

        if (!pinnedOff.isEmpty()) {
            out.add(getString(R.string.section_pinned_off));
            out.addAll(pinnedOff);
        }
        if (!pinnedOn.isEmpty()) {
            out.add(getString(R.string.section_pinned_on));
            out.addAll(pinnedOn);
        }
        if (!others.isEmpty()) {
            out.add(getString(R.string.section_others));
            out.addAll(others);
        }
        return out;
    }

    private boolean matches(AppItem item) {
        if (TextUtils.isEmpty(query)) {
            return true;
        }
        return item.label.toLowerCase().contains(query)
                || item.pkg.toLowerCase().contains(query);
    }

    private void rebuildAndNotify() {
        adapter.replaceItems(buildDisplay());
    }

    private void updateStatus() {
        statusView.setText(getString(
                R.string.status_template, enabled.size(), all.size()));
    }

    // ---------------------------------------------------- OnToggleListener

    @Override
    public void onToggle(AppItem item, boolean on) {
        if (on) {
            enabled.add(item.pkg);
        } else {
            enabled.remove(item.pkg);
        }
        if (!persist()) {
            showGrantHint();
        }
        updateStatus();
        rebuildAndNotify();
    }
}
