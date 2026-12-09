package com.zkaria.tv;

import android.app.*;
import android.content.*;
import android.net.wifi.WifiManager;
import android.os.*;
import android.text.format.Formatter;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** Local Xtream-compatible gateway for channels available in Zkaria TV. */
public class XtreamServerService extends Service {
    public static final String ACTION_START="com.zkaria.tv.XTREAM_START";
    public static final String ACTION_STOP="com.zkaria.tv.XTREAM_STOP";
    public static final int PORT=8888;
    private static final String API="https://live.liatv.net/api";
    private static volatile boolean running=false;
    private static volatile String localIp="0.0.0.0";
    private static volatile String lastError="";
    private ServerSocket serverSocket;
    private Thread acceptThread;
    private ExecutorService clients=Executors.newCachedThreadPool();
    private final LinkedHashMap<Integer,JSONObject> channels=new LinkedHashMap<>();
    private final Map<Integer,CacheEntry> streamCache=new ConcurrentHashMap<>();
    private String username="", password="";

    private static class CacheEntry { String url; long time; CacheEntry(String u){url=u;time=System.currentTimeMillis();} }

    public static boolean isRunning(){return running;}
    public static String getLocalIp(){return localIp;}
    public static String getLastError(){return lastError;}

    @Override public void onCreate(){super.onCreate(); createChannel(); android.content.SharedPreferences p=getSharedPreferences("xtream",0); username=p.getString("username","zkaria"); password=p.getString("password","tv2026");}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null && ACTION_STOP.equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        startForeground(7721,notification("يتم تشغيل سيرفر Xtream المحلي..."));
        if(!running) startServer();
        return START_STICKY;
    }
    private void createChannel(){
        if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel("zkaria_xtream","Zkaria Xtream Server",NotificationManager.IMPORTANCE_LOW);c.setDescription("حالة سيرفر مشاركة القنوات المحلي");((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);}
    }
    private Notification notification(String message){
        Intent open=new Intent(this,XtreamActivity.class); PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0));
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"zkaria_xtream"):new Notification.Builder(this);
        return b.setContentTitle("Zkaria TV • Xtream").setContentText(message).setSmallIcon(android.R.drawable.ic_media_play).setContentIntent(pi).setOngoing(true).build();
    }
    private void updateNotification(String s){((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(7721,notification(s));}
    private void startServer(){
        running=true; lastError=""; localIp=findIp();
        acceptThread=new Thread(()->{
            try{
                serverSocket=new ServerSocket();serverSocket.setReuseAddress(true);serverSocket.bind(new InetSocketAddress("0.0.0.0",PORT));
                if(!running){serverSocket.close();return;}
                loadChannels(); updateNotification("يعمل على http://"+localIp+":"+PORT);
                while(running){final Socket s=serverSocket.accept();clients.execute(()->handleClient(s));}
            }catch(Exception e){lastError=e.getMessage()==null?"Server error":e.getMessage();running=false;updateNotification("توقف السيرفر: "+lastError);stopSelf();}
        },"Zkaria-Xtream-Server");acceptThread.start();
    }
    private String findIp(){
        try{WifiManager wm=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);if(wm!=null){int ip=wm.getConnectionInfo().getIpAddress();String s=Formatter.formatIpAddress(ip);if(s!=null&&!s.equals("0.0.0.0"))return s;}}catch(Exception ignored){}
        try{Enumeration<NetworkInterface> ns=NetworkInterface.getNetworkInterfaces();while(ns.hasMoreElements()){NetworkInterface n=ns.nextElement();Enumeration<InetAddress> as=n.getInetAddresses();while(as.hasMoreElements()){InetAddress a=as.nextElement();if(!a.isLoopbackAddress()&&a instanceof Inet4Address)return a.getHostAddress();}}}catch(Exception ignored){}
        return "127.0.0.1";
    }
    private JSONObject apiGet(String path)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(API+"/"+path).openConnection();c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setRequestProperty("Accept","application/json");
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))>0)out.write(b,0,n);return new JSONObject(out.toString("UTF-8"));}finally{c.disconnect();}
    }
    private void loadChannels(){
        try{
            JSONObject data=apiGet("networks");JSONObject nets=data.optJSONObject("networks");if(nets==null)throw new Exception("API لم يرجع قائمة الباقات");
            int id=1;Iterator<String> it=nets.keys();while(it.hasNext()){String nid=it.next();JSONObject net=nets.optJSONObject(nid);if(net==null)continue;JSONObject cs=net.optJSONObject("channels");if(cs==null)continue;Iterator<String> ci=cs.keys();while(ci.hasNext()){String cid=ci.next();JSONObject ch=cs.optJSONObject(cid);if(ch==null)continue;JSONObject row=new JSONObject(ch.toString());row.put("_source_id",cid);row.put("_network",nid);row.put("_category",net.optString("name","Live TV"));channels.put(id++,row);}}
            updateNotification("جاهز • "+channels.size()+" قناة • "+localIp+":"+PORT);
        }catch(Exception e){lastError="تعذر تحميل القنوات: "+e.getMessage();updateNotification(lastError);}
    }
    private void handleClient(Socket socket){
        try(Socket s=socket){s.setSoTimeout(45000);BufferedReader r=new BufferedReader(new InputStreamReader(s.getInputStream(),"UTF-8"));String line=r.readLine();if(line==null)return;String[] p=line.split(" ");if(p.length<2)return;String path=p[1];String h;while((h=r.readLine())!=null&&!h.isEmpty()){}
            URI uri=new URI(path);String route=uri.getPath();Map<String,String> q=parseQuery(uri.getRawQuery());
            if(route.equals("/")){sendText(s,200,"text/plain; charset=utf-8","Zkaria TV Xtream Server is running");return;}
            if(route.equals("/player_api.php")||route.equals("/panel_api.php")){if(!auth(q.get("username"),q.get("password"))){sendJson(s,403,new JSONObject().put("user_info",new JSONObject().put("auth",0)));return;}handlePlayerApi(s,q);return;}
            if(route.equals("/get.php")){if(!auth(q.get("username"),q.get("password"))){sendText(s,403,"text/plain","Forbidden");return;}sendM3u(s);return;}
            if(route.startsWith("/live/")){String[] a=route.split("/");if(a.length>=5&&auth(a[2],a[3])){int id=parseInt(a[4].replaceAll("\\..*$",""),-1);proxyChannel(s,id);return;}}
            if(route.startsWith("/proxy/")){String[] a=route.split("/");if(a.length>=4&&auth(a[2],a[3])){String u=q.get("u");if(u!=null){URL target=new URL(u);if(!("http".equalsIgnoreCase(target.getProtocol())||"https".equalsIgnoreCase(target.getProtocol())))throw new Exception("Invalid proxy protocol");proxyUrl(s,target);return;}}}
            sendText(s,404,"text/plain","Not found");
        }catch(Exception ignored){}
    }
    private boolean auth(String u,String p){return username.equals(u)&&password.equals(p);}
    private void handlePlayerApi(Socket s,Map<String,String> q)throws Exception{
        String action=q.get("action");if(action==null){JSONObject root=new JSONObject();root.put("user_info",new JSONObject().put("username",username).put("password",password).put("auth",1).put("status","Active").put("exp_date",null).put("is_trial","0").put("active_cons","0").put("max_connections","3").put("allowed_output_formats",new JSONArray().put("m3u8").put("ts")));root.put("server_info",new JSONObject().put("url",localIp).put("port",PORT).put("https_port",PORT).put("server_protocol","http").put("timezone","Africa/Algiers"));sendJson(s,200,root);return;}
        if(action.equals("get_live_categories")){JSONArray a=new JSONArray();LinkedHashSet<String> cats=new LinkedHashSet<>();for(JSONObject ch:channels.values())cats.add(ch.optString("_category","Live TV"));int id=1;for(String c:cats)a.put(new JSONObject().put("category_id",id++).put("category_name",c).put("parent_id",0));sendJson(s,200,a);return;}
        if(action.equals("get_live_streams")){JSONArray a=new JSONArray();int id=1;for(JSONObject ch:channels.values()){a.put(streamInfo(id++,ch));}sendJson(s,200,a);return;}
        if(action.equals("get_short_epg")||action.equals("get_simple_data_table")){sendJson(s,200,new JSONObject().put("epg_listings",new JSONArray()));return;}
        sendJson(s,200,new JSONArray());
    }
    private JSONObject streamInfo(int id,JSONObject ch)throws Exception{
        String name=ch.optString("name","Live TV");String logo=ch.optString("logo",ch.optString("image",ch.optString("icon","")));
        return new JSONObject().put("num",id).put("name",name).put("stream_type","live").put("stream_id",id).put("stream_icon",logo).put("epg_channel_id","").put("added","0").put("is_adult",0).put("category_id",categoryId(ch.optString("_category","Live TV"))).put("category_ids",new JSONArray().put(categoryId(ch.optString("_category","Live TV")))).put("custom_sid","").put("tv_archive",0).put("direct_source","").put("container_extension","ts");
    }
    private int categoryId(String name){int i=1;for(String c:new LinkedHashSet<String>(){{for(JSONObject x:channels.values())add(x.optString("_category","Live TV"));}}){if(c.equals(name))return i;i++;}return 1;}
    private void sendM3u(Socket s)throws Exception{
        StringBuilder b=new StringBuilder("#EXTM3U\n");int id=1;for(JSONObject ch:channels.values()){String name=ch.optString("name","Live TV");String group=ch.optString("_category","Live TV").replace(","," ");String logo=ch.optString("logo",ch.optString("image",ch.optString("icon","")));b.append("#EXTINF:-1 tvg-id=\"").append(id).append("\" tvg-name=\"").append(esc(name)).append("\" tvg-logo=\"").append(esc(logo)).append("\" group-title=\"").append(esc(group)).append("\",").append(name).append("\n");b.append("http://").append(localIp).append(':').append(PORT).append("/live/").append(username).append('/').append(password).append('/').append(id).append(".ts\n");id++;}sendText(s,200,"audio/x-mpegurl; charset=utf-8",b.toString());
    }
    private String esc(String s){return s.replace("\"","").replace("\n"," ").replace("\r"," ");}
    private void proxyChannel(Socket s,int id)throws Exception{JSONObject ch=channels.get(id);if(ch==null){sendText(s,404,"text/plain","Unknown channel");return;}String url=getStreamUrl(id,ch);proxyUrl(s,new URL(url));}
    private String getStreamUrl(int id,JSONObject ch)throws Exception{
        CacheEntry ce=streamCache.get(id);if(ce!=null&&System.currentTimeMillis()-ce.time<45000)return ce.url;
        String source=ch.optString("_source_id");JSONObject res=apiGet("channels/"+URLEncoder.encode(source,"UTF-8")+"/stream");JSONObject d=res.optJSONObject("data");JSONArray ss=d==null?null:d.optJSONArray("servers");if(ss==null||ss.length()==0)throw new Exception("No stream server");
        String url="";for(int i=0;i<ss.length();i++){JSONObject v=ss.optJSONObject(i);if(v==null)continue;url=v.optString("proxyUrl",v.optString("url",""));if(url.startsWith("http://")||url.startsWith("https://"))break;url="";}if(url.isEmpty())throw new Exception("Invalid stream URL");streamCache.put(id,new CacheEntry(url));return url;
    }
    private void proxyUrl(Socket s,URL url)throws Exception{
        HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setConnectTimeout(18000);c.setReadTimeout(45000);c.setInstanceFollowRedirects(true);c.setRequestProperty("User-Agent","ZkariaTV-Xtream/2.1");c.setRequestProperty("Accept","*/*");int code=c.getResponseCode();String type=c.getContentType()==null?"application/octet-stream":c.getContentType();
        boolean playlist=url.getPath().toLowerCase(Locale.ROOT).contains("m3u8")||type.toLowerCase(Locale.ROOT).contains("mpegurl");
        InputStream in=code>=400?c.getErrorStream():c.getInputStream();if(in==null){sendText(s,502,"text/plain","Upstream stream unavailable");c.disconnect();return;}
        if(playlist){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0)out.write(buf,0,n);String body=out.toString("UTF-8");body=rewritePlaylist(body,url);sendText(s,code,"application/vnd.apple.mpegurl",body);}
        else{OutputStream out=s.getOutputStream();writeHeaders(out,code,type);byte[] buf=new byte[32768];int n;while((n=in.read(buf))>0){out.write(buf,0,n);out.flush();}}
        in.close();c.disconnect();
    }
    private String rewritePlaylist(String body,URL base)throws Exception{
        StringBuilder out=new StringBuilder();String[] lines=body.split("\\r?\\n");for(String line:lines){String x=line.trim();if(x.isEmpty()){out.append('\n');continue;}if(x.startsWith("#")){if(x.contains("URI=\"")){int p=x.indexOf("URI=\"")+5;int e=x.indexOf('"',p);if(e>p){String old=x.substring(p,e);String absolute=new URL(base,old).toString();x=x.substring(0,p)+localProxy(absolute)+x.substring(e);}}out.append(x).append('\n');}else out.append(localProxy(new URL(base,x).toString())).append('\n');}return out.toString();
    }
    private String localProxy(String u){try{return "http://"+localIp+":"+PORT+"/proxy/"+username+"/"+password+"?u="+URLEncoder.encode(u,"UTF-8");}catch(Exception e){return u;}}
    private Map<String,String> parseQuery(String raw)throws Exception{Map<String,String> m=new HashMap<>();if(raw==null)return m;for(String p:raw.split("&")){String[] a=p.split("=",2);m.put(URLDecoder.decode(a[0],"UTF-8"),a.length>1?URLDecoder.decode(a[1],"UTF-8"):"");}return m;}
    private int parseInt(String s,int d){try{return Integer.parseInt(s);}catch(Exception e){return d;}}
    private void sendJson(Socket s,int code,Object obj)throws Exception{sendText(s,code,"application/json; charset=utf-8",obj.toString());}
    private void sendText(Socket s,int code,String type,String body)throws Exception{byte[] b=body.getBytes("UTF-8");OutputStream o=s.getOutputStream();writeHeaders(o,code,type,b.length);o.write(b);o.flush();}
    private void writeHeaders(OutputStream o,int code,String type)throws Exception{writeHeaders(o,code,type,-1);}
    private void writeHeaders(OutputStream o,int code,String type,int length)throws Exception{String reason=code==200?"OK":code==403?"Forbidden":code==404?"Not Found":"Bad Gateway";String h="HTTP/1.1 "+code+" "+reason+"\r\nContent-Type: "+type+"\r\nAccess-Control-Allow-Origin: *\r\nConnection: close\r\n"+(length>=0?"Content-Length: "+length+"\r\n":"")+"\r\n";o.write(h.getBytes("UTF-8"));o.flush();}
    @Override public void onDestroy(){running=false;try{if(serverSocket!=null)serverSocket.close();}catch(Exception ignored){}if(clients!=null)clients.shutdownNow();((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(7721);super.onDestroy();}
    @Override public android.os.IBinder onBind(Intent i){return null;}
}
