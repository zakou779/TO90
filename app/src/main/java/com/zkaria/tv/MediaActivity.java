package com.zkaria.tv;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.util.LruCache;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.*;
import java.io.*;
import java.util.*;

/** Movie, series and anime discovery. API paths and authentication are retained from the source project. */
public class MediaActivity extends Activity {
    private static final String BASE="https://fashd.com/faselhd15/public/api";
    private static final String TOKEN="p2lbgWkFrykA4QyUmpHihzmc5BNzIABq";
    private static final String AUTH="Bearer AuHLIRR82MvrdTTeaQKUxdA7mlNuk0WD6NnX2ffpn0wqeMP5zwkCClOHClRIbCFf";
    private static final String UA="EasyPlex (Android 10; STK-LX1; HUAWEI HWSTK-HF; ar)";
    private static final int BG=0xFF080A12, CARD=0xFF171923, RED=0xFF6255D9, GOLD=0xFFFFC46B, MUTED=0xFFB6B5C4;

    private LinearLayout root,content,bar,genreBar;
    private ScrollView mediaScroll;
    private TextView status;
    private EditText search;
    private Object currentPageData;
    private final ArrayDeque<PageSnapshot> pageHistory=new ArrayDeque<>();
    private static final class PageSnapshot {
        final Object data; final String section; final int scrollY,page;
        PageSnapshot(Object d,String s,int y,int p){data=d;section=s;scrollY=y;page=p;}
    }
    private int page=1,selectedEpisodeIndex=0,requestGeneration=0;
    private String section="movies",selectedGenre="الكل";
    private boolean searchMode=false,loadingMore=false,hasMore=true;
    private JSONArray currentCatalog=new JSONArray(),currentEpisodes=new JSONArray();
    private JSONObject currentSeriesDetail;
    private final Handler carouselHandler=new Handler(Looper.getMainLooper());
    private final ArrayList<JSONObject> featuredItems=new ArrayList<>();
    private int featuredIndex=0;
    private ImageView featuredImage;
    private TextView featuredTitle,featuredPosition;
    private Runnable carouselRunnable;
    private volatile HttpURLConnection activeConnection;
    private volatile Thread activeTask;
    private static final LruCache<String,Bitmap> IMAGE_CACHE=new LruCache<String,Bitmap>(8*1024*1024){
        @Override protected int sizeOf(String key,Bitmap value){return value.getByteCount();}
    };
    public static void clearImageCache(){IMAGE_CACHE.evictAll();}

    private int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    private TextView txt(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private GradientDrawable bg(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    private Button btn(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setTextSize(13);b.setMinHeight(dp(42));b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(RED));return b;}

    @Override public void onCreate(Bundle b){
        super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        section=getIntent().getStringExtra("section");if(section==null||(!section.equals("movies")&&!section.equals("series")&&!section.equals("animes")))section="movies";
        build();loadList();
    }

    private void build(){
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(14),dp(10),dp(14),dp(10));root.setBackgroundColor(BG);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        Button back=btn("‹");back.setTextSize(23);back.setBackgroundTintList(android.content.res.ColorStateList.valueOf(CARD));top.addView(back,new LinearLayout.LayoutParams(dp(48),dp(44)));back.setOnClickListener(v->navigateBack());
        LinearLayout brand=new LinearLayout(this);brand.setOrientation(1);brand.setPadding(dp(10),0,0,0);
        brand.addView(txt("ZAKARIA TV",19,Color.WHITE,true));brand.addView(txt("مكتبة المشاهدة",10,MUTED,false));top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView searchIcon=txt("⌕",28,GOLD,true);searchIcon.setPadding(dp(12),0,dp(4),0);top.addView(searchIcon);root.addView(top);

        HorizontalScrollView tabsScroll=new HorizontalScrollView(this);tabsScroll.setHorizontalScrollBarEnabled(false);
        bar=new LinearLayout(this);bar.setPadding(0,dp(12),0,dp(9));
        addTab("أفلام","movies");addTab("مسلسلات","series");addTab("أنمي","animes");tabsScroll.addView(bar);root.addView(tabsScroll);

        search=new EditText(this);search.setSingleLine(true);search.setTextColor(Color.WHITE);search.setHintTextColor(0xFF898A99);
        search.setHint("ابحث عن فيلم أو مسلسل...");search.setPadding(dp(14),0,dp(14),0);search.setBackground(bg(CARD,14,0xFF303341));
        root.addView(search,new LinearLayout.LayoutParams(-1,dp(46)));
        Button find=btn("بحث");LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,dp(40));fp.topMargin=dp(6);root.addView(find,fp);find.setOnClickListener(v->doSearch(search.getText().toString().trim()));
        search.setOnEditorActionListener((v,action,event)->{doSearch(search.getText().toString().trim());return true;});

