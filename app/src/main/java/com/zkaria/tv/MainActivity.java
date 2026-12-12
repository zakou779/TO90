package com.zkaria.tv;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import org.json.*;
import java.net.*;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
    private static final String BASE = "https://live.liatv.net/api";
    private static final String INSTAGRAM_URL = "https://www.instagram.com/_u.wej?jplx=MTkzNHZhejc3bXBqMA==";
    private LinearLayout root, list, chips;
    private ScrollView homeScroll;
    private View liveAnchor;
    private TextView status, title;
    private EditText search;
    private JSONArray allChannels = new JSONArray();
    private JSONArray zakouChannels = new JSONArray();
    private JSONArray zakouCategories = new JSONArray();
    private ArrayList<String> networkIds = new ArrayList<>(), networkNames = new ArrayList<>();
    private String currentNetwork = "all";
    private String currentBrand = "";
    private boolean favoritesOnly = false;
    private final Set<String> favorites = new HashSet<>();
    private boolean lightTheme = false;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.rgb(9,9,20));
        getWindow().setNavigationBarColor(Color.rgb(9,9,20));
        favorites.addAll(getSharedPreferences("prefs",0).getStringSet("favorites",new HashSet<String>()));
        lightTheme = getSharedPreferences("prefs",0).getBoolean("light_theme", false);
        buildUI();
        loadNetworks();
        loadZakouFeed();
    }

    private int dp(float v){ return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
    private GradientDrawable shape(int color,int radius,int stroke){
        if (lightTheme) {
            if (color == 0xFF17172A) color = 0xFFF1EEF8;
            else if (color == 0xFF1A1720) color = 0xFFE8E2F2;
            else if (color == 0xFF292044) color = 0xFFE5DDF2;
            else if (color == 0xFF090914) color = 0xFFF7F5FB;
        }
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));
        if(stroke>0)d.setStroke(dp(1), lightTheme ? 0xFFD0C5E2 : stroke);
        return d;
    }
    private TextView text(String s,int size,int color,boolean bold){
        if (lightTheme && (color == Color.WHITE || color == 0xFFAAA9C2 || color == 0xFFB6B3CE || color == 0xFFB8B5D0 || color == 0xFF8D83AA)) {
            color = 0xFF252039;
        }
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return t;
    }
    private void buildUI(){
        root=new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(14),dp(10),dp(14),dp(10));
        root.setBackgroundColor(lightTheme ? 0xFFF7F5FB : 0xFF070A13);
        ScrollView sc=new ScrollView(this); sc.setFillViewport(true); sc.setClipToPadding(false); homeScroll=sc;
        LinearLayout page=new LinearLayout(this); page.setOrientation(1);
        root.addView(sc,new LinearLayout.LayoutParams(-1,0,1)); sc.addView(page);

        LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); top.setPadding(0,dp(3),0,dp(8));
        ImageView mark=new ImageView(this); mark.setImageResource(R.drawable.zakaria_mark); mark.setScaleType(ImageView.ScaleType.CENTER_CROP);
        top.addView(mark,new LinearLayout.LayoutParams(dp(46),dp(46)));
        LinearLayout names=new LinearLayout(this); names.setOrientation(1); names.setPadding(dp(10),0,0,0);
        names.addView(text("ZAKARIA TV",21,Color.WHITE,true));
        names.addView(text("سينما • مسلسلات • بث مباشر",11,0xFFB7B7C8,false));
        top.addView(names,new LinearLayout.LayoutParams(0,-2,1));
        TextView settings=text("⚙",24,0xFFFFC46B,true); settings.setPadding(dp(13),dp(8),dp(6),dp(8));
        settings.setOnClickListener(v->showSettings()); top.addView(settings); page.addView(top);

        FrameLayout hero=new FrameLayout(this); hero.setBackground(shape(0xFF151321,22,0xFF63303B));
        hero.setClipToOutline(true);
        ImageView heroImage=new ImageView(this); heroImage.setImageResource(R.drawable.zakaria_splash); heroImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        hero.addView(heroImage,new FrameLayout.LayoutParams(-1,dp(188)));
        LinearLayout heroShade=new LinearLayout(this); heroShade.setOrientation(1); heroShade.setGravity(Gravity.BOTTOM); heroShade.setPadding(dp(15),dp(12),dp(15),dp(13));
        android.graphics.drawable.GradientDrawable shade=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x00101422,0xE6070912});
        heroShade.setBackground(shade);
        TextView heroTitle=text("ليلتك تبدأ من هنا",20,Color.WHITE,true); heroShade.addView(heroTitle);
        TextView heroSub=text("اكتشف مكتبة المشاهدة والقنوات في مكان واحد",12,0xFFE4DFE7,false); heroSub.setPadding(0,dp(3),0,dp(9)); heroShade.addView(heroSub);
        Button explore=new Button(this); explore.setText("استكشف المكتبة  ›"); explore.setAllCaps(false); explore.setTextColor(Color.WHITE); explore.setTextSize(13);
        explore.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF6255D9));
        heroShade.addView(explore,new LinearLayout.LayoutParams(-1,dp(43)));
        hero.addView(heroShade,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,dp(188)); hp.bottomMargin=dp(14); page.addView(hero,hp);
        explore.setOnClickListener(v->startActivity(new Intent(this,MediaActivity.class)));

        TextView sectionTitle=text("اكتشف ZAKARIA TV",17,Color.WHITE,true); sectionTitle.setPadding(dp(2),dp(2),0,dp(8)); page.addView(sectionTitle);
        LinearLayout shortcuts=new LinearLayout(this); shortcuts.setOrientation(0); shortcuts.setGravity(Gravity.CENTER_VERTICAL);
        Button movies=shortcut("🎬  أفلام"); Button series=shortcut("📺  مسلسلات"); Button anime=shortcut("🎌  أنمي");
        LinearLayout.LayoutParams sh=new LinearLayout.LayoutParams(0,dp(46),1); sh.setMargins(0,0,dp(6),0); shortcuts.addView(movies,sh);
        LinearLayout.LayoutParams sh2=new LinearLayout.LayoutParams(0,dp(46),1); sh2.setMargins(dp(3),0,dp(3),0); shortcuts.addView(series,sh2);
        LinearLayout.LayoutParams sh3=new LinearLayout.LayoutParams(0,dp(46),1); sh3.setMargins(dp(6),0,0,0); shortcuts.addView(anime,sh3);
        page.addView(shortcuts); movies.setOnClickListener(v->openLibrary("movies")); series.setOnClickListener(v->openLibrary("series")); anime.setOnClickListener(v->openLibrary("animes"));

        Button library2=shortcut("▣  المكتبة الثانية • قنوات وأفلام");
        LinearLayout.LayoutParams l2p=new LinearLayout.LayoutParams(-1,dp(46)); l2p.topMargin=dp(8); page.addView(library2,l2p);
        library2.setOnClickListener(v->startActivity(new Intent(this,Library2Activity.class)));

        LinearLayout liveHeader=new LinearLayout(this); liveHeader.setGravity(Gravity.CENTER_VERTICAL); liveHeader.setPadding(dp(2),dp(18),dp(2),dp(7));
        liveAnchor=liveHeader;
        TextView liveTitle=text("القنوات المباشرة",18,Color.WHITE,true); liveHeader.addView(liveTitle,new LinearLayout.LayoutParams(0,-2,1));
        TextView liveTag=text("LIVE  ●",10,0xFFFF6878,true); liveHeader.addView(liveTag); page.addView(liveHeader);
        search=new EditText(this); search.setSingleLine(true); search.setTextColor(lightTheme ? 0xFF252039 : Color.WHITE); search.setHintTextColor(lightTheme ? 0xFF77718A : 0xFF88869F);
        search.setHint("ابحث عن قناة أو شبكة..."); search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setPadding(dp(15),0,dp(15),0); search.setBackground(shape(0xFF17172A,15,0xFF49303B));
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,dp(48)); sp.bottomMargin=dp(5); page.addView(search,sp);
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){renderChannels();}
            public void afterTextChanged(android.text.Editable e){}
        });
        HorizontalScrollView hsv=new HorizontalScrollView(this); hsv.setHorizontalScrollBarEnabled(false);
        chips=new LinearLayout(this); chips.setOrientation(0); chips.setPadding(0,dp(10),0,dp(9)); hsv.addView(chips); page.addView(hsv);
        title=text("كل القنوات",16,Color.WHITE,true); page.addView(title);
        status=text("جاري الاتصال بالسيرفر...",12,0xFFB8B5C8,false); status.setPadding(0,dp(7),0,dp(8)); page.addView(status);
        list=new LinearLayout(this); list.setOrientation(1); page.addView(list);
        TextView footer=text("تم تطوير هذا التطبيق من قبل جزيري • مطور مستقل",11,0xFF9C91A4,false);
        footer.setGravity(Gravity.CENTER); footer.setPadding(0,dp(22),0,dp(14)); page.addView(footer);

        LinearLayout bottomNav=new LinearLayout(this);bottomNav.setGravity(Gravity.CENTER);bottomNav.setPadding(dp(4),dp(5),dp(4),dp(4));bottomNav.setBackground(shape(0xFF12141E,18,0xFF30303A));
        TextView homeNav=navItem("⌂\nالرئيسية",true), libraryNav=navItem("▣\nالمكتبة",false), liveNav=navItem("◉\nمباشر",false), settingsNav=navItem("⚙\nالإعدادات",false);
        bottomNav.addView(homeNav,new LinearLayout.LayoutParams(0,dp(48),1));
        bottomNav.addView(libraryNav,new LinearLayout.LayoutParams(0,dp(48),1));
        bottomNav.addView(liveNav,new LinearLayout.LayoutParams(0,dp(48),1));
        bottomNav.addView(settingsNav,new LinearLayout.LayoutParams(0,dp(48),1));
        root.addView(bottomNav,new LinearLayout.LayoutParams(-1,dp(58)));
        homeNav.setOnClickListener(v->homeScroll.smoothScrollTo(0,0));
        libraryNav.setOnClickListener(v->startActivity(new Intent(this,MediaActivity.class)));
        liveNav.setOnClickListener(v->homeScroll.post(()->homeScroll.smoothScrollTo(0,liveAnchor.getTop())));
        settingsNav.setOnClickListener(v->showSettings());
        setContentView(root);
    }

    private TextView navItem(String label,boolean selected){
        TextView t=text(label,10,selected?0xFFFFC46B:0xFFB9B7C5,true);t.setGravity(Gravity.CENTER);t.setLineSpacing(0f,0.9f);return t;
    }
    private Button shortcut(String label){
        Button b=new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(12); b.setTextColor(Color.WHITE);
        b.setPadding(dp(4),0,dp(4),0); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF28202A)); return b;
    }
    private void openLibrary(String section){
        Intent in=new Intent(this,MediaActivity.class); in.putExtra("section",section); startActivity(in);
    }

    private JSONObject request(String path) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+"/"+path).openConnection();
        c.setRequestMethod("GET"); c.setConnectTimeout(12000); c.setReadTimeout(15000);
        c.setRequestProperty("Accept","application/json");
        try { InputStream in=c.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] buf=new byte[4096]; int n; while((n=in.read(buf))!=-1)out.write(buf,0,n);
            return new JSONObject(out.toString("UTF-8"));
        } finally { c.disconnect(); }
    }
    private void loadNetworks(){
        status.setText("⏳ جاري تحميل الباقات...");
        new Thread(()->{try{
            JSONObject data=request("networks");
            if(!"success".equals(data.optString("status")))throw new Exception("API status not success");
            JSONObject nets=data.optJSONObject("networks"); if(nets==null)throw new Exception("No networks object");
            JSONArray channels=new JSONArray(); ArrayList<String> ids=new ArrayList<>(), names=new ArrayList<>();
            Iterator<String> it=nets.keys();
            while(it.hasNext()){String id=it.next(); JSONObject net=nets.optJSONObject(id); if(net==null)continue;
                ids.add(id); names.add(net.optString("name",id));
                JSONObject chs=net.optJSONObject("channels"); if(chs!=null){Iterator<String> ci=chs.keys();while(ci.hasNext()){
                    String cid=ci.next(); JSONObject ch=chs.optJSONObject(cid); if(ch==null)continue;
                    JSONObject item=new JSONObject(ch.toString()); item.put("_id",cid); item.put("_network",id); item.put("_networkName",net.optString("name",id)); channels.put(item);
                }}
            }
            allChannels=channels;
            networkIds = new ArrayList<>(ids); networkNames = new ArrayList<>(names);
            runOnUiThread(()->{status.setText("تم تحميل "+(channels.length()+zakouChannels.length())+" قناة من المصادر المتاحة");
                buildChips(networkIds,networkNames); renderChannels();});
        }catch(Exception e){runOnUiThread(()->status.setText("تعذر الاتصال: "+e.getMessage()+" — تحقق من اتصال الإنترنت."));}}).start();
    }
    /** Loads the optional ZAKOU Flask feed without changing the original live API. */
    private void loadZakouFeed(){
        String configured=getSharedPreferences("zkaria_settings",0).getString("zakou_feed_url","").trim();
        if(configured.isEmpty()) return;
        while(configured.endsWith("/")) configured=configured.substring(0,configured.length()-1);
        final String base=configured;
        new Thread(()->{
            try{
                JSONArray cats=fetchJsonArray(base+"/api/categories/live");
                JSONArray raw=fetchChannels(base+"/api/channels?kind=live&limit=1000&offset=0");
                HashMap<String,String> names=new HashMap<>();
                for(int i=0;i<cats.length();i++){
                    JSONObject c=cats.optJSONObject(i); if(c!=null) names.put(c.optString("id"),c.optString("name","قنوات إضافية"));
                }
                JSONArray normalized=new JSONArray();
                for(int i=0;i<raw.length();i++){
                    JSONObject x=raw.optJSONObject(i); if(x==null) continue;
                    String id=x.optString("id","").trim(); if(id.isEmpty()) continue;
                    String cat=x.optString("category","");
                    JSONObject item=new JSONObject();
                    item.put("_id","zakou:"+id); item.put("_stream_id",id); item.put("_source","zakou");
                    item.put("_network","zakou:"+cat); item.put("_networkName",names.containsKey(cat)?names.get(cat):"ZAKOU IPTV");
                    item.put("name",x.optString("name","قناة")); item.put("logo",x.optString("icon",""));
                    item.put("_streamUrl",base+"/live/TT/TT/"+id+".ts"); item.put("_feedBase",base);
                    normalized.put(item);
                }
                runOnUiThread(()->{
                    zakouCategories=cats; zakouChannels=normalized;
                    status.setText("تم تحميل "+(allChannels.length()+zakouChannels.length())+" قناة من المصادر المتاحة");
                    buildChips(networkIds,networkNames); renderChannels();
                });
            }catch(Exception e){
                runOnUiThread(()->{ if(status!=null && zakouChannels.length()==0) status.setText("القنوات الأصلية تعمل كالمعتاد • تعذر تحديث مصدر ZAKOU الإضافي"); });
            }
        },"ZK-ZAKOU-FEED").start();
    }

    private JSONArray fetchJsonArray(String address)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        c.setConnectTimeout(12000); c.setReadTimeout(20000); c.setRequestProperty("Accept","application/json");
        try{int code=c.getResponseCode();InputStream in=(code>=200&&code<300)?c.getInputStream():c.getErrorStream();
            ByteArrayOutputStream out=new ByteArrayOutputStream(); if(in!=null){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);in.close();}
            if(code<200||code>=300)throw new IOException("HTTP "+code);return new JSONArray(out.toString("UTF-8"));
        }finally{c.disconnect();}
    }
    private JSONArray fetchChannels(String address)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        c.setConnectTimeout(12000); c.setReadTimeout(25000); c.setRequestProperty("Accept","application/json");
        try{int code=c.getResponseCode();InputStream in=(code>=200&&code<300)?c.getInputStream():c.getErrorStream();
            ByteArrayOutputStream out=new ByteArrayOutputStream(); if(in!=null){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);in.close();}
            if(code<200||code>=300)throw new IOException("HTTP "+code);JSONObject body=new JSONObject(out.toString("UTF-8"));return body.optJSONArray("items")!=null?body.optJSONArray("items"):new JSONArray();
        }finally{c.disconnect();}
    }

    private void buildChips(ArrayList<String> ids,ArrayList<String> names){
        chips.removeAllViews(); addChip("كل القنوات","all");
        for(int i=0;i<ids.size();i++)addChip(names.get(i),ids.get(i));
        for(int i=0;i<zakouCategories.length();i++){
            JSONObject c=zakouCategories.optJSONObject(i); if(c!=null)addChip(c.optString("name","ZAKOU IPTV"),"zakou:"+c.optString("id",""));
        }
        addChip("★ المفضلة","favorites");
        boolean hasBein=false,hasMbc=false;
        for(int i=0;i<allChannels.length();i++){JSONObject c=allChannels.optJSONObject(i);if(c==null)continue;String n=c.optString("name","").toLowerCase(Locale.ROOT);if(n.contains("bein")||n.contains("بي إن")||n.contains("بين سبورت"))hasBein=true;if(n.contains("mbc")||n.contains("ام بي سي")||n.contains("إم بي سي"))hasMbc=true;}
        if(hasBein)addBrandChip("beIN SPORTS","bein");
        if(hasMbc)addBrandChip("MBC","mbc");
    }
    private void addBrandChip(String label,String brand){
        TextView t=text(label,12,Color.WHITE,true);t.setPadding(dp(15),dp(10),dp(15),dp(10));t.setBackground(shape(brand.equals(currentBrand)?0xFF6255D9:0xFF1A1720,24,0xFF493F73));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.setMargins(0,0,dp(8),0);chips.addView(t,p);
        t.setOnClickListener(v->{currentBrand=currentBrand.equals(brand)?"":brand;currentNetwork="all";favoritesOnly=false;title.setText(currentBrand.isEmpty()?"كل القنوات":label);for(int i=0;i<chips.getChildCount();i++){View x=chips.getChildAt(i);if(x instanceof TextView)((TextView)x).setBackground(shape(x==t&&!currentBrand.isEmpty()?0xFF6255D9:0xFF1A1720,24,0xFF493F73));}renderChannels();});
    }
    private void addChip(String label,String id){
        TextView t=text(label,12,Color.WHITE,true); t.setPadding(dp(15),dp(10),dp(15),dp(10));
        t.setBackground(shape(id.equals(currentNetwork)?0xFF6255D9:0xFF1A1720,24,0xFF59313A));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2); p.setMargins(0,0,dp(8),0); chips.addView(t,p);
        t.setOnClickListener(v->{currentBrand="";currentNetwork=id;favoritesOnly=id.equals("favorites");title.setText(favoritesOnly?"قنواتك المفضلة":"القنوات");
            for(int i=0;i<chips.getChildCount();i++){View x=chips.getChildAt(i); if(x instanceof TextView)((TextView)x).setBackground(shape(x==t?0xFF6255D9:0xFF1A1720,24,0xFF59313A));}
            renderChannels();});
    }
    private void renderChannels(){
        if(list==null)return; list.removeAllViews();
        String q=search==null?"":search.getText().toString().toLowerCase(Locale.ROOT);
        int shown=renderChannelArray(allChannels,q)+renderChannelArray(zakouChannels,q);
        if(shown==0){TextView empty=text("لا توجد قنوات مطابقة حالياً",14,0xFFAAA9C2,false); empty.setPadding(0,dp(25),0,dp(25)); list.addView(empty);}
    }
    private int renderChannelArray(JSONArray source,String q){
        int shown=0;
        for(int i=0;i<source.length();i++){
            JSONObject ch=source.optJSONObject(i); if(ch==null)continue;
            String id=ch.optString("_id"), name=ch.optString("name","قناة بدون اسم");
            if(!currentNetwork.equals("all")&&!currentNetwork.equals("favorites")&&!currentNetwork.equals(ch.optString("_network")))continue;
            if(!currentBrand.isEmpty()){
                String lower=name.toLowerCase(Locale.ROOT);
                boolean match=currentBrand.equals("bein")?(lower.contains("bein")||lower.contains("بي إن")||lower.contains("بين سبورت")):(lower.contains("mbc")||lower.contains("ام بي سي")||lower.contains("إم بي سي"));
                if(!match)continue;
            }
            if(favoritesOnly&&!favorites.contains(id))continue;
            if(!name.toLowerCase(Locale.ROOT).contains(q))continue;
            addChannelCard(ch); shown++;
        }
        return shown;
    }
    private void addChannelCard(JSONObject ch){
        String id=ch.optString("_id"), name=ch.optString("name","قناة");
        LinearLayout card=new LinearLayout(this); card.setGravity(Gravity.CENTER_VERTICAL); card.setPadding(dp(13),dp(12),dp(12),dp(12));
        card.setBackground(shape(0xFF17172A,17,0xFF30234D));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2); cp.bottomMargin=dp(9); list.addView(card,cp);
        ImageView icon=new ImageView(this); icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setPadding(dp(8),dp(8),dp(8),dp(8)); icon.setBackground(shape(0xFF292044,13,0));
        icon.setImageResource(android.R.drawable.ic_media_play);
        card.addView(icon,new LinearLayout.LayoutParams(dp(48),dp(48)));
        String logoUrl=ch.optString("logo",ch.optString("image",ch.optString("icon",ch.optString("thumbnail",ch.optString("poster",ch.optString("cover",""))))));
        if(logoUrl.startsWith("http://") || logoUrl.startsWith("https://"))loadChannelLogo(logoUrl,icon,name);
        LinearLayout info=new LinearLayout(this); info.setOrientation(1); info.setPadding(dp(12),0,dp(5),0);
        info.addView(text(name,15,Color.WHITE,true)); info.addView(text(ch.optString("_networkName","Live TV")+"  •  بث مباشر",11,0xFFAAA9C2,false));
        card.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        TextView fav=text(favorites.contains(id)?"★":"☆",24,0xFFFFD45C,true); card.addView(fav);
        fav.setOnClickListener(v->{if(favorites.contains(id))favorites.remove(id);else favorites.add(id);
            getSharedPreferences("prefs",0).edit().putStringSet("favorites",new HashSet<>(favorites)).apply(); fav.setText(favorites.contains(id)?"★":"☆");});
        card.setOnClickListener(v->{
            if("zakou".equals(ch.optString("_source"))) openZakouChannel(ch);
            else openChannel(id,name);
        });
    }
    private void openZakouChannel(JSONObject channel){
        String url=channel.optString("_streamUrl","");
        if(!(url.startsWith("http://")||url.startsWith("https://"))){
            Toast.makeText(this,"رابط القناة الإضافية غير صالح",Toast.LENGTH_SHORT).show(); return;
        }
        try{
            JSONObject source=new JSONObject(); source.put("serverName","ZAKOU IPTV"); source.put("url",url);
            JSONArray sources=new JSONArray(); sources.put(source);
            Intent intent=new Intent(this,PlayerActivity.class);
            intent.putExtra("channel_name",channel.optString("name","قناة"));
            intent.putExtra("servers",sources.toString()); intent.putExtra("playback_mode","live");
            intent.putExtra("poster_url",channel.optString("logo",""));
            runOnUiThread(()->startActivity(intent));
        }catch(Exception e){Toast.makeText(this,"تعذر تجهيز القناة",Toast.LENGTH_SHORT).show();}
    }

    private void openChannel(String id,String fallback){
        status.setText("⏳ جاري تجهيز البث...");
        new Thread(()->{try{
            JSONObject response=request("channels/"+URLEncoder.encode(id,"UTF-8")+"/stream");
            if(!"success".equals(response.optString("status")))throw new Exception("Stream unavailable");
            JSONObject data=response.optJSONObject("data"); if(data==null)throw new Exception("No stream data");
            JSONArray servers=data.optJSONArray("servers"); if(servers==null||servers.length()==0)throw new Exception("No servers");
            Intent intent=new Intent(this,PlayerActivity.class); intent.putExtra("channel_name",data.optString("name",fallback)); intent.putExtra("servers",servers.toString()); intent.putExtra("playback_mode","live");
            runOnUiThread(()->{status.setText("جاهز للتشغيل"); startActivity(intent);});
        }catch(Exception e){runOnUiThread(()->new AlertDialog.Builder(this).setTitle("تعذر تشغيل القناة").setMessage("لم يتم العثور على رابط بث صالح. "+e.getMessage()).setPositiveButton("حسناً",null).show());}}).start();
    }
    private void showSettings(){
        final Dialog dialog = new Dialog(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(1);
        panel.setPadding(dp(20), dp(16), dp(20), dp(18));
        panel.setBackground(shape(lightTheme ? 0xFFF7F5FB : 0xFF12111F, 24, 0xFF7042B8));
        TextView heading = text("إعدادات Zkaria TV", 20, lightTheme ? 0xFF211A35 : Color.WHITE, true);
        panel.addView(heading);
        TextView hint = text("خصص تجربة المشاهدة كما تحب", 12, lightTheme ? 0xFF625B73 : 0xFFAAA4BC, false);
        hint.setPadding(0, dp(4), 0, dp(12)); panel.addView(hint);
        TextView themeTitle = text("المظهر", 15, lightTheme ? 0xFF211A35 : Color.WHITE, true); panel.addView(themeTitle);
        LinearLayout themes = new LinearLayout(this);
        Button night = new Button(this); night.setText("🌙 الوضع الليلي"); styleSocial(night,0xFF59309B);
        Button day = new Button(this); day.setText("☀ الوضع النهاري"); styleSocial(day,0xFFB17A28);
        LinearLayout.LayoutParams h = new LinearLayout.LayoutParams(0,dp(48),1); h.setMargins(0,dp(8),dp(5),dp(12)); themes.addView(night,h);
        LinearLayout.LayoutParams h2 = new LinearLayout.LayoutParams(0,dp(48),1); h2.setMargins(dp(5),dp(8),0,dp(12)); themes.addView(day,h2);
        panel.addView(themes);
        night.setOnClickListener(v->setThemeMode(false,dialog)); day.setOnClickListener(v->setThemeMode(true,dialog));
        Button advanced = new Button(this); advanced.setText("🛡  الإعدادات المتقدمة والخصوصية"); styleSocial(advanced,0xFF344A83);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1,dp(48)); ap.bottomMargin=dp(10); panel.addView(advanced,ap);
        advanced.setOnClickListener(v->{dialog.dismiss();startActivity(new Intent(this,SettingsActivity.class));});
        Button xtream = new Button(this); xtream.setText("▣  إضافة / إدارة حساب Xtream"); styleSocial(xtream,0xFF6255D9);
        LinearLayout.LayoutParams xp = new LinearLayout.LayoutParams(-1,dp(48)); xp.bottomMargin=dp(10); panel.addView(xtream, panel.indexOfChild(advanced)+1, xp);
        xtream.setOnClickListener(v->{dialog.dismiss();startActivity(new Intent(this,XtreamActivity.class));});
        TextView about = text("Zkaria TV تطبيق مستقل صُمم لتجربة مشاهدة بسيطة وسريعة.\\n\\nتم تطوير هذا التطبيق من قبل جزيري — مطور مستقل.\\n\\nشكراً لاستخدامك التطبيق؛ دعمك وملاحظاتك تساعد على تحسين الإصدارات القادمة.",13,
                lightTheme ? 0xFF39334A : 0xFFD4CFE2,false);
        about.setPadding(dp(13),dp(12),dp(13),dp(12)); about.setBackground(shape(lightTheme?0xFFECE7F5:0xFF201A31,14,0xFF44345E)); panel.addView(about);
        Button instagram = new Button(this); instagram.setText("◎  تابع المطور على Instagram"); styleSocial(instagram,0xFF9B35D6);
        LinearLayout.LayoutParams social = new LinearLayout.LayoutParams(-1,dp(48)); social.topMargin=dp(12); panel.addView(instagram,social);
        instagram.setOnClickListener(v->openSocial("https://www.instagram.com/_u.wej/"));
        Button telegram = new Button(this); telegram.setText("➤  Telegram  •  @volkov_off"); styleSocial(telegram,0xFF168BCB);
        LinearLayout.LayoutParams tg = new LinearLayout.LayoutParams(-1,dp(48)); tg.topMargin=dp(8); panel.addView(telegram,tg);
        telegram.setOnClickListener(v->openSocial("https://t.me/volkov_off"));
        TextView contact = text("للمساعدة أو الإبلاغ عن مشكلة: @volkov_off",12,lightTheme?0xFF625B73:0xFFAAA4BC,false);
        contact.setGravity(Gravity.CENTER); contact.setPadding(0,dp(10),0,0); panel.addView(contact);
        Button close = new Button(this); close.setText("إغلاق"); styleSocial(close,0xFF373047);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1,dp(44)); cl.topMargin=dp(8); panel.addView(close,cl);
        close.setOnClickListener(v->dialog.dismiss());
        dialog.setContentView(panel); dialog.show();
        if(dialog.getWindow()!=null){
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT,(int)(getResources().getDisplayMetrics().heightPixels*0.72f));
            dialog.getWindow().setGravity(Gravity.BOTTOM);
            WindowManager.LayoutParams p=dialog.getWindow().getAttributes(); p.dimAmount=0.58f; dialog.getWindow().setAttributes(p);
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
    }

    private void styleSocial(Button button,int color){
        button.setAllCaps(false); button.setTextColor(Color.WHITE); button.setTextSize(14);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
    }

    private void openSocial(String url){
        try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)));}
        catch(Exception e){Toast.makeText(this,"تعذر فتح الرابط",Toast.LENGTH_SHORT).show();}
    }

    private void setThemeMode(boolean light,Dialog dialog){
        lightTheme=light;
        getSharedPreferences("prefs",0).edit().putBoolean("light_theme",light).apply();
        dialog.dismiss(); recreate();
    }

    private void maybeShowInstagramPromo(){
        long last=getSharedPreferences("prefs",0).getLong("instagram_promo_time",0L);
        long now=System.currentTimeMillis();
        if(now-last < 24L*60L*60L*1000L)return;
        new Handler().postDelayed(()->{
            if(isFinishing() || isDestroyed())return;
            LinearLayout box=new LinearLayout(this);
            box.setOrientation(1); box.setPadding(dp(20),dp(8),dp(20),dp(8));
            TextView message=text("يعجبك التطبيق؟ 💜\\n\\nيسعدني دعمك ومتابعتك على Instagram! تابع حساب المطور ليصلك كل جديد من أعمالي وتحديثاتي.\\n\\nدعمك يشجعني على تطوير المزيد ✨",15,Color.WHITE,false);
            box.addView(message);
            new AlertDialog.Builder(this).setTitle("رسالة من المطور").setView(box)
                .setPositiveButton("تابعني على Instagram",(d,w)->{
                    getSharedPreferences("prefs",0).edit().putLong("instagram_promo_time",System.currentTimeMillis()).apply();
                    try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(INSTAGRAM_URL)));}catch(Exception e){}
                })
                .setNegativeButton("لاحقاً",(d,w)->getSharedPreferences("prefs",0).edit().putLong("instagram_promo_time",System.currentTimeMillis()).apply())
                .show();
        },1800);
    }

    private void loadChannelLogo(String imageUrl, ImageView target, String channelName){
        if(imageUrl==null || imageUrl.trim().isEmpty()){ target.setImageDrawable(null); target.setBackground(shape(0xFF292044,13,0)); target.setImageResource(android.R.drawable.ic_media_play); return; }
        new Thread(()->{
            try{
                HttpURLConnection c=(HttpURLConnection)new URL(imageUrl).openConnection();
                c.setConnectTimeout(7000); c.setReadTimeout(7000); c.setInstanceFollowRedirects(true);
                Bitmap bitmap=BitmapFactory.decodeStream(c.getInputStream()); c.disconnect();
                if(bitmap!=null)runOnUiThread(()->{target.setBackground(shape(0xFF292044,13,0));target.setImageDrawable(new BitmapDrawable(getResources(),bitmap));target.setScaleType(ImageView.ScaleType.CENTER_CROP);});
            }catch(Exception ignored){}
        }).start();
    }
}