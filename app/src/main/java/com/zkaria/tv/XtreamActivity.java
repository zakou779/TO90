package com.zkaria.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.*;
import java.io.*;
import java.util.*;

/** Xtream-compatible client for accounts and streams the user is authorized to access. */
public final class XtreamActivity extends Activity {
    private static final String PREF="xtream_profile";
    private EditText hostInput,userInput,passInput;
    private LinearLayout content,categories;
    private TextView state;
    private String base="", username="", password="", selectedCategory="all";
    private JSONArray allStreams=new JSONArray(), allCategories=new JSONArray();
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView label(String s,int size,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.WHITE);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),0xFF34384A);return d;}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF6255D9));return b;}

    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(0xFF080A13);getWindow().setNavigationBarColor(0xFF080A13);build();loadSaved();}
    private void build(){
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(16),dp(12),dp(16),dp(12));root.setBackgroundColor(0xFF080A13);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);Button back=button("‹ رجوع");top.addView(back);back.setOnClickListener(v->finish());TextView title=label("اتصال Xtream",21,true);title.setPadding(dp(12),0,0,0);top.addView(title);root.addView(top);
        TextView note=label("أضف بيانات اشتراك تملك صلاحية استخدامه. لا يلزم تطابق IP الهاتف والتلفاز مع السيرفر البعيد. الحسابات تحفظ محلياً.",12,false);note.setTextColor(0xFFB9BBD0);note.setPadding(0,dp(10),0,dp(10));root.addView(note);
        hostInput=field("عنوان السيرفر مثال: http://server.example:8080");userInput=field("اسم المستخدم");passInput=field("كلمة المرور");passInput.setInputType(129);
        root.addView(hostInput);root.addView(userInput);root.addView(passInput);
        LinearLayout actions=new LinearLayout(this);Button save=button("حفظ وتحقق من الاتصال"),disable=button("تعطيل الحساب");LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(0,dp(48),1);a.setMargins(0,dp(8),dp(5),0);actions.addView(save,a);LinearLayout.LayoutParams b=new LinearLayout.LayoutParams(0,dp(48),1);b.setMargins(dp(5),dp(8),0,0);actions.addView(disable,b);root.addView(actions);
        save.setOnClickListener(v->connectAndSave());disable.setOnClickListener(v->{getSharedPreferences(PREF,0).edit().putBoolean("enabled",false).apply();allStreams=new JSONArray();allCategories=new JSONArray();categories.removeAllViews();content.removeAllViews();state.setText("تم تعطيل الحساب المحفوظ.");});
        state=label("لم يتم الاتصال بعد.",12,false);state.setTextColor(0xFFFFC46B);state.setPadding(0,dp(12),0,dp(8));root.addView(state);
        HorizontalScrollView hsv=new HorizontalScrollView(this);hsv.setHorizontalScrollBarEnabled(false);categories=new LinearLayout(this);categories.setPadding(0,dp(6),0,dp(8));hsv.addView(categories);root.addView(hsv);
        ScrollView scroll=new ScrollView(this);content=new LinearLayout(this);content.setOrientation(1);scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
    }
    private EditText field(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(Color.WHITE);e.setHintTextColor(0xFF8E91A8);e.setHint(hint);e.setPadding(dp(13),0,dp(13),0);e.setBackground(bg(0xFF171B29,12));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(49));p.topMargin=dp(7);e.setLayoutParams(p);return e;}
    private void loadSaved(){android.content.SharedPreferences p=getSharedPreferences(PREF,0);hostInput.setText(p.getString("host",""));userInput.setText(p.getString("username",""));passInput.setText(p.getString("password",""));if(!p.getBoolean("enabled",true))state.setText("الحساب المحفوظ معطّل حالياً.");}
    private String normalizeHost(String h){String s=h.trim();String suffix="/player_api.php";if(s.endsWith(suffix))s=s.substring(0,s.length()-suffix.length());while(s.endsWith("/"))s=s.substring(0,s.length()-1);return s;}
    private String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
    private JSONObject api(String action)throws Exception{
        String url=base+"/player_api.php?username="+enc(username)+"&password="+enc(password)+(action==null?"":"&action="+enc(action));
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(12000);c.setReadTimeout(18000);c.setRequestProperty("Accept","application/json");
        try{int code=c.getResponseCode();InputStream in=code>=200&&code<300?c.getInputStream():c.getErrorStream();ByteArrayOutputStream out=new ByteArrayOutputStream();if(in!=null){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);in.close();}if(code<200||code>=300)throw new Exception("HTTP "+code);return new JSONObject(out.toString("UTF-8"));}finally{c.disconnect();}
    }
    private JSONArray apiArray(String action)throws Exception{String url=base+"/player_api.php?username="+enc(username)+"&password="+enc(password)+"&action="+enc(action);HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(12000);c.setReadTimeout(20000);try{int code=c.getResponseCode();if(code<200||code>=300)throw new Exception("HTTP "+code);ByteArrayOutputStream o=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)o.write(b,0,n);}Object parsed=new org.json.JSONTokener(o.toString("UTF-8")).nextValue();if(parsed instanceof JSONArray)return (JSONArray)parsed;throw new Exception("API response is not a list");}finally{c.disconnect();}}
    private void connectAndSave(){base=normalizeHost(hostInput.getText().toString());username=userInput.getText().toString().trim();password=passInput.getText().toString();if(!(base.startsWith("http://")||base.startsWith("https://"))||username.isEmpty()||password.isEmpty()){state.setText("أدخل عنوان السيرفر واسم المستخدم وكلمة المرور بشكل صحيح.");return;}
        ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(passInput.getWindowToken(),0);state.setText("جارٍ التحقق من الحساب...");
        new Thread(()->{try{JSONObject auth=api(null);JSONObject info=auth.optJSONObject("user_info");if(info==null||info.optInt("auth",0)!=1)throw new Exception("بيانات الحساب غير مقبولة أو الحساب غير نشط.");JSONArray cats=apiArray("get_live_categories");JSONArray streams=apiArray("get_live_streams");getSharedPreferences(PREF,0).edit().putString("host",base).putString("username",username).putString("password",password).putBoolean("enabled",true).apply();runOnUiThread(()->{allCategories=cats;allStreams=streams;state.setText("تم الاتصال. القنوات: "+streams.length()+" • التصنيفات: "+cats.length());renderCategories();renderStreams();});}catch(Exception e){runOnUiThread(()->state.setText("تعذر الاتصال: "+e.getMessage()));}} ,"ZK-XTREAM-CONNECT").start();
    }
    private boolean isAgeRestrictedLabel(String value){String x=value==null?"":value.toLowerCase(Locale.ROOT);return x.contains("18+")||x.contains("adult")||x.contains("xxx")||x.contains("محتوى للبالغين")||x.contains("للكبار فقط");}
    private boolean isSafeStream(JSONObject stream){String name=stream.optString("name","");if(isAgeRestrictedLabel(name))return false;String catId=stream.optString("category_id","");for(int i=0;i<allCategories.length();i++){JSONObject c=allCategories.optJSONObject(i);if(c!=null&&catId.equals(c.optString("category_id"))&&isAgeRestrictedLabel(c.optString("category_name","")))return false;}return true;}
    private void renderCategories(){categories.removeAllViews();addCategory("كل القنوات","all");for(int i=0;i<allCategories.length();i++){JSONObject c=allCategories.optJSONObject(i);if(c==null)continue;String id=c.optString("category_id"),name=c.optString("category_name","تصنيف");if(!isAgeRestrictedLabel(name))addCategory(name,id);}}
    private void addCategory(String name,String id){Button b=button(name);b.setTextSize(11);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(id.equals(selectedCategory)?0xFF6255D9:0xFF24293A));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(38));p.setMargins(0,0,dp(6),0);categories.addView(b,p);b.setOnClickListener(v->{selectedCategory=id;renderCategories();renderStreams();});}
    private void renderStreams(){content.removeAllViews();int count=0;for(int i=0;i<allStreams.length();i++){JSONObject s=allStreams.optJSONObject(i);if(s==null||!isSafeStream(s))continue;String cat=s.optString("category_id","");if(!selectedCategory.equals("all")&&!selectedCategory.equals(cat))continue;String name=s.optString("name","قناة");Button b=button("▶  "+name);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.setBackground(bg(0xFF171B29,12));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(50));p.bottomMargin=dp(7);content.addView(b,p);b.setOnClickListener(v->playStream(s));count++;}if(count==0)content.addView(label("لا توجد قنوات في هذا التصنيف.",13,false));}
    private void playStream(JSONObject s){try{String id=s.optString("stream_id","");if(id.isEmpty())throw new Exception("Missing stream_id");String ext=s.optString("container_extension","ts");if(ext.isEmpty())ext="ts";String url=base+"/live/"+enc(username)+"/"+enc(password)+"/"+enc(id)+"."+enc(ext);JSONObject source=new JSONObject();source.put("serverName","Xtream");source.put("server","Xtream");source.put("url",url);JSONArray list=new JSONArray();list.put(source);Intent in=new Intent(this,PlayerActivity.class);in.putExtra("channel_name",s.optString("name","Xtream TV"));in.putExtra("servers",list.toString());in.putExtra("playback_mode","live");startActivity(in);}catch(Exception e){Toast.makeText(this,"تعذر تجهيز القناة: "+e.getMessage(),Toast.LENGTH_LONG).show();}}
}
