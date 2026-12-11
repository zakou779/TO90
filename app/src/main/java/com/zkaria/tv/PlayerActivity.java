package com.zkaria.tv;

import android.app.PictureInPictureParams;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.util.Rational;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.AspectRatioFrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;
import java.util.HashMap;
import java.util.Map;

public class PlayerActivity extends AppCompatActivity {
    private ExoPlayer player;
    private DefaultTrackSelector trackSelector;
    private DefaultHttpDataSource.Factory httpFactory;
    private PlayerView playerView;
    private FrameLayout videoFrame;
    private LinearLayout root, topBar, infoPanel, serverPanel, actionBar;
    private LinearLayout serversBox;
    private TextView status, title;
    private JSONArray servers;
    private String channelName = "Live TV";
    private boolean fullScreen = false;
    private boolean inPip = false;
    private int selectedServer = -1;
    private boolean autoFailover = false;
    private final java.util.ArrayList<String> failedServerNames = new java.util.ArrayList<>();

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        channelName = getIntent().getStringExtra("channel_name");
        if (channelName == null || channelName.trim().isEmpty()) channelName = "Live TV";
        try {
            servers = new JSONArray(getIntent().getStringExtra("servers"));
        } catch (Exception e) {
            servers = new JSONArray();
        }
        autoFailover = getIntent().getBooleanExtra("auto_failover", false);
        try {
            JSONArray initialFailed = new JSONArray(getIntent().getStringExtra("failed_servers"));
            for (int i=0;i<initialFailed.length();i++) failedServerNames.add(initialFailed.optString(i));
        } catch (Exception ignored) {}

