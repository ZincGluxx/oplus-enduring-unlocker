package io.github.zincgluxx.oplusenduring;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 应用列表适配器：条目为 {@link AppItem} 或分组标题（String）。 */
class AppListAdapter extends BaseAdapter {

    interface OnToggleListener {
        void onToggle(AppItem item, boolean on);
    }

    private static final int TYPE_SECTION = 0;
    private static final int TYPE_APP = 1;

    private final List<Object> items = new ArrayList<>();
    private final Set<String> enabled;
    private final OnToggleListener listener;
    private final LayoutInflater inflater;

    AppListAdapter(LayoutInflater inflater, Set<String> enabled, OnToggleListener listener) {
        this.inflater = inflater;
        this.enabled = enabled;
        this.listener = listener;
    }

    void replaceItems(List<Object> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public Object getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public int getViewTypeCount() {
        return 2;
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position) instanceof String ? TYPE_SECTION : TYPE_APP;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Object item = items.get(position);

        if (item instanceof String) {
            View v = convertView;
            if (v == null || v.getTag() != null) {
                v = inflater.inflate(R.layout.item_section, parent, false);
                v.setTag(null);
            }
            ((TextView) v.findViewById(R.id.section_title)).setText((String) item);
            return v;
        }

        final AppItem row = (AppItem) item;
        ViewHolder h;
        View v = convertView;
        if (v == null || !(v.getTag() instanceof ViewHolder)) {
            v = inflater.inflate(R.layout.item_app, parent, false);
            h = new ViewHolder(v);
            v.setTag(h);
        } else {
            h = (ViewHolder) v.getTag();
        }

        h.icon.setImageDrawable(row.icon);
        h.label.setText(row.label);
        h.pkg.setText(row.pkg);
        h.toggle.setOnCheckedChangeListener(null);
        h.toggle.setChecked(enabled.contains(row.pkg));
        h.toggle.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (listener != null) {
                    listener.onToggle(row, isChecked);
                }
            }
        });
        return v;
    }

    private static class ViewHolder {
        final ImageView icon;
        final TextView label;
        final TextView pkg;
        final Switch toggle;

        ViewHolder(View v) {
            icon = v.findViewById(R.id.icon);
            label = v.findViewById(R.id.label);
            pkg = v.findViewById(R.id.pkg);
            toggle = v.findViewById(R.id.toggle);
        }
    }
}
