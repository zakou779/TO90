package com.zkaria.tv;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conservative resolver for host definitions whose HTTP flow is explicit in the supplied capture. */
public final class ServerResolver {
    private static JSONArray hosts;
    private ServerResolver() {}

    private static synchronized JSONArray hosts(Context context) throws Exception {
        if (hosts != null) return hosts;
        try (InputStream in = context.getAssets().open("server_hosts.json")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(); byte[] b = new byte[8192]; int n;
            while ((n=in.read(b))>0) out.write(b,0,n);
            hosts = new JSONArray(new String(out.toByteArray(), StandardCharsets.UTF_8));
        }
        return hosts;
    }

    public static JSONObject resolve(Context context, String sourceUrl) throws Exception {
        if (sourceUrl == null || !(sourceUrl.startsWith("http://") || sourceUrl.startsWith("https://")))
            throw new Exception("رابط غير صالح");
        JSONObject host = findHost(context, sourceUrl);
        String referer = host == null ? "" : host.optString("referer", "");
        String ua = host == null ? "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36" : host.optString("useragent", "");
        String candidate = sourceUrl;

        // Only call resolver URLs that explicitly declare a URL parameter in the supplied host config.
        if (host != null) {
            String endpoint = host.optString("urlsite", "").trim();
            String lower = endpoint.toLowerCase(Locale.ROOT);
            if (!endpoint.isEmpty() && (lower.endsWith("?api=") || lower.endsWith("?url=") || lower.endsWith("?apiurl="))) {
                candidate = fetch(endpoint + URLEncoder.encode(sourceUrl, "UTF-8"), ua, referer);
                String extracted = extract(candidate, host.optString("site", ""));
                if (!extracted.isEmpty()) candidate = extracted;
            }
        }

        if (!isDirect(candidate)) {
            String page = fetch(candidate, ua, referer);
            String extracted = extract(page, host == null ? "" : host.optString("site", ""));
            if (extracted.isEmpty()) extracted = extract(page, "");
            if (!extracted.isEmpty()) candidate = extracted;
        }
        if (!isDirect(candidate)) throw new Exception("لم أتمكن من استخراج رابط مباشر؛ هذا السيرفر يحتاج طريقة استخراج غير مدعومة حالياً.");
        JSONObject result = new JSONObject();
        result.put("url", candidate);
        result.put("referer", referer);
        result.put("userAgent", ua);
        return result;
    }

    private static JSONObject findHost(Context c, String url) throws Exception {
        String hostName = new URL(url).getHost().toLowerCase(Locale.ROOT);
        JSONArray a = hosts(c);
        for (int i=0;i<a.length();i++) {
            JSONObject h=a.optJSONObject(i); if(h==null) continue;
            JSONArray domains=h.optJSONArray("domains");
            if(domains!=null) for(int j=0;j<domains.length();j++) {
                String d=domains.optString(j,"").toLowerCase(Locale.ROOT);
                if(!d.isEmpty() && (hostName.equals(d) || hostName.endsWith("."+d))) return h;
            }
            String pattern=h.optString("regex_pattern","");
            if(!pattern.isEmpty()) try { if(Pattern.compile(pattern,Pattern.CASE_INSENSITIVE).matcher(url).matches()) return h; } catch(Exception ignored) {}
        }
        return null;
    }

    private static String fetch(String url, String ua, String referer) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(12000); c.setReadTimeout(18000); c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent",ua==null||ua.isEmpty()?"ZAKARIA-TV/2.3":ua);
        c.setRequestProperty("Accept","*/*");
        if(referer!=null&&!referer.isEmpty()) c.setRequestProperty("Referer",referer);
        int code=c.getResponseCode(); InputStream in=(code>=200&&code<300)?c.getInputStream():c.getErrorStream();
        if(in==null) throw new Exception("HTTP "+code);
        ByteArrayOutputStream out=new ByteArrayOutputStream(); byte[] b=new byte[8192]; int n;
        while((n=in.read(b))>0) out.write(b,0,n); in.close(); c.disconnect();
        if(code<200||code>=300) throw new Exception("HTTP "+code);
        return out.toString("UTF-8");
    }

    private static String extract(String body, String sitePattern) {
        if(body==null) return "";
        try {
            JSONObject o=new JSONObject(body);
            JSONArray arr=o.optJSONArray("filtered_content");
            if(arr!=null) for(int i=0;i<arr.length();i++){String u=arr.optString(i,"");if(isDirect(u))return clean(u);}
            String[] keys={"file","url","source","src","link","stream"};
            for(String k:keys){String u=o.optString(k,"");if(isDirect(u))return clean(u);}
        } catch(Exception ignored) {}
        try {
            JSONArray a=new JSONArray(body);
            for(int i=0;i<a.length();i++){Object v=a.opt(i);if(v instanceof String && isDirect((String)v))return clean((String)v);}
        } catch(Exception ignored) {}
        if(sitePattern!=null&&!sitePattern.isEmpty()) try {
            Matcher m=Pattern.compile(sitePattern,Pattern.CASE_INSENSITIVE|Pattern.DOTALL).matcher(body);
            if(m.find()&&m.groupCount()>=1){String u=m.group(1);if(isDirect(u))return clean(u);}
        } catch(Exception ignored) {}
        Pattern p=Pattern.compile("(?i)(https?:\\/\\/[^\"'\\s<>]+?\\.(?:m3u8|mp4|mpd|webm)(?:\\?[^\"'\\s<>]*)?)");
        Matcher m=p.matcher(body); if(m.find()) return clean(m.group(1).replace("\\/","/"));
        return "";
    }
    private static String clean(String s){return s==null?"":s.replace("\\/","/").replace("&amp;","&").trim();}
    public static boolean isDirect(String u){if(u==null)return false;String x=u.toLowerCase(Locale.ROOT);return x.matches("(?s)^https?://.*\\.(m3u8|mp4|m4v|webm|mpd|mp3|aac)(\\?.*)?$")||x.contains(".m3u8?")||x.contains("type=m3u8")||x.contains("format=mp4");}
}
