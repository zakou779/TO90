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
    private static final int CATALOG_PAGES=4;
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
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(0xFF090914);getWindow().setNavigationBarColor(0xFF090914);String initial=getIntent().getStringExtra("initial_section");if("series".equals(initial)||"animes".equals(initial))section=initial;build();loadList();}
    private void build(){
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(14),dp(12),dp(14),dp(14));root.setBackgroundColor(0xFF090914);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        Button back=btn("‹ رجوع");top.addView(back,new LinearLayout.LayoutParams(dp(82),dp(44)));back.setOnClickListener(v->finish());
        TextView brand=txt("ZKARIA  •  مكتبة المشاهدة",18,Color.WHITE,true);brand.setPadding(dp(12),0,0,0);top.addView(brand);root.addView(top);
        LinearLayout hero=new LinearLayout(this);hero.setOrientation(1);hero.setPadding(dp(16),dp(16),dp(16),dp(16));
        GradientDrawable heroBg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xFF3B176B,0xFF172B5A,0xFF171326});heroBg.setCornerRadius(dp(20));heroBg.setStroke(dp(1),0xFF68439B);hero.setBackground(heroBg);
        hero.addView(txt("ZAKARIA  •  STREAMING",10,0xFFE1C8FF,true));
        TextView heroTitle=txt("اكتشف عالماً من الترفيه",22,Color.WHITE,true);heroTitle.setPadding(0,dp(7),0,dp(5));hero.addView(heroTitle);
        hero.addView(txt("أفلام ومسلسلات وأنمي من مكتبتك",12,0xFFD1C9E7,false));
        LinearLayout.LayoutParams heroP=new LinearLayout.LayoutParams(-1,-2);heroP.topMargin=dp(14);root.addView(hero,heroP);
        HorizontalScrollView hsv=new HorizontalScrollView(this);hsv.setHorizontalScrollBarEnabled(false);bar=new LinearLayout(this);bar.setPadding(0,dp(12),0,dp(10));
        String[] labels={"🎬 الأفلام","📺 المسلسلات","🎌 الأنمي"};
        String[] keys={"movies","series","animes"};
        for(int i=0;i<keys.length;i++){final String k=keys[i];Button b=btn(labels[i]);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(44));p.setMargins(0,0,dp(8),0);bar.addView(b,p);b.setOnClickListener(v->{section=k;page=1;loadList();});}
        hsv.addView(bar);root.addView(hsv);
        search=new EditText(this);search.setSingleLine(true);search.setTextColor(Color.WHITE);search.setHintTextColor(0xFF9B93AE);search.setHint("ابحث عن فيلم أو مسلسل أو أنمي");search.setPadding(dp(14),0,dp(14),0);search.setBackground(bg(0xFF191526,14));root.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));
        Button find=btn("بحث");root.addView(find,new LinearLayout.LayoutParams(-1,dp(43)));find.setOnClickListener(v->doSearch(search.getText().toString().trim()));
        status=txt("جاري الاتصال...",12,0xFFBDB5D0,false);status.setPadding(0,dp(10),0,dp(8));root.addView(status);
        ScrollView scroll=new ScrollView(this);content=new LinearLayout(this);content.setOrientation(1);scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        addBottomNavigation();
        setContentView(root);
    }
    private void addBottomNavigation(){
        LinearLayout nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER);nav.setPadding(dp(4),dp(6),dp(4),dp(6));GradientDrawable nbg=new GradientDrawable();nbg.setColor(0xFF11101D);nbg.setCornerRadius(dp(18));nbg.setStroke(dp(1),0xFF302448);nav.setBackground(nbg);
        String[] labels={"⌂\nالرئيسية","▣\nالأفلام","▤\nالمسلسلات","✦\nالأنمي","◉\nالقنوات"};String[] keys={"home","movies","series","animes","live"};
        for(int i=0;i<labels.length;i++){final int tab=i;TextView item=txt(labels[i],10,((i==1&&section.equals("movies"))||(i==2&&section.equals("series"))||(i==3&&section.equals("animes")))?0xFFC69BFF:0xFFAAA4BC,true);item.setGravity(Gravity.CENTER);item.setPadding(dp(2),dp(5),dp(2),dp(5));nav.addView(item,new LinearLayout.LayoutParams(0,dp(48),1));item.setOnClickListener(v->{if(tab==0||tab==4){finish();}else{section=keys[tab];page=1;loadList();}});}
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,-2);np.topMargin=dp(7);root.addView(nav,np);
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
    private void loadList(){
        final String sec=section;final int start=page;
        async("تحميل مكتبة المحتوى...",()->{
            JSONArray combined=new JSONArray();HashSet<String> seen=new HashSet<>();JSONObject first=null;
            for(int offset=0;offset<CATALOG_PAGES;offset++){
                int pg=start+offset;
                String ep=sec.equals("movies")?"genres/movies/all/"+TOKEN+"?page="+pg:sec.equals("series")?"genres/series/all/"+TOKEN+"?page="+pg:"genres/animes/all/"+TOKEN+"?page="+pg;
                JSONObject response=get(ep);if(first==null)first=response;
                JSONArray items=response.optJSONArray("data");if(items==null||items.length()==0)break;
                for(int i=0;i<items.length();i++){
                    JSONObject item=items.optJSONObject(i);if(item==null)continue;
                    boolean anime=item.optInt("is_anime",0)==1;
                    if((sec.equals("series")||sec.equals("animes")) && (sec.equals("animes")!=anime))continue;
                    String key=item.optString("type",sec)+":"+item.optString("id",item.optString("title",item.optString("name","")));
                    if(seen.add(key))combined.put(item);
                }
            }
            JSONObject result=first==null?new JSONObject():new JSONObject(first.toString());
            result.put("data",rankPopular(combined));result.put("_loaded_pages",Math.min(CATALOG_PAGES,Math.max(1,combined.length())));return result;
        });
    }
    private JSONArray rankPopular(JSONArray source){
        ArrayList<JSONObject> items=new ArrayList<>();
        for(int i=0;i<source.length();i++){JSONObject o=source.optJSONObject(i);if(o!=null)items.add(o);}
        Collections.sort(items,(a,b)->Double.compare(popularityScore(b),popularityScore(a)));
        JSONArray out=new JSONArray();for(JSONObject o:items)out.put(o);return out;
    }
    private double popularityScore(JSONObject o){
        String[] keys={"popularity","vote_average","rating","imdb_rating","views","view_count","likes","favorites","vote_count"};
        double score=0;for(String k:keys){Object v=o.opt(k);if(v instanceof Number){double n=((Number)v).doubleValue();double weight=k.equals("popularity")||k.contains("views")?1.0:k.equals("vote_count")?0.0001:2.0;score+=n*weight;}}
        return score;
    }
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
    private void renderItems(JSONArray a,boolean searchMode){
        if(a==null||a.length()==0){status.setText("لا توجد نتائج.");return;}
        TextView shelfTitle=txt(searchMode?"نتائج البحث":"الأكثر شهرة • مكتبة واسعة",17,Color.WHITE,true);shelfTitle.setPadding(0,dp(5),0,dp(10));content.addView(shelfTitle);
        HorizontalScrollView shelf=new HorizontalScrollView(this);shelf.setHorizontalScrollBarEnabled(false);shelf.setFillViewport(false);
        LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setPadding(dp(2),dp(2),dp(2),dp(10));shelf.addView(row);content.addView(shelf,new LinearLayout.LayoutParams(-1,-2));
        for(int i=0;i<a.length();i++){
            JSONObject item=a.optJSONObject(i);if(item==null)continue;
            String name=item.optString("title",item.optString("name","بدون عنوان"));int id=item.optInt("id",-1);String poster=item.optString("poster_path","");String type=item.optString("type","");
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(7),dp(7),dp(7),dp(8));card.setBackground(bg(0xFF191526,13));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(142),dp(246));cp.setMargins(0,0,dp(10),0);row.addView(card,cp);
            ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setBackground(bg(0xFF29213A,9));card.addView(image,new LinearLayout.LayoutParams(-1,dp(174)));loadImage(poster,image);
            TextView title=txt(name,13,Color.WHITE,true);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setPadding(dp(2),dp(7),dp(2),dp(2));card.addView(title);
            TextView kind=txt(searchMode?type:section.equals("movies")?"فيلم":section.equals("series")?"مسلسل":"أنمي",11,0xFFB8B0CC,false);card.addView(kind);
            View.OnClickListener click=v->{if(id>=0){String t=type;if(t.isEmpty())t=section.equals("movies")?"movie":section.equals("animes")?"anime":"serie";openDetail(t,id);}};card.setOnClickListener(click);
        }
    }
    private void addPaging(){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);Button prev=btn("السابق"),next=btn("تحميل المزيد");row.addView(prev);row.addView(next);content.addView(row);prev.setOnClickListener(v->{if(page>1){page=Math.max(1,page-CATALOG_PAGES);loadList();}});next.setOnClickListener(v->{page+=CATALOG_PAGES;loadList();});}
    private void openDetail(String type,int id){async("تحميل التفاصيل...",()->{section=type.equals("anime")?"animes":type.equals("serie")?"series":"movies";JSONObject o=get(type.equals("movie")?"media/detail/"+id+"/"+TOKEN:type.equals("anime")?"animes/show/"+id+"/"+TOKEN:"series/show/"+id+"/"+TOKEN);return o;});}
    private void renderMovie(JSONObject o){content.removeAllViews();content.addView(txt(o.optString("title","فيلم"),22,Color.WHITE,true));addPoster(o.optString("poster_path",""));content.addView(txt(o.optString("overview","لا يوجد وصف"),14,0xFFD0C9DE,false));content.addView(txt("روابط المشاهدة والسيرفرات",17,Color.WHITE,true));JSONArray vids=o.optJSONArray("videos");addVideoButtons(vids);}
    private void renderShow(JSONObject o,boolean anime){content.removeAllViews();content.addView(txt(o.optString("name",""),22,Color.WHITE,true));addPoster(o.optString("poster_path",""));content.addView(txt(o.optString("overview","لا يوجد وصف"),14,0xFFD0C9DE,false));JSONArray seasons=o.optJSONArray("seasons");if(seasons==null||seasons.length()==0){content.addView(txt("لا توجد مواسم متاحة.",13,0xFFB8B0CC,false));return;}for(int i=0;i<seasons.length();i++){JSONObject s=seasons.optJSONObject(i);if(s==null)continue;int id=s.optInt("id");Button b=btn(s.optString("name","الموسم "+(i+1)));content.addView(b,new LinearLayout.LayoutParams(-1,dp(48)));b.setOnClickListener(v->loadSeason(id,anime));}}
    private void loadSeason(int id,boolean anime){async("تحميل الحلقات...",()->{JSONObject o=get(anime?"animes/seasons/"+id+"/"+TOKEN+"?page=1":"series/season/"+id+"/"+TOKEN);JSONArray a=o.optJSONArray("episodes");if(a==null)a=o.optJSONArray("data");return a==null?new JSONArray():a;});}
    private void renderEpisodes(JSONArray a,boolean unused,int ignored){if(a==null||a.length()==0){status.setText("لا توجد حلقات.");return;}content.removeAllViews();for(int i=0;i<a.length();i++){JSONObject ep=a.optJSONObject(i);if(ep==null)continue;LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(12),dp(10),dp(12),dp(10));box.setBackground(bg(0xFF191526,12));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(8);content.addView(box,p);box.addView(txt(ep.optString("name","حلقة "+(i+1)),15,Color.WHITE,true));addVideoButtonsTo(box,ep.optJSONArray("videos"));}}
    private void addVideoButtons(JSONArray a){addVideoButtonsTo(content,a);}
    private void addVideoButtonsTo(LinearLayout target,JSONArray a){if(a==null||a.length()==0){target.addView(txt("لا توجد روابط مشاهدة في الاستجابة.",13,0xFFB8B0CC,false));return;}for(int i=0;i<a.length();i++){JSONObject v=a.optJSONObject(i);if(v==null)continue;String url=v.optString("link","");String server=v.optString("server","سيرفر "+(i+1));Button b=btn("▶ "+server);target.addView(b,new LinearLayout.LayoutParams(-1,dp(46)));b.setOnClickListener(w->play(url,server));}}
    private void play(String url,String server){if(url==null||url.trim().isEmpty())return;try{if(isDirect(url)){JSONArray a=new JSONArray();JSONObject v=new JSONObject();v.put("serverName",server);v.put("url",url);a.put(v);Intent in=new Intent(this,PlayerActivity.class);in.putExtra("channel_name",server);in.putExtra("servers",a.toString());startActivity(in);}else{Intent in=new Intent(this,WebPlayerActivity.class);in.putExtra("url",url);in.putExtra("title",server);startActivity(in);}}catch(Exception e){status.setText("خطأ: "+e.getMessage());}}
    private boolean isDirect(String u){String x=u.toLowerCase(Locale.ROOT);return x.matches("(?s).*\\.(m3u8|mp4|m4v|webm|mpd|mp3|aac)(\\?.*)?$")||x.contains(".m3u8?")||x.contains("type=m3u8")||x.contains("format=mp4");}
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
