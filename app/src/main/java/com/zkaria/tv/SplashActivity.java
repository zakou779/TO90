package com.zkaria.tv;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/** Branded launch screen for ZAKARIA TV. */
public final class SplashActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable openHome = () -> {
        if (isFinishing()) return;
        startActivity(new Intent(this, MainActivity.class));
        finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.rgb(5, 8, 18));
        ImageView art = new ImageView(this);
        art.setImageResource(R.drawable.zakaria_splash);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(art, new FrameLayout.LayoutParams(-1, -1));
        TextView credit = new TextView(this);
        credit.setText("تم تطوير هذا التطبيق من قبل جزيري\nمطور مستقل");
        credit.setTextColor(0xFFE8D7B1);
        credit.setTextSize(12);
        credit.setGravity(Gravity.CENTER);
        credit.setShadowLayer(8f, 0f, 2f, Color.BLACK);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        cp.bottomMargin = (int)(getResources().getDisplayMetrics().density * 28);
        frame.addView(credit, cp);
        setContentView(frame);
        handler.postDelayed(openHome, 1900L);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(openHome);
        super.onDestroy();
    }
}
