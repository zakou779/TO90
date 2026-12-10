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
    private TextView status, title;
    private EditText search;
    private JSONArray allChannels = new JSONArray();
    private String currentNetwork = "all";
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
    }

    private int dp(float v){ return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
    private GradientDrawable shape(int color,int radius,int stroke){
        if (lightTheme) {
            if (color == 0xFF17172A) color = 0xFFF1EEF8;
            else if (color == 0xFF19192C) color = 0xFFE8E2F2;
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
        root=new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(16),dp(12),dp(16),dp(10));
        root.setBackgroundColor(lightTheme ? 0xFFF7F5FB : Color.rgb(9,9,20));
        ScrollView sc=new ScrollView(this); sc.setFillViewport(true);
        LinearLayout page=new LinearLayout(this); page.setOrientation(1);
        root.addView(sc,new LinearLayout.LayoutParams(-1,0,1)); sc.addView(page);

        LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        TextView logo=text("◈",34,0xFFB45CFF,true); top.addView(logo);
        LinearLayout names=new LinearLayout(this); names.setOrientation(1); names.setPadding(dp(10),0,0,0);
        names.addView(text("ZAKARIA TV",23,Color.WHITE,true));
        names.addView(text("عالم الترفيه والمشاهدة بين يديك",12,0xFFAAA9C2,false)); top.addView(names,new LinearLayout.LayoutParams(0,-2,1));
        TextView settings=text("⚙",25,0xFFB45CFF,true); settings.setPadding(dp(12),dp(8),dp(5),dp(8));
        settings.setOnClickListener(v->showSettings()); top.addView(settings); page.addView(top);
        LinearLayout heroCard=new LinearLayout(this); heroCard.setOrientation(1);
        heroCard.setPadding(dp(18),dp(19),dp(18),dp(18));
        GradientDrawable heroBg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF32105E,0xFF172A58,0xFF11111F}); heroBg.setCornerRadius(dp(22));
        heroBg.setStroke(dp(1),0xFF6940A0); heroCard.setBackground(heroBg);
        TextView heroTag=text("ZAKARIA ORIGINAL EXPERIENCE",10,0xFFE1C8FF,true);
        heroCard.addView(heroTag);
        TextView hero=text("كل ما تحب مشاهدته\nفي مكان واحد",24,Color.WHITE,true);
        hero.setPadding(0,dp(9),0,dp(6)); heroCard.addView(hero);
        TextView sub=text("قنوات مباشرة • أفلام • مسلسلات • أنمي",12,0xFFD0C8E7,false); heroCard.addView(sub);
        Button mediaHub=new Button(this); mediaHub.setText("▶  اكتشف مكتبة المشاهدة"); mediaHub.setAllCaps(false); mediaHub.setTextColor(Color.WHITE); mediaHub.setTextSize(14); mediaHub.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF7C3AED));
        LinearLayout.LayoutParams mediaParams=new LinearLayout.LayoutParams(-1,dp(48)); mediaParams.topMargin=dp(15); heroCard.addView(mediaHub,mediaParams);
        mediaHub.setOnClickListener(v->startActivity(new Intent(this,MediaActivity.class)));
        LinearLayout.LayoutParams heroLp=new LinearLayout.LayoutParams(-1,-2); heroLp.topMargin=dp(17); page.addView(heroCard,heroLp);
        TextView liveHeading=text("قنوات البث المباشر",18,Color.WHITE,true); liveHeading.setPadding(0,dp(18),0,dp(3)); page.addView(liveHeading);
        TextView liveSub=text("اختر باقتك واستمتع بالمشاهدة",12,0xFFB6B3CE,false); page.addView(liveSub);
        search=new EditText(this); search.setSingleLine(true); search.setTextColor(lightTheme ? 0xFF252039 : Color.WHITE); search.setHintTextColor(lightTheme ? 0xFF77718A : 0xFF88869F);
        search.setHint("ابحث عن قناة..."); search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setPadding(dp(15),0,dp(15),0); search.setBackground(shape(0xFF17172A,15,0xFF34235C));
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,dp(48)); sp.topMargin=dp(18); page.addView(search,sp);
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){renderChannels();}
            public void afterTextChanged(android.text.Editable e){}
        });
        HorizontalScrollView hsv=new HorizontalScrollView(this); hsv.setHorizontalScrollBarEnabled(false);
        chips=new LinearLayout(this); chips.setOrientation(0); chips.setPadding(0,dp(14),0,dp(12)); hsv.addView(chips); page.addView(hsv);
        title=text("القنوات",18,Color.WHITE,true); page.addView(title);
        status=text("جاري الاتصال بالسيرفر...",13,0xFFB8B5D0,false); status.setPadding(0,dp(8),0,dp(8)); page.addView(status);
        list=new LinearLayout(this); list.setOrientation(1); page.addView(list);
        TextView footer=text("صُنع بكل فخر بواسطة زكريا  ✦",12,0xFF8D83AA,false);
        footer.setGravity(Gravity.CENTER); footer.setPadding(0,dp(22),0,dp(10)); page.addView(footer);
        addBottomNavigation();
        setContentView(root);
    }

    private void addBottomNavigation(){
        LinearLayout nav=new LinearLayout(this); nav.setGravity(Gravity.CENTER); nav.setPadding(dp(4),dp(7),dp(4),dp(7));
        GradientDrawable nbg=new GradientDrawable(); nbg.setColor(0xFF11101D); nbg.setCornerRadius(dp(18)); nbg.setStroke(dp(1),0xFF302448); nav.setBackground(nbg);
        String[] labels={"⌂\nالرئيسية","▣\nالأفلام","▤\nالمسلسلات","✦\nالأنمي","◉\nالقنوات"};
        for(int i=0;i<labels.length;i++){ final int tab=i; TextView item=text(labels[i],10,i==0?0xFFC69BFF:0xFFAAA4BC,true); item.setGravity(Gravity.CENTER); item.setPadding(dp(3),dp(5),dp(3),dp(5));
            nav.addView(item,new LinearLayout.LayoutParams(0,dp(48),1)); item.setOnClickListener(v->{if(tab==0||tab==4){currentNetwork="all";favoritesOnly=false;renderChannels();}else{Intent in=new Intent(this,MediaActivity.class);in.putExtra("initial_section",tab==1?"movies":tab==2?"series":"animes");startActivity(in);}});
        }
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,-2); np.topMargin=dp(7); root.addView(nav,np);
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
            runOnUiThread(()->{status.setText("تم تحميل "+channels.length()+" قناة من "+ids.size()+" باقة");
                buildChips(ids,names); renderChannels();});
        }catch(Exception e){runOnUiThread(()->status.setText("تعذر الاتصال: "+e.getMessage()+" — تحقق من اتصال الإنترنت."));}}).start();
    }
    private void buildChips(ArrayList<String> ids,ArrayList<String> names){
        chips.removeAllViews(); addChip("كل القنوات","all");
        for(int i=0;i<ids.size();i++)addChip(names.get(i),ids.get(i));
        addChip("★ المفضلة","favorites");
    }
    private void addChip(String label,String id){
        TextView t=text(label,12,Color.WHITE,true); t.setPadding(dp(15),dp(10),dp(15),dp(10));
        t.setBackground(shape(id.equals(currentNetwork)?0xFF7628E8:0xFF19192C,24,0xFF3C2865));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2); p.setMargins(0,0,dp(8),0); chips.addView(t,p);
        t.setOnClickListener(v->{currentNetwork=id;favoritesOnly=id.equals("favorites");title.setText(favoritesOnly?"قنواتك المفضلة":"القنوات");
            for(int i=0;i<chips.getChildCount();i++){View x=chips.getChildAt(i); if(x instanceof TextView)((TextView)x).setBackground(shape(x==t?0xFF7628E8:0xFF19192C,24,0xFF3C2865));}
            renderChannels();});
    }
    private void renderChannels(){
        if(list==null)return; list.removeAllViews(); String q=search==null?"":search.getText().toString().toLowerCase(Locale.ROOT); int shown=0;
        for(int i=0;i<allChannels.length();i++){JSONObject ch=allChannels.optJSONObject(i); if(ch==null)continue;
            String id=ch.optString("_id"), name=ch.optString("name","قناة بدون اسم");
            if(!currentNetwork.equals("all")&&!currentNetwork.equals("favorites")&&!currentNetwork.equals(ch.optString("_network")))continue;
            if(favoritesOnly&&!favorites.contains(id))continue;
            if(!name.toLowerCase(Locale.ROOT).contains(q))continue;
            addChannelCard(ch); shown++;
        }
        if(shown==0){TextView empty=text("لا توجد قنوات مطابقة حالياً",14,0xFFAAA9C2,false); empty.setPadding(0,dp(25),0,dp(25)); list.addView(empty);}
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
        card.setOnClickListener(v->openChannel(id,name));
    }
    private void openChannel(String id,String fallback){
        status.setText("⏳ جاري تجهيز البث...");
        new Thread(()->{try{
            JSONObject response=request("channels/"+URLEncoder.encode(id,"UTF-8")+"/stream");
            if(!"success".equals(response.optString("status")))throw new Exception("Stream unavailable");
            JSONObject data=response.optJSONObject("data"); if(data==null)throw new Exception("No stream data");
            JSONArray servers=data.optJSONArray("servers"); if(servers==null||servers.length()==0)throw new Exception("No servers");
            Intent intent=new Intent(this,PlayerActivity.class); intent.putExtra("channel_name",data.optString("name",fallback)); intent.putExtra("servers",servers.toString());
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
        Button xtream = new Button(this); xtream.setText("📡  Xtream Server • مشاركة القنوات للتلفاز"); styleSocial(xtream,0xFF6421C8);
        LinearLayout.LayoutParams xp = new LinearLayout.LayoutParams(-1,dp(50)); xp.topMargin=dp(4); xp.bottomMargin=dp(12); panel.addView(xtream,xp);
        xtream.setOnClickListener(v->{dialog.dismiss();startActivity(new Intent(this,XtreamActivity.class));});
        Button advanced = new Button(this); advanced.setText("🛡  الإعدادات المتقدمة والخصوصية"); styleSocial(advanced,0xFF344A83);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1,dp(48)); ap.bottomMargin=dp(10); panel.addView(advanced,ap);
        advanced.setOnClickListener(v->{dialog.dismiss();startActivity(new Intent(this,SettingsActivity.class));});
        TextView about = text("Zkaria TV تطبيق مستقل صُمم لتجربة مشاهدة بسيطة وسريعة.\\n\\nالفكرة والتطوير: زكريا.\\n\\nشكراً لاستخدامك التطبيق؛ دعمك وملاحظاتك تساعد على تحسين الإصدارات القادمة.",13,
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