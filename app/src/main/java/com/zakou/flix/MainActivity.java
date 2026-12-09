package com.zakou.flix;

import android.app.*;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.*;
import android.text.Editable;
import android.text.TextWatcher;
import java.util.*;

public class MainActivity extends Activity {
    final int BG = Color.rgb(9,7,17), PANEL = Color.rgb(23,18,34), PURPLE = Color.rgb(176,38,255);
    LinearLayout root, content, nav;
    String page = "home", activeCategory = "الكل";
    EditText searchBox;
    ArrayList<Film> films = new ArrayList<>();
    HashSet<String> favorites = new HashSet<>();

    static class Film {
        String title, type, year, rating, emoji, desc;
        int c1, c2;
        Film(String t,String ty,String y,String r,String e,String d,int a,int b){
            title=t;type=ty;year=y;rating=r;emoji=e;desc=d;c1=Color.parseColor(a==0?"#40205F":String.format("#%06X",0xFFFFFF&a));c2=Color.parseColor(String.format("#%06X",0xFFFFFF&b));
        }
    }

    @Override public void onCreate(Bundle b){ super.onCreate(b); getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG); seed(); showHome(); }

    void seed(){
        films.add(new Film("مدينة الظلال","أكشن","2026","8.8","🌃","محقق يكتشف أسراراً تقلب المدينة رأساً على عقب.",0x4B1F68,0x172D55));
        films.add(new Film("آخر الناجين","خيال علمي","2025","9.1","🚀","رحلة إلى عالم جديد حيث يبدأ الأمل من الصفر.",0x123C61,0x28144D));
        films.add(new Film("ضحكة في الوقت الخطأ","كوميديا","2024","7.9","😂","مواقف غير متوقعة تجمع أصدقاء في مغامرة مضحكة.",0x78451E,0x40205F));
        films.add(new Film("الملف الأسود","غموض","2026","8.5","🕵️","رسالة مجهولة تقود صحفياً إلى لغز قديم.",0x28364C,0x451C45));
        films.add(new Film("مملكة الجليد","مغامرة","2025","8.2","❄️","فريق شجاع يعبر أراضي مجهولة لإنقاذ مملكته.",0x14506A,0x25205A));
        films.add(new Film("قلبان","دراما","2023","7.7","💜","حكاية إنسانية عن الصداقة والفرص الثانية.",0x642A54,0x25204C));
        films.add(new Film("المهمة الأخيرة","أكشن","2025","8.4","⚡","عميل سابق يعود لمواجهة أصعب تحدٍ في حياته.",0x6A2A25,0x21152F));
        films.add(new Film("ما وراء النجوم","خيال علمي","2024","8.6","🌌","إشارة غامضة تصل من أعماق الفضاء.",0x173D72,0x4B1A63));
    }

    GradientDrawable shape(int color,int radius){ GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(radius); return d; }
    GradientDrawable gradient(int a,int b,int radius){ GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b}); d.setCornerRadius(radius); return d; }
    TextView text(String s,int size,int color,boolean bold){ TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); if(bold)t.setTypeface(null,Typeface.BOLD); t.setGravity(Gravity.CENTER_VERTICAL); return t; }
    LinearLayout column(){ LinearLayout l=new LinearLayout(this); l.setOrientation(1); return l; }
    LinearLayout row(){ LinearLayout l=new LinearLayout(this); l.setOrientation(0); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    void base(String title){
        root=column(); root.setBackgroundColor(BG); root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        setContentView(root);
        LinearLayout header=row(); header.setPadding(18,15,18,12);
        TextView brand=text("ZAKOU",22,Color.WHITE,true); TextView flix=text(" FLIX",22,PURPLE,true);
        LinearLayout logo=row(); logo.addView(brand); logo.addView(flix);
        header.addView(logo,new LinearLayout.LayoutParams(0,-2,1));
        TextView action=text(page.equals("home")?"⌕":"✦",27,Color.WHITE,true); action.setGravity(Gravity.CENTER); header.addView(action,new LinearLayout.LayoutParams(42,42));
        action.setOnClickListener(v->showSearch());
        root.addView(header);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        content=column(); content.setPadding(16,4,16,22); scroll.addView(content);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        buildNav();
    }
    void buildNav(){
        nav=row(); nav.setBackgroundColor(Color.rgb(16,12,25)); nav.setPadding(6,8,6,8);
        String[][] items={{"⌂","الرئيسية","home"},{"▦","التصنيفات","cats"},{"♡","مكتبتي","saved"},{"⚙","الإعدادات","settings"}};
        for(String[] it:items){ LinearLayout cell=column(); cell.setGravity(Gravity.CENTER); TextView ic=text(it[0],22,page.equals(it[2])?PURPLE:0xFFAAA3B7,true); ic.setGravity(Gravity.CENTER); TextView tx=text(it[1],11,page.equals(it[2])?Color.WHITE:0xFFAAA3B7,false); tx.setGravity(Gravity.CENTER); cell.addView(ic); cell.addView(tx); nav.addView(cell,new LinearLayout.LayoutParams(0,-2,1)); cell.setOnClickListener(v->{ if(it[2].equals("home"))showHome(); else if(it[2].equals("cats"))showCats(); else if(it[2].equals("saved"))showSaved(); else showSettings(); }); }
        root.addView(nav);
    }
    void heading(String s){ TextView t=text(s,19,Color.WHITE,true); t.setPadding(2,18,2,10); content.addView(t); }
    void showHome(){
        page="home"; base("الرئيسية");
        LinearLayout hero=column(); hero.setPadding(18,18,18,18); hero.setBackground(gradient(0xFF542080,0xFF172C56,22));
        TextView tag=text("اختيارات ZAKOU لهذا الأسبوع  ✦",12,0xFFE5C8FF,true); hero.addView(tag);
        TextView big=text("اكتشف عالماً من\nالأفلام والمسلسلات",25,Color.WHITE,true); big.setPadding(0,16,0,8); hero.addView(big);
        TextView sub=text("قصص جديدة • تصنيفات متنوعة • تجربة ممتعة",12,0xFFE3D9ED,false); hero.addView(sub);
        Button explore=button("اكتشف الآن"); hero.addView(explore); explore.setOnClickListener(v->showCats());
        content.addView(hero);
        heading("الأكثر مشاهدة");
        addHorizontal(films);
        heading("أضيفت حديثاً");
        addGrid(films.subList(2,films.size()));
    }
    Button button(String s){ Button b=new Button(this); b.setText(s); b.setTextColor(Color.WHITE); b.setTextSize(13); b.setAllCaps(false); b.setBackground(gradient(0xFFB026FF,0xFF7025D8,40)); return b; }
    void addHorizontal(List<Film> list){
        HorizontalScrollView hs=new HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false); LinearLayout strip=row();
        for(Film f:list) strip.addView(card(f,145,190),new LinearLayout.LayoutParams(145,190));
        hs.addView(strip); content.addView(hs);
    }
    void addGrid(List<Film> list){
        for(int i=0;i<list.size();i+=2){ LinearLayout r=row(); for(int j=i;j<Math.min(i+2,list.size());j++) r.addView(card(list.get(j),-1,190),new LinearLayout.LayoutParams(0,190,1)); if(i+1>=list.size())r.addView(new View(this),new LinearLayout.LayoutParams(0,190,1)); content.addView(r); }
    }
    View card(Film f,int w,int h){
        LinearLayout c=column(); c.setPadding(8,8,8,8); c.setBackground(shape(PANEL,16)); LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(w,h); cp.setMargins(0,0,10,10); c.setLayoutParams(cp);
        FrameLayout art=new FrameLayout(this); art.setBackground(gradient(f.c1,f.c2,13));
        TextView em=text(f.emoji,42,Color.WHITE,true); em.setGravity(Gravity.CENTER); art.addView(em,new FrameLayout.LayoutParams(-1,-1));
        TextView rating=text("★ "+f.rating,11,0xFFFFD66B,true); rating.setPadding(8,4,8,4); rating.setBackground(shape(0xAA090711,20)); FrameLayout.LayoutParams rp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT); rp.setMargins(6,6,6,0); art.addView(rating,rp);
        c.addView(art,new LinearLayout.LayoutParams(-1,0,1));
        TextView name=text(f.title,14,Color.WHITE,true); name.setMaxLines(1); c.addView(name);
        TextView meta=text(f.type+"  •  "+f.year,11,0xFFB9B0C5,false); c.addView(meta);
        c.setOnClickListener(v->showDetail(f)); return c;
    }
    void showCats(){
        page="cats"; base("التصنيفات"); heading("اختر النوع الذي تحبه");
        String[] cats={"الكل","أكشن","خيال علمي","كوميديا","غموض","مغامرة","دراما"};
        for(String cat:cats){ TextView b=text((activeCategory.equals(cat)?"✓  ":"")+"  "+cat,15,Color.WHITE,true); b.setPadding(16,13,16,13); b.setBackground(shape(activeCategory.equals(cat)?0xFF522477:PANEL,14)); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.setMargins(0,4,0,7); content.addView(b,p); b.setOnClickListener(v->{activeCategory=cat; showCategoryResults(cat);}); }
        heading("عناوين مقترحة"); addGrid(films);
    }
    void showCategoryResults(String cat){
        page="cats"; base("نتائج التصنيف"); heading(cat);
        ArrayList<Film> list=new ArrayList<>(); for(Film f:films)if(cat.equals("الكل")||f.type.equals(cat))list.add(f);
        if(list.isEmpty())content.addView(text("لا توجد نتائج حالياً",14,Color.LTGRAY,false)); else addGrid(list);
    }
    void showSaved(){
        page="saved"; base("مكتبتي"); heading("قائمة المشاهدة");
        ArrayList<Film> list=new ArrayList<>(); for(Film f:films)if(favorites.contains(f.title))list.add(f);
        if(list.isEmpty()){ TextView empty=text("♡\n\nلم تضف أي عنوان بعد.\nافتح تفاصيل أي فيلم واضغط إضافة إلى مكتبتي.",16,0xFFBEB5CC,false); empty.setGravity(Gravity.CENTER); empty.setPadding(15,70,15,70); content.addView(empty); } else addGrid(list);
    }
    void showDetail(Film f){
        page="detail"; base("التفاصيل");
        TextView poster=text(f.emoji,72,Color.WHITE,true); poster.setGravity(Gravity.CENTER); poster.setBackground(gradient(f.c1,f.c2,22)); content.addView(poster,new LinearLayout.LayoutParams(-1,220));
        heading(f.title); content.addView(text(f.type+"  •  "+f.year+"  •  ★ "+f.rating,13,0xFFFFD66B,true));
        TextView desc=text(f.desc,15,0xFFD5CDDE,false); desc.setPadding(0,14,0,18); content.addView(desc);
        Button play=button("▶  تشغيل تجريبي"); content.addView(play); play.setOnClickListener(v->showPlayer(f));
        Button fav=button(favorites.contains(f.title)?"✓  إزالة من مكتبتي":"♡  أضف إلى مكتبتي"); content.addView(fav);
        fav.setOnClickListener(v->{ if(favorites.contains(f.title))favorites.remove(f.title);else favorites.add(f.title); showDetail(f); });
        TextView note=text("ملاحظة: هذا نموذج تجريبي. أضف رابط فيديو تملكه أو تملك ترخيص عرضه لتفعيل المشاهدة.",12,0xFFAAA1B6,false); note.setPadding(0,18,0,0); content.addView(note);
    }
    void showPlayer(Film f){
        page="player"; base("المشغل");
        TextView screen=text("▶\n\n"+f.title+"\n\nمساحة تشغيل الفيديو",20,Color.WHITE,true); screen.setGravity(Gravity.CENTER); screen.setBackground(gradient(0xFF21152F,0xFF08070D,18)); content.addView(screen,new LinearLayout.LayoutParams(-1,230));
        heading("المشاهدة"); content.addView(text("لم يتم إضافة مصدر فيديو لهذا العنوان. يمكنك ربط مشغل Android برابط بث قانوني تملكه.",14,0xFFD0C7D8,false));
        Button back=button("العودة للتفاصيل"); content.addView(back); back.setOnClickListener(v->showDetail(f));
    }
    void showSearch(){
        page="search"; base("البحث");
        searchBox=new EditText(this); searchBox.setSingleLine(true); searchBox.setHint("ابحث عن فيلم أو مسلسل..."); searchBox.setTextColor(Color.WHITE); searchBox.setHintTextColor(0xFF8F879B); searchBox.setPadding(14,12,14,12); searchBox.setBackground(shape(PANEL,14)); content.addView(searchBox);
        LinearLayout results=column(); content.addView(results); renderSearch(results,"");
        searchBox.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){} public void onTextChanged(CharSequence s,int st,int before,int count){renderSearch(results,s.toString());} public void afterTextChanged(Editable e){}});
    }
    void renderSearch(LinearLayout box,String q){
        box.removeAllViews(); ArrayList<Film> found=new ArrayList<>(); for(Film f:films)if(f.title.contains(q)||f.type.contains(q))found.add(f);
        if(found.isEmpty())box.addView(text("لا توجد نتائج مطابقة",14,Color.LTGRAY,false)); else addGridTo(box,found);
    }
    void addGridTo(LinearLayout box,List<Film> list){ for(Film f:list)box.addView(card(f,-1,180)); }
    void showSettings(){
        page="settings"; base("الإعدادات"); heading("التطبيق");
        String[] opts={"المظهر: داكن","جودة العرض: تلقائي","الإشعارات: مفعّلة","اللغة: العربية","حول ZAKOU FLIX"};
        for(String s:opts){ TextView t=text("⚙     "+s+"     ›",15,Color.WHITE,false); t.setPadding(15,18,15,18); t.setBackground(shape(PANEL,14)); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,0,0,9);content.addView(t,p); t.setOnClickListener(v->Toast.makeText(this,s,Toast.LENGTH_SHORT).show());}
        heading("عن التطبيق"); content.addView(text("ZAKOU FLIX\nواجهة عربية لاكتشاف الأفلام والمسلسلات.\nتم التطوير بواسطة ZAKOU.",14,0xFFBDB4C9,false));
    }
}
