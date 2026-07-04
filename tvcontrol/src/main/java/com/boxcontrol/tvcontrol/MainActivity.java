package com.boxcontrol.tvcontrol;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class MainActivity extends Activity {
    private TextView usageStatusValue;
    private TextView accessibilityStatusValue;
    private TextView overlayStatusValue;
    private TextView monitorStatusValue;
    private TextView bootStartStatusValue;
    private TextView bootLaunchStatusValue;
    private TextView lastBlockedValue;
    private View usageStatusCard;
    private View accessibilityStatusCard;
    private View overlayStatusCard;
    private View monitorStatusCard;
    private View bootStartStatusCard;
    private View bootLaunchStatusCard;
    private AppListAdapter adapter;
    private LimitStore store;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tv_control_main);

        store = new LimitStore(this);
        usageStatusCard = findViewById(R.id.usageStatusCard);
        accessibilityStatusCard = findViewById(R.id.accessibilityStatusCard);
        overlayStatusCard = findViewById(R.id.overlayStatusCard);
        monitorStatusCard = findViewById(R.id.monitorStatusCard);
        bootStartStatusCard = findViewById(R.id.bootStartStatusCard);
        bootLaunchStatusCard = findViewById(R.id.bootLaunchStatusCard);
        usageStatusValue = findViewById(R.id.usageStatusValue);
        accessibilityStatusValue = findViewById(R.id.accessibilityStatusValue);
        overlayStatusValue = findViewById(R.id.overlayStatusValue);
        monitorStatusValue = findViewById(R.id.monitorStatusValue);
        bootStartStatusValue = findViewById(R.id.bootStartStatusValue);
        bootLaunchStatusValue = findViewById(R.id.bootLaunchStatusValue);
        lastBlockedValue = findViewById(R.id.lastBlockedValue);
        Button usageAccessButton = findViewById(R.id.usageAccessButton);
        Button accessibilityButton = findViewById(R.id.accessibilityButton);
        Button overlayButton = findViewById(R.id.overlayButton);
        Button pinButton = findViewById(R.id.pinButton);
        Button resetButton = findViewById(R.id.resetButton);
        Button bootStartButton = findViewById(R.id.bootStartButton);
        Button bootLaunchButton = findViewById(R.id.bootLaunchButton);
        Button startMonitorButton = findViewById(R.id.startMonitorButton);
        Button stopMonitorButton = findViewById(R.id.stopMonitorButton);
        Button refreshButton = findViewById(R.id.refreshButton);
        ListView listView = findViewById(R.id.appListView);

        adapter = new AppListAdapter(this);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) ->
                adapter.showLimitDialog(adapter.getAppEntry(position))
        );

        usageAccessButton.setOnClickListener(v -> startActivity(UsageHelper.usageAccessIntent()));
        accessibilityButton.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        overlayButton.setOnClickListener(v -> openOverlaySettings());
        pinButton.setOnClickListener(v -> showPinDialog());
        resetButton.setOnClickListener(v -> showResetDialog());
        bootStartButton.setOnClickListener(v -> toggleBootStart());
        bootLaunchButton.setOnClickListener(v -> toggleBootLaunch());
        startMonitorButton.setOnClickListener(v -> startMonitor());
        stopMonitorButton.setOnClickListener(v -> stopMonitor());
        refreshButton.setOnClickListener(v -> refreshState());

        refreshState();
        ensureMonitorStartedIfReady();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshState();
        ensureMonitorStartedIfReady();
    }

    private void refreshState() {
        updateStatus();
        loadApps();
    }

    private void updateStatus() {
        boolean hasUsageAccess = UsageHelper.hasUsageAccess(this);
        boolean accessibilityEnabled = TvControlAccessibilityService.isEnabled();
        boolean canDrawOverlays = Settings.canDrawOverlays(this);
        boolean monitorEnabled = store.isMonitorEnabled();
        boolean bootStartEnabled = store.isAutoStartOnBootEnabled();
        boolean bootLaunchEnabled = store.isLaunchAppOnBootEnabled();
        String lastBlocked = store.getLastBlockedPackage();
        if (TextUtils.isEmpty(lastBlocked)) {
            lastBlocked = getString(R.string.none_value);
        }

        bindStatusCard(usageStatusCard, usageStatusValue, hasUsageAccess, getString(R.string.status_ready), getString(R.string.status_missing));
        bindStatusCard(accessibilityStatusCard, accessibilityStatusValue, accessibilityEnabled, getString(R.string.status_ready), getString(R.string.status_missing));
        bindStatusCard(overlayStatusCard, overlayStatusValue, canDrawOverlays, getString(R.string.status_ready), getString(R.string.status_missing));
        bindStatusCard(monitorStatusCard, monitorStatusValue, monitorEnabled, getString(R.string.status_running), getString(R.string.status_stopped));
        bindStatusCard(bootStartStatusCard, bootStartStatusValue, bootStartEnabled, getString(R.string.status_enabled), getString(R.string.status_disabled));
        bindStatusCard(bootLaunchStatusCard, bootLaunchStatusValue, bootLaunchEnabled, getString(R.string.status_enabled), getString(R.string.status_disabled));
        lastBlockedValue.setText(lastBlocked);
    }

    private void loadApps() {
        List<AppEntry> apps = UsageHelper.getLaunchableApps(this);
        adapter.setItems(apps);
    }

    private void startMonitor() {
        if (!UsageHelper.hasUsageAccess(this)) {
            Toast.makeText(this, R.string.usage_access_required, Toast.LENGTH_LONG).show();
            startActivity(UsageHelper.usageAccessIntent());
            return;
        }

        store.setMonitorEnabled(true);
        Intent intent = MonitorService.startIntent(this);
        startForegroundService(intent);
        updateStatus();
        Toast.makeText(this, R.string.monitor_started, Toast.LENGTH_SHORT).show();
    }

    private void ensureMonitorStartedIfReady() {
        if (!store.isMonitorEnabled()) {
            return;
        }
        if (!UsageHelper.hasUsageAccess(this)) {
            return;
        }
        startForegroundService(MonitorService.startIntent(this));
        updateStatus();
    }

    private void stopMonitor() {
        store.setMonitorEnabled(false);
        startService(MonitorService.stopIntent(this));
        updateStatus();
        Toast.makeText(this, R.string.monitor_stopped, Toast.LENGTH_SHORT).show();
    }

    private void openOverlaySettings() {
        Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())
        );
        startActivity(intent);
    }

    private void showPinDialog() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setText(store.getAdminPin());

        new AlertDialog.Builder(this)
                .setTitle(R.string.pin_dialog_title)
                .setView(input)
                .setPositiveButton(R.string.save_button, (dialog, which) -> {
                    String pin = input.getText().toString().trim();
                    if (pin.length() < 4) {
                        Toast.makeText(this, R.string.pin_too_short, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    store.setAdminPin(pin);
                    Toast.makeText(this, R.string.pin_saved, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel_button, null)
                .show();
    }

    private void toggleBootStart() {
        boolean nextValue = !store.isAutoStartOnBootEnabled();
        store.setAutoStartOnBootEnabled(nextValue);
        updateStatus();
        Toast.makeText(
                this,
                nextValue ? R.string.boot_start_enabled : R.string.boot_start_disabled,
                Toast.LENGTH_SHORT
        ).show();
    }

    private void toggleBootLaunch() {
        boolean nextValue = !store.isLaunchAppOnBootEnabled();
        store.setLaunchAppOnBootEnabled(nextValue);
        updateStatus();
        Toast.makeText(
                this,
                nextValue ? R.string.boot_launch_enabled : R.string.boot_launch_disabled,
                Toast.LENGTH_SHORT
        ).show();
    }

    private void showResetDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.reset_dialog_title)
                .setMessage(R.string.reset_dialog_message)
                .setPositiveButton(R.string.reset_button, (dialog, which) -> {
                    store.clearAppControlState();
                    refreshState();
                    Toast.makeText(this, R.string.reset_done, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel_button, null)
                .show();
    }

    private void bindStatusCard(View card, TextView valueView, boolean isPositive, String positiveText, String negativeText) {
        card.setBackgroundResource(isPositive ? R.drawable.status_card_green : R.drawable.status_card_red);
        valueView.setText(isPositive ? positiveText : negativeText);
    }
}
