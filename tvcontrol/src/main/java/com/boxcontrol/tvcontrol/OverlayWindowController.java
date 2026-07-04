package com.boxcontrol.tvcontrol;

import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

public class OverlayWindowController {
    private final Context context;
    private final WindowManager windowManager;
    private View overlayView;
    private TextView titleText;
    private TextView subtitleText;
    private boolean attached;

    public OverlayWindowController(Context context) {
        this.context = context.getApplicationContext();
        this.windowManager = (WindowManager) this.context.getSystemService(Context.WINDOW_SERVICE);
    }

    public boolean canShow() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context);
    }

    public void showStatus(String title, String subtitle) {
        if (!canShow() || windowManager == null) {
            hide();
            return;
        }

        ensureView();
        titleText.setText(title);
        subtitleText.setText(subtitle);

        if (!attached) {
            windowManager.addView(overlayView, buildLayoutParams());
            attached = true;
        }
    }

    public void hide() {
        if (attached && overlayView != null && windowManager != null) {
            windowManager.removeView(overlayView);
        }
        attached = false;
    }

    private void ensureView() {
        if (overlayView != null) {
            return;
        }
        overlayView = LayoutInflater.from(context).inflate(R.layout.overlay_remaining_time, null);
        titleText = overlayView.findViewById(R.id.overlayTitleText);
        subtitleText = overlayView.findViewById(R.id.overlaySubtitleText);
    }

    private WindowManager.LayoutParams buildLayoutParams() {
        int overlayType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.END;
        params.x = 24;
        params.y = 120;
        return params;
    }
}
