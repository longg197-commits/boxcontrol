package com.boxcontrol.tvcontrol;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }

        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            return;
        }

        LimitStore store = new LimitStore(context);
        if (!store.isMonitorEnabled() || !store.isAutoStartOnBootEnabled()) {
            return;
        }

        Intent serviceIntent = MonitorService.startIntent(context);
        serviceIntent.putExtra(MonitorService.EXTRA_START_REASON, MonitorService.START_REASON_BOOT);
        serviceIntent.putExtra(MonitorService.EXTRA_LAUNCH_MAIN_ON_BOOT, store.isLaunchAppOnBootEnabled());
        context.startForegroundService(serviceIntent);
    }
}
