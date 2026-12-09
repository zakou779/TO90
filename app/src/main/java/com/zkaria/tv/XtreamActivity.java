package com.zkaria.tv;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.Gravity;
import android.widget.*;

public class XtreamActivity extends Activity {
    private LinearLayout root;
    private TextView state,ipText,userText,passText,apiText,m3uText;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable refresher=new Runnable(){public void run(){refresh();handler.postDelayed(this,1200);}};
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private TextView label(String s,int size,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.WHITE);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private GradientDrawable bg(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(15));d.setStroke(dp(1),0xFF453064);return d;}
    private Button btn(String s,int color){Button b=new Button(this);b.setText(s);b.setTextColor(Color.WHITE);b.setTextSize(14);b.setAllCaps(false);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));return b;}
    private String username,password;
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(0xFF090914);getWindow().setNavigationBarColor(0xFF090914);ensureCredentials();build();}
    private void ensureCredentials(){android.content.SharedPreferences p=getSharedPreferences("xtream",0);username=p.getString("username",null);password=p.getString("password",null);if(username==null||password==null){java.security.SecureRandom r=new java.security.SecureRandom();username="zk"+java.util.UUID.randomUUID().toString().replace("-","").substring(0,8);password=java.util.UUID.randomUUID().toString().replace("-","").substring(0,16);p.edit().putString("username",username).putString("password",password).apply();}}
    private void build(){
        ScrollView scroll=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(18),dp(18),dp(18),dp(24));root.setBackgroundColor(0xFF090914);scroll.addView(root);setContentView(scroll);
        Button back=btn("‹ رجوع",0xFF292044);root.addView(back,new LinearLayout.LayoutParams(-2,dp(44)));back.setOnClickListener(v->finish());
        TextView title=label("Xtream Server",25,true);title.setPadding(0,dp(20),0,dp(4));root.addView(title);
        TextView sub=label("حوّل قنوات Zkaria TV إلى سيرفر محلي لتشغيلها على التلفاز وتطبيقات IPTV.",13,false);sub.setTextColor(0xFFB9B2CC);root.addView(sub);
        LinearLayout statusCard=new LinearLayout(this);statusCard.setOrientation(1);statusCard.setPadding(dp(15),dp(14),dp(15),dp(14));statusCard.setBackground(bg(0xFF171326));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=dp(18);root.addView(statusCard,cp);
        state=label("● السيرفر متوقف",17,true);statusCard.addView(state);
        ipText=label("IP: --",14,false);ipText.setPadding(0,dp(8),0,0);statusCard.addView(ipText);
        TextView port=label("Port: 8888  •  Protocol: HTTP",13,false);port.setTextColor(0xFFB9B2CC);statusCard.addView(port);
        LinearLayout actions=new LinearLayout(this);actions.setOrientation(1);LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,-2);ap.topMargin=dp(14);root.addView(actions,ap);
        Button start=btn("▶  تشغيل السيرفر",0xFF7628E8);actions.addView(start,new LinearLayout.LayoutParams(-1,dp(52)));
        Button stop=btn("■  إيقاف السيرفر",0xFF44304F);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,dp(48));sp.topMargin=dp(8);actions.addView(stop,sp);
        start.setOnClickListener(v->startServer());stop.setOnClickListener(v->stopServer());
        TextView creds=label("بيانات الدخول",18,true);creds.setPadding(0,dp(22),0,dp(8));root.addView(creds);
        userText=label("اسم المستخدم: "+username,15,false);passText=label("كلمة المرور: "+password,15,false);userText.setPadding(dp(14),dp(12),dp(14),dp(12));passText.setPadding(dp(14),dp(12),dp(14),dp(12));userText.setBackground(bg(0xFF171326));passText.setBackground(bg(0xFF171326));root.addView(userText);LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,-2);pp.topMargin=dp(7);root.addView(passText,pp);
        TextView links=label("روابط الاتصال",18,true);links.setPadding(0,dp(22),0,dp(8));root.addView(links);
        apiText=label("Xtream URL: http://IP:8888",13,false);m3uText=label("M3U: رابط قائمة القنوات المحلية",12,false);apiText.setPadding(dp(12),dp(12),dp(12),dp(12));m3uText.setPadding(dp(12),dp(12),dp(12),dp(12));apiText.setBackground(bg(0xFF171326));m3uText.setBackground(bg(0xFF171326));root.addView(apiText);LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(-1,-2);mp.topMargin=dp(7);root.addView(m3uText,mp);
        Button copy=btn("نسخ رابط M3U",0xFF6421C8);LinearLayout.LayoutParams cop=new LinearLayout.LayoutParams(-1,dp(46));cop.topMargin=dp(9);root.addView(copy,cop);copy.setOnClickListener(v->copyM3u());
        Button copyLogin=btn("نسخ بيانات Xtream كاملة",0xFF49306F);LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-1,dp(46));clp.topMargin=dp(7);root.addView(copyLogin,clp);copyLogin.setOnClickListener(v->copyLogin());
        Button help=btn("📘  تعليمات تشغيل السيرفر على التلفاز",0xFF168BCB);LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,dp(50));hp.topMargin=dp(12);root.addView(help,hp);help.setOnClickListener(v->showHelp());
        TextView note=label("ملاحظة: الهاتف والتلفاز يجب أن يكونا متصلين بنفس شبكة Wi‑Fi. أبقِ التطبيق أو إشعار السيرفر فعالاً أثناء المشاهدة.",12,false);note.setTextColor(0xFFB9B2CC);note.setPadding(0,dp(15),0,0);root.addView(note);
        refresh();
    }
    private void startServer(){try{Intent i=new Intent(this,XtreamServerService.class);i.setAction(XtreamServerService.ACTION_START);if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);Toast.makeText(this,"جاري تشغيل السيرفر وتحميل القنوات...",Toast.LENGTH_LONG).show();handler.removeCallbacks(refresher);handler.post(refresher);}catch(Exception e){Toast.makeText(this,"تعذر تشغيل السيرفر: "+e.getMessage(),Toast.LENGTH_LONG).show();}}
    private void stopServer(){try{stopService(new Intent(this,XtreamServerService.class));Toast.makeText(this,"تم طلب إيقاف السيرفر",Toast.LENGTH_SHORT).show();refresh();}catch(Exception e){}}
    private void refresh(){boolean on=XtreamServerService.isRunning();String ip=XtreamServerService.getLocalIp();String err=XtreamServerService.getLastError();state.setText(on?(err.isEmpty()?"● السيرفر يعمل":"● يعمل مع تنبيه: "+err):"● السيرفر متوقف");state.setTextColor(on?0xFF63E6A0:0xFFFF8A8A);ipText.setText("IP: "+(on?ip:"--"));apiText.setText("Xtream URL: http://"+(on?ip:"IP")+":8888");m3uText.setText("M3U: http://"+(on?ip:"IP")+":8888/get.php?username="+username+"&password="+password+"&type=m3u_plus");}
    private void copyM3u(){if(!XtreamServerService.isRunning()){Toast.makeText(this,"شغّل السيرفر أولاً",Toast.LENGTH_SHORT).show();return;}String u="http://"+XtreamServerService.getLocalIp()+":8888/get.php?username="+username+"&password="+password+"&type=m3u_plus";((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Zkaria TV M3U",u));Toast.makeText(this,"تم نسخ رابط M3U",Toast.LENGTH_SHORT).show();}
    private void copyLogin(){if(!XtreamServerService.isRunning()){Toast.makeText(this,"شغّل السيرفر أولاً",Toast.LENGTH_SHORT).show();return;}String ip=XtreamServerService.getLocalIp();String data="Server: http://"+ip+":8888\nUsername: "+username+"\nPassword: "+password;((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Xtream Login",data));Toast.makeText(this,"تم نسخ بيانات Xtream",Toast.LENGTH_SHORT).show();}
    private void showHelp(){
        String msg="1) اتصل بالهاتف والتلفاز بنفس شبكة Wi‑Fi.\n\n2) افتح Zkaria TV ثم الإعدادات ثم Xtream Server.\n\n3) اضغط تشغيل السيرفر وانتظر حتى تظهر حالة (السيرفر يعمل) وعنوان IP.\n\n4) في تطبيق IPTV على التلفاز اختر إضافة Playlist / Xtream Codes API.\n\n5) أدخل البيانات التالية:\nServer / URL: http://عنوان-IP-الظاهر:8888\nUsername: "+username+"\nPassword: "+password+"\n\n6) احفظ أو اضغط Login، وستظهر القنوات والتصنيفات المتاحة في Zkaria TV.\n\nبديل: اختر M3U Playlist والصق رابط M3U الظاهر في صفحة السيرفر.\n\nلإيقاف المشاركة ارجع إلى Zkaria TV واضغط إيقاف السيرفر. إذا تغيّرت شبكة Wi‑Fi فقد يتغير IP ويجب تحديثه في التلفاز.\n\nمهم: الخدمة محلية داخل الشبكة وليست رابطاً عاماً عبر الإنترنت. لا تشارك بيانات الدخول مع أشخاص غير موثوقين.";
        new AlertDialog.Builder(this).setTitle("طريقة تشغيل Zkaria TV على التلفاز").setMessage(msg).setPositiveButton("فهمت",null).setNeutralButton("نسخ رابط M3U",(d,w)->copyM3u()).show();
    }
    @Override protected void onResume(){super.onResume();handler.post(refresher);}
    @Override protected void onPause(){super.onPause();handler.removeCallbacks(refresher);}
}
