package com.zkaria.tv;

import android.app.PictureInPictureParams;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import android.widget.ImageView;
import java.net.HttpURLConnection;
import java.net.URL;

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
import java.util.HashSet;
import java.util.Set;
import android.os.Handler;
import android.os.Looper;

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
    private final Set<Integer> attemptedServers = new HashSet<>();
    private final Handler playbackHandler = new Handler(Looper.getMainLooper());
    private Runnable startupTimeout;
    private Runnable playbackConfirmation;
    private int attemptToken = 0;
    private String mediaTitle = "";
    private boolean autoplay = true;
    private boolean playbackConfirmed = false;
    private boolean failureHandled = false;
    private boolean liveChannel = false;
    private String posterUrl = "";
    private String mediaOverview = "";

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        if (getSharedPreferences("zkaria_settings",0).getBoolean("keep_screen_on",true)) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        channelName = getIntent().getStringExtra("channel_name");
        if (channelName == null || channelName.trim().isEmpty()) channelName = "Live TV";
        mediaTitle = getIntent().getStringExtra("media_title");
        if (mediaTitle == null || mediaTitle.trim().isEmpty()) mediaTitle = channelName;
        autoplay = getSharedPreferences("zkaria_settings",0).getBoolean("autoplay",true);
        liveChannel = "live".equals(getIntent().getStringExtra("playback_mode"));
        posterUrl = getIntent().getStringExtra("poster_url"); if (posterUrl == null) posterUrl = "";
        mediaOverview = getIntent().getStringExtra("media_overview"); if (mediaOverview == null) mediaOverview = "";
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
        else status.setText("لا توجد سيرفرات متاحة لهذا المحتوى.");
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

        Button back = makeButton("‹ رجوع", 0xFF29232B);
        topBar.addView(back);
        back.setOnClickListener(v -> finish());

        title = makeText(channelName, 17, Color.WHITE, true);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setPadding(dp(12), 0, dp(8), 0);
        topBar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        Button settings = makeButton("⚙", 0xFF29232B);
        topBar.addView(settings);
        settings.setOnClickListener(v -> showPlayerOptions());

        root.addView(topBar, new LinearLayout.LayoutParams(-1, -2));

        videoFrame = new FrameLayout(this);
        videoFrame.setBackgroundColor(Color.BLACK);

        playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setControllerAutoShow(true);
        playerView.setControllerShowTimeoutMs(3500);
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

        LinearLayout detailsRow = new LinearLayout(this);
        detailsRow.setGravity(Gravity.TOP);
        detailsRow.setPadding(0, dp(10), 0, dp(5));
        if (!liveChannel && !posterUrl.isEmpty()) {
            ImageView poster = new ImageView(this);
            poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
            android.graphics.drawable.GradientDrawable posterBg = new android.graphics.drawable.GradientDrawable();
            posterBg.setColor(0xFF242633); posterBg.setCornerRadius(dp(9)); poster.setBackground(posterBg);
            detailsRow.addView(poster, new LinearLayout.LayoutParams(dp(76), dp(106)));
            loadPoster(posterUrl, poster);
        }
        LinearLayout detailText = new LinearLayout(this);
        detailText.setOrientation(LinearLayout.VERTICAL);
        detailText.setPadding(dp(11), 0, dp(2), 0);
        detailText.addView(makeText(liveChannel ? "بث مباشر" : mediaTitle, 15, Color.WHITE, true));
        if (!mediaOverview.isEmpty()) {
            TextView synopsis = makeText(mediaOverview, 11, 0xFFD0CBE0, false);
            synopsis.setMaxLines(4);
            synopsis.setPadding(0, dp(5), 0, 0);
            detailText.addView(synopsis);
        }
        TextView credit = makeText("ZAKARIA TV  •  تم التطوير بواسطة جزيري", 10, 0xFFFFC46B, false);
        credit.setPadding(0, dp(7), 0, 0);
        detailText.addView(credit);
        detailsRow.addView(detailText, new LinearLayout.LayoutParams(0, -2, 1));
        infoPanel.addView(detailsRow);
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

        Button rewind = makeButton("−10 ث", 0xFF252B3A);
        Button playPause = makeButton("▶ تشغيل", 0xFF6255D9);
        Button forward = makeButton("+10 ث", 0xFF252B3A);
        Button pipAgain = makeButton("عائمة", 0xFF252B3A);
        Button external = makeButton("خارجي", 0xFF252B3A);
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(0, dp(46), 1);
        actionParams.setMargins(dp(2), 0, dp(2), 0);
        actionBar.addView(rewind, actionParams); actionBar.addView(playPause, actionParams);
        actionBar.addView(forward, actionParams); actionBar.addView(pipAgain, actionParams); actionBar.addView(external, actionParams);
        rewind.setOnClickListener(v -> { if(player!=null) player.seekTo(Math.max(0,player.getCurrentPosition()-10000)); });
        forward.setOnClickListener(v -> { if(player!=null) player.seekTo(Math.min(player.getDuration(),player.getCurrentPosition()+10000)); });
        playPause.setOnClickListener(v -> { if(player!=null){if(player.isPlaying())player.pause();else player.play();} });
        pipAgain.setOnClickListener(v -> enterPip());
        external.setOnClickListener(v -> openExternalPlayer());
        root.addView(actionBar, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);
    }

    private void createPlayer() {
        httpFactory = new DefaultHttpDataSource.Factory()
                .setUserAgent("Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36 ZAKARIA-TV")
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
            @Override public void onPlaybackStateChanged(int playbackState) {
                if (status == null) return;
                if (playbackState == Player.STATE_BUFFERING) {
                    status.setText("⏳ جاري تحميل الفيديو عبر " + currentServerName() + "...");
                    if (autoplay) scheduleStartupTimeout(attemptToken, 28000);
                } else if (playbackState == Player.STATE_READY) {
                    if (startupTimeout != null) playbackHandler.removeCallbacks(startupTimeout);
                    if (playbackConfirmed) status.setText("● يعمل الآن بنجاح عبر " + currentServerName());
                    else {
                        status.setText("⏳ تم تحميل المصدر؛ نتحقق من استمرار التشغيل عبر " + currentServerName() + "...");
                        if (autoplay) schedulePlaybackConfirmation(attemptToken);
                    }
                } else if (playbackState == Player.STATE_ENDED) {
                    status.setText("انتهى الفيديو.");
                }
            }

            @Override public void onIsPlayingChanged(boolean isPlaying) {
                if (isPlaying) {
                    if (startupTimeout != null) playbackHandler.removeCallbacks(startupTimeout);
                    if (!playbackConfirmed) schedulePlaybackConfirmation(attemptToken);
                }
            }

            @Override public void onPlayerError(PlaybackException error) {
                String stage = classifyPlaybackStage(error);
                failCurrentServer(attemptToken, stage, error.getErrorCodeName() + ": " + error.getMessage());
            }
        });
        playerView.setPlayer(player);
    }

    private String currentServerName(){
        JSONObject current=servers!=null?servers.optJSONObject(selectedServer):null;
        return current==null?"":current.optString("serverName",current.optString("server","سيرفر"));
    }

    private void buildServerButtons() {
        for (int i = 0; i < servers.length(); i++) {
            JSONObject server = servers.optJSONObject(i);
            if (server == null) continue;
            final int index = i;
            Button button = makeButton(server.optString("serverName", server.optString("server", "سيرفر " + (i + 1))), 0xFFE11D36);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, -2);
            bp.setMargins(dp(4), 0, dp(4), 0);
            serversBox.addView(button, bp);
            button.setOnClickListener(v -> { attemptedServers.clear(); failedServerNames.clear(); playServer(index); });
        }
    }

    private void playServer(int index) {
        JSONObject source = servers.optJSONObject(index);
        if (player == null || attemptedServers.contains(index)) return;
        attemptedServers.add(index);
        selectedServer = index;
        final int token = ++attemptToken;
        cancelPlaybackChecks();
        playbackConfirmed = false;
        failureHandled = false;
        if (source == null) { failCurrentServer(token,"استخراج","عنصر السيرفر فارغ أو ليس كائن JSON صالحاً"); return; }
        status.setText("⏳ تجربة السيرفر " + (index+1) + "/" + servers.length() + " — " + source.optString("server", source.optString("serverName", "السيرفر")) + "...");
        player.stop(); player.clearMediaItems();
        if (liveChannel) {
            playLegacyChannelSource(index, source, token);
            return;
        }

        new Thread(() -> {
            try {
                JSONObject resolved = ServerResolver.resolve(this, source, mediaTitle);
                runOnUiThread(() -> {
                    if (isFinishing() || token != attemptToken) return;
                    try { servers.put(index, resolved); startResolvedPlayback(index, resolved, token); }
                    catch (Exception e) { failCurrentServer(token, "إعداد المشغل", e.getMessage()); }
                });
            } catch (Exception e) {
                String stage = e instanceof ServerResolver.ResolveException ? ((ServerResolver.ResolveException)e).stage : "استخراج";
                String message = e.getClass().getSimpleName() + ": " + (e.getMessage()==null?"Unknown error":e.getMessage());
                runOnUiThread(() -> { if (!isFinishing() && token == attemptToken) failCurrentServer(token, stage, message); });
            }
        }, "ZK-EXTRACT-" + index).start();
    }

    /** Live-TV sources keep the original API schema and direct playback path unchanged. */
    private void playLegacyChannelSource(int index, JSONObject source, int token) {
        String url = source.optString("proxyUrl", "");
        if (url.isEmpty() || "null".equals(url)) url = source.optString("url", "");
        url = url.trim();
        if (!(url.startsWith("https://") || url.startsWith("http://"))) {
            failCurrentServer(token, "استخراج", "مصدر القناة لا يحتوي url أو proxyUrl صالحاً");
            return;
        }
        try {
            Map<String,String> requestHeaders = new HashMap<>();
            JSONObject headers = source.optJSONObject("headers");
            if (headers != null) {
                java.util.Iterator<String> keys = headers.keys();
                while (keys.hasNext()) {
                    String key = keys.next(); String value = headers.optString(key, "");
                    if (!value.isEmpty()) requestHeaders.put(key, value);
                }
            }
            httpFactory.setDefaultRequestProperties(requestHeaders);
            MediaItem.Builder item = new MediaItem.Builder().setUri(url);
            String lower = url.toLowerCase(Locale.ROOT);
            if (lower.contains(".m3u8") || lower.contains("m3u8")) item.setMimeType(MimeTypes.APPLICATION_M3U8);
            else if (lower.contains(".mpd")) item.setMimeType(MimeTypes.APPLICATION_MPD);
            status.setText("⏳ جاري الاتصال بالقناة عبر " + source.optString("serverName", source.optString("server", "السيرفر")));
            player.setMediaItem(item.build()); player.prepare();
            if (autoplay) player.play();
        } catch (Exception e) {
            failCurrentServer(token, "إعداد المشغل", e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private void loadPoster(String imageUrl, ImageView target) {
        if (imageUrl == null || imageUrl.trim().isEmpty()) return;
        target.setTag(imageUrl);
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(imageUrl).openConnection();
                connection.setConnectTimeout(8000); connection.setReadTimeout(8000); connection.setInstanceFollowRedirects(true);
                Bitmap bitmap = BitmapFactory.decodeStream(connection.getInputStream());
                if (bitmap != null) runOnUiThread(() -> { if (imageUrl.equals(target.getTag())) target.setImageBitmap(bitmap); });
            } catch (Exception ignored) {
            } finally { if (connection != null) connection.disconnect(); }
        }, "ZK-PLAYER-POSTER").start();
    }

    private void startResolvedPlayback(int index, JSONObject server, int token) {
        if (token != attemptToken || player == null) return;
        String url = server.optString("url", "").trim();
        if (!(url.startsWith("https://") || url.startsWith("http://"))) {
            failCurrentServer(token, "استخراج", "المستخرج لم يُرجع رابط تشغيل صالحاً"); return;
        }
        try {
            Map<String,String> requestHeaders = new HashMap<>();
            JSONObject headers = server.optJSONObject("headers");
            if (headers != null) {
                java.util.Iterator<String> keys = headers.keys();
                while (keys.hasNext()) { String key=keys.next(); String value=headers.optString(key, ""); if (!value.isEmpty()) requestHeaders.put(key,value); }
            }
            httpFactory.setDefaultRequestProperties(requestHeaders);
            String name = server.optString("serverName", server.optString("server", "السيرفر"));
            status.setText("⏳ تم استخراج المصدر من " + name + "؛ جاري تشغيل الفيديو...");
            MediaItem.Builder item = new MediaItem.Builder().setUri(url);
            String path=android.net.Uri.parse(url).getPath();
            String lower=(path==null?url:path).toLowerCase(Locale.ROOT);
            if (lower.endsWith(".m3u8") || lower.contains(".m3u8/")) item.setMimeType(MimeTypes.APPLICATION_M3U8);
            else if (lower.endsWith(".mpd")) item.setMimeType(MimeTypes.APPLICATION_MPD);
            else if (lower.endsWith(".mkv")) item.setMimeType(MimeTypes.VIDEO_MATROSKA);
            else if (lower.endsWith(".mp4")) item.setMimeType(MimeTypes.VIDEO_MP4);
            player.stop(); player.clearMediaItems(); player.setMediaItem(item.build()); player.prepare();
            if (autoplay) { player.play(); scheduleStartupTimeout(token,28000); }
            else status.setText("تم تجهيز المصدر من " + name + ". اضغط تشغيل لبدء المشاهدة.");
        } catch (Exception e) { failCurrentServer(token,"إعداد المشغل",e.getClass().getSimpleName()+": "+e.getMessage()); }
    }

    private void scheduleStartupTimeout(int token,long delayMs) {
        if (startupTimeout != null) playbackHandler.removeCallbacks(startupTimeout);
        startupTimeout = () -> {
            if (token == attemptToken && player != null && player.getPlayWhenReady() && !player.isPlaying() && player.getPlaybackState() != Player.STATE_ENDED)
                failCurrentServer(token,playbackConfirmed?"Segment/استمرار التشغيل":"اتصال/تشغيل","انتهت مهلة انتظار التشغيل دون استمرار الفيديو.");
        };
        playbackHandler.postDelayed(startupTimeout,delayMs);
    }

    private void schedulePlaybackConfirmation(int token) {
        if (playbackConfirmation != null) playbackHandler.removeCallbacks(playbackConfirmation);
        playbackConfirmation = () -> {
            if (token != attemptToken || playbackConfirmed || player == null) return;
            if (player.getPlaybackState() == Player.STATE_READY && player.isPlaying()) {
                playbackConfirmed=true;
                if (startupTimeout != null) playbackHandler.removeCallbacks(startupTimeout);
                status.setText("● يعمل الآن بنجاح عبر " + currentServerName());
            } else if (autoplay) {
                scheduleStartupTimeout(token,18000);
            }
        };
        playbackHandler.postDelayed(playbackConfirmation,7000);
    }

    private void cancelPlaybackChecks() {
        if (startupTimeout != null) playbackHandler.removeCallbacks(startupTimeout);
        if (playbackConfirmation != null) playbackHandler.removeCallbacks(playbackConfirmation);
        startupTimeout=null; playbackConfirmation=null;
    }

    private String classifyPlaybackStage(PlaybackException error) {
        StringBuilder details=new StringBuilder(String.valueOf(error));
        Throwable cause=error.getCause(); int depth=0;
        while(cause!=null && depth++<8){details.append(' ').append(cause.getClass().getName()).append(' ').append(cause.getMessage());cause=cause.getCause();}
        String detail=details.toString().toLowerCase(Locale.ROOT);
        if (detail.contains("hlsmediachunk") || detail.contains("segment") || detail.contains("chunk") || detail.contains(".ts")) return "Segment";
        if (detail.contains("playlist") || detail.contains("manifest") || detail.contains("m3u8") || detail.contains("hlsplaylist")) return "Playlist";
        if (detail.contains("http") || detail.contains("connect") || detail.contains("timeout") || detail.contains("datasource")) return "اتصال";
        return "تشغيل";
    }

    private void failCurrentServer(int token,String stage,String message) {
        if (token != attemptToken || isFinishing() || failureHandled) return;
        failureHandled = true;
        cancelPlaybackChecks();
        String failed=currentServerName();
        if (failed.isEmpty()) failed="سيرفر "+(selectedServer+1);
        if (!failedServerNames.contains(failed)) failedServerNames.add(failed);
        PlaybackLog.record(this,failed,mediaTitle,stage,message==null?"Unknown error":message);
        if (player != null) { player.stop(); player.clearMediaItems(); }
        int next=selectedServer+1;
        while (next<servers.length() && attemptedServers.contains(next)) next++;
        if (autoFailover && next<servers.length()) {
            status.setText("تعذر تشغيل "+failed+" ("+stage+")؛ تجربة السيرفر التالي...");
            final int nextIndex=next;
            playerView.postDelayed(() -> playServer(nextIndex),250);
        } else {
            StringBuilder report=new StringBuilder("لم ينجح تشغيل هذا المحتوى عبر السيرفرات المتاحة.\n\nالسيرفرات التي فشلت:");
            for(String name:failedServerNames) report.append("\n• ").append(name);
            report.append("\n\nتم حفظ تفاصيل الأخطاء في تقرير التشخيص.");
            status.setText("تعذر تشغيل الفيديو عبر جميع السيرفرات.");
            new android.app.AlertDialog.Builder(PlayerActivity.this)
                    .setTitle("تعذر تشغيل المحتوى")
                    .setMessage(report.toString())
                    .setPositiveButton("تصدير التقرير",(d,w)->PlaybackLog.shareReport(this))
                    .setNegativeButton("إغلاق",null).show();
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
        String[] options = {"شاشة عائمة فوق التطبيقات", "سرعة التشغيل", "ملاءمة الفيديو للشاشة", "إعادة تشغيل المصدر", "فتح في مشغل خارجي"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("إعدادات المشغل")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) enterPip();
                    else if (which == 1) chooseSpeed();
                    else if (which == 2) chooseResizeMode();
                    else if (which == 3 && selectedServer >= 0) { attemptedServers.clear(); failedServerNames.clear(); playServer(selectedServer); }
                    else if (which == 4) openExternalPlayer();
                }).setNegativeButton("إغلاق", null).show();
    }

    private void openExternalPlayer() {
        try {
            if (player == null || player.getCurrentMediaItem() == null || player.getCurrentMediaItem().localConfiguration == null) {
                Toast.makeText(this, "لا يوجد رابط تشغيل جاهز بعد.", Toast.LENGTH_SHORT).show(); return;
            }
            String uri = player.getCurrentMediaItem().localConfiguration.uri.toString();
            android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_VIEW);
            intent.setDataAndType(android.net.Uri.parse(uri), "video/*");
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(android.content.Intent.createChooser(intent, "اختر مشغل الفيديو"));
        } catch (Exception e) { Toast.makeText(this, "لا يوجد مشغل خارجي متوافق أو تعذر فتح الرابط.", Toast.LENGTH_LONG).show(); }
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
        cancelPlaybackChecks();
        if (player != null) {
            playerView.setPlayer(null);
            player.release();
            player = null;
        }
        super.onDestroy();
    }
}
