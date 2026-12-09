package com.zkaria.tv;

import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.*;
import android.content.res.ColorStateList;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.ui.PlayerView;
import org.json.JSONArray;
import org.json.JSONObject;

public class PlayerActivity extends AppCompatActivity {
    private ExoPlayer player;
    private PlayerView playerView;
    private LinearLayout serversBox;
    private JSONArray servers;
    private TextView status;
    private String channelName = "Live TV";
    private int selectedServer = -1;
    private boolean released = false;

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        channelName = getIntent().getStringExtra("channel_name");
        if (channelName == null || channelName.trim().isEmpty()) channelName = "Live TV";
        try { servers = new JSONArray(getIntent().getStringExtra("servers")); }
        catch (Exception e) { servers = new JSONArray(); }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF090914);

        TextView title = new TextView(this);
        title.setText("‹   " + channelName);
        title.setTextColor(Color.WHITE);
        title.setTextSize(19);
        title.setPadding(dp(16), dp(14), dp(16), dp(14));
        title.setOnClickListener(v -> finish());
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);
        playerView.setKeepScreenOn(true);
        root.addView(playerView, new LinearLayout.LayoutParams(-1, 0, 1));

        status = new TextView(this);
        status.setText("⏳ جاري تجهيز البث...");
        status.setTextColor(0xFFD0CBE0);
        status.setPadding(dp(16), dp(12), dp(16), dp(8));
        root.addView(status);

        TextView label = new TextView(this);
        label.setText("اختر سيرفر البث");
        label.setTextColor(Color.WHITE);
        label.setTextSize(16);
        label.setPadding(dp(16), dp(8), dp(16), dp(8));
        root.addView(label);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        serversBox = new LinearLayout(this);
        serversBox.setPadding(dp(12), dp(5), dp(12), dp(14));
        hsv.addView(serversBox);
        root.addView(hsv);

        TextView footer = new TextView(this);
        footer.setText("Zkaria TV  •  تطوير زكريا");
        footer.setTextColor(0xFF77738E);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(10), 0, dp(15));
        root.addView(footer);
        setContentView(root);

        createPlayer();
        for (int i = 0; i < servers.length(); i++) {
            JSONObject server = servers.optJSONObject(i);
            if (server == null) continue;
            final int index = i;
            Button button = new Button(this);
            button.setText(server.optString("serverName", "سيرفر " + (i + 1)));
            button.setTextColor(Color.WHITE);
            button.setAllCaps(false);
            button.setBackgroundTintList(ColorStateList.valueOf(0xFF6421C8));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, -2);
            bp.setMargins(dp(4), 0, dp(4), 0);
            serversBox.addView(button, bp);
            button.setOnClickListener(v -> playServer(index));
        }
        if (servers.length() > 0) playServer(0);
        else status.setText("لا توجد سيرفرات متاحة لهذه القناة.");
    }

    private void createPlayer() {
        DefaultHttpDataSource.Factory httpFactory = new DefaultHttpDataSource.Factory()
                .setUserAgent("ZkariaTV/1.0 (Android)")
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(20000)
                .setAllowCrossProtocolRedirects(true);
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(this).setDataSourceFactory(httpFactory))
                .build();
        player.setHandleAudioBecomingNoisy(true);
        player.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_BUFFERING) status.setText("⏳ جاري تحميل البث...");
                else if (playbackState == Player.STATE_READY) status.setText("● البث يعمل الآن");
                else if (playbackState == Player.STATE_ENDED) status.setText("انتهى البث.");
            }
            @Override public void onPlayerError(PlaybackException error) {
                String message = error.getErrorCodeName();
                status.setText("تعذر تشغيل هذا السيرفر: " + message + " — جرّب سيرفراً آخر.");
            }
        });
        playerView.setPlayer(player);
    }

    private void playServer(int index) {
        JSONObject server = servers.optJSONObject(index);
        if (server == null || player == null) return;
        String url = server.optString("proxyUrl", "");
        if (url.isEmpty() || "null".equals(url)) url = server.optString("url", "");
        url = url.trim();
        if (!(url.startsWith("https://") || url.startsWith("http://"))) {
            status.setText("رابط السيرفر غير صالح.");
            return;
        }
        try {
            status.setText("⏳ جاري الاتصال بـ " + server.optString("serverName", "السيرفر"));
            MediaItem.Builder item = new MediaItem.Builder().setUri(url);
            String lower = url.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains(".m3u8") || lower.contains("m3u8")) item.setMimeType(MimeTypes.APPLICATION_M3U8);
            player.stop();
            player.clearMediaItems();
            player.setMediaItem(item.build());
            player.prepare();
            player.play();
            selectedServer = index;
        } catch (Exception e) {
            status.setText("خطأ في تجهيز البث: " + e.getMessage());
        }
    }

    @Override protected void onStop() {
        super.onStop();
        if (player != null) player.pause();
    }

    @Override protected void onDestroy() {
        if (player != null) {
            playerView.setPlayer(null);
            player.release();
            player = null;
        }
        released = true;
        super.onDestroy();
    }
}
