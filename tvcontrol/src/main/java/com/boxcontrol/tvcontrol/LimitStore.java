package com.boxcontrol.tvcontrol;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Map;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class LimitStore {
    private static final String PREFS = "tv_control_prefs";
    private static final String KEY_PIN = "admin_pin";
    private static final String KEY_MONITOR_ENABLED = "monitor_enabled";
    private static final String KEY_LAST_BLOCKED = "last_blocked_package";
    private static final String KEY_AUTO_START_ON_BOOT = "auto_start_on_boot";
    private static final String KEY_LAUNCH_APP_ON_BOOT = "launch_app_on_boot";
    private static final String KEY_LOCKED_PACKAGE = "locked_package";
    private static final String KEY_LAST_UNLOCK_MINUTES = "last_unlock_minutes";

    private final SharedPreferences prefs;

    public LimitStore(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public int getLimitMinutes(String packageName) {
        return prefs.getInt("limit_" + packageName, 0);
    }

    public void setLimitMinutes(String packageName, int minutes) {
        prefs.edit().putInt("limit_" + packageName, Math.max(0, minutes)).apply();
    }

    public int getExtraMinutesToday(String packageName) {
        return prefs.getInt("bonus_" + todayKey() + "_" + packageName, 0);
    }

    public void addExtraMinutesToday(String packageName, int extraMinutes) {
        String key = "bonus_" + todayKey() + "_" + packageName;
        int current = prefs.getInt(key, 0);
        prefs.edit().putInt(key, current + Math.max(0, extraMinutes)).apply();
    }

    public void setExtraMinutesToday(String packageName, int extraMinutes) {
        String key = "bonus_" + todayKey() + "_" + packageName;
        prefs.edit().putInt(key, Math.max(0, extraMinutes)).apply();
    }

    public String getAdminPin() {
        return prefs.getString(KEY_PIN, "1234");
    }

    public void setAdminPin(String pin) {
        prefs.edit().putString(KEY_PIN, pin).apply();
    }

    public boolean isMonitorEnabled() {
        return prefs.getBoolean(KEY_MONITOR_ENABLED, true);
    }

    public void setMonitorEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MONITOR_ENABLED, enabled).apply();
    }

    public boolean isAutoStartOnBootEnabled() {
        return prefs.getBoolean(KEY_AUTO_START_ON_BOOT, true);
    }

    public void setAutoStartOnBootEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_AUTO_START_ON_BOOT, enabled).apply();
    }

    public boolean isLaunchAppOnBootEnabled() {
        return prefs.getBoolean(KEY_LAUNCH_APP_ON_BOOT, true);
    }

    public void setLaunchAppOnBootEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_LAUNCH_APP_ON_BOOT, enabled).apply();
    }

    public String getLastBlockedPackage() {
        return prefs.getString(KEY_LAST_BLOCKED, "");
    }

    public void setLastBlockedPackage(String packageName) {
        prefs.edit().putString(KEY_LAST_BLOCKED, packageName).apply();
    }

    public String getLockedPackage() {
        return prefs.getString(KEY_LOCKED_PACKAGE, "");
    }

    public void setLockedPackage(String packageName) {
        prefs.edit().putString(KEY_LOCKED_PACKAGE, packageName == null ? "" : packageName).apply();
    }

    public void clearLockedPackage() {
        prefs.edit().remove(KEY_LOCKED_PACKAGE).apply();
    }

    public int getLastUnlockMinutes() {
        return prefs.getInt(KEY_LAST_UNLOCK_MINUTES, 30);
    }

    public void setLastUnlockMinutes(int minutes) {
        prefs.edit().putInt(KEY_LAST_UNLOCK_MINUTES, Math.max(1, minutes)).apply();
    }

    public void clearAppControlState() {
        SharedPreferences.Editor editor = prefs.edit();
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            String key = entry.getKey();
            if (key.startsWith("limit_") || key.startsWith("bonus_")) {
                editor.remove(key);
            }
        }
        editor.remove(KEY_LAST_BLOCKED);
        editor.remove(KEY_LOCKED_PACKAGE);
        editor.apply();
    }

    private String todayKey() {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
    }
}
