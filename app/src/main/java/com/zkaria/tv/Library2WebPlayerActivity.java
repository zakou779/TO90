package com.zkaria.tv;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.webkit.*;
import android.widget.FrameLayout;
import android.widget.Toast;
import android.graphics.Color;

/** Minimal in-app browser for VOD URLs that are playable in the browser. */
public class Library2WebPlayerActivity extends Activity {
    private WebView web;
    private View customView;
    private WebChromeClient chromeClient;
    private WebChromeClient.CustomViewCallback customCallback;
    private int oldSystemUi;
    private String title="ZAKARIA TV";
    private void immersive(){getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);}
    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);immersive();
        String url=getIntent().getStringExtra("url");title=getIntent().getStringExtra("title");if(title==null)title="ZAKARIA TV";
        if(url==null||!(url.startsWith("http://")||url.startsWith("https://"))){Toast.makeText(this,"رابط الفيلم غير صالح",Toast.LENGTH_LONG).show();finish();return;}
        FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(Color.BLACK);web=new WebView(this);web.setBackgroundColor(Color.BLACK);
        WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setMediaPlaybackRequiresUserGesture(false);s.setLoadsImagesAutomatically(true);s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);s.setUserAgentString("Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36");
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,true);
        web.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){String next=request.getUrl().toString();return !(next.startsWith("http://")||next.startsWith("https://"));}@Override public void onPageFinished(WebView view,String address){super.onPageFinished(view,address);immersive();}});
        chromeClient=new WebChromeClient(){@Override public void onShowCustomView(View view,CustomViewCallback callback){if(customView!=null){callback.onCustomViewHidden();return;}customView=view;customCallback=callback;frame.addView(view,new FrameLayout.LayoutParams(-1,-1));web.setVisibility(View.GONE);immersive();}@Override public void onHideCustomView(){if(customView==null)return;frame.removeView(customView);customView=null;web.setVisibility(View.VISIBLE);if(customCallback!=null){customCallback.onCustomViewHidden();customCallback=null;}immersive();}@Override public void onReceivedTitle(WebView view,String pageTitle){setTitle(title);}};
        frame.addView(web,new FrameLayout.LayoutParams(-1,-1));setContentView(frame);web.loadUrl(url);
    }
    @Override public void onBackPressed(){if(customView!=null){if(chromeClient!=null)chromeClient.onHideCustomView();return;}if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
    @Override protected void onPause(){if(web!=null)web.onPause();super.onPause();}
    @Override protected void onResume(){super.onResume();if(web!=null)web.onResume();immersive();}
    @Override protected void onDestroy(){if(web!=null){web.stopLoading();web.loadUrl("about:blank");web.destroy();web=null;}super.onDestroy();}
}
