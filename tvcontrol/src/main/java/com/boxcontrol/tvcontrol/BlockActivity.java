package com.boxcontrol.tvcontrol;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;

public class BlockActivity extends Activity {
    public static final String EXTRA_PACKAGE_NAME = "package_name";
    private static boolean visible;

    private String packageName;

    public static boolean isVisible() {
        return visible;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                            | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            );
        }
        setContentView(R.layout.activity_block);

        packageName = getIntent().getStringExtra(EXTRA_PACKAGE_NAME);
        if (packageName == null) {
            packageName = "";
        }

        TextView packageText = findViewById(R.id.blockedPackageText);
        TextView usageText = findViewById(R.id.blockedUsageText);
        EditText pinInput = findViewById(R.id.pinInput);
        EditText unlockMinutesInput = findViewById(R.id.unlockMinutesInput);
        Button unlockOneHourButton = findViewById(R.id.unlockOneHourButton);
        Button unlockThreeHoursButton = findViewById(R.id.unlockThreeHoursButton);
        Button unlockTodayButton = findViewById(R.id.unlockTodayButton);
        Button unlockButton = findViewById(R.id.unlockButton);
        Button homeButton = findViewById(R.id.homeButton);

        LimitStore store = new LimitStore(this);
        long used = UsageHelper.getTodayUsageMinutes(this, packageName);
        int limit = store.getLimitMinutes(packageName);
        int bonus = store.getExtraMinutesToday(packageName);
        int lastUnlockMinutes = store.getLastUnlockMinutes();

        packageText.setText(getString(R.string.blocked_package_label, packageName));
        usageText.setText(getString(R.string.blocked_usage_label, used, limit + bonus));
        unlockMinutesInput.setText(String.valueOf(lastUnlockMinutes));
        unlockMinutesInput.setSelection(unlockMinutesInput.getText().length());

        unlockButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!validatePin(pinInput, store)) {
                    return;
                }

                String unlockMinutesRaw = unlockMinutesInput.getText().toString().trim();
                if (TextUtils.isEmpty(unlockMinutesRaw)) {
                    Toast.makeText(BlockActivity.this, R.string.unlock_minutes_required, Toast.LENGTH_SHORT).show();
                    return;
                }

                int unlockMinutes;
                try {
                    unlockMinutes = Integer.parseInt(unlockMinutesRaw);
                } catch (NumberFormatException exception) {
                    Toast.makeText(BlockActivity.this, R.string.unlock_minutes_invalid, Toast.LENGTH_SHORT).show();
                    return;
                }

                if (unlockMinutes <= 0) {
                    Toast.makeText(BlockActivity.this, R.string.unlock_minutes_invalid, Toast.LENGTH_SHORT).show();
                    return;
                }

                applyUnlockMinutes(store, limit, unlockMinutes, true);
            }
        });

        unlockOneHourButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!validatePin(pinInput, store)) {
                    return;
                }
                applyUnlockMinutes(store, limit, 60, false);
            }
        });

        unlockThreeHoursButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!validatePin(pinInput, store)) {
                    return;
                }
                applyUnlockMinutes(store, limit, 180, false);
            }
        });

        unlockTodayButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!validatePin(pinInput, store)) {
                    return;
                }
                applyUnlockUntilEndOfDay(store, limit);
            }
        });

        homeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!TvControlAccessibilityService.goHome()) {
                    Intent homeIntent = new Intent(Intent.ACTION_MAIN);
                    homeIntent.addCategory(Intent.CATEGORY_HOME);
                    homeIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(homeIntent);
                }
                finish();
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        visible = true;
    }

    @Override
    protected void onStop() {
        visible = false;
        super.onStop();
    }

    private void launchBlockedApp() {
        Intent launchIntent = UsageHelper.getLaunchIntent(this, packageName);
        if (launchIntent == null) {
            return;
        }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try {
            startActivity(launchIntent);
        } catch (Exception ignored) {
            // Some ROMs may block relaunch; in that case user remains in current screen.
        }
    }

    private boolean validatePin(EditText pinInput, LimitStore store) {
        String pin = pinInput.getText().toString().trim();
        if (TextUtils.isEmpty(pin) || !pin.equals(store.getAdminPin())) {
            Toast.makeText(this, R.string.pin_invalid, Toast.LENGTH_SHORT).show();
            return false;
        }
        return true;
    }

    private void applyUnlockMinutes(LimitStore store, int limit, int unlockMinutes, boolean rememberAsCustom) {
        long currentUsedMillis = UsageHelper.getTodayUsageMillis(this, packageName);
        int currentUsedMinutesRoundedUp = (int) Math.ceil(currentUsedMillis / 60000.0d);
        int requiredTotalAllowedMinutes = currentUsedMinutesRoundedUp + unlockMinutes;
        int recalculatedBonusMinutes = Math.max(0, requiredTotalAllowedMinutes - limit);

        store.setExtraMinutesToday(packageName, recalculatedBonusMinutes);
        if (rememberAsCustom) {
            store.setLastUnlockMinutes(unlockMinutes);
        }
        store.clearLockedPackage();
        launchBlockedApp();
        Toast.makeText(
                this,
                getString(R.string.extra_time_granted_custom, unlockMinutes),
                Toast.LENGTH_SHORT
        ).show();
        finish();
    }

    private void applyUnlockUntilEndOfDay(LimitStore store, int limit) {
        int unlockMinutes = minutesUntilEndOfDay();
        long currentUsedMillis = UsageHelper.getTodayUsageMillis(this, packageName);
        int currentUsedMinutesRoundedUp = (int) Math.ceil(currentUsedMillis / 60000.0d);
        int requiredTotalAllowedMinutes = currentUsedMinutesRoundedUp + unlockMinutes;
        int recalculatedBonusMinutes = Math.max(0, requiredTotalAllowedMinutes - limit);

        store.setExtraMinutesToday(packageName, recalculatedBonusMinutes);
        store.clearLockedPackage();
        launchBlockedApp();
        Toast.makeText(this, R.string.extra_time_granted_today, Toast.LENGTH_SHORT).show();
        finish();
    }

    private int minutesUntilEndOfDay() {
        Calendar now = Calendar.getInstance();
        Calendar endOfDay = (Calendar) now.clone();
        endOfDay.set(Calendar.HOUR_OF_DAY, 23);
        endOfDay.set(Calendar.MINUTE, 59);
        endOfDay.set(Calendar.SECOND, 59);
        endOfDay.set(Calendar.MILLISECOND, 999);
        long remainingMillis = Math.max(60_000L, endOfDay.getTimeInMillis() - now.getTimeInMillis());
        return (int) Math.ceil(remainingMillis / 60000.0d);
    }
}
