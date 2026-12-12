package com.zkaria.tv;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.util.*;

/** Second ZAKOU library: Xtream Flask feed for LIVE and VOD. Original app APIs remain separate. */
public class Library2Activity extends Activity {
    private static final int BG=0xFF080A12, CARD=0xFF171923, RED=0xFF6255D9, MUTED=0xFFB6B5C4;
    private String base="", kind="live", category="", searchText="";
    private int offset=0, total=0;
    private boolean loading=false;
    private int generation=0;
    private LinearLayout root, tabs, categories, grid;
    private TextView status;
    private EditText search;
    private final ArrayList<JSONObject> items=new ArrayList<>();
    private final LinkedHashMap<String,String> categoryNames=new LinkedHashMap<>();
    private final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());

    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private GradientDrawable shape(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setTextSize(12);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(RED));return b;}

    @Override public void onCreate(Bundle state){super.onCreate(state);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        base=getSharedPreferences("zkaria_settings",0).getString("zakou_feed_url","").trim();
        while(base.endsWith("/"))base=base.substring(0,base.length()-1);
        build();
        if(base.isEmpty()) status.setText("أضف رابط سيرفر مكتبة 2 من الإعدادات أولاً."); else loadCategoriesAndItems();
    }

    private void build(){
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(14),dp(10),dp(14),dp(10));root.setBackgroundColor(BG);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        Button back=button("‹ رجوع");top.addView(back,new LinearLayout.LayoutParams(-2,dp(42)));back.setOnClickListener(v->finish());
        TextView title=text("المكتبة الثانية",20,Color.WHITE,true);title.setPadding(dp(12),0,0,0);top.addView(title);root.addView(top);
        HorizontalScrollView tabScroll=new HorizontalScrollView(this);tabScroll.setHorizontalScrollBarEnabled(false);
        tabs=new LinearLayout(this);tabs.setPadding(0,dp(10),0,dp(8));tabScroll.addView(tabs);root.addView(tabScroll);
        addKindTab("📺 القنوات","live");addKindTab("🎬 الأفلام","vod");
        search=new EditText(this);search.setSingleLine(true);search.setTextColor(Color.WHITE);search.setHintTextColor(MUTED);search.setHint("ابحث بالاسم...");search.setPadding(dp(12),0,dp(12),0);search.setBackground(shape(CARD,12,0xFF303341));
        root.addView(search,new LinearLayout.LayoutParams(-1,dp(46)));
        search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){searchText=s.toString().trim();reload();}public void afterTextChanged(android.text.Editable e){}});
        HorizontalScrollView catScroll=new HorizontalScrollView(this);catScroll.setHorizontalScrollBarEnabled(false);categories=new LinearLayout(this);categories.setPadding(0,dp(8),0,dp(7));catScroll.addView(categories);root.addView(catScroll);
        status=text("جاري التحميل...",11,MUTED,false);status.setPadding(0,dp(5),0,dp(8));root.addView(status);
        ScrollView scroll=new ScrollView(this);grid=new LinearLayout(this);grid.setOrientation(1);scroll.addView(grid);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Button more=button("عرض المزيد");root.addView(more,new LinearLayout.LayoutParams(-1,dp(44)));more.setOnClickListener(v->loadPage(false));
        setContentView(root);
    }

    private void addKindTab(String label,String value){Button b=button(label);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(40));p.setMargins(0,0,dp(8),0);tabs.addView(b,p);b.setOnClickListener(v->{kind=value;category="";search.setText("");searchText="";reload();loadCategories();});}

    private JSONObject getJson(String address)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();c.setConnectTimeout(15000);c.setReadTimeout(25000);c.setInstanceFollowRedirects(true);c.setRequestProperty("Accept","application/json");c.setRequestProperty("User-Agent","ZAKARIA-TV/6.0 Android");
        try{int code=c.getResponseCode();InputStream in=(code>=200&&code<300)?c.getInputStream():c.getErrorStream();ByteArrayOutputStream out=new ByteArrayOutputStream();if(in!=null){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);in.close();}String body=out.toString("UTF-8");if(code<200||code>=300)throw new IOException("HTTP "+code+": "+body);return new JSONObject(body);}finally{c.disconnect();}
    }
    private JSONArray getArray(String address)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();c.setConnectTimeout(15000);c.setReadTimeout(25000);c.setInstanceFollowRedirects(true);c.setRequestProperty("Accept","application/json");
        try{int code=c.getResponseCode();InputStream in=(code>=200&&code<300)?c.getInputStream():c.getErrorStream();ByteArrayOutputStream out=new ByteArrayOutputStream();if(in!=null){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);in.close();}if(code<200||code>=300)throw new IOException("HTTP "+code);return new JSONArray(out.toString("UTF-8"));}finally{c.disconnect();}
    }
    private void loadCategories(){if(base.isEmpty())return;final String requestedKind=kind;new Thread(()->{try{JSONArray a=getArray(base+"/api/categories/"+requestedKind);LinkedHashMap<String,String> map=new LinkedHashMap<>();for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x!=null)map.put(x.optString("id"),x.optString("name","تصنيف"));}runOnUiThread(()->{if(!requestedKind.equals(kind))return;categoryNames.clear();categoryNames.putAll(map);renderCategories();});}catch(Exception e){runOnUiThread(()->{if(requestedKind.equals(kind))status.setText("تعذر تحميل التصنيفات: "+e.getMessage());});}} ,"ZK-LIB2-CATS").start();}
    private void renderCategories(){categories.removeAllViews();addCategoryChip("الكل","");for(String id:categoryNames.keySet())addCategoryChip(categoryNames.get(id),id);}
    private void addCategoryChip(String label,String id){Button b=button(label);b.setTextSize(11);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(id.equals(category)?RED:0xFF292B37));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(36));p.setMargins(0,0,dp(6),0);categories.addView(b,p);b.setOnClickListener(v->{category=id;renderCategories();reload();});}
    private void reload(){generation++;loading=false;offset=0;total=0;items.clear();grid.removeAllViews();loadPage(true);}
    private void loadCategoriesAndItems(){loadCategories();reload();}
    private void loadPage(boolean reset){if(loading||base.isEmpty())return;loading=true;status.setText("⏳ جاري تحميل "+(kind.equals("live")?"القنوات":"الأفلام")+"...");final int requestedOffset=offset,requestGeneration=generation;final String k=kind,cat=category,q=searchText;
        new Thread(()->{try{String url=base+"/api/channels?kind="+enc(k)+"&cat="+enc(cat)+"&q="+enc(q)+"&limit=12&offset="+requestedOffset;JSONObject data=getJson(url);JSONArray arr=data.optJSONArray("items");if(arr==null)arr=new JSONArray();ArrayList<JSONObject> fresh=new ArrayList<>();for(int i=0;i<arr.length();i++){JSONObject x=arr.optJSONObject(i);if(x!=null)fresh.add(x);}int count=data.optInt("total",fresh.size());runOnUiThread(()->{if(requestGeneration!=generation||!k.equals(kind)){loading=false;return;}items.addAll(fresh);offset+=fresh.size();total=count;renderItems(reset);loading=false;status.setText("تم تحميل "+items.size()+" من "+total);});}catch(Exception e){runOnUiThread(()->{if(requestGeneration==generation){loading=false;status.setText("تعذر تحميل المكتبة: "+e.getMessage());}});}} ,"ZK-LIB2-DATA").start();}
    private String enc(String s){try{return java.net.URLEncoder.encode(s,"UTF-8");}catch(Exception e){return "";}}

    private void renderItems(boolean reset){if(reset)grid.removeAllViews();for(int i=grid.getChildCount()*2;i<items.size();i+=2){LinearLayout row=new LinearLayout(this);row.setOrientation(0);for(int j=i;j<Math.min(i+2,items.size());j++)row.addView(card(items.get(j)),new LinearLayout.LayoutParams(0,-2,1));if(i+1>=items.size()){View spacer=new View(this);row.addView(spacer,new LinearLayout.LayoutParams(0,dp(1),1));}LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.bottomMargin=dp(9);grid.addView(row,rp);}}
    private View card(JSONObject item){LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(5),dp(5),dp(5),dp(7));card.setBackground(shape(CARD,12,0xFF292B38));
        FrameLayout poster=new FrameLayout(this);poster.setBackground(shape(0xFF242633,8,0));card.addView(poster,new LinearLayout.LayoutParams(-1,dp(150)));
        ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);poster.addView(image,new FrameLayout.LayoutParams(-1,-1));
        TextView fallback=text(kind.equals("live")?"📺":"🎬",38,0xFFFFC46B,true);fallback.setGravity(Gravity.CENTER);poster.addView(fallback,new FrameLayout.LayoutParams(-1,-1));
        String icon=item.optString("icon","");if(!icon.isEmpty())loadImage(icon,image,fallback);else image.setVisibility(View.GONE);
        TextView name=text(item.optString("name","بدون اسم"),12,Color.WHITE,true);name.setMaxLines(2);name.setGravity(Gravity.CENTER);name.setPadding(dp(3),dp(7),dp(3),dp(2));card.addView(name);
        card.setOnClickListener(v->{if(kind.equals("live"))playLive(item);else playMovie(item);});return card;}
    private android.graphics.drawable.Drawable placeholder(String glyph){android.graphics.drawable.GradientDrawable d=shape(0xFF252638,8,0);return d;}
    private void loadImage(String address,ImageView target,TextView fallback){target.setTag(address);new Thread(()->{HttpURLConnection c=null;try{c=(HttpURLConnection)new URL(address).openConnection();c.setConnectTimeout(9000);c.setReadTimeout(12000);c.setInstanceFollowRedirects(true);c.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36");c.setRequestProperty("Referer","");Bitmap bmp=BitmapFactory.decodeStream(c.getInputStream());if(bmp!=null)runOnUiThread(()->{if(address.equals(target.getTag())){target.setImageBitmap(bmp);fallback.setVisibility(View.GONE);}});}catch(Exception ignored){}finally{if(c!=null)c.disconnect();}} ,"ZK-LIB2-IMG").start();}
    private void playLive(JSONObject item){String id=item.optString("id","");if(id.isEmpty())return;String url=base+"/live/TT/TT/"+id+".ts";try{JSONObject source=new JSONObject();source.put("url",url);source.put("serverName","ZAKOU IPTV");JSONArray servers=new JSONArray().put(source);Intent in=new Intent(this,PlayerActivity.class);in.putExtra("channel_name",item.optString("name","قناة"));in.putExtra("servers",servers.toString());in.putExtra("playback_mode","live");startActivity(in);}catch(Exception e){Toast.makeText(this,"تعذر فتح القناة",Toast.LENGTH_SHORT).show();}}
    private void playMovie(JSONObject item){String url=item.optString("original_url","").trim();if(!(url.startsWith("http://")||url.startsWith("https://"))){Toast.makeText(this,"رابط الفيلم غير متاح حالياً. أعد تحديث المكتبة.",Toast.LENGTH_LONG).show();return;}Intent in=new Intent(this,Library2WebPlayerActivity.class);in.putExtra("url",url);in.putExtra("title",item.optString("name","فيلم"));in.putExtra("extension",item.optString("ext","mp4"));startActivity(in);}
}
