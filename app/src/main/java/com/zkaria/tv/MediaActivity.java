package com.zkaria.tv;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.net.*;
import java.io.*;
import java.util.*;
import android.util.LruCache;

public class MediaActivity extends Activity {
    private static final String BASE="https://fashd.com/faselhd15/public/api";
    private static final String TOKEN="p2lbgWkFrykA4QyUmpHihzmc5BNzIABq";
    private static final String AUTH="Bearer AuHLIRR82MvrdTTeaQKUxdA7mlNuk0WD6NnX2ffpn0wqeMP5zwkCClOHClRIbCFf";
    private static final String UA="EasyPlex (Android 10; STK-LX1; HUAWEI HWSTK-HF; ar)";
    private LinearLayout root,content,bar;
    private TextView status,heading;
    private EditText search;
    private int page=1;
    private String section="movies";
    private int purple=0xFF7C3AED;
    private volatile HttpURLConnection activeConnection;
    private volatile Thread activeTask;
    private static final LruCache<String,Bitmap> IMAGE_CACHE = new LruCache<String,Bitmap>(6*1024*1024) {
        @Override protected int sizeOf(String key,Bitmap value){return value.getByteCount();}
    };
    public static void clearImageCache(){IMAGE_CACHE.evictAll();}
    private int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    private TextView txt(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,1);return t;}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),0xFF35264F);return d;}
    private Button btn(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setTextSize(13);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(purple));return b;}
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(0xFF090914);getWindow().setNavigationBarColor(0xFF090914);build();loadList();}
    private void build(){
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(14),dp(12),dp(14),dp(14));root.setBackgroundColor(0xFF090914);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        Button back=btn("‹ رجوع");top.addView(back,new LinearLayout.LayoutParams(dp(82),dp(44)));back.setOnClickListener(v->finish());
        TextView brand=txt("ZKARIA  •  مكتبة المشاهدة",18,Color.WHITE,true);brand.setPadding(dp(12),0,0,0);top.addView(brand);root.addView(top);
        TextView hero=txt("الأفلام والمسلسلات والأنمي",22,Color.WHITE,true);hero.setPadding(0,dp(20),0,dp(5));root.addView(hero);
        TextView desc=txt("المحتوى والصور وروابط المشاهدة من API المرفق",12,0xFFB8B0CC,false);root.addView(desc);
        HorizontalScrollView hsv=new HorizontalScrollView(this);hsv.setHorizontalScrollBarEnabled(false);bar=new LinearLayout(this);bar.setPadding(0,dp(12),0,dp(10));
        String[] labels={"🎬 الأفلام","📺 المسلسلات","🎌 الأنمي"};
        String[] keys={"movies","series","animes"};
        for(int i=0;i<keys.length;i++){final String k=keys[i];Button b=btn(labels[i]);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(44));p.setMargins(0,0,dp(8),0);bar.addView(b,p);b.setOnClickListener(v->{section=k;page=1;loadList();});}
        hsv.addView(bar);root.addView(hsv);
        search=new EditText(this);search.setSingleLine(true);search.setTextColor(Color.WHITE);search.setHintTextColor(0xFF9B93AE);search.setHint("ابحث عن فيلم أو مسلسل أو أنمي");search.setPadding(dp(14),0,dp(14),0);search.setBackground(bg(0xFF191526,14));root.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));
        Button find=btn("بحث");root.addView(find,new LinearLayout.LayoutParams(-1,dp(43)));find.setOnClickListener(v->doSearch(search.getText().toString().trim()));
        status=txt("جاري الاتصال...",12,0xFFBDB5D0,false);status.setPadding(0,dp(10),0,dp(8));root.addView(status);
        ScrollView scroll=new ScrollView(this);content=new LinearLayout(this);content.setOrientation(1);scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
    }
    private JSONObject get(String path)throws Exception{
        android.content.SharedPreferences cache=getSharedPreferences("media_api_cache",0);
        String key="j_"+Integer.toHexString(path.hashCode());
        String cached=cache.getString(key,null);
        long cachedAt=cache.getLong(key+"_time",0L);
        if(cached!=null && System.currentTimeMillis()-cachedAt<180000L){
            try{return new JSONObject(cached);}catch(Exception ignored){}
        }
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+"/"+path).openConnection();
        activeConnection=c;
        c.setConnectTimeout(15000);c.setReadTimeout(20000);c.setRequestProperty("Accept","application/json");c.setRequestProperty("authorization",AUTH);c.setRequestProperty("user-agent",UA);c.setRequestProperty("packagename","com.flech.mathquiz");
        try {
            int code=c.getResponseCode();InputStream in=(code>=200&&code<300)?c.getInputStream():c.getErrorStream();
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            if(in!=null){byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0)out.write(buf,0,n);in.close();}
            String body=out.toString("UTF-8");
            if(code<200||code>=300)throw new Exception("HTTP "+code);
            if(body.length()<450000)cache.edit().putString(key,body).putLong(key+"_time",System.currentTimeMillis()).apply();
            return new JSONObject(body);
        } catch(Exception networkError) {
            if(cached!=null){try{return new JSONObject(cached);}catch(Exception ignored){}}
            throw networkError;
        } finally {c.disconnect();if(activeConnection==c)activeConnection=null;}
    }
    private void async(String label,Work work){
        if(activeTask!=null)activeTask.interrupt();
        if(activeConnection!=null)activeConnection.disconnect();
        status.setText("⏳ "+label);content.removeAllViews();
        Thread task=new Thread(()->{try{Object o=work.run();if(!isFinishing())runOnUiThread(()->{if(!isFinishing()){status.setText("● تم الاتصال");show(o);}});}
            catch(Exception e){if(!isFinishing())runOnUiThread(()->{if(!isFinishing())status.setText("تعذر الاتصال. تحقق من الإنترنت أو حاول مجدداً.");});}});
        activeTask=task;task.start();
    }
    interface Work{Object run()throws Exception;}
    private void loadList(){final String sec=section;final int pg=page;async("تحميل المحتوى...",()->{String ep=sec.equals("movies")?"genres/movies/all/"+TOKEN+"?page="+pg:sec.equals("series")?"genres/series/all/"+TOKEN+"?page="+pg:"genres/animes/all/"+TOKEN+"?page="+pg;return get(ep);});}
    private void doSearch(String q){if(q.isEmpty()){status.setText("اكتب اسم ما تريد البحث عنه");return;}async("البحث...",()->get("search/"+URLEncoder.encode(q,"UTF-8").replace("+","%20")+"|vide/"+TOKEN));}
    private void show(Object result){
        content.removeAllViews();
        if(result instanceof JSONArray){renderEpisodes((JSONArray)result,false,0);return;}
        if(result instanceof JSONObject){JSONObject o=(JSONObject)result;
            if(o.has("search")){JSONArray a=o.optJSONArray("search");renderItems(a,true);return;}
            if(o.has("data")){JSONArray a=o.optJSONArray("data");if(a!=null){if(section.equals("series")||section.equals("animes")){JSONArray filtered=new JSONArray();for(int i=0;i<a.length();i++){JSONObject it=a.optJSONObject(i);if(it!=null){boolean anime=it.optInt("is_anime",0)==1;if(section.equals("animes")==anime)filtered.put(it);}}a=filtered;}renderItems(a,false);addPaging();return;}}
            if(o.has("videos")){renderMovie(o);return;}
            if(o.has("seasons")){renderShow(o,section.equals("animes"));return;}
            if(o.has("episodes")){renderEpisodes(o.optJSONArray("episodes"),false,0);return;}
        }
        status.setText("استجابة API غير متوقعة.");
    }
    private void renderItems(JSONArray a,boolean searchMode){if(a==null||a.length()==0){status.setText("لا توجد نتائج.");return;}for(int i=0;i<a.length();i++){JSONObject item=a.optJSONObject(i);if(item==null)continue;String name=item.optString("title",item.optString("name","بدون عنوان"));int id=item.optInt("id",-1);String poster=item.optString("poster_path","");String type=item.optString("type","");
            LinearLayout card=new LinearLayout(this);card.setGravity(Gravity.CENTER_VERTICAL);card.setPadding(dp(9),dp(8),dp(9),dp(8));card.setBackground(bg(0xFF191526,14));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(112));cp.bottomMargin=dp(9);content.addView(card,cp);
            ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setBackground(bg(0xFF29213A,8));card.addView(image,new LinearLayout.LayoutParams(dp(72),dp(96)));loadImage(poster,image);
            LinearLayout info=new LinearLayout(this);info.setOrientation(1);info.setPadding(dp(12),0,dp(5),0);card.addView(info,new LinearLayout.LayoutParams(0,-2,1));info.addView(txt(name,15,Color.WHITE,true));info.addView(txt(searchMode?type:section.equals("movies")?"فيلم":section.equals("series")?"مسلسل":"أنمي",12,0xFFB8B0CC,false));
            Button open=btn("التفاصيل");info.addView(open,new LinearLayout.LayoutParams(-2,dp(40)));View.OnClickListener click=v->{if(id<0)return;String t=type;if(t.isEmpty())t=section.equals("movies")?"movie":section.equals("animes")?"anime":"serie";openDetail(t,id);};card.setOnClickListener(click);open.setOnClickListener(click);
        }}
    private void addPaging(){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);Button prev=btn("السابق"),next=btn("التالي");row.addView(prev);row.addView(next);content.addView(row);prev.setOnClickListener(v->{if(page>1){page--;loadList();}});next.setOnClickListener(v->{page++;loadList();});}
    private void openDetail(String type,int id){async("تحميل التفاصيل...",()->{section=type.equals("anime")?"animes":type.equals("serie")?"series":"movies";JSONObject o=get(type.equals("movie")?"media/detail/"+id+"/"+TOKEN:type.equals("anime")?"animes/show/"+id+"/"+TOKEN:"series/show/"+id+"/"+TOKEN);return o;});}
    private void renderMovie(JSONObject o){
        content.removeAllViews();
        content.addView(txt(o.optString("title","فيلم"),22,Color.WHITE,true));
        addPoster(o.optString("poster_path",""));
        content.addView(txt(o.optString("overview","لا يوجد وصف"),14,0xFFD0C9DE,false));
        Button play=btn("▶ تشغيل الفيلم تلقائياً");
        content.addView(play,new LinearLayout.LayoutParams(-1,dp(50)));
        JSONArray vids=o.optJSONArray("videos");
        play.setOnClickListener(v->prepareAndPlay(vids,o.optString("title","فيلم")));
    }
    private void renderShow(JSONObject o,boolean anime){content.removeAllViews();content.addView(txt(o.optString("name",""),22,Color.WHITE,true));addPoster(o.optString("poster_path",""));content.addView(txt(o.optString("overview","لا يوجد وصف"),14,0xFFD0C9DE,false));JSONArray seasons=o.optJSONArray("seasons");if(seasons==null||seasons.length()==0){content.addView(txt("لا توجد مواسم متاحة.",13,0xFFB8B0CC,false));return;}for(int i=0;i<seasons.length();i++){JSONObject s=seasons.optJSONObject(i);if(s==null)continue;int id=s.optInt("id");Button b=btn(s.optString("name","الموسم "+(i+1)));content.addView(b,new LinearLayout.LayoutParams(-1,dp(48)));b.setOnClickListener(v->loadSeason(id,anime));}}
    private void loadSeason(int id,boolean anime){async("تحميل الحلقات...",()->{JSONObject o=get(anime?"animes/seasons/"+id+"/"+TOKEN+"?page=1":"series/season/"+id+"/"+TOKEN);JSONArray a=o.optJSONArray("episodes");if(a==null)a=o.optJSONArray("data");return a==null?new JSONArray():a;});}
    private void renderEpisodes(JSONArray a,boolean unused,int ignored){
        if(a==null||a.length()==0){status.setText("لا توجد حلقات.");return;}
        content.removeAllViews();
        for(int i=0;i<a.length();i++){
            JSONObject ep=a.optJSONObject(i);if(ep==null)continue;
            LinearLayout box=new LinearLayout(this);box.setOrientation(1);
            box.setPadding(dp(12),dp(10),dp(12),dp(10));box.setBackground(bg(0xFF191526,12));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(8);content.addView(box,p);
            String episodeName=ep.optString("name","حلقة "+(i+1));
            box.addView(txt(episodeName,15,Color.WHITE,true));
            Button play=btn("▶ تشغيل الحلقة تلقائياً");
            box.addView(play,new LinearLayout.LayoutParams(-1,dp(46)));
            JSONArray videos=ep.optJSONArray("videos");
            play.setOnClickListener(v->prepareAndPlay(videos,episodeName));
        }
    }

    /** Resolve every available source in the background; only successful direct streams reach Media3. */
    private void prepareAndPlay(JSONArray videos,String mediaTitle){
        if(videos==null||videos.length()==0){status.setText("لا توجد مصادر تشغيل لهذا المحتوى.");return;}
        status.setText("⏳ جاري تجربة السيرفرات تلقائياً...");
        new Thread(()->{
            JSONArray playable=new JSONArray();
            JSONArray failed=new JSONArray();
            for(int i=0;i<videos.length();i++){
                JSONObject source=videos.optJSONObject(i);if(source==null)continue;
                String name=source.optString("server","سيرفر "+(i+1));
                String url=source.optString("link","").trim();
                if(url.isEmpty()){failed.put(name);continue;}
                try{
                    JSONObject resolved;
                    if(isDirect(url)){
                        resolved=new JSONObject();resolved.put("url",url);
                        resolved.put("referer",source.optString("referer",""));
                        resolved.put("userAgent",source.optString("userAgent",""));
                    }else resolved=ServerResolver.resolve(this,url);
                    String direct=resolved.optString("url","");
                    if(!isDirect(direct))throw new Exception("not direct");
                    JSONObject item=new JSONObject();
                    item.put("serverName",name);item.put("url",direct);
                    JSONObject headers=new JSONObject();
                    String ref=resolved.optString("referer","");String ua=resolved.optString("userAgent","");
                    if(!ref.isEmpty())headers.put("Referer",ref);
                    if(!ua.isEmpty())headers.put("User-Agent",ua);
                    item.put("headers",headers);playable.put(item);
                }catch(Exception failure){failed.put(name);}
                final int tried=i+1,total=videos.length();
                runOnUiThread(()->{if(!isFinishing())status.setText("⏳ فحص السيرفرات "+tried+"/"+total);});
            }
            runOnUiThread(()->{
                if(isFinishing())return;
                if(playable.length()==0){
                    StringBuilder report=new StringBuilder("لم ينجح أي سيرفر في استخراج رابط مباشر.\nالسيرفرات التي تحتاج تحديثاً:\n");
                    for(int i=0;i<failed.length();i++)report.append("• ").append(failed.optString(i)).append("\n");
                    status.setText(report.toString());
                    return;
                }
                Intent in=new Intent(this,PlayerActivity.class);
                in.putExtra("channel_name",mediaTitle);
                in.putExtra("servers",playable.toString());
                in.putExtra("auto_failover",true);
                in.putExtra("failed_servers",failed.toString());
                startActivity(in);
            });
        },"ZAKARIA-AutoServers").start();
    }
    private boolean isDirect(String u){if(u==null)return false;String x=u.toLowerCase(Locale.ROOT);return x.matches("(?s).*\\.(m3u8|mp4|m4v|webm|mpd|mp3|aac)(\\?.*)?$")||x.contains(".m3u8?")||x.contains("type=m3u8")||x.contains("format=mp4");}
    private void addPoster(String u){ImageView im=new ImageView(this);im.setScaleType(ImageView.ScaleType.CENTER_CROP);content.addView(im,new LinearLayout.LayoutParams(dp(150),dp(210)));loadImage(u,im);}
    private void loadImage(String u,ImageView im){
        if(u==null||!(u.startsWith("http://")||u.startsWith("https://")))return;
        Bitmap cached=IMAGE_CACHE.get(u);if(cached!=null){im.setImageBitmap(cached);return;}
        im.setTag(u);new Thread(()->{HttpURLConnection c=null;try{
            c=(HttpURLConnection)new URL(u).openConnection();c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setInstanceFollowRedirects(true);
            Bitmap b=BitmapFactory.decodeStream(c.getInputStream());if(b!=null){IMAGE_CACHE.put(u,b);Bitmap result=b;runOnUiThread(()->{if(u.equals(im.getTag()))im.setImageBitmap(result);});}
        }catch(Exception ignored){}finally{if(c!=null)c.disconnect();}}).start();
    }
    @Override protected void onDestroy(){if(activeTask!=null)activeTask.interrupt();if(activeConnection!=null)activeConnection.disconnect();super.onDestroy();}
}
