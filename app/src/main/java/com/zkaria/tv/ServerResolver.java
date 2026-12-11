package com.zkaria.tv;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Independent, provider-specific extractors. No provider shares cookies or request headers. */
public final class ServerResolver {
    private static final String API_HANERIX = "https://mawdhou3.com/scrapefinal/earnvids.php";
    private static final String API_TURKI = "https://mawdhou3.com/scrapefinal/turki.php";
    private static final String API_VIDARAA = "https://mawdhou3.com/scrapefinal/vidaara.php";
    private static final String UA_CHROME_141 = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36";
    private static final String UA_CHROME_124 = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
    private static final String UA_ANDROID = "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36";
    private static final Map<String, ProviderSession> SESSIONS = new ConcurrentHashMap<>();

    private ServerResolver() {}

    public static JSONObject resolve(Context context, JSONObject source, String mediaTitle) throws Exception {
        String sourceUrl = source.optString("link", "").trim();
        String serverName = source.optString("server", source.optString("name", "سيرفر غير معروف")).trim();
        if (!sourceUrl.startsWith("http://") && !sourceUrl.startsWith("https://"))
            throw new ResolveException("استخراج", "رابط المصدر غير صالح: " + sourceUrl);

        if (isDirect(sourceUrl)) return directResult(serverName, sourceUrl, source);
        String provider = detectProvider(serverName, sourceUrl);
        if (provider == null) {
            if (isDirect(sourceUrl)) return directResult(serverName, sourceUrl, source);
            throw new ResolveException("استخراج", "لم يتم التعرف على نوع السيرفر: " + serverName + " / " + host(sourceUrl));
        }

        ProviderSession s = SESSIONS.get(provider);
        if (s == null) {
            synchronized (SESSIONS) { s = SESSIONS.get(provider); if (s == null) { s = new ProviderSession(); SESSIONS.put(provider, s); } }
        }
        try {
            Extracted extracted = extract(provider, sourceUrl, s);
            if (extracted.master == null || !extracted.master.startsWith("http"))
                throw new ResolveException("استخراج", "لم يتم العثور على رابط HLS صالح");

            Map<String,String> headers = extracted.headers;
            HttpURLConnection check = s.open(extracted.master, "GET", headers, null, 30000, 30000);
            int code = check.getResponseCode();
            s.saveCookies(check);
            byte[] body = readAll(code >= 200 && code < 300 ? check.getInputStream() : check.getErrorStream());
            String contentType = check.getContentType() == null ? "" : check.getContentType();
            String finalUrl = check.getURL().toString();
            check.disconnect();
            String playlist = new String(body, StandardCharsets.UTF_8);
            if (code < 200 || code >= 300)
                throw new ResolveException("Playlist", "HTTP " + code + " أثناء تحميل Master Playlist");
            if (!playlist.contains("#EXTM3U") && !contentType.toLowerCase(Locale.ROOT).contains("mpegurl"))
                throw new ResolveException("Playlist", "الاستجابة ليست HLS Playlist صالحة");

            JSONObject result = new JSONObject();
            result.put("serverName", serverName.isEmpty() ? provider : serverName);
            result.put("provider", provider);
            if ("HANERIX".equals(provider)) {
                result.put("url", finalUrl);
                result.put("headers", jsonHeaders(headers));
                result.put("proxy", false);
            } else {
                int port = portFor(provider);
                LocalHlsProxy proxy = LocalHlsProxy.get(port, provider, s, headers);
                proxy.setInitialPlaylist(finalUrl, playlist);
                result.put("url", proxy.getStartUrl());
                result.put("headers", new JSONObject());
                result.put("proxy", true);
                result.put("port", proxy.getPort());
            }
            result.put("mediaTitle", mediaTitle == null ? "" : mediaTitle);
            return result;
        } catch (ResolveException e) {
            throw e;
        } catch (Exception e) {
            throw new ResolveException("استخراج", e.getClass().getSimpleName() + ": " + safeMessage(e));
        }
    }

