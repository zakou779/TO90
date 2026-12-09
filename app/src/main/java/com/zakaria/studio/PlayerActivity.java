package com.zakaria.studio;

import android.app.*;
import android.os.*;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import org.json.*;

public class PlayerActivity extends AppCompatActivity {
    private ExoPlayer player; private PlayerView playerView; private LinearLayout serversBox;
    private JSONArray servers; private TextView status; private String channelName;
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    @Override protected void onCreate(Bundle b){super.onCreate(b);
        getWindow().setStatusBarColor(Color.BLACK); getWindow().setNavigationBarColor(Color.BLACK);
        channelName=getIntent().getStringExtra("channel_name"); if(channelName==null)channelName="Live TV";
        try{servers=new JSONArray(getIntent().getStringExtra("servers"));}catch(Exception e){servers=new JSONArray();}
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(0xFF090914);
        TextView title=new TextView(this);title.setText("‹   "+channelName);title.setTextColor(Color.WHITE);title.setTextSize(18);title.setPadding(dp(16),dp(16),dp(16),dp(16));
        title.setOnClickListener(v->finish());root.addView(title);
        playerView=new PlayerView(this);playerView.setUseController(true);playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);
        root.addView(playerView,new LinearLayout.LayoutParams(-1,0,1));
        status=new TextView(this);status.setText("جاري الاتصال بسيرفر البث...");status.setTextColor(0xFFBDB8D4);status.setPadding(dp(16),dp(12),dp(16),dp(8));root.addView(status);
        TextView label=new TextView(this);label.setText("اختر سيرفر البث");label.setTextColor(Color.WHITE);label.setTextSize(16);label.setPadding(dp(16),dp(8),dp(16),dp(8));root.addView(label);
        HorizontalScrollView hsv=new HorizontalScrollView(this);serversBox=new LinearLayout(this);serversBox.setPadding(dp(12),dp(5),dp(12),dp(14));hsv.addView(serversBox);root.addView(hsv);
        TextView footer=new TextView(this);footer.setText("LIATV WORLD  •  تطوير زكريا");footer.setTextColor(0xFF77738E);footer.setGravity(Gravity.CENTER);footer.setPadding(0,dp(10),0,dp(15));root.addView(footer);
        setContentView(root);
        player=new ExoPlayer.Builder(this).build();playerView.setPlayer(player);
        for(int i=0;i<servers.length();i++){final int index=i;JSONObject s=servers.optJSONObject(i);if(s==null)continue;
            String n=s.optString("serverName","سيرفر "+(i+1));
            Button btn=new Button(this);btn.setText(n);btn.setTextColor(Color.WHITE);btn.setAllCaps(false);
            btn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF6421C8));
            serversBox.addView(btn);btn.setOnClickListener(v->playServer(index));
        }
        if(servers.length()>0)playServer(0);else status.setText("لا توجد سيرفرات متاحة.");
    }
    private void playServer(int index){
        JSONObject server=servers.optJSONObject(index);if(server==null)return;
        String url=server.optString("proxyUrl");if(url.isEmpty()||url.equals("null"))url=server.optString("url");
        if(url.isEmpty()||url.equals("null")){status.setText("رابط السيرفر غير صالح.");return;}
        try{
            MediaItem.Builder item=new MediaItem.Builder().setUri(url);
            if(url.toLowerCase().contains(".m3u8"))item.setMimeType(MimeTypes.APPLICATION_M3U8);
            player.setMediaItem(item.build());player.prepare();player.play();
            status.setText("▶ يتم تشغيل: "+server.optString("serverName","السيرفر "+(index+1)));
        }catch(Exception e){status.setText("خطأ في تشغيل البث: "+e.getMessage());}
    }
    @Override public void onBackPressed(){super.onBackPressed();}
    @Override protected void onStop(){super.onStop();if(player!=null)player.pause();}
    @Override protected void onDestroy(){if(player!=null){player.release();player=null;}super.onDestroy();}
}