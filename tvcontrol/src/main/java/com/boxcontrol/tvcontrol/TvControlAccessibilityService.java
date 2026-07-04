package com.boxcontrol.tvcontrol;

import android.accessibilityservice.AccessibilityService;
import android.text.TextUtils;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;

public class TvControlAccessibilityService extends AccessibilityService {
    private static final String TAG = "BoxControl";
    private static TvControlAccessibilityService instance;
    private static String lastForegroundPackage = "";
    private static long lastForegroundEventTime = 0L;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        Log.d(TAG, "Accessibility service connected");
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) {
            return;
        }
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && event.getEventType() != AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            return;
        }

        CharSequence packageName = event.getPackageName();
        if (TextUtils.isEmpty(packageName)) {
            return;
        }

        lastForegroundPackage = packageName.toString();
        lastForegroundEventTime = System.currentTimeMillis();
        Log.d(TAG, "Accessibility foreground=" + lastForegroundPackage
                + ", eventType=" + event.getEventType());
    }

    @Override
    public void onInterrupt() {
        // No-op.
    }

    @Override
    public void onDestroy() {
        if (instance == this) {
            instance = null;
        }
        Log.d(TAG, "Accessibility service destroyed");
        super.onDestroy();
    }

    public static boolean goHome() {
        return instance != null && instance.performGlobalAction(GLOBAL_ACTION_HOME);
    }

    public static boolean isEnabled() {
        return instance != null;
    }

    public static String getLastForegroundPackage() {
        return lastForegroundPackage == null ? "" : lastForegroundPackage;
    }

    public static long getLastForegroundEventTime() {
        return lastForegroundEventTime;
    }
}