    private static Extracted extract(String provider, String embed, ProviderSession s) throws Exception {
        switch (provider) {
            case "HANERIX": {
                Map<String,String> pageHeaders = headers(UA_CHROME_141, "https://topcinemaa.vip/", null);
                HttpURLConnection pageConn = s.open(embed, "GET", pageHeaders, null, 30000, 30000);
                int status = pageConn.getResponseCode(); s.saveCookies(pageConn);
                String html = new String(readAll(status >= 200 && status < 300 ? pageConn.getInputStream() : pageConn.getErrorStream()), StandardCharsets.UTF_8);
                pageConn.disconnect();
                if (status < 200 || status >= 300) throw new ResolveException("استخراج", "Hanerix Embed HTTP " + status);
                Map<String,String> postHeaders = headers("okhttp/5.0.0-alpha.6", null, "application/x-www-form-urlencoded");
                postHeaders.put("Accept", "application/json");
                String form = form("content", html) + "&" + form("url", embed);
                HttpURLConnection api = s.open(API_HANERIX, "POST", postHeaders, form.getBytes(StandardCharsets.UTF_8), 30000, 60000);
                int apiStatus = api.getResponseCode(); s.saveCookies(api);
                String json = new String(readAll(apiStatus >= 200 && apiStatus < 300 ? api.getInputStream() : api.getErrorStream()), StandardCharsets.UTF_8);
                api.disconnect();
                if (apiStatus < 200 || apiStatus >= 300) throw new ResolveException("استخراج", "Hanerix API HTTP " + apiStatus);
                String master = firstFilteredUrl(json);
                if (master.isEmpty()) throw new ResolveException("استخراج", "Hanerix API لم يُرجع filtered_content");
                Map<String,String> streamHeaders = headers(UA_CHROME_141, embed, null);
                streamHeaders.put("Origin", origin(embed));
                streamHeaders.put("Accept", "*/*");
                String cookie = s.cookieHeader(master); if (!cookie.isEmpty()) streamHeaders.put("Cookie", cookie);
                return new Extracted(master, streamHeaders);
            }
            case "ANAFAST": {
                String ua = UA_CHROME_124;
                Map<String,String> h = headers(ua, null, null); h.put("Accept", "*/*");
                String html = s.getText(embed, h, 30000);
                Matcher m = Pattern.compile("file\\s*:\\s*[\"'](https?://[^\"']+)", Pattern.CASE_INSENSITIVE).matcher(html);
                if (!m.find()) throw new ResolveException("استخراج", "لم يتم العثور على رابط Anafast");
                Map<String,String> stream = headers(ua, embed, null);
                stream.put("Origin", origin(embed)); stream.put("Accept", "*/*");
                return new Extracted(clean(m.group(1)), stream);
            }
            case "STREAMRUBY": {
                Map<String,String> h = headers(UA_CHROME_124, null, null); h.put("Accept", "*/*");
                ProviderSession.TextResponse page = s.getTextResponse(embed, h, 30000);
                Matcher m = Pattern.compile("sources\\s*:\\s*\\[\\s*\\{\\s*file\\s*:\\s*[\"']([^\"']+)", Pattern.CASE_INSENSITIVE).matcher(page.body);
                if (!m.find()) throw new ResolveException("استخراج", "لم يتم العثور على StreamRuby sources.file");
                Map<String,String> stream = headers(UA_CHROME_124, page.url, null);
                stream.put("Origin", origin(page.url)); stream.put("Accept", "*/*");
                return new Extracted(clean(m.group(1)), stream);
            }
            case "VIDSPEED": {
                Map<String,String> h = headers(UA_CHROME_141, "https://google.com", null);
                String html = s.getText(embed, h, 30000);
                String decoded = unpackPacker(html, true);
                Matcher m = Pattern.compile("file:\\s*\"(https?://[^\"]+\\.m3u8[^\"]*)\"", Pattern.CASE_INSENSITIVE).matcher(decoded);
                if (!m.find()) throw new ResolveException("استخراج", "VidSpeed: لم يتم العثور على M3U8 بعد فك Packer");
                Map<String,String> stream = headers(UA_CHROME_141, embed, null);
                stream.put("Origin", origin(embed)); stream.put("Accept", "*/*");
                return new Extracted(clean(m.group(1)), stream);
            }
            case "VIDTUBE": {
                Map<String,String> h = headers(UA_ANDROID, embed, null); h.put("Origin", origin(embed));
                String html = s.getText(embed, h, 30000);
                Matcher scripts = Pattern.compile("<script\\b[^>]*>(.*?)</script\\s*>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL).matcher(html);
                String master = "";
                while (scripts.find()) {
                    String script = scripts.group(1);
                    if (!script.contains("eval(function(p,a,c,k,e,d)")) continue;
                    try {
                        String decoded = unpackPacker(script, false);
                        Matcher m = Pattern.compile("file\\s*:\\s*[\"'](https?://[^\"']+\\.m3u8[^\"']*)", Pattern.CASE_INSENSITIVE).matcher(decoded);
                        if (m.find()) { master = clean(m.group(1)); break; }
                    } catch (Exception decodeFailure) {
                        android.util.Log.w("ZAKARIA-TV", "VidTube packed script skipped: " + decodeFailure.getMessage());
                    }
                }
                if (master.isEmpty()) throw new ResolveException("استخراج", "VidTube: فشل فك Packer أو لم يظهر رابط M3U8");
                Map<String,String> stream = headers(UA_ANDROID, embed, null);
                stream.put("Origin", origin(embed)); stream.put("Accept", "*/*");
                return new Extracted(master, stream);
            }
            case "TURKI_MP5": {
                String endpoint = API_TURKI + "?api=" + URLEncoder.encode(embed, "UTF-8");
                Map<String,String> h = headers(UA_CHROME_141, embed, null);
                String body = s.getText(endpoint, h, 30000);
                Matcher m = Pattern.compile("file\\s*:\\s*[\"'](https?://[^\"']+\\.m3u8[^\"']*)", Pattern.CASE_INSENSITIVE).matcher(body);
                boolean hasFileMatch = m.find();
                if (!hasFileMatch) {
                    m = Pattern.compile("https?://[^\"'\\s<>]+\\.m3u8[^\"'\\s<>]*", Pattern.CASE_INSENSITIVE).matcher(body);
                    hasFileMatch = m.find();
                }
                if (!hasFileMatch) throw new ResolveException("استخراج", "Turki API لم يُرجع M3U8");
                String master = m.groupCount() >= 1 ? m.group(1) : m.group(0);
                if (master == null || master.isEmpty()) master = m.group(0);
                Map<String,String> stream = headers(UA_CHROME_141, embed, null);
                stream.put("Accept", "*/*");
                return new Extracted(clean(master), stream);
            }
            case "VIDARAA": {
                Map<String,String> h = headers(UA_CHROME_141, embed, null);
                String html = s.getText(embed, h, 30000);
                Map<String,String> apiHeaders = headers("okhttp/5.0.0-alpha.6", embed, "application/x-www-form-urlencoded");
                apiHeaders.put("Accept", "application/json");
                String form = form("content", html) + "&" + form("url", embed);
                HttpURLConnection api = s.open(API_VIDARAA, "POST", apiHeaders, form.getBytes(StandardCharsets.UTF_8), 30000, 45000);
                int code = api.getResponseCode(); s.saveCookies(api);
                String json = new String(readAll(code >= 200 && code < 300 ? api.getInputStream() : api.getErrorStream()), StandardCharsets.UTF_8);
                api.disconnect();
                if (code < 200 || code >= 300) throw new ResolveException("استخراج", "Vidaraa API HTTP " + code);
                JSONObject data = new JSONObject(json);
                if (!"success".equalsIgnoreCase(data.optString("status", ""))) throw new ResolveException("استخراج", "Vidaraa API status ليس success");
                String master = firstFilteredUrl(json);
                if (master.isEmpty()) throw new ResolveException("استخراج", "Vidaraa API لم يُرجع filtered_content");
                Map<String,String> stream = headers(UA_CHROME_141, embed, null);
                stream.put("Accept", "*/*");
                return new Extracted(master, stream);
            }
        }
        throw new ResolveException("استخراج", "Extractor غير مدعوم: " + provider);
    }

    private static JSONObject directResult(String name, String url, JSONObject source) throws Exception {
        JSONObject r = new JSONObject(); r.put("serverName", name); r.put("url", url); r.put("proxy", false);
        JSONObject h = source.optJSONObject("headers"); if (h == null) h = new JSONObject();
        String referer=source.optString("referer",""); String userAgent=source.optString("userAgent","");
        if(!referer.isEmpty())h.put("Referer",referer); if(!userAgent.isEmpty())h.put("User-Agent",userAgent);
        r.put("headers", h); return r;
    }

    private static String detectProvider(String server, String link) {
        String n = (server == null ? "" : server).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        String h = host(link).toLowerCase(Locale.ROOT);
        if (n.contains("hanerix") || n.contains("streamwish") || h.contains("hanerix.com") || h.contains("streamwish")) return "HANERIX";
        if (n.contains("anafast") || h.contains("anafast")) return "ANAFAST";
        if (n.contains("streamruby") || n.contains("stmruby") || h.contains("stmruby.com") || h.contains("nuvorel.top")) return "STREAMRUBY";
        if (n.contains("vidspeed") || h.contains("vidspeed")) return "VIDSPEED";
        if (n.contains("vidtube") || h.contains("vidtube")) return "VIDTUBE";
        if (n.contains("turki") || n.contains("mp5") || h.contains("okhd.site")) return "TURKI_MP5";
        if (n.contains("vidaraa") || h.contains("vidaraa")) return "VIDARAA";
        return null;
    }

    private static int portFor(String provider) {
        switch (provider) {
            case "ANAFAST": return 8787;
            case "STREAMRUBY": return 8788;
            case "VIDSPEED": return 8789;
            case "VIDTUBE": return 8790;
            case "TURKI_MP5": return 8791;
            case "VIDARAA": return 8792;
            default: return 0;
        }
    }

    private static String unpackPacker(String input) throws Exception { return unpackPacker(input,false); }

    private static String unpackPacker(String input,boolean forceBase36) throws Exception {
        Matcher m = Pattern.compile("\\}\\s*\\(\\s*'((?:\\\\.|[^'])*)'\\s*,\\s*(\\d+)\\s*,\\s*(\\d+)\\s*,\\s*'((?:\\\\.|[^'])*)'\\.split\\('\\|'\\)", Pattern.DOTALL).matcher(input);
        if (!m.find()) throw new Exception("Packed JavaScript pattern not found");
        String code = m.group(1).replace("\\'", "'").replace("\\\\", "\\");
        int radix = forceBase36 ? 36 : Integer.parseInt(m.group(2));
        int count = Integer.parseInt(m.group(3));
        String[] words = m.group(4).split("\\|", -1);
        for (int i = count - 1; i >= 0; i--) {
            if (i >= words.length || words[i].isEmpty()) continue;
            String token = encodePackerToken(i, radix);
            code = Pattern.compile("\\b" + Pattern.quote(token) + "\\b").matcher(code).replaceAll(Matcher.quoteReplacement(words[i]));
        }
        return code;
    }

    private static String encodePackerToken(int value,int radix) {
        StringBuilder out=new StringBuilder(); int n=value;
        do { int digit=n%radix; char ch=digit>35?(char)(digit+29):Character.forDigit(digit,36); out.insert(0,ch); n/=radix; } while(n>0);
        return out.toString();
    }

    private static String firstFilteredUrl(String json) throws Exception {
        JSONObject o = new JSONObject(json); JSONArray a = o.optJSONArray("filtered_content");
        if (a != null) {
            for (int i=0;i<a.length();i++) { String u = clean(a.optString(i, "")); if (u.toLowerCase(Locale.ROOT).contains(".m3u8")) return u; }
            if (a.length() > 0) return clean(a.optString(0, ""));
        }
        String single=clean(o.optString("filtered_content", ""));
        return single.toLowerCase(Locale.ROOT).contains(".m3u8") ? single : "";
    }

    private static Map<String,String> headers(String ua, String referer, String contentType) {
        Map<String,String> h = new HashMap<>(); if (ua != null) h.put("User-Agent", ua);
        if (referer != null && !referer.isEmpty()) h.put("Referer", referer);
        if (contentType != null) h.put("Content-Type", contentType);
        h.put("Accept", "*/*"); return h;
    }
    private static JSONObject jsonHeaders(Map<String,String> headers) throws Exception { JSONObject o = new JSONObject(); for (Map.Entry<String,String> e:headers.entrySet()) o.put(e.getKey(),e.getValue()); return o; }
    private static String form(String k, String v) throws Exception { return URLEncoder.encode(k,"UTF-8") + "=" + URLEncoder.encode(v,"UTF-8"); }
    private static String host(String url) { try { return new URL(url).getHost(); } catch(Exception e) { return ""; } }
    private static String origin(String url) { try { URL u=new URL(url); return u.getProtocol()+"://"+u.getHost(); } catch(Exception e) { return ""; } }
    private static String clean(String s) { return s == null ? "" : s.replace("\\/","/").replace("&amp;","&").trim(); }
    public static boolean isDirect(String u) { if (u == null) return false; String x=u.toLowerCase(Locale.ROOT); return x.matches("(?s)^https?://.*\\.(m3u8|mp4|m4v|webm|mpd|mp3|aac)(\\?.*)?$") || x.contains(".m3u8?") || x.contains("type=m3u8") || x.contains("format=mp4"); }
    private static byte[] readAll(InputStream in) throws Exception { if (in == null) return new byte[0]; try (InputStream x=in; ByteArrayOutputStream out=new ByteArrayOutputStream()) { byte[] b=new byte[16384]; int n; while((n=x.read(b))!=-1) out.write(b,0,n); return out.toByteArray(); } }
    private static String safeMessage(Exception e) { return e.getMessage() == null ? e.toString() : e.getMessage(); }

    static final class Extracted { final String master; final Map<String,String> headers; Extracted(String m, Map<String,String> h) { master=m; headers=h; } }

    static final class ProviderSession {
        private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        synchronized HttpURLConnection open(String url, String method, Map<String,String> headers, byte[] body, int connect, int read) throws Exception {
            String current=url; String currentMethod=method; byte[] currentBody=body;
            for(int redirects=0;redirects<=10;redirects++) {
                HttpURLConnection c=(HttpURLConnection)new URL(current).openConnection();
                c.setInstanceFollowRedirects(false); c.setUseCaches(false); c.setConnectTimeout(connect); c.setReadTimeout(read); c.setRequestMethod(currentMethod);
                if (headers != null) for (Map.Entry<String,String> e:headers.entrySet()) c.setRequestProperty(e.getKey(),e.getValue());
                try { Map<String,List<String>> cookieHeaders=cookies.get(new URI(current), Collections.emptyMap()); for (Map.Entry<String,List<String>> e:cookieHeaders.entrySet()) if (!e.getValue().isEmpty()) c.setRequestProperty(e.getKey(), joinCookieValues(e.getValue())); } catch(Exception ignored) {}
                if (currentBody != null) { c.setDoOutput(true); try(OutputStream out=c.getOutputStream()){out.write(currentBody);} }
                int code=c.getResponseCode(); saveCookies(c);
                String location=c.getHeaderField("Location");
                if ((code==301||code==302||code==303||code==307||code==308) && location!=null && !location.isEmpty()) {
                    String next=new URL(new URL(current),location).toString(); c.disconnect(); current=next;
                    if(code==303 || ((code==301||code==302) && "POST".equalsIgnoreCase(currentMethod))) { currentMethod="GET"; currentBody=null; }
                    continue;
                }
                return c;
            }
            throw new Exception("Too many redirects: " + url);
        }
        private String joinCookieValues(List<String> values) { StringBuilder out=new StringBuilder(); for(String value:values){if(out.length()>0)out.append("; ");out.append(value);} return out.toString(); }
        synchronized String cookieHeader(String url) {
            try { Map<String,List<String>> map=cookies.get(new URI(url),Collections.emptyMap()); List<String> values=map.get("Cookie"); if(values==null||values.isEmpty()) values=map.get("Cookie2"); if(values==null)return ""; StringBuilder joined=new StringBuilder(); for(String value:values){if(joined.length()>0)joined.append("; ");joined.append(value);} return joined.toString(); } catch(Exception e) { return ""; }
        }
        synchronized void saveCookies(HttpURLConnection c) {
            try { cookies.put(c.getURL().toURI(), c.getHeaderFields()); } catch(Exception ignored) {}
        }
        String getText(String url, Map<String,String> h, int timeout) throws Exception { return getTextResponse(url,h,timeout).body; }
        TextResponse getTextResponse(String url, Map<String,String> h, int timeout) throws Exception {
            HttpURLConnection c=open(url,"GET",h,null,timeout,timeout); int code=c.getResponseCode(); saveCookies(c); String finalUrl=c.getURL().toString(); byte[] bytes=readAll(code>=200&&code<300?c.getInputStream():c.getErrorStream()); c.disconnect(); if(code<200||code>=300) throw new Exception("HTTP "+code+" for "+url); return new TextResponse(finalUrl,new String(bytes,StandardCharsets.UTF_8));
        }
        static final class TextResponse { final String url,body; TextResponse(String u,String b){url=u;body=b;} }
    }

    public static final class ResolveException extends Exception {
        public final String stage; public ResolveException(String stage,String message){super(message);this.stage=stage;}
    }
}
