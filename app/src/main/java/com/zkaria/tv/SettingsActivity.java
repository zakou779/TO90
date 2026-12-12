package com.zkaria.tv;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import java.io.File;

/** User-controlled playback, privacy and local cache settings. */
public class SettingsActivity extends Activity {
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private GradientDrawable bg(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));d.setStroke(dp(1),0xFF49313B);return d;}
    private TextView label(String value,int size,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(Color.WHITE);if(bold)t.setTypeface(null,1);return t;}
    private LinearLayout root;
    private android.content.SharedPreferences prefs;

    @Override public void onCreate(Bundle b){
        super.onCreate(b);prefs=getSharedPreferences("zkaria_settings",0);
        getWindow().setStatusBarColor(0xFF080A12);getWindow().setNavigationBarColor(0xFF080A12);
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(16),dp(12),dp(16),dp(20));root.setBackgroundColor(0xFF080A12);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        Button back=new Button(this);back.setText("‹ رجوع");back.setAllCaps(false);top.addView(back);back.setOnClickListener(v->finish());
        TextView title=label("إعدادات ZAKARIA TV",21,true);title.setPadding(dp(12),0,0,0);top.addView(title);root.addView(top);
        ScrollView scroll=new ScrollView(this);LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setPadding(0,dp(12),0,0);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body.addView(label("جودة وتجربة التشغيل",17,true));
        addSpinner(body,"الحد الأقصى لجودة الفيديو","quality",new String[]{"تلقائي","حتى 480p","حتى 720p","حتى 1080p"},0);
        addSpinner(body,"سرعة التشغيل الافتراضية","speed",new String[]{"0.5x","0.75x","1.0x","1.25x","1.5x","2.0x"},2);
        addSwitch(body,"التشغيل التلقائي","autoplay",true);
        addSwitch(body,"تجربة السيرفر التالي تلقائياً عند الفشل","auto_failover",true);
        addSwitch(body,"إبقاء الشاشة مضاءة أثناء المشاهدة","keep_screen_on",true);
        body.addView(label("التخزين والبيانات",17,true));
        Button cache=button("مسح Cache التطبيق");body.addView(cache);cache.setOnClickListener(v->{deleteContents(getCacheDir());getSharedPreferences("media_api_cache",0).edit().clear().apply();MediaActivity.clearImageCache();Toast.makeText(this,"تم مسح Cache التطبيق",Toast.LENGTH_SHORT).show();});
        body.addView(label("مصادر خارجية",17,true));
        body.addView(label("مصدر المكتبة الثانية ZAKOU IPTV (قنوات وأفلام)",14,true));
        EditText feedUrl=new EditText(this); feedUrl.setSingleLine(true); feedUrl.setTextColor(Color.WHITE); feedUrl.setHintTextColor(0xFF9292A0);
        feedUrl.setHint("https://your-server.example"); feedUrl.setText(prefs.getString("zakou_feed_url",""));
        feedUrl.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI); feedUrl.setPadding(dp(12),0,dp(12),0); feedUrl.setBackground(bg(0xFF171923));
        LinearLayout.LayoutParams feedParams=new LinearLayout.LayoutParams(-1,dp(48)); feedParams.topMargin=dp(8); body.addView(feedUrl,feedParams);
        TextView feedHelp=label("ضع عنوان السيرفر الذي يشغّل Flask بدون / في النهاية. تستخدم المكتبة /api/categories/live و /api/categories/vod و /api/channels؛ يجب أن يكون السيرفر متاحاً من الهاتف.",11,false); feedHelp.setTextColor(0xFFB8B5C8); feedHelp.setPadding(dp(4),dp(6),dp(4),0); body.addView(feedHelp);
        Button saveFeed=button("حفظ مصدر المكتبة الثانية"); body.addView(saveFeed);
        saveFeed.setOnClickListener(v->{String value=feedUrl.getText().toString().trim(); while(value.endsWith("/"))value=value.substring(0,value.length()-1);
            if(!value.isEmpty()&&!(value.startsWith("http://")||value.startsWith("https://"))){Toast.makeText(this,"أدخل عنواناً يبدأ بـ http:// أو https://",Toast.LENGTH_LONG).show();return;}
            prefs.edit().putString("zakou_feed_url",value).apply(); Toast.makeText(this,"تم حفظ المصدر. ارجع للرئيسية لإعادة تحميل القنوات.",Toast.LENGTH_LONG).show();});
        Button xtream=button("إضافة / إدارة حساب Xtream"); body.addView(xtream); xtream.setOnClickListener(v->startActivity(new android.content.Intent(this,XtreamActivity.class)));
        body.addView(label("تشخيص السيرفرات",17,true));
        Button report=button("تصدير تقرير السيرفرات الفاشلة");body.addView(report);
        report.setOnClickListener(v->PlaybackLog.shareReport(this));
        Button clearReport=button("مسح سجل الإخفاقات");body.addView(clearReport);
        clearReport.setOnClickListener(v->{new android.app.AlertDialog.Builder(this).setTitle("مسح سجل الإخفاقات؟").setMessage("سيتم حذف تقرير الأخطاء المحفوظ محلياً.").setNegativeButton("إلغاء",null).setPositiveButton("مسح",(d,w)->{PlaybackLog.clear(this);Toast.makeText(this,"تم مسح سجل الإخفاقات",Toast.LENGTH_SHORT).show();}).show();});
        body.addView(label("حول التطبيق",17,true));
        TextView about=label("ZAKARIA TV\nPackage: com.zkaria.tv\nVersion: 5.0\nتم تطوير هذا التطبيق من قبل جزيري — مطور مستقل.\nواجهة سينمائية جديدة، مكتبة أفلام ومسلسلات، مشغل Media3، وسجل تشخيص للأخطاء.",13,false);
        about.setTextColor(0xFFD0C9D7);about.setPadding(dp(10),dp(10),dp(10),dp(20));body.addView(about);
        setContentView(root);
    }
    private void addSwitch(LinearLayout parent,String title,String key,boolean def){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(8),dp(8),dp(8));row.setBackground(bg(0xFF171923));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(8);parent.addView(row,p);
        TextView t=label(title,14,false);row.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        Switch sw=new Switch(this);sw.setChecked(prefs.getBoolean(key,def));row.addView(sw);sw.setOnCheckedChangeListener((b,c)->prefs.edit().putBoolean(key,c).apply());
    }
    private void addSpinner(LinearLayout parent,String title,String key,String[] values,int def){
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(12),dp(9),dp(12),dp(8));card.setBackground(bg(0xFF171923));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(8);parent.addView(card,p);card.addView(label(title,14,false));
        Spinner spinner=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,values);spinner.setAdapter(adapter);
        int selected=prefs.getInt(key,def);spinner.setSelection(Math.max(0,Math.min(selected,values.length-1)));card.addView(spinner);
        spinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> a){}public void onItemSelected(android.widget.AdapterView<?> a,android.view.View v,int pos,long id){prefs.edit().putInt(key,pos).apply();}});
    }
    private Button button(String text){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF6255D9));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(48));p.topMargin=dp(8);b.setLayoutParams(p);return b;}
    private void deleteContents(File f){if(f==null||!f.exists())return;if(f.isDirectory()){File[] files=f.listFiles();if(files!=null)for(File x:files)deleteContents(x);}else f.delete();}
}
