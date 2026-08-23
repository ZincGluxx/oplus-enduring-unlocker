package io.github.zincgluxx.oplusenduring;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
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

    private SharedPreferences prefs;
    private Set<String> enabled = new HashSet<>();

    private final List<AppItem> all = new ArrayList<>();
    private AppListAdapter adapter;
    private TextView statusView;
    private EditText search;
    private String query = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(Config.PREF_FILE, MODE_PRIVATE);
        if (!prefs.contains(Config.PREF_KEY_ENABLED)) {
            Set<String> seed = new HashSet<>();
            seed.add(Config.DEFAULT_ENABLED);
            prefs.edit().putStringSet(Config.PREF_KEY_ENABLED, seed)
                    .putBoolean(Config.PREF_KEY_INITIALIZED, true).apply();
        }
        enabled = new HashSet<>(
                prefs.getStringSet(Config.PREF_KEY_ENABLED, Collections.<String>emptySet()));

        ListView list = findViewById(android.R.id.list);
        View header = LayoutInflater.from(this).inflate(R.layout.header_info, list, false);
        statusView = header.findViewById(R.id.status);
        search = header.findViewById(R.id.search);
        View restartBtn = header.findViewById(R.id.btn_restart);
        list.addHeaderView(header, null, false);

        adapter = new AppListAdapter(getLayoutInflater(), enabled, this);
        list.setAdapter(adapter);

        restartBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmRestartEngine();
            }
        });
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

    // ------------------------------------------------------------- engine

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
            runOnUiThread(() -> Toast.makeText(this,
                    r.ok() ? R.string.restart_done : R.string.restart_fail,
                    Toast.LENGTH_LONG).show());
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
                boolean isSystem =
                        (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                // 普通系统应用不展示；主流应用或已启用项始终展示
                if (isSystem && !curated && !enabled.contains(info.packageName)) {
                    continue;
                }
                Drawable icon = pm.getApplicationIcon(info);
                String label = String.valueOf(pm.getApplicationLabel(info));
                rows.add(new AppItem(info.packageName, label, icon, curated));
            }
            Collections.sort(rows, new Comparator<AppItem>() {
                @Override
                public int compare(AppItem a, AppItem b) {
                    return a.label.compareToIgnoreCase(b.label);
                }
            });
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
        prefs.edit().putStringSet(Config.PREF_KEY_ENABLED, new HashSet<>(enabled)).apply();
        updateStatus();
        rebuildAndNotify();
    }
}
