package com.samarid.shotmark;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.ImageView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;

public class ShotButtonService extends AccessibilityService {

    private WindowManager wm;
    private ImageView button;
    private WindowManager.LayoutParams lp;
    private boolean busy = false;

    @Override
    protected void onServiceConnected() {
        if (button != null) return;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        float d = getResources().getDisplayMetrics().density;
        int size = (int) (52 * d);
        int pad = (int) (13 * d);

        button = new ImageView(this);
        button.setImageResource(android.R.drawable.ic_menu_camera);
        button.setColorFilter(Color.WHITE);
        button.setPadding(pad, pad, pad, pad);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(0xCCFF3B30);
        button.setBackground(bg);

        lp = new WindowManager.LayoutParams(size, size,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = 0;
        lp.y = (int) (220 * d);

        button.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int startX, startY;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX();
                        downY = e.getRawY();
                        startX = lp.x;
                        startY = lp.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - downX;
                        float dy = e.getRawY() - downY;
                        if (Math.abs(dx) > 15 || Math.abs(dy) > 15) moved = true;
                        if (moved) {
                            lp.x = startX + (int) dx;
                            lp.y = startY + (int) dy;
                            wm.updateViewLayout(button, lp);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) capture();
                        return true;
                }
                return false;
            }
        });

        wm.addView(button, lp);
    }

    private void capture() {
        if (Build.VERSION.SDK_INT < 30) {
            toast("The button needs Android 11 or newer");
            return;
        }
        if (busy) return;
        busy = true;
        button.setVisibility(View.INVISIBLE); // keep the button out of the picture
        button.postDelayed(this::takeShot, 250);
    }

    private void takeShot() {
        takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
            @Override
            public void onSuccess(ScreenshotResult result) {
                try {
                    Bitmap hw = Bitmap.wrapHardwareBuffer(result.getHardwareBuffer(), result.getColorSpace());
                    Bitmap bmp = hw.copy(Bitmap.Config.ARGB_8888, false);
                    result.getHardwareBuffer().close();

                    File f = new File(getCacheDir(), "pending.png");
                    try (FileOutputStream out = new FileOutputStream(f)) {
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
                    }

                    Intent i = new Intent(ShotButtonService.this, MainActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    i.putExtra("shot", f.getAbsolutePath());
                    startActivity(i);
                } catch (Exception e) {
                    toast("Screenshot failed");
                }
                restore();
            }

            @Override
            public void onFailure(int errorCode) {
                toast("Screenshot failed (" + errorCode + ")");
                restore();
            }
        });
    }

    private void restore() {
        busy = false;
        if (button != null) button.setVisibility(View.VISIBLE);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }

    @Override
    public void onDestroy() {
        if (button != null) {
            wm.removeView(button);
            button = null;
        }
        super.onDestroy();
    }
}