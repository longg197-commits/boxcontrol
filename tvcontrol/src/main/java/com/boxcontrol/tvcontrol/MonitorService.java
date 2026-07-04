package com.boxcontrol.tvcontrol;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

public class MonitorService extends Service {
    private static final String TAG = "BoxControl";
    public static final String ACTION_START = "com.boxcontrol.tvcontrol.action.START";
    public static final String ACTION_STOP = "com.boxcontrol.tvcontrol.action.STOP";
    public static final String EXTRA_START_REASON = "start_reason";
    public static final String EXTRA_LAUNCH_MAIN_ON_BOOT = "launch_main_on_boot";
    public static final String START_REASON_BOOT = "boot";

    private static final String CHANNEL_ID = "tv_control_monitor";
    private static final int NOTIFICATION_ID = 1001;
    private static final long POLL_INTERVAL_MS = 1_000L;
    private static final long FOREGROUND_STABILITY_GRACE_MS = 4_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private OverlayWindowController overlayWindowController;
    private String activeForegroundPackage = "";
    private long activeForegroundBaseUsageMillis = 0L;
    private long activeForegroundStartElapsedRealtime = 0L;
    private String lastStableForegroundPackage = "";
    private long lastStableForegroundSeenElapsedRealtime = 0L;
    private final Runnable monitorRunnable = new Runnable() {
        @Override
        public void run() {
            checkForegroundApp();
            handler.postDelayed(this, POLL_INTERVAL_MS);
        }
    };

    public static Intent startIntent(Context context) {
        Intent intent = new Intent(context, MonitorService.class);
        intent.setAction(ACTION_START);
        return intent;
    }

