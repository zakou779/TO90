package com.zkaria.tv;

import android.app.*;
import android.os.*;
import android.graphics.Color;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import java.util.Locale;

public class WebPlayerActivity extends Activity {
    private WebView web;
    private TextView state;
    private android.content.SharedPreferences prefs;
    private int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);prefs=getSharedPreferences("zkaria_settings",0);
        getWindow().setStatusBarColor(0xFF090914);getWindow().setNavigationBarColor(0xFF090914);
        String url=getIntent().getStringExtra("url");
        if(url==null||!isHttp(url)){finish();return;}
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(Color.BLACK);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);top.setPadding(dp(10),dp(5),dp(10),dp(5));
        Button back=new Button(this);back.setText("‹ رجوع");back.setAllCaps(false);top.addView(back);back.setOnClickListener(v->finish());
        TextView title=new TextView(this);title.setText(getIntent().getStringExtra("title"));title.setTextColor(Color.WHITE);title.setTextSize(15);title.setPadding(dp(10),0,0,0);top.addView(title);root.addView(top);
        state=new TextView(this);state.setText("تحميل صفحة المشاهدة...");state.setTextColor(0xFFBDB5D0);state.setPadding(dp(12),dp(5),dp(12),dp(5));root.addView(state);
        web=new WebView(this);web.setBackgroundColor(Color.BLACK);WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setMediaPlaybackRequiresUserGesture(true);
        s.setLoadsImagesAutomatically(true);s.setSupportMultipleWindows(false);s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);
        web.setWebChromeClient(new WebChromeClient(){@Override public boolean onCreateWindow(WebView v,boolean dialog,boolean userGesture,android.os.Message resultMsg){return false;}});
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return handleNavigation(v,r.getUrl().toString());}
            @Override public boolean shouldOverrideUrlLoading(WebView v,String u){return handleNavigation(v,u);}
            @Override public void onPageStarted(WebView v,String u,android.graphics.Bitmap favicon){
                if(prefs.getBoolean("block_ads",true)){
                    String host="";try{host=Uri.parse(u).getHost();}catch(Exception ignored){}
                    if(host!=null && isBlocked(host.toLowerCase(Locale.ROOT))){
                        v.stopLoading();state.setText("تم منع تحويل إعلاني تلقائياً.");
                        if(v.canGoBack())v.goBack();
                    }
                }
            }
            @Override public void onPageFinished(WebView v,String u){state.setText("صفحة المشاهدة جاهزة • إذا لم يعمل الرابط جرّب سيرفراً آخر.");}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                if(prefs.getBoolean("block_ads",true)){
                    String host=r.getUrl().getHost();if(host!=null&&isBlocked(host.toLowerCase(Locale.ROOT)))return new WebResourceResponse("text/plain","utf-8",null);
                }
                return super.shouldInterceptRequest(v,r);
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame())state.setText("تعذر تحميل صفحة المشاهدة: "+e.getDescription());}
            @Override public void onSafeBrowsingHit(WebView v,WebResourceRequest r,int threatType,SafeBrowsingResponse response){
                if(Build.VERSION.SDK_INT>=27){response.backToSafety(true);state.setText("تم حظر صفحة صنّفها Safe Browsing على أنها غير آمنة.");}
                else super.onSafeBrowsingHit(v,r,threatType,response);
            }
        });
        root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);web.loadUrl(url);
    }
    private boolean isHttp(String u){return u!=null&&(u.startsWith("https://")||u.startsWith("http://"));}
    private boolean handleNavigation(WebView v,String u){
        if(!isHttp(u)){state.setText("تم منع فتح تطبيق أو بروتوكول خارجي تلقائياً.");return true;}
        String host="";try{host=Uri.parse(u).getHost();}catch(Exception ignored){}
        if(host==null)return true;
        if(prefs.getBoolean("block_ads",true) && isBlocked(host.toLowerCase(Locale.ROOT))){
            state.setText("تم حظر نطاق إعلاني معروف.");
            return true;
        }
        // Video hosts commonly redirect to a different domain. Keep HTTP(S)
        // navigation inside this WebView without interrupting playback with
        // repeated confirmation dialogs. Non-web schemes remain blocked above.
        return false;
    }
    private boolean isBlocked(String h){
        String[] domains={"doubleclick.net","googlesyndication.com","googleadservices.com","adservice.google.","google-analytics.com","googletagmanager.com","popads.net","popcash.net","popunder.net","exoclick.com","adsterra.com","propellerads.com","trafficjunky.net","taboola.com","outbrain.com","adf.ly","ouo.io","linkvertise.com","clk.sh","onclickads.net","hilltopads.net","monetag.com","admaven.com"," juicyads.com","trafficstars.com","zeropark.com","pushground.com","richpush.io"};
        for(String d:domains)if(h.equals(d)||h.endsWith("."+d)||h.contains(d))return true;
        String[] markers={"adserver","adservice","adsystem","popunder","popup","trackercdn","tracking-ad","clickunder","push-notification","traffic-hub"};
        for(String marker:markers)if(h.contains(marker))return true;
        return false;
    }
    @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
    @Override protected void onDestroy(){if(web!=null){web.stopLoading();web.loadUrl("about:blank");web.clearHistory();web.removeAllViews();web.destroy();web=null;}super.onDestroy();}
}