        buildPlayerLayout();
        createPlayer();
        buildServerButtons();
        if (servers.length() > 0) playServer(0);
        else status.setText("لا توجد سيرفرات متاحة لهذه القناة.");
    }

    private TextView makeText(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        return t;
    }

    private Button makeButton(String label, int color) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setMinHeight(dp(42));
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setBackgroundTintList(ColorStateList.valueOf(color));
        return b;
    }

    private void buildPlayerLayout() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF090914);

        topBar = new LinearLayout(this);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(14), dp(8), dp(10), dp(8));

        Button back = makeButton("‹ رجوع", 0xFF292044);
        topBar.addView(back);
        back.setOnClickListener(v -> finish());

        title = makeText(channelName, 17, Color.WHITE, true);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setPadding(dp(12), 0, dp(8), 0);
        topBar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        Button settings = makeButton("⚙", 0xFF292044);
        topBar.addView(settings);
        settings.setOnClickListener(v -> showPlayerOptions());

        root.addView(topBar, new LinearLayout.LayoutParams(-1, -2));

        videoFrame = new FrameLayout(this);
        videoFrame.setBackgroundColor(Color.BLACK);

        playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);
        playerView.setKeepScreenOn(true);
        int savedResizeMode = getSharedPreferences("zkaria_settings", MODE_PRIVATE)
                .getInt("resize_mode", androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT);
        if (savedResizeMode < androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT ||
                savedResizeMode > androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM) {
            savedResizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT;
        }
        playerView.setResizeMode(savedResizeMode);
        FrameLayout.LayoutParams videoParams = new FrameLayout.LayoutParams(-1, -1);
        videoFrame.addView(playerView, videoParams);

        // Small, unobtrusive Zkaria TV watermark inside the video.
        TextView watermark = makeText("◈  ZKARIA TV", 11, Color.WHITE, true);
        watermark.setPadding(dp(9), dp(5), dp(9), dp(5));
        watermark.setBackgroundTintList(null);
        android.graphics.drawable.GradientDrawable markBg = new android.graphics.drawable.GradientDrawable();
        markBg.setColor(0x990A0715);
        markBg.setCornerRadius(dp(8));
        markBg.setStroke(dp(1), 0x887D43D6);
        watermark.setBackground(markBg);
        FrameLayout.LayoutParams markParams = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        markParams.setMargins(dp(8), dp(8), dp(12), dp(12));
        videoFrame.addView(watermark, markParams);

        Button full = makeButton("⛶", 0xCC6421C8);
        full.setTextSize(20);
        FrameLayout.LayoutParams fullParams = new FrameLayout.LayoutParams(dp(48), dp(44), Gravity.TOP | Gravity.END);
        fullParams.setMargins(0, dp(10), dp(10), 0);
        videoFrame.addView(full, fullParams);
        full.setOnClickListener(v -> toggleFullScreen());

        Button pip = makeButton("▣", 0xCC292044);
        pip.setTextSize(18);
        FrameLayout.LayoutParams pipParams = new FrameLayout.LayoutParams(dp(48), dp(44), Gravity.BOTTOM | Gravity.START);
        pipParams.setMargins(dp(10), 0, 0, dp(10));
        videoFrame.addView(pip, pipParams);
        pip.setOnClickListener(v -> enterPip());

        root.addView(videoFrame, new LinearLayout.LayoutParams(-1, dp(225)));

        infoPanel = new LinearLayout(this);
        infoPanel.setOrientation(LinearLayout.VERTICAL);
        infoPanel.setPadding(dp(15), dp(10), dp(15), dp(2));

        status = makeText("⏳ جاري تجهيز البث...", 13, 0xFFD0CBE0, false);
        infoPanel.addView(status);

        TextView brandLine = makeText("Zkaria TV  •  مشاهدة ممتعة أينما كنت", 11, 0xFF9B8DBB, false);
        brandLine.setPadding(0, dp(5), 0, 0);
        infoPanel.addView(brandLine);
        root.addView(infoPanel, new LinearLayout.LayoutParams(-1, -2));

        serverPanel = new LinearLayout(this);
        serverPanel.setOrientation(LinearLayout.VERTICAL);
        TextView serverLabel = makeText("سيرفرات البث", 15, Color.WHITE, true);
        serverLabel.setPadding(dp(15), dp(12), dp(15), dp(4));
        serverPanel.addView(serverLabel);

        android.widget.HorizontalScrollView hsv = new android.widget.HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        serversBox = new LinearLayout(this);
        serversBox.setPadding(dp(10), dp(3), dp(10), dp(12));
        hsv.addView(serversBox);
        serverPanel.addView(hsv);
        root.addView(serverPanel, new LinearLayout.LayoutParams(-1, -2));
        if (autoFailover) serverPanel.setVisibility(View.GONE);

        actionBar = new LinearLayout(this);
        actionBar.setGravity(Gravity.CENTER);
        actionBar.setPadding(dp(8), dp(4), dp(8), dp(12));

        Button previous = makeButton("⟲ إعادة", 0xFF292044);
        Button pipAgain = makeButton("▣ شاشة عائمة", 0xFF6421C8);
        Button fullAgain = makeButton("⛶ ملء الشاشة", 0xFF6421C8);
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(0, -2, 1);
        actionParams.setMargins(dp(3), 0, dp(3), 0);
        actionBar.addView(previous, actionParams);
        actionBar.addView(fullAgain, actionParams);
        actionBar.addView(pipAgain, actionParams);
        previous.setOnClickListener(v -> {
            if (selectedServer >= 0) playServer(selectedServer);
        });
        fullAgain.setOnClickListener(v -> toggleFullScreen());
        pipAgain.setOnClickListener(v -> enterPip());
        root.addView(actionBar, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);
    }

    private void createPlayer() {
        httpFactory = new DefaultHttpDataSource.Factory()
                .setUserAgent("ZkariaTV/3.0 (Android)")
                .setConnectTimeoutMs(20000)
                .setReadTimeoutMs(30000)
                .setAllowCrossProtocolRedirects(true);

        trackSelector = new DefaultTrackSelector(this);
        int quality=getSharedPreferences("zkaria_settings",0).getInt("quality",0);
        if(quality==1)trackSelector.setParameters(trackSelector.buildUponParameters().setMaxVideoSize(854,480));
        else if(quality==2)trackSelector.setParameters(trackSelector.buildUponParameters().setMaxVideoSize(1280,720));
        else if(quality==3)trackSelector.setParameters(trackSelector.buildUponParameters().setMaxVideoSize(1920,1080));
        player = new ExoPlayer.Builder(this)
                .setTrackSelector(trackSelector)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(this).setDataSourceFactory(httpFactory))
                .build();
        player.setHandleAudioBecomingNoisy(true);
        int speedIndex = getSharedPreferences("zkaria_settings", MODE_PRIVATE).getInt("speed", 2);
        float[] speeds = {0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f};
        player.setPlaybackSpeed(speeds[Math.max(0, Math.min(speedIndex, speeds.length - 1))]);
        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (status == null) return;
                if (playbackState == Player.STATE_BUFFERING) status.setText("⏳ جاري تحميل البث...");
                else if (playbackState == Player.STATE_READY) status.setText("● البث يعمل الآن عبر "+currentServerName());
                else if (playbackState == Player.STATE_ENDED) status.setText("انتهى البث.");
                else if (playbackState == Player.STATE_IDLE && !autoFailover) status.setText("المشغل جاهز.");
            }

            @Override
            public void onPlayerError(PlaybackException error) {
                if (status == null) return;
                if (autoFailover) {
                    String failed=currentServerName();
                    if(!failed.isEmpty()&&!failedServerNames.contains(failed))failedServerNames.add(failed);
                    int next=selectedServer+1;
                    if(next<servers.length()){
                        status.setText("تعذر تشغيل "+failed+"؛ تجربة السيرفر التالي تلقائياً...");
                        playerView.postDelayed(()->playServer(next),350);
                    }else{
                        StringBuilder report=new StringBuilder("لم يعمل أي سيرفر داخل المشغل.\nالسيرفرات التي تحتاج تحديثاً:\n");
                        for(String name:failedServerNames)report.append("• ").append(name).append("\n");
                        status.setText(report.toString());
                        new android.app.AlertDialog.Builder(PlayerActivity.this)
                                .setTitle("تقرير السيرفرات غير العاملة")
                                .setMessage(report.toString())
                                .setPositiveButton("حسناً",null).show();
                    }
                } else status.setText("تعذر تشغيل السيرفر: " + error.getErrorCodeName() + " — جرّب سيرفراً آخر.");
            }
        });
        playerView.setPlayer(player);
    }

    private String currentServerName(){
        JSONObject current=servers!=null?servers.optJSONObject(selectedServer):null;
        return current==null?"":current.optString("serverName","سيرفر");
    }

    private void buildServerButtons() {
        for (int i = 0; i < servers.length(); i++) {
            JSONObject server = servers.optJSONObject(i);
            if (server == null) continue;
            final int index = i;
            Button button = makeButton(server.optString("serverName", "سيرفر " + (i + 1)), 0xFF6421C8);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, -2);
            bp.setMargins(dp(4), 0, dp(4), 0);
            serversBox.addView(button, bp);
            button.setOnClickListener(v -> playServer(index));
        }
    }

    private void playServer(int index) {
        JSONObject server = servers.optJSONObject(index);
        if (server == null || player == null) return;
        selectedServer = index;
        String url = server.optString("proxyUrl", "");
        if (url.isEmpty() || "null".equals(url)) url = server.optString("url", "");
        url = url.trim();
        if (!(url.startsWith("https://") || url.startsWith("http://"))) {
            status.setText("رابط السيرفر غير صالح.");
            return;
        }
        try {
            Map<String,String> requestHeaders = new HashMap<>();
            JSONObject headers = server.optJSONObject("headers");
            if (headers != null) {
                java.util.Iterator<String> keys = headers.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    String value = headers.optString(key, "");
                    if (!value.isEmpty()) requestHeaders.put(key, value);
                }
            }
            httpFactory.setDefaultRequestProperties(requestHeaders);
            status.setText("⏳ جاري الاتصال بـ " + server.optString("serverName", "السيرفر"));
            MediaItem.Builder item = new MediaItem.Builder().setUri(url);
            String lower = url.toLowerCase(Locale.ROOT);
            if (lower.contains(".m3u8") || lower.contains("m3u8")) item.setMimeType(MimeTypes.APPLICATION_M3U8);
            else if (lower.contains(".mpd")) item.setMimeType(MimeTypes.APPLICATION_MPD);
            player.stop();
            player.clearMediaItems();
            player.setMediaItem(item.build());
            player.prepare();
            boolean autoplay=getSharedPreferences("zkaria_settings",0).getBoolean("autoplay",true);
            if(autoplay)player.play();
            else status.setText("تم تجهيز الفيديو. اضغط تشغيل للبدء.");
            selectedServer = index;
        } catch (Exception e) {
            status.setText("خطأ في تجهيز البث: " + e.getMessage());
        }
    }

    /** Opens the playback-speed selector and stores the selected value. */
    private void chooseSpeed() {
        if (player == null) {
            Toast.makeText(this, "المشغل غير جاهز حالياً.", Toast.LENGTH_SHORT).show();
            return;
        }

        final float[] speeds = {0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f};
        final String[] labels = {"0.5x", "0.75x", "1.0x (عادي)", "1.25x", "1.5x", "2.0x"};
        int currentIndex = 2;
        float currentSpeed = player.getPlaybackParameters().speed;
        for (int i = 0; i < speeds.length; i++) {
            if (Math.abs(speeds[i] - currentSpeed) < 0.01f) {
                currentIndex = i;
                break;
            }
        }

        new android.app.AlertDialog.Builder(this)
                .setTitle("سرعة التشغيل")
                .setSingleChoiceItems(labels, currentIndex, (dialog, which) -> {
                    if (which >= 0 && which < speeds.length && player != null) {
                        player.setPlaybackSpeed(speeds[which]);
                        getSharedPreferences("zkaria_settings", MODE_PRIVATE)
                                .edit().putInt("speed", which).apply();
                        Toast.makeText(this, "سرعة التشغيل: " + labels[which], Toast.LENGTH_SHORT).show();
                    }
                    dialog.dismiss();
                })
                .setNegativeButton("إغلاق", null)
                .show();
    }

    /** Changes the video aspect ratio mode: Fit, Fill (stretch), or Zoom (crop). */
    private void chooseResizeMode() {
        if (playerView == null) {
            Toast.makeText(this, "واجهة الفيديو غير جاهزة.", Toast.LENGTH_SHORT).show();
            return;
        }

        final int[] modes = {
                AspectRatioFrameLayout.RESIZE_MODE_FIT,
                AspectRatioFrameLayout.RESIZE_MODE_FILL,
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        };
        final String[] labels = {"Fit — احتواء كامل", "Fill — ملء الشاشة", "Zoom — تكبير وقص"};
        int currentMode = getSharedPreferences("zkaria_settings", MODE_PRIVATE)
                .getInt("resize_mode", AspectRatioFrameLayout.RESIZE_MODE_FIT);
        int selected = 0;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i] == currentMode) {
                selected = i;
                break;
            }
        }

        new android.app.AlertDialog.Builder(this)
                .setTitle("ملاءمة الصورة")
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    if (which >= 0 && which < modes.length && playerView != null) {
                        playerView.setResizeMode(modes[which]);
                        getSharedPreferences("zkaria_settings", MODE_PRIVATE)
                                .edit().putInt("resize_mode", modes[which]).apply();
                    }
                    dialog.dismiss();
                })
                .setNegativeButton("إغلاق", null)
                .show();
    }

    private void toggleFullScreen() {
        fullScreen = !fullScreen;
        if (fullScreen) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN |
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            topBar.setVisibility(View.GONE);
            infoPanel.setVisibility(View.GONE);
            serverPanel.setVisibility(View.GONE);
            actionBar.setVisibility(View.GONE);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) videoFrame.getLayoutParams();
            lp.height = 0;
            lp.weight = 1;
            videoFrame.setLayoutParams(lp);
            Toast.makeText(this, "وضع التلفاز — اضغط ⛶ للخروج", Toast.LENGTH_SHORT).show();
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
            topBar.setVisibility(View.VISIBLE);
            infoPanel.setVisibility(View.VISIBLE);
            serverPanel.setVisibility(autoFailover ? View.GONE : View.VISIBLE);
            actionBar.setVisibility(View.VISIBLE);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) videoFrame.getLayoutParams();
            lp.height = dp(225);
            lp.weight = 0;
            videoFrame.setLayoutParams(lp);
        }
    }

    private void enterPip() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            Toast.makeText(this, "الشاشة العائمة تحتاج Android 8 أو أحدث.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            if (player != null && player.isPlaying()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    PictureInPictureParams params = new PictureInPictureParams.Builder()
                            .setAspectRatio(new Rational(16, 9))
                            .build();
                    enterPictureInPictureMode(params);
                }
            } else {
                Toast.makeText(this, "شغّل القناة أولاً لاستخدام الشاشة العائمة.", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "تعذر تشغيل الشاشة العائمة على هذا الجهاز.", Toast.LENGTH_SHORT).show();
        }
    }

    private void showPlayerOptions() {
        String[] options = {"وضع التلفاز — شاشة كاملة", "شاشة عائمة فوق التطبيقات", "سرعة التشغيل", "ملاءمة الصورة: Fit / Fill / Zoom", "إعادة تشغيل القناة"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("إعدادات المشغل")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) toggleFullScreen();
                    else if (which == 1) enterPip();
                    else if (which == 2) chooseSpeed();
                    else if (which == 3) chooseResizeMode();
                    else if (which == 4 && selectedServer >= 0) playServer(selectedServer);
                }).setNegativeButton("إغلاق", null).show();
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, android.content.res.Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        inPip = isInPictureInPictureMode;
        if (root != null) {
            topBar.setVisibility(inPip ? View.GONE : (fullScreen ? View.GONE : View.VISIBLE));
            infoPanel.setVisibility(inPip || fullScreen ? View.GONE : View.VISIBLE);
            serverPanel.setVisibility(inPip || fullScreen || autoFailover ? View.GONE : View.VISIBLE);
            actionBar.setVisibility(inPip || fullScreen ? View.GONE : View.VISIBLE);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null && !inPip) player.pause();
    }

    @Override
    protected void onDestroy() {
        if (player != null) {
            playerView.setPlayer(null);
            player.release();
            player = null;
        }
        super.onDestroy();
    }
}