        HorizontalScrollView genresScroll=new HorizontalScrollView(this);genresScroll.setHorizontalScrollBarEnabled(false);
        genreBar=new LinearLayout(this);genreBar.setPadding(0,dp(10),0,dp(7));genresScroll.addView(genreBar);root.addView(genresScroll);
        status=txt("جاري تحميل المكتبة...",11,MUTED,false);status.setPadding(dp(2),dp(3),0,dp(7));root.addView(status);
        mediaScroll=new ScrollView(this);mediaScroll.setFillViewport(false);mediaScroll.setClipToPadding(false);
        content=new LinearLayout(this);content.setOrientation(1);content.setPadding(0,0,0,dp(18));mediaScroll.addView(content);
        root.addView(mediaScroll,new LinearLayout.LayoutParams(-1,0,1));
        mediaScroll.setOnScrollChangeListener((View v,int x,int y,int ox,int oy)->{
            if(!searchMode&&!loadingMore&&hasMore&&y+mediaScroll.getHeight()>=content.getHeight()-dp(420))loadMore();
        });
        setContentView(root);renderTabs();
    }

    private void addTab(String label,String key){Button b=btn(label);b.setTag(key);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(42));p.setMargins(0,0,dp(7),0);bar.addView(b,p);b.setOnClickListener(v->{section=key;page=1;searchMode=false;selectedGenre="الكل";pageHistory.clear();currentPageData=null;search.setText("");loadList();renderTabs();});}
    private void renderTabs(){for(int i=0;i<bar.getChildCount();i++){View v=bar.getChildAt(i);if(v instanceof Button){String key=String.valueOf(v.getTag());((Button)v).setBackgroundTintList(android.content.res.ColorStateList.valueOf(key.equals(section)?RED:0xFF282B36));}}}

    private JSONObject get(String path)throws Exception{
        android.content.SharedPreferences cache=getSharedPreferences("media_api_cache",0);
        String key="j_"+Integer.toHexString(path.hashCode());String cached=cache.getString(key,null);long cachedAt=cache.getLong(key+"_time",0L);
        if(cached!=null&&System.currentTimeMillis()-cachedAt<180000L){try{return new JSONObject(cached);}catch(Exception ignored){}}
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+"/"+path).openConnection();activeConnection=c;
        c.setConnectTimeout(15000);c.setReadTimeout(20000);c.setRequestProperty("Accept","application/json");c.setRequestProperty("authorization",AUTH);c.setRequestProperty("user-agent",UA);c.setRequestProperty("packagename","com.flech.mathquiz");
        try{int code=c.getResponseCode();InputStream in=(code>=200&&code<300)?c.getInputStream():c.getErrorStream();ByteArrayOutputStream out=new ByteArrayOutputStream();
            if(in!=null){byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0)out.write(buf,0,n);in.close();}String body=out.toString("UTF-8");
            if(code<200||code>=300)throw new Exception("HTTP "+code);if(body.length()<450000)cache.edit().putString(key,body).putLong(key+"_time",System.currentTimeMillis()).apply();return new JSONObject(body);
        }catch(Exception e){if(cached!=null){try{return new JSONObject(cached);}catch(Exception ignored){}}throw e;}
        finally{c.disconnect();if(activeConnection==c)activeConnection=null;}
    }

    private void async(String label,Work work){
        if(activeTask!=null)activeTask.interrupt();if(activeConnection!=null)activeConnection.disconnect();
        final int generation=++requestGeneration;loadingMore=false;
        status.setText("⏳ "+label);content.removeAllViews();
        Thread task=new Thread(()->{try{Object result=work.run();if(!isFinishing())runOnUiThread(()->{if(!isFinishing()&&generation==requestGeneration){status.setText("● تم تحميل البيانات");show(result);}});}
            catch(Exception e){if(!isFinishing())runOnUiThread(()->{if(!isFinishing()&&generation==requestGeneration)status.setText("تعذر الاتصال بالمكتبة. حاول مجدداً.");});}},"ZK-MEDIA-LOAD");activeTask=task;task.start();
    }
    interface Work{Object run()throws Exception;}
    private String listEndpoint(int pg){return section.equals("movies")?"genres/movies/all/"+TOKEN+"?page="+pg:section.equals("series")?"genres/series/all/"+TOKEN+"?page="+pg:"genres/animes/all/"+TOKEN+"?page="+pg;}
    private void loadList(){page=1;hasMore=true;loadingMore=false;searchMode=false;currentCatalog=new JSONArray();async("تحميل "+sectionLabel()+"...",()->get(listEndpoint(1)));}
    private String sectionLabel(){return section.equals("movies")?"الأفلام":section.equals("series")?"المسلسلات":"الأنمي";}
    private void doSearch(String q){if(q.isEmpty()){status.setText("اكتب اسم الفيلم أو المسلسل للبحث");return;}searchMode=true;page=1;selectedGenre="الكل";async("البحث عن "+q+"...",()->get("search/"+URLEncoder.encode(q,"UTF-8").replace("+","%20")+"|vide/"+TOKEN));}

    private void show(Object result){
        currentPageData=result;content.removeAllViews();
        if(result instanceof JSONArray){currentEpisodes=(JSONArray)result;renderEpisodeBrowser();return;}
        if(!(result instanceof JSONObject)){status.setText("استجابة غير متوقعة من المكتبة.");return;}
        JSONObject o=(JSONObject)result;
        if(o.has("search")){searchMode=true;currentCatalog=o.optJSONArray("search");if(currentCatalog==null)currentCatalog=new JSONArray();renderCatalog();return;}
        if(o.has("data")){JSONArray a=o.optJSONArray("data");if(a!=null){if(section.equals("series")||section.equals("animes")){JSONArray filtered=new JSONArray();for(int i=0;i<a.length();i++){JSONObject it=a.optJSONObject(i);if(it!=null){boolean anime=it.optInt("is_anime",0)==1;if(section.equals("animes")==anime)filtered.put(it);}}a=filtered;}currentCatalog=a;hasMore=a.length()>0;renderCatalog();return;}}
        if(o.has("videos")){renderMovie(o);return;}
        if(o.has("seasons")){renderShow(o,section.equals("animes"));return;}
        if(o.has("episodes")){currentEpisodes=o.optJSONArray("episodes");renderEpisodeBrowser();return;}
        status.setText("لم نتعرف على شكل بيانات المحتوى.");
    }

    private void renderCatalog(){
        content.removeAllViews();renderGenreChips();
        ArrayList<JSONObject> filtered=new ArrayList<>();
        for(int i=0;i<currentCatalog.length();i++){JSONObject item=currentCatalog.optJSONObject(i);if(item!=null&&(selectedGenre.equals("الكل")||itemHasGenre(item,selectedGenre)))filtered.add(item);}
        if(filtered.isEmpty()){content.addView(emptyState(searchMode?"لا توجد نتائج بحث":"لا توجد عناصر ضمن هذا التصنيف"));return;}
        addFeaturedCard(filtered);
        TextView heading=txt(searchMode?"نتائج البحث":"اكتشف "+sectionLabel(),17,Color.WHITE,true);heading.setPadding(dp(2),dp(16),0,dp(10));content.addView(heading);
        for(int i=0;i<filtered.size();i+=2){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.TOP);content.addView(row,new LinearLayout.LayoutParams(-1,-2));
            addPosterCard(row,filtered.get(i));if(i+1<filtered.size())addPosterCard(row,filtered.get(i+1));else row.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));}
        status.setText(filtered.size()+" عنصر معروض • يتم تحميل المزيد تلقائياً أثناء التمرير");
        if(!searchMode && hasMore){
            mediaScroll.post(()->{ if(!isFinishing() && !loadingMore && hasMore && content.getHeight() <= mediaScroll.getHeight()+dp(100)) loadMore(); });
        }
    }

    private void addFeaturedCard(ArrayList<JSONObject> items){
        carouselHandler.removeCallbacksAndMessages(null);featuredItems.clear();
        for(int i=0;i<Math.min(items.size(),6);i++)featuredItems.add(items.get(i));featuredIndex=0;
        FrameLayout hero=new FrameLayout(this);hero.setBackground(bg(CARD,18,0xFF63313C));hero.setClipToOutline(true);
        featuredImage=new ImageView(this);featuredImage.setScaleType(ImageView.ScaleType.CENTER_CROP);hero.addView(featuredImage,new FrameLayout.LayoutParams(-1,dp(190)));
        LinearLayout shade=new LinearLayout(this);shade.setOrientation(1);shade.setGravity(Gravity.BOTTOM);shade.setPadding(dp(13),dp(10),dp(13),dp(10));
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x00101018,0xEA080A12}));
        shade.addView(txt("اختيارات ZAKARIA TV",10,GOLD,true));featuredTitle=txt("",19,Color.WHITE,true);featuredTitle.setMaxLines(2);shade.addView(featuredTitle);
        LinearLayout controls=new LinearLayout(this);controls.setGravity(Gravity.CENTER_VERTICAL);controls.setPadding(0,dp(5),0,0);
        Button previous=btn("‹");Button details=btn("التفاصيل  ›");Button next=btn("›");
        LinearLayout.LayoutParams arrow=new LinearLayout.LayoutParams(dp(42),dp(38));controls.addView(previous,arrow);
        LinearLayout.LayoutParams center=new LinearLayout.LayoutParams(0,dp(38),1);center.setMargins(dp(7),0,dp(7),0);controls.addView(details,center);
        controls.addView(next,new LinearLayout.LayoutParams(dp(42),dp(38)));
        shade.addView(controls);featuredPosition=txt("",10,0xFFE5DCE0,false);featuredPosition.setGravity(Gravity.CENTER);featuredPosition.setPadding(0,dp(4),0,0);shade.addView(featuredPosition);
        hero.addView(shade,new FrameLayout.LayoutParams(-1,-1));LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,dp(190));hp.bottomMargin=dp(4);content.addView(hero,hp);
        View.OnClickListener open=v->openFeatured();hero.setOnClickListener(open);details.setOnClickListener(open);
        previous.setOnClickListener(v->moveFeatured(-1));next.setOnClickListener(v->moveFeatured(1));
        updateFeaturedCard();
        carouselRunnable=new Runnable(){@Override public void run(){if(isFinishing()||featuredItems.size()<2)return;moveFeatured(1);carouselHandler.postDelayed(this,6500L);}};
        carouselHandler.postDelayed(carouselRunnable,6500L);
    }
    private void moveFeatured(int delta){if(featuredItems.isEmpty())return;featuredIndex=(featuredIndex+delta+featuredItems.size())%featuredItems.size();updateFeaturedCard();}
    private void updateFeaturedCard(){
        if(featuredItems.isEmpty())return;JSONObject item=featuredItems.get(featuredIndex);
        String name=item.optString("title",item.optString("name","عنوان غير متاح"));
        if(featuredTitle!=null)featuredTitle.setText(name);
        if(featuredPosition!=null)featuredPosition.setText((featuredIndex+1)+" / "+featuredItems.size());
        if(featuredImage!=null){featuredImage.setImageDrawable(null);loadImage(item.optString("backdrop_path",item.optString("poster_path","")),featuredImage);}
    }
    private void openFeatured(){
        if(featuredItems.isEmpty())return;JSONObject item=featuredItems.get(featuredIndex);int id=item.optInt("id",-1);if(id<0)return;
        String type=item.optString("type",section.equals("movies")?"movie":section.equals("animes")?"anime":"serie");openDetail(type,id);
    }

    private void addPosterCard(LinearLayout row,JSONObject item){
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(5),dp(5),dp(5),dp(8));card.setBackground(bg(CARD,14,0xFF292B38));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1);cp.setMargins(0,dp(4),dp(7),dp(8));row.addView(card,cp);
        ImageView poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.CENTER_CROP);poster.setBackground(bg(0xFF252633,9,0));card.addView(poster,new LinearLayout.LayoutParams(-1,dp(202)));
        loadImage(item.optString("poster_path",item.optString("backdrop_path","")),poster);
        String name=item.optString("title",item.optString("name","بدون عنوان"));TextView title=txt(name,13,Color.WHITE,true);title.setMaxLines(2);title.setPadding(dp(3),dp(8),dp(3),dp(2));card.addView(title);
        String year=item.optString("release_date",item.optString("first_air_date",""));if(year.length()>=4)year=year.substring(0,4);else year=sectionLabel();
        TextView meta=txt(year,10,MUTED,false);meta.setPadding(dp(3),0,0,0);card.addView(meta);
        card.setOnClickListener(v->{int id=item.optInt("id",-1);if(id<0)return;String type=item.optString("type",section.equals("movies")?"movie":section.equals("animes")?"anime":"serie");openDetail(type,id);});
    }

    private void renderGenreChips(){
        if(genreBar==null)return;genreBar.removeAllViews();LinkedHashSet<String> genres=new LinkedHashSet<>();genres.add("الكل");
        for(int i=0;i<currentCatalog.length();i++){JSONObject item=currentCatalog.optJSONObject(i);if(item==null)continue;genres.addAll(genresOf(item));}
        for(String genre:genres){Button b=btn(genre);b.setTextSize(11);b.setMinHeight(dp(36));b.setPadding(dp(12),0,dp(12),0);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(genre.equals(selectedGenre)?RED:0xFF292B37));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(36));p.setMargins(0,0,dp(6),0);genreBar.addView(b,p);b.setOnClickListener(v->{selectedGenre=genre;renderCatalog();});}
    }
    private Set<String> genresOf(JSONObject item){
        LinkedHashSet<String> out=new LinkedHashSet<>();JSONArray arr=item.optJSONArray("genres");if(arr==null)arr=item.optJSONArray("categories");
        if(arr!=null)for(int i=0;i<arr.length();i++){Object g=arr.opt(i);String value=g instanceof JSONObject?((JSONObject)g).optString("name",((JSONObject)g).optString("title","")):String.valueOf(g);if(!value.trim().isEmpty())out.add(prettyGenre(value.trim()));}
        String single=item.optString("genre",item.optString("genre_name",""));for(String g:single.split("[,|/]")){if(!g.trim().isEmpty())out.add(prettyGenre(g.trim()));}
        return out;
    }
    private String prettyGenre(String g){String x=g.toLowerCase(Locale.ROOT);if(x.contains("horror"))return "رعب";if(x.contains("comedy"))return "كوميديا";if(x.contains("action"))return "أكشن";if(x.contains("drama"))return "دراما";if(x.contains("romance"))return "رومانسية";if(x.contains("thriller"))return "إثارة";if(x.contains("sci-fi")||x.contains("science fiction"))return "خيال علمي";if(x.contains("adventure"))return "مغامرة";return g;}
    private boolean itemHasGenre(JSONObject item,String genre){return genresOf(item).contains(genre);}

    private void loadMore(){
        if(loadingMore||!hasMore||searchMode)return;
        loadingMore=true;final int next=page+1;final int generation=requestGeneration;
        status.setText("⏳ يتم تحميل مجموعة إضافية من "+sectionLabel()+"...");
        Thread t=new Thread(()->{try{
            JSONObject response=get(listEndpoint(next));JSONArray raw=response.optJSONArray("data");if(raw==null)raw=new JSONArray();
            JSONArray pageItems=raw;
            if(section.equals("series")||section.equals("animes")){JSONArray filtered=new JSONArray();for(int i=0;i<raw.length();i++){JSONObject it=raw.optJSONObject(i);if(it!=null){boolean anime=it.optInt("is_anime",0)==1;if(section.equals("animes")==anime)filtered.put(it);}}pageItems=filtered;}
            final JSONArray more=pageItems;final int rawCount=raw.length();
            runOnUiThread(()->{
                if(generation!=requestGeneration)return;
                loadingMore=false;page=next;currentPageData=response;
                HashSet<String> known=new HashSet<>();for(int i=0;i<currentCatalog.length();i++){JSONObject old=currentCatalog.optJSONObject(i);if(old!=null)known.add(old.optString("id",old.optString("slug",old.optString("title",old.optString("name","#"+i)))));}
                ArrayList<JSONObject> fresh=new ArrayList<>();
                for(int i=0;i<more.length();i++){JSONObject item=more.optJSONObject(i);if(item==null)continue;String key=item.optString("id",item.optString("slug",item.optString("title",item.optString("name","#page"+next+"_"+i))));if(known.add(key)){currentCatalog.put(item);fresh.add(item);}}
                // An empty page or a repeated page means the API has no further unique results.
                hasMore=rawCount>0 && !fresh.isEmpty();
                if(!fresh.isEmpty()){
                    appendPosterRows(fresh);
                    renderGenreChips();
                    status.setText(currentCatalog.length()+" عنصر • صفحة "+page+" • اسحب لاكتشاف المزيد");
                }else status.setText("وصلت إلى نهاية القائمة.");
                mediaScroll.post(()->{if(!isFinishing()&&!loadingMore&&hasMore&&content.getHeight()<=mediaScroll.getScrollY()+mediaScroll.getHeight()+dp(160))loadMore();});
            });
        }catch(Exception e){runOnUiThread(()->{if(generation==requestGeneration){loadingMore=false;status.setText("تعذر تحميل المزيد. اسحب مجدداً للمحاولة.");}});}},"ZK-MEDIA-PAGE-"+next);
        activeTask=t;t.start();
    }

    private void appendPosterRows(ArrayList<JSONObject> items){
        for(int i=0;i<items.size();i+=2){
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.TOP);
            content.addView(row,new LinearLayout.LayoutParams(-1,-2));
            addPosterCard(row,items.get(i));
            if(i+1<items.size())addPosterCard(row,items.get(i+1));
            else row.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        }
    }

    private View emptyState(String message){TextView t=txt(message,14,MUTED,false);t.setGravity(Gravity.CENTER);t.setPadding(0,dp(45),0,dp(45));return t;}
    private void pushPage(){if(currentPageData!=null)pageHistory.push(new PageSnapshot(currentPageData,section,mediaScroll==null?0:mediaScroll.getScrollY(),page));}
    private void navigateBack(){if(!pageHistory.isEmpty()){PageSnapshot prev=pageHistory.pop();section=prev.section;page=prev.page;show(prev.data);renderTabs();if(mediaScroll!=null)mediaScroll.post(()->mediaScroll.scrollTo(0,prev.scrollY));status.setText("● رجعت إلى الصفحة السابقة");}else finish();}
    @Override public void onBackPressed(){navigateBack();}

    private void openDetail(String type,int id){pushPage();section=type.equals("anime")?"animes":type.equals("serie")?"series":"movies";renderTabs();async("تحميل التفاصيل...",()->get(type.equals("movie")?"media/detail/"+id+"/"+TOKEN:type.equals("anime")?"animes/show/"+id+"/"+TOKEN:"series/show/"+id+"/"+TOKEN));}

    private void renderMovie(JSONObject o){
        content.removeAllViews();String name=o.optString("title","فيلم");addDetailHero(name,o.optString("backdrop_path",o.optString("poster_path","")),o.optString("poster_path",""));
        addMetaLine(o);TextView overview=txt(o.optString("overview","لا يوجد وصف متاح لهذا الفيلم."),13,0xFFD4D3DD,false);overview.setPadding(dp(2),dp(9),dp(2),dp(15));content.addView(overview);
        Button play=btn("▶  تشغيل الفيلم");content.addView(play,new LinearLayout.LayoutParams(-1,dp(50)));JSONArray vids=o.optJSONArray("videos");
        play.setOnClickListener(v->prepareAndPlay(vids,name,o.optString("poster_path",""),o.optString("overview",""),"movie"));
    }

    private void renderShow(JSONObject o,boolean anime){
        currentSeriesDetail=o;content.removeAllViews();String name=o.optString("name",o.optString("title","مسلسل"));
        addDetailHero(name,o.optString("backdrop_path",o.optString("poster_path","")),o.optString("poster_path",""));addMetaLine(o);
        TextView overview=txt(o.optString("overview","لا يوجد وصف متاح."),13,0xFFD4D3DD,false);overview.setPadding(dp(2),dp(8),dp(2),dp(14));content.addView(overview);
        TextView seasonsTitle=txt("المواسم والحلقات",17,Color.WHITE,true);seasonsTitle.setPadding(dp(2),dp(10),0,dp(8));content.addView(seasonsTitle);
        JSONArray seasons=o.optJSONArray("seasons");if(seasons==null||seasons.length()==0){content.addView(emptyState("لا توجد مواسم متاحة حالياً"));return;}
        for(int i=0;i<seasons.length();i++){JSONObject season=seasons.optJSONObject(i);if(season==null)continue;final int id=season.optInt("id");Button b=btn(season.optString("name","الموسم "+(i+1)));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(46));p.bottomMargin=dp(7);content.addView(b,p);b.setOnClickListener(v->loadSeason(id,anime));}
    }

    private void addDetailHero(String name,String backdrop,String posterUrl){
        FrameLayout hero=new FrameLayout(this);hero.setBackground(bg(CARD,18,0xFF49313B));hero.setClipToOutline(true);
        ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);hero.addView(image,new FrameLayout.LayoutParams(-1,dp(220)));loadImage(backdrop,image);
        LinearLayout shade=new LinearLayout(this);shade.setOrientation(1);shade.setGravity(Gravity.BOTTOM);shade.setPadding(dp(15),dp(12),dp(15),dp(14));shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x00101018,0xF0070912}));
        shade.addView(txt("ZAKARIA TV  •  تفاصيل المحتوى",10,GOLD,true));TextView title=txt(name,22,Color.WHITE,true);title.setMaxLines(2);shade.addView(title);
        hero.addView(shade,new FrameLayout.LayoutParams(-1,-1));content.addView(hero,new LinearLayout.LayoutParams(-1,dp(220)));
        if(posterUrl!=null&&!posterUrl.isEmpty()){TextView posterHint=txt("تفاصيل العمل",11,MUTED,false);posterHint.setPadding(dp(2),dp(8),0,0);content.addView(posterHint);}
    }
    private void addMetaLine(JSONObject o){
        String year=o.optString("release_date",o.optString("first_air_date",""));if(year.length()>=4)year=year.substring(0,4);else year="";
        String rating=o.has("vote_average")?"★ "+o.optString("vote_average"):"";String runtime=o.has("runtime")?o.optString("runtime")+" دقيقة":"";
        String line=(year.isEmpty()?"":year)+((!rating.isEmpty()&&!year.isEmpty())?"   •   ":"")+rating+((!runtime.isEmpty()&&(!rating.isEmpty()||!year.isEmpty()))?"   •   ":"")+runtime;
        if(!line.trim().isEmpty()){TextView t=txt(line,11,GOLD,true);t.setPadding(dp(2),dp(9),0,0);content.addView(t);}
    }

    private void loadSeason(int id,boolean anime){selectedEpisodeIndex=0;pushPage();async("تحميل حلقات الموسم...",()->{JSONObject o=get(anime?"animes/seasons/"+id+"/"+TOKEN+"?page=1":"series/season/"+id+"/"+TOKEN);JSONArray a=o.optJSONArray("episodes");if(a==null)a=o.optJSONArray("data");return a==null?new JSONArray():a;});}
    private void renderEpisodeBrowser(){
        content.removeAllViews();if(currentEpisodes==null||currentEpisodes.length()==0){content.addView(emptyState("لا توجد حلقات لهذا الموسم"));return;}
        if(currentSeriesDetail!=null){
            String seriesName=currentSeriesDetail.optString("name",currentSeriesDetail.optString("title","المسلسل"));
            addDetailHero(seriesName,currentSeriesDetail.optString("backdrop_path",currentSeriesDetail.optString("poster_path","")),currentSeriesDetail.optString("poster_path",""));
            TextView seriesOverview=txt(currentSeriesDetail.optString("overview","تفاصيل المسلسل"),12,0xFFBFC0CD,false);
            seriesOverview.setPadding(dp(2),dp(8),dp(2),dp(10));content.addView(seriesOverview);
        }
        if(selectedEpisodeIndex<0||selectedEpisodeIndex>=currentEpisodes.length())selectedEpisodeIndex=0;
        JSONObject selected=currentEpisodes.optJSONObject(selectedEpisodeIndex);if(selected!=null){
            String epName=selected.optString("name","حلقة "+(selectedEpisodeIndex+1));String poster=selected.optString("still_path",selected.optString("poster_path",selected.optString("backdrop_path","")));
            addDetailHero(epName,poster,poster);TextView desc=txt(selected.optString("overview","تفاصيل الحلقة غير متاحة."),13,0xFFD4D3DD,false);desc.setPadding(dp(2),dp(10),dp(2),dp(12));content.addView(desc);
            Button play=btn("▶  تشغيل هذه الحلقة");content.addView(play,new LinearLayout.LayoutParams(-1,dp(48)));JSONArray videos=selected.optJSONArray("videos");
            play.setOnClickListener(v->prepareAndPlay(videos,epName,poster,selected.optString("overview",""),"episode"));
        }
        TextView listTitle=txt("حلقات الموسم",17,Color.WHITE,true);listTitle.setPadding(dp(2),dp(18),0,dp(9));content.addView(listTitle);
        for(int i=0;i<currentEpisodes.length();i++){JSONObject ep=currentEpisodes.optJSONObject(i);if(ep==null)continue;final int index=i;
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(9),dp(8),dp(9),dp(8));row.setBackground(bg(i==selectedEpisodeIndex?0xFF34202A:CARD,13,i==selectedEpisodeIndex?RED:0xFF292B38));
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,dp(88));rp.bottomMargin=dp(7);content.addView(row,rp);
            ImageView thumb=new ImageView(this);thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);thumb.setBackground(bg(0xFF252633,8,0));row.addView(thumb,new LinearLayout.LayoutParams(dp(112),dp(70)));
            loadImage(ep.optString("still_path",ep.optString("poster_path","")),thumb);
            LinearLayout info=new LinearLayout(this);info.setOrientation(1);info.setPadding(dp(10),0,0,0);row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            info.addView(txt("الحلقة "+(i+1),10,GOLD,true));TextView epTitle=txt(ep.optString("name","حلقة "+(i+1)),13,Color.WHITE,true);epTitle.setMaxLines(2);info.addView(epTitle);
            TextView pick=txt(i==selectedEpisodeIndex?"محددة الآن":"عرض التفاصيل",10,MUTED,false);info.addView(pick);
            row.setOnClickListener(v->{selectedEpisodeIndex=index;renderEpisodeBrowser();mediaScroll.post(()->mediaScroll.scrollTo(0,0));});
        }
    }

    private void prepareAndPlay(JSONArray videos,String mediaTitle,String poster,String overview,String kind){
        if(videos==null||videos.length()==0){Toast.makeText(this,"لا توجد مصادر تشغيل لهذا المحتوى.",Toast.LENGTH_LONG).show();return;}
        Intent in=new Intent(this,PlayerActivity.class);in.putExtra("channel_name",mediaTitle);in.putExtra("media_title",mediaTitle);in.putExtra("servers",videos.toString());
        in.putExtra("auto_failover",getSharedPreferences("zkaria_settings",0).getBoolean("auto_failover",true));in.putExtra("poster_url",poster==null?"":poster);in.putExtra("media_overview",overview==null?"":overview);in.putExtra("media_kind",kind);startActivity(in);
    }

    private void loadImage(String url,ImageView target){
        if(url==null||!(url.startsWith("http://")||url.startsWith("https://")))return;Bitmap cached=IMAGE_CACHE.get(url);if(cached!=null){target.setImageBitmap(cached);return;}
        target.setTag(url);new Thread(()->{HttpURLConnection c=null;try{c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(9000);c.setReadTimeout(9000);c.setInstanceFollowRedirects(true);Bitmap b=BitmapFactory.decodeStream(c.getInputStream());if(b!=null){IMAGE_CACHE.put(url,b);runOnUiThread(()->{if(url.equals(target.getTag()))target.setImageBitmap(b);});}}
            catch(Exception ignored){}finally{if(c!=null)c.disconnect();}},"ZK-IMAGE").start();
    }
    @Override protected void onPause(){carouselHandler.removeCallbacksAndMessages(null);super.onPause();}
    @Override protected void onResume(){super.onResume();if(featuredItems.size()>1){if(carouselRunnable!=null){carouselHandler.removeCallbacksAndMessages(null);carouselHandler.postDelayed(carouselRunnable,6500L);}}}
    @Override protected void onDestroy(){carouselHandler.removeCallbacksAndMessages(null);if(activeTask!=null)activeTask.interrupt();if(activeConnection!=null)activeConnection.disconnect();super.onDestroy();}
}
