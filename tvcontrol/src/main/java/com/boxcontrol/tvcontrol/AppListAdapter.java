package com.boxcontrol.tvcontrol;

import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class AppListAdapter extends BaseAdapter {
    private final Context context;
    private final LayoutInflater inflater;
    private final LimitStore store;
    private final List<AppEntry> items = new ArrayList<>();

    public AppListAdapter(Context context) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.store = new LimitStore(context);
    }

    public void setItems(List<AppEntry> apps) {
        items.clear();
        items.addAll(apps);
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

    public AppEntry getAppEntry(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = inflater.inflate(R.layout.item_app_limit, parent, false);
        }

        AppEntry app = items.get(position);
        TextView labelText = view.findViewById(R.id.appLabelText);
        TextView packageText = view.findViewById(R.id.appPackageText);
        TextView limitText = view.findViewById(R.id.appLimitText);

        long usedMinutes = UsageHelper.getTodayUsageMinutes(context, app.packageName);
        int limitMinutes = store.getLimitMinutes(app.packageName);
        int extraMinutes = store.getExtraMinutesToday(app.packageName);

        labelText.setText(app.label);
        packageText.setText(app.packageName);
        if (limitMinutes > 0) {
            limitText.setText(context.getString(R.string.limit_row_value, limitMinutes + extraMinutes, usedMinutes));
        } else {
            limitText.setText(R.string.limit_not_set);
        }
        return view;
    }

    public void showLimitDialog(AppEntry app) {
        final CharSequence[] options = new CharSequence[] {
                context.getString(R.string.limit_15m),
                context.getString(R.string.limit_30m),
                context.getString(R.string.limit_60m),
                context.getString(R.string.limit_120m),
                context.getString(R.string.limit_custom),
                context.getString(R.string.limit_clear)
        };
        final int[] values = new int[] {15, 30, 60, 120, -1, 0};

        new AlertDialog.Builder(context)
                .setTitle(app.label)
                .setItems(options, (dialog, which) -> {
                    if (values[which] == -1) {
                        showCustomLimitDialog(app);
                        return;
                    }
                    store.setLimitMinutes(app.packageName, values[which]);
                    notifyDataSetChanged();
                })
                .show();
    }

    private void showCustomLimitDialog(AppEntry app) {
        EditText input = new EditText(context);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint(R.string.limit_custom_hint);
        int currentLimit = store.getLimitMinutes(app.packageName);
        if (currentLimit > 0) {
            input.setText(String.valueOf(currentLimit));
            input.setSelection(input.getText().length());
        }

        new AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.limit_custom_title, app.label))
                .setView(input)
                .setPositiveButton(R.string.save_button, (dialog, which) -> {
                    String rawValue = input.getText().toString().trim();
                    if (rawValue.isEmpty()) {
                        Toast.makeText(context, R.string.limit_custom_empty, Toast.LENGTH_SHORT).show();
                        return;
                    }

                    int minutes;
                    try {
                        minutes = Integer.parseInt(rawValue);
                    } catch (NumberFormatException exception) {
                        Toast.makeText(context, R.string.limit_custom_invalid, Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (minutes <= 0) {
                        Toast.makeText(context, R.string.limit_custom_invalid, Toast.LENGTH_SHORT).show();
                        return;
                    }

                    store.setLimitMinutes(app.packageName, minutes);
                    notifyDataSetChanged();
                })
                .setNegativeButton(R.string.cancel_button, null)
                .show();
    }
}