    public static Intent stopIntent(Context context) {
        Intent intent = new Intent(context, MonitorService.class);
        intent.setAction(ACTION_STOP);
        return intent;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        overlayWindowController = new OverlayWindowController(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }

        startForeground(NOTIFICATION_ID, buildNotification(getString(R.string.monitor_running)));
        handler.removeCallbacks(monitorRunnable);
        handler.post(monitorRunnable);

        if (intent != null
                && START_REASON_BOOT.equals(intent.getStringExtra(EXTRA_START_REASON))
                && intent.getBooleanExtra(EXTRA_LAUNCH_MAIN_ON_BOOT, false)) {
            handler.postDelayed(this::launchMainActivity, 5_000L);
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(monitorRunnable);
        if (overlayWindowController != null) {
            overlayWindowController.hide();
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void checkForegroundApp() {
        LimitStore store = new LimitStore(this);
        String packageName = getStableForegroundPackage(store);
        String lockedPackage = store.getLockedPackage();

        if (!lockedPackage.isEmpty()) {
            enforceLockedPackage(lockedPackage, packageName);
            return;
        }

        if (packageName.isEmpty() || packageName.equals(getPackageName())) {
            Log.d(TAG, "Foreground idle, resolvedPackage=" + packageName);
            resetForegroundTracking();
            updateNotification(getString(R.string.monitor_running));
            showIdleOverlay();
            return;
        }

        long usedMillis = getLiveUsageMillis(packageName);
        long usedMinutes = usedMillis / 60000L;
        int limitMinutes = store.getLimitMinutes(packageName);
        int allowedMinutes = limitMinutes + store.getExtraMinutesToday(packageName);
        Log.d(TAG, "Foreground active package=" + packageName
                + ", usedMillis=" + usedMillis
                + ", limitMinutes=" + limitMinutes
                + ", allowedMinutes=" + allowedMinutes);

        updateNotification(getString(R.string.monitoring_package, packageName, usedMinutes));
        updateOverlay(packageName, limitMinutes, allowedMinutes, usedMillis);

        if (limitMinutes > 0 && usedMinutes >= allowedMinutes) {
            store.setLastBlockedPackage(packageName);
            store.setLockedPackage(packageName);
            enforceLockedPackage(packageName, packageName);
        }
    }

    private void enforceLockedPackage(String lockedPackage, String currentForegroundPackage) {
        updateNotification(getString(R.string.blocked_package, lockedPackage));
        showBlockedOverlay(lockedPackage);

        if (!currentForegroundPackage.isEmpty() && !currentForegroundPackage.equals(getPackageName())) {
            TvControlAccessibilityService.goHome();
        }

        if (!BlockActivity.isVisible()) {
            Intent blockIntent = new Intent(this, BlockActivity.class);
            blockIntent.putExtra(BlockActivity.EXTRA_PACKAGE_NAME, lockedPackage);
            blockIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            try {
                startActivity(blockIntent);
            } catch (Exception ignored) {
                // Some ROMs may delay activity launch; service keeps retrying every second.
            }
        }
    }

    private long getLiveUsageMillis(String packageName) {
        long nowElapsedRealtime = SystemClock.elapsedRealtime();
        if (!packageName.equals(activeForegroundPackage)) {
            activeForegroundPackage = packageName;
            activeForegroundBaseUsageMillis = UsageHelper.getTodayUsageMillis(this, packageName);
            activeForegroundStartElapsedRealtime = nowElapsedRealtime;
            return activeForegroundBaseUsageMillis;
        }

        long realtimeDelta = Math.max(0L, nowElapsedRealtime - activeForegroundStartElapsedRealtime);
        return activeForegroundBaseUsageMillis + realtimeDelta;
    }

    private void resetForegroundTracking() {
        activeForegroundPackage = "";
        activeForegroundBaseUsageMillis = 0L;
        activeForegroundStartElapsedRealtime = 0L;
    }

    private String getStableForegroundPackage(LimitStore store) {
        String rawForegroundPackage = UsageHelper.getForegroundPackage(this);
        long nowElapsedRealtime = SystemClock.elapsedRealtime();

        if (!rawForegroundPackage.isEmpty() && !rawForegroundPackage.equals(getPackageName())) {
            lastStableForegroundPackage = rawForegroundPackage;
            lastStableForegroundSeenElapsedRealtime = nowElapsedRealtime;
            Log.d(TAG, "Resolved foreground directly=" + rawForegroundPackage);
            return rawForegroundPackage;
        }

        if (!lastStableForegroundPackage.isEmpty()
                && nowElapsedRealtime - lastStableForegroundSeenElapsedRealtime <= FOREGROUND_STABILITY_GRACE_MS
                && store.getLimitMinutes(lastStableForegroundPackage) > 0) {
            Log.d(TAG, "Reusing recent foreground=" + lastStableForegroundPackage);
            return lastStableForegroundPackage;
        }

        if ((rawForegroundPackage.isEmpty() || rawForegroundPackage.equals(getPackageName()))
                && !activeForegroundPackage.isEmpty()
                && store.getLimitMinutes(activeForegroundPackage) > 0) {
            Log.d(TAG, "Keeping active limited package=" + activeForegroundPackage
                    + " because resolved package is empty/self");
            return activeForegroundPackage;
        }

        if (rawForegroundPackage.equals(getPackageName())) {
            Log.d(TAG, "Resolved foreground as self package, treating as idle");
            return "";
        }
        Log.d(TAG, "Resolved foreground fallback=" + rawForegroundPackage);
        return rawForegroundPackage;
    }

    private void updateOverlay(String packageName, int limitMinutes, int allowedMinutes, long usedMillis) {
        if (overlayWindowController == null) {
            return;
        }

        if (!overlayWindowController.canShow()) {
            updateNotification(getString(R.string.overlay_not_permitted));
            return;
        }

        if (limitMinutes <= 0) {
            showIdleOverlay();
            return;
        }

        long allowedMillis = allowedMinutes * 60_000L;
        long remainingMillis = Math.max(0L, allowedMillis - usedMillis);
        long remainingMinutes = remainingMillis / 60000L;
        long remainingSeconds = (remainingMillis / 1000L) % 60L;
        String appLabel = UsageHelper.getApplicationLabel(this, packageName);

        overlayWindowController.showStatus(
                getString(R.string.overlay_remaining_title, appLabel),
                getString(
                        R.string.overlay_remaining_subtitle,
                        getString(R.string.overlay_time_format, remainingMinutes, remainingSeconds)
                )
        );
    }

    private void showIdleOverlay() {
        if (overlayWindowController == null || !overlayWindowController.canShow()) {
            return;
        }
        overlayWindowController.showStatus(
                getString(R.string.overlay_idle_title),
                getString(R.string.overlay_idle_subtitle)
        );
    }

    private void showBlockedOverlay(String lockedPackage) {
        if (overlayWindowController == null || !overlayWindowController.canShow()) {
            return;
        }
        overlayWindowController.showStatus(
                getString(R.string.overlay_blocked_title, UsageHelper.getApplicationLabel(this, lockedPackage)),
                getString(R.string.overlay_blocked_subtitle)
        );
    }

    private void launchMainActivity() {
        Intent launchIntent = new Intent(this, MainActivity.class);
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try {
            startActivity(launchIntent);
        } catch (Exception ignored) {
            // Some ROMs block boot-time activity launches; monitor service still stays active.
        }
    }

    private Notification buildNotification(String contentText) {
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder builder = new Notification.Builder(this, CHANNEL_ID);

        return builder
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(getString(R.string.monitor_notification_title))
                .setContentText(contentText)
                .setOngoing(true)
                .setContentIntent(pendingIntent)
                .build();
    }

    private void updateNotification(String contentText) {
        NotificationManager notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (notificationManager != null) {
            notificationManager.notify(NOTIFICATION_ID, buildNotification(contentText));
        }
    }

    private void createChannel() {
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                getString(R.string.monitor_channel_name),
                NotificationManager.IMPORTANCE_LOW
        );
        channel.setDescription(getString(R.string.monitor_channel_description));

        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        if (notificationManager != null) {
            notificationManager.createNotificationChannel(channel);
        }
    }
}
