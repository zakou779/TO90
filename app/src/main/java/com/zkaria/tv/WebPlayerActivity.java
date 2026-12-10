package com.zkaria.tv;

import android.app.*;
import android.os.*;
import android.graphics.Color;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import android.net.Uri;
import java.io.ByteArrayInputStream;
import java.util.Collections;
import java.util.Locale;

public class WebPlayerActivity extends Activity {
    private WebView web;
    private TextView state;
    private android.content.SharedPreferences prefs;

    private int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("zkaria_settings",0);
        getWindow().setStatusBarColor(0xFF090914);
        getWindow().setNavigationBarColor(0xFF090914);

        String url=getIntent().getStringExtra("url");
        if(!isHttp(url)){finish();return;}

        LinearLayout root=new LinearLayout(this);
        root.setOrientation(1);
        root.setBackgroundColor(Color.BLACK);

        LinearLayout top=new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(10),dp(5),dp(10),dp(5));
        Button back=new Button(this);
        back.setText("‹ رجوع");
        back.setAllCaps(false);
        top.addView(back);
        back.setOnClickListener(v->finish());

        TextView title=new TextView(this);
        title.setText(getIntent().getStringExtra("title"));
        title.setTextColor(Color.WHITE);
        title.setTextSize(15);
        title.setPadding(dp(10),0,0,0);
        top.addView(title);
        root.addView(top);

        state=new TextView(this);
        state.setText("تحميل صفحة المشاهدة...");
        state.setTextColor(0xFFBDB5D0);
        state.setPadding(dp(12),dp(5),dp(12),dp(5));
        root.addView(state);

        web=new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        // Keep the behavior of the previously working player: some embed players
        // start only after the user selected a server in the app.
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadsImagesAutomatically(true);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        // Some providers still serve their video frames over HTTP inside HTTPS pages.
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);

        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onCreateWindow(WebView v,boolean dialog,boolean userGesture,Message resultMsg){
                // Ad pop-up windows are not opened as separate windows.
                return false;
            }
        });

        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request){
                return handleNavigation(request.getUrl().toString(),request.isForMainFrame());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,String target){
                return handleNavigation(target,true);
            }
            @Override public void onPageStarted(WebView v,String target,android.graphics.Bitmap favicon){
                String host=hostOf(target);
                if(host!=null)android.util.Log.d("ZKARIA_PLAYER","PAGE_START host="+host);
            }
            @Override public void onPageFinished(WebView v,String target){
                String host=hostOf(target);
                if(host!=null)android.util.Log.d("ZKARIA_PLAYER","PAGE_FINISH host="+host);
                state.setText("صفحة المشاهدة جاهزة • اختر تشغيل الفيديو داخل الصفحة إذا لزم الأمر.");
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest request){
                if(prefs.getBoolean("block_ads",true) && !request.isForMainFrame()){
                    String host=request.getUrl().getHost();
                    if(host!=null && isKnownAdHost(host.toLowerCase(Locale.ROOT))){
                        android.util.Log.d("ZKARIA_PLAYER","BLOCK_RESOURCE host="+host);
                        return emptyResponse();
                    }
                }
                return super.shouldInterceptRequest(v,request);
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest request,WebResourceError error){
                if(request.isForMainFrame())state.setText("تعذر تحميل صفحة المشاهدة: "+error.getDescription());
            }
            @Override public void onSafeBrowsingHit(WebView v,WebResourceRequest request,int threatType,SafeBrowsingResponse response){
                if(Build.VERSION.SDK_INT>=27){
                    response.backToSafety(true);
                    state.setText("تم حظر صفحة صنّفها النظام على أنها غير آمنة.");
                }else super.onSafeBrowsingHit(v,request,threatType,response);
            }
        });

        root.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        web.loadUrl(url);
    }

    private boolean isHttp(String url){
        return url!=null && (url.startsWith("https://") || url.startsWith("http://"));
    }

    private String hostOf(String url){
        try{return Uri.parse(url).getHost();}catch(Exception ignored){return null;}
    }

    private boolean handleNavigation(String target,boolean mainFrame){
        if(!isHttp(target)){
            if(mainFrame)state.setText("تم منع فتح تطبيق أو رابط خارجي.");
            return true;
        }
        String host=hostOf(target);
        if(host==null)return true;

        // Important: do not reject every different host. Video providers commonly
        // redirect from an embed page to a separate CDN/media host.
        // Only known advertising-network hosts are rejected automatically.
        if(prefs.getBoolean("block_ads",true) && isKnownAdHost(host.toLowerCase(Locale.ROOT))){
            android.util.Log.d("ZKARIA_PLAYER","BLOCK_NAV host="+host);
            if(mainFrame)state.setText("تم منع تحويل إعلاني معروف، وبقيت صفحة المشاهدة.");
            return true;
        }

        android.util.Log.d("ZKARIA_PLAYER","ALLOW_NAV host="+host+" main="+mainFrame);
        return false;
    }

    private boolean isKnownAdHost(String host){
        String[] domains={
            "doubleclick.net","googlesyndication.com","googleadservices.com",
            "popads.net","popcash.net","popunder.net","exoclick.com",
            "adsterra.com","propellerads.com","trafficjunky.net","taboola.com",
            "outbrain.com","onclickads.net","hilltopads.net","monetag.com",
            "admaven.com","trafficstars.com","zeropark.com","pushground.com",
            "richpush.io"
        };
        for(String domain:domains){
            if(host.equals(domain) || host.endsWith("."+domain))return true;
        }
        return host.contains("adservice.google.") || host.equals("pagead2.googlesyndication.com");
    }

    private WebResourceResponse emptyResponse(){
        return new WebResourceResponse(
            "text/plain","UTF-8",204,"No Content",
            Collections.<String,String>emptyMap(),
            new ByteArrayInputStream(new byte[0])
        );
    }

    @Override public void onBackPressed(){
        if(web!=null && web.canGoBack())web.goBack();
        else super.onBackPressed();
    }

    @Override protected void onDestroy(){
        if(web!=null){
            web.stopLoading();
            web.loadUrl("about:blank");
            web.clearHistory();
            web.removeAllViews();
            web.destroy();
            web=null;
        }
        super.onDestroy();
    }
}
