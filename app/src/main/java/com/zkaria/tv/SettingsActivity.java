package com.zkaria.tv;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;
import java.io.File;

/** User-controlled playback, privacy and local cache settings. */
public class SettingsActivity extends Activity {
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private GradientDrawable bg(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));d.setStroke(dp(1),0xFF382A55);return d;}
    private TextView label(String value,int size,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(Color.WHITE);if(bold)t.setTypeface(null,1);return t;}
    private LinearLayout root;
    private android.content.SharedPreferences prefs;

    @Override public void onCreate(Bundle b){
        super.onCreate(b);prefs=getSharedPreferences("zkaria_settings",0);
        getWindow().setStatusBarColor(0xFF090914);getWindow().setNavigationBarColor(0xFF090914);
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(16),dp(12),dp(16),dp(20));root.setBackgroundColor(0xFF090914);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        Button back=new Button(this);back.setText("‹ رجوع");back.setAllCaps(false);top.addView(back);back.setOnClickListener(v->finish());
        TextView title=label("الإعدادات المتقدمة",21,true);title.setPadding(dp(12),0,0,0);top.addView(title);root.addView(top);
        ScrollView scroll=new ScrollView(this);LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setPadding(0,dp(12),0,0);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body.addView(label("جودة وتجربة التشغيل",17,true));
        addSpinner(body,"الحد الأقصى لجودة الفيديو","quality",new String[]{"تلقائي","حتى 480p","حتى 720p","حتى 1080p"},0);
        addSpinner(body,"سرعة التشغيل الافتراضية","speed",new String[]{"1.0x","0.75x","1.25x","1.5x","2.0x"},0);
        addSwitch(body,"التشغيل التلقائي","autoplay",true);
        body.addView(label("الخصوصية وحماية صفحات المشاهدة",17,true));
        addSwitch(body,"حظر نطاقات الإعلانات والمتتبعات المعروفة","block_ads",true);
        addSwitch(body,"الحماية من النوافذ المنبثقة","block_popups",true);
        addSwitch(body,"طلب موافقتك قبل الانتقال إلى نطاق خارجي","confirm_external",true);
        addSwitch(body,"حماية التحويلات الخارجية","protect_redirects",true);
        TextView warning=label("ملاحظة: الحماية لا تضمن إزالة كل إعلانات المواقع، وقد تعتمد بعض المشغلات على نطاقات خارجية لتشغيل الفيديو. لن يتم تجاوز أنظمة حماية المواقع.",12,false);
        warning.setTextColor(0xFFB9B2CC);warning.setPadding(dp(10),dp(10),dp(10),dp(14));body.addView(warning);
        body.addView(label("التخزين والبيانات",17,true));
        Button cache=button("مسح Cache التطبيق");body.addView(cache);cache.setOnClickListener(v->{deleteContents(getCacheDir());getSharedPreferences("media_api_cache",0).edit().clear().apply();MediaActivity.clearImageCache();Toast.makeText(this,"تم مسح Cache التطبيق",Toast.LENGTH_SHORT).show();});
        Button web=button("مسح بيانات WebView وملفات الارتباط");body.addView(web);web.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("مسح بيانات WebView؟").setMessage("سيتم حذف Cache وملفات الارتباط وبيانات المواقع المخزنة محلياً. قد تحتاج إلى تسجيل الدخول مجدداً في بعض المواقع.").setNegativeButton("إلغاء",null).setPositiveButton("مسح", (d,w)->clearWebData()).show());
        body.addView(label("حول التطبيق",17,true));
        TextView about=label("ZAKARIA TV ULTRA\nPackage: com.zkaria.tv\nVersion: 3.0\nAndroid: 10 وما فوق\nمصادر المحتوى واتصالاتها تبقى وفق إعدادات المشروع الأصلي.",13,false);
        about.setTextColor(0xFFB9B2CC);about.setPadding(dp(10),dp(10),dp(10),dp(20));body.addView(about);
        setContentView(root);
    }
    private void addSwitch(LinearLayout parent,String title,String key,boolean def){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(8),dp(8),dp(8));row.setBackground(bg(0xFF171326));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(8);parent.addView(row,p);
        TextView t=label(title,14,false);row.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        Switch sw=new Switch(this);sw.setChecked(prefs.getBoolean(key,def));row.addView(sw);sw.setOnCheckedChangeListener((b,c)->prefs.edit().putBoolean(key,c).apply());
    }
    private void addSpinner(LinearLayout parent,String title,String key,String[] values,int def){
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(12),dp(9),dp(12),dp(8));card.setBackground(bg(0xFF171326));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(8);parent.addView(card,p);card.addView(label(title,14,false));
        Spinner spinner=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,values);spinner.setAdapter(adapter);
        int selected=prefs.getInt(key,def);spinner.setSelection(Math.max(0,Math.min(selected,values.length-1)));card.addView(spinner);
        spinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> a){}public void onItemSelected(android.widget.AdapterView<?> a,android.view.View v,int pos,long id){prefs.edit().putInt(key,pos).apply();}});
    }
    private Button button(String text){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF5630A2));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(48));p.topMargin=dp(8);b.setLayoutParams(p);return b;}
    private void deleteContents(File f){if(f==null||!f.exists())return;if(f.isDirectory()){File[] files=f.listFiles();if(files!=null)for(File x:files)deleteContents(x);}else f.delete();}
    private void clearWebData(){
        try{WebView w=new WebView(this);w.clearCache(true);w.clearHistory();w.clearFormData();w.destroy();CookieManager.getInstance().removeAllCookies(v->{});CookieManager.getInstance().flush();WebStorage.getInstance().deleteAllData();Toast.makeText(this,"تم طلب مسح بيانات WebView",Toast.LENGTH_LONG).show();}
        catch(Exception e){Toast.makeText(this,"تعذر مسح بعض بيانات WebView",Toast.LENGTH_LONG).show();}
    }
}
