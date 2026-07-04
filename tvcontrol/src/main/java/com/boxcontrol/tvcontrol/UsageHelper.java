package com.boxcontrol.tvcontrol;

import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Process;
import android.provider.Settings;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class UsageHelper {
    private UsageHelper() {
    }

    public static boolean hasUsageAccess(Context context) {
        AppOpsManager appOps = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        if (appOps == null) {
            return false;
        }
        int mode;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            mode = appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.getPackageName()
            );
        } else {
            mode = appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.getPackageName()
            );
        }
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    public static Intent usageAccessIntent() {
        return new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
    }

    public static List<AppEntry> getLaunchableApps(Context context) {
        PackageManager packageManager = context.getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolveInfos = packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL);
        Set<String> seenPackages = new HashSet<>();
        List<AppEntry> apps = new ArrayList<>();

        for (ResolveInfo resolveInfo : resolveInfos) {
            String packageName = resolveInfo.activityInfo.packageName;
            if (context.getPackageName().equals(packageName) || seenPackages.contains(packageName)) {
                continue;
            }
            seenPackages.add(packageName);
            CharSequence label = resolveInfo.loadLabel(packageManager);
            apps.add(new AppEntry(label == null ? packageName : label.toString(), packageName));
        }

        Collections.sort(apps, Comparator.comparing(entry -> entry.label.toLowerCase(Locale.ROOT)));
        return apps;
    }

    public static String getApplicationLabel(Context context, String packageName) {
        PackageManager packageManager = context.getPackageManager();
        try {
            CharSequence label = packageManager.getApplicationLabel(
                    packageManager.getApplicationInfo(packageName, PackageManager.MATCH_ALL)
            );
            return label == null ? packageName : label.toString();
        } catch (PackageManager.NameNotFoundException exception) {
            return packageName;
        }
    }

    public static Intent getLaunchIntent(Context context, String packageName) {
        PackageManager packageManager = context.getPackageManager();
        Intent leanbackIntent = packageManager.getLeanbackLaunchIntentForPackage(packageName);
        if (leanbackIntent != null) {
            return leanbackIntent;
        }
        return packageManager.getLaunchIntentForPackage(packageName);
    }

    public static long getTodayUsageMinutes(Context context, String packageName) {
        return getTodayUsageMillis(context, packageName) / 60000L;
    }

    public static long getTodayUsageMillis(Context context, String packageName) {
        UsageStatsManager usageStatsManager = context.getSystemService(UsageStatsManager.class);
        if (usageStatsManager == null) {
            return 0L;
        }

        long start = startOfDayMillis();
        long end = System.currentTimeMillis();
        List<UsageStats> stats = usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end);
        if (stats == null) {
            return 0L;
        }

        for (UsageStats usageStats : stats) {
            if (packageName.equals(usageStats.getPackageName())) {
                return usageStats.getTotalTimeInForeground();
            }
        }
        return 0L;
    }

    public static String getForegroundPackage(Context context) {
        String accessibilityPackage = TvControlAccessibilityService.getLastForegroundPackage();
        long accessibilityEventAgeMs = System.currentTimeMillis() - TvControlAccessibilityService.getLastForegroundEventTime();
        if (!TextUtils.isEmpty(accessibilityPackage) && !context.getPackageName().equals(accessibilityPackage)) {
            return accessibilityPackage;
        }
        if (!TextUtils.isEmpty(accessibilityPackage)
                && context.getPackageName().equals(accessibilityPackage)
                && accessibilityEventAgeMs <= 3_000L) {
            return accessibilityPackage;
        }

        String runningTaskPackage = getRunningTaskPackage(context);
        if (!runningTaskPackage.isEmpty()) {
            return runningTaskPackage;
        }

        UsageStatsManager usageStatsManager = context.getSystemService(UsageStatsManager.class);
        if (usageStatsManager == null) {
            return "";
        }

        long end = System.currentTimeMillis();
        long start = end - 60_000L;
        UsageEvents events = usageStatsManager.queryEvents(start, end);
        UsageEvents.Event event = new UsageEvents.Event();
        String lastPackage = "";

        while (events.hasNextEvent()) {
            events.getNextEvent(event);
            if (event.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED
                    || event.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                lastPackage = event.getPackageName();
            }
        }

        if (!lastPackage.isEmpty()) {
            return lastPackage;
        }

        // Fallback for boxes that stop emitting fresh foreground events after the app
        // remains in front for a while.
        List<UsageStats> recentStats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                end - 5 * 60_000L,
                end
        );
        if (recentStats == null || recentStats.isEmpty()) {
            return "";
        }

        UsageStats mostRecent = null;
        for (UsageStats usageStats : recentStats) {
            if (mostRecent == null || usageStats.getLastTimeUsed() > mostRecent.getLastTimeUsed()) {
                mostRecent = usageStats;
            }
        }

        if (mostRecent == null) {
            return "";
        }
        if (end - mostRecent.getLastTimeUsed() > 15_000L) {
            return "";
        }
        return mostRecent.getPackageName() == null ? "" : mostRecent.getPackageName();
    }

    private static String getRunningTaskPackage(Context context) {
        ActivityManager activityManager = context.getSystemService(ActivityManager.class);
        if (activityManager == null) {
            return "";
        }

        try {
            List<ActivityManager.RunningTaskInfo> tasks = activityManager.getRunningTasks(3);
            if (tasks == null) {
                return "";
            }
            for (ActivityManager.RunningTaskInfo task : tasks) {
                ComponentName topActivity = task.topActivity;
                if (topActivity == null) {
                    continue;
                }
                String packageName = topActivity.getPackageName();
                if (!TextUtils.isEmpty(packageName) && !context.getPackageName().equals(packageName)) {
                    return packageName;
                }
            }
        } catch (SecurityException ignored) {
            return "";
        }
        return "";
    }

    private static long startOfDayMillis() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }
}
