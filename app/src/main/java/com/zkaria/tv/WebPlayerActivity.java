package com.zkaria.tv;

import android.app.*;
import android.os.*;
import android.graphics.Color;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;

public class WebPlayerActivity extends Activity {
    private WebView web;
    private TextView state;
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);
        String url=getIntent().getStringExtra("url");if(url==null||!(url.startsWith("http://")||url.startsWith("https://"))){finish();return;}
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(0xFF080810);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);top.setPadding(dp(10),dp(5),dp(10),dp(5));
        Button back=new Button(this);back.setText("‹ رجوع");back.setAllCaps(false);top.addView(back);back.setOnClickListener(v->finish());
        TextView title=new TextView(this);title.setText(getIntent().getStringExtra("title"));title.setTextColor(Color.WHITE);title.setTextSize(15);title.setPadding(dp(10),0,0,0);top.addView(title);root.addView(top);
        state=new TextView(this);state.setText("تحميل صفحة المشاهدة...");state.setTextColor(0xFFBDB5D0);state.setPadding(dp(12),dp(5),dp(12),dp(5));root.addView(state);
        web=new WebView(this);web.setBackgroundColor(Color.BLACK);WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setMediaPlaybackRequiresUserGesture(false);s.setLoadsImagesAutomatically(true);s.setSupportMultipleWindows(false);s.setAllowFileAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){String u=r.getUrl().toString();return !(u.startsWith("http://")||u.startsWith("https://"));}
            @Override public void onPageFinished(WebView v,String u){state.setText("إذا ظهرت صفحة السيرفر أو زر تشغيل، أكمل من داخل الصفحة.");}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                String u=r.getUrl().toString().toLowerCase();
                // Lightweight filtering of common ad/tracker hosts. This is not a universal ad blocker.
                String[] blocked={"doubleclick.net","googlesyndication.com","adservice.google.","popads.net","popcash.net","exoclick.com","adsterra.com","propellerads.com","trafficjunky.net"};
                for(String h:blocked)if(u.contains(h))return new WebResourceResponse("text/plain","UTF-8",new java.io.ByteArrayInputStream(new byte[0]));
                return super.shouldInterceptRequest(v,r);
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())state.setText("تعذر تحميل صفحة السيرفر: "+e.getDescription());}
        });
        root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);web.loadUrl(url);
    }
    @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
    @Override protected void onDestroy(){if(web!=null){web.stopLoading();web.destroy();web=null;}super.onDestroy();}
}
