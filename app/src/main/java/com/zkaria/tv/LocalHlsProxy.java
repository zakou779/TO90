package com.zkaria.tv;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One loopback HTTP proxy per provider. Each instance owns its own session and headers. */
final class LocalHlsProxy {
    private static final Map<Integer,LocalHlsProxy> INSTANCES = new ConcurrentHashMap<>();
    private int port;
    private final String provider;
    private final ServerResolver.ProviderSession session;
    private volatile Map<String,String> upstreamHeaders;
    private volatile String initialUrl;
    private volatile String initialPlaylist;
    private volatile boolean running;
    private ServerSocket serverSocket;

    static LocalHlsProxy get(int port, String provider, ServerResolver.ProviderSession session, Map<String,String> headers) throws Exception {
        LocalHlsProxy proxy = INSTANCES.get(port);
        if (proxy == null) {
            LocalHlsProxy fresh = new LocalHlsProxy(port, provider, session, headers);
            LocalHlsProxy previous = INSTANCES.putIfAbsent(port, fresh);
            proxy = previous == null ? fresh : previous;
        }
        proxy.update(session, headers);
        proxy.ensureStarted();
        return proxy;
    }

    private LocalHlsProxy(int port, String provider, ServerResolver.ProviderSession session, Map<String,String> headers) {
        this.port=port; this.provider=provider; this.session=session; this.upstreamHeaders=new HashMap<>(headers);
    }

    private synchronized void update(ServerResolver.ProviderSession s, Map<String,String> h) {
        // The provider instance is stable; session objects are provider-specific and not shared.
        if (s != this.session) throw new IllegalStateException("Proxy session mismatch for " + provider);
        this.upstreamHeaders = new HashMap<>(h);
    }

    synchronized void setInitialPlaylist(String url, String body) {
        initialUrl=url; initialPlaylist=body;
    }

    String getStartUrl() { return "http://127.0.0.1:" + port + "/start"; }
    int getPort() { return port; }

    private synchronized void ensureStarted() throws Exception {
        if (running) return;
        try {
            serverSocket = new ServerSocket(port, 16, java.net.InetAddress.getByName("127.0.0.1"));
        } catch (java.net.BindException occupied) {
            // A Termux test proxy may still own the documented port; keep this provider isolated on an ephemeral loopback port.
            serverSocket = new ServerSocket(0, 16, java.net.InetAddress.getByName("127.0.0.1"));
            port = serverSocket.getLocalPort();
        }
        running=true;
        Thread acceptor = new Thread(() -> {
            while (running) {
                try {
                    Socket client=serverSocket.accept();
                    Thread worker=new Thread(() -> handle(client), "ZK-HLS-"+provider);
                    worker.setDaemon(true); worker.start();
                } catch (Exception e) {
                    if (running) android.util.Log.e("ZAKARIA-TV", provider+" proxy accept error", e);
                }
            }
        }, "ZK-PROXY-"+provider);
        acceptor.setDaemon(true); acceptor.start();
    }

    private void handle(Socket socket) {
        try (Socket client=socket;
             BufferedInputStream in=new BufferedInputStream(client.getInputStream());
             BufferedOutputStream out=new BufferedOutputStream(client.getOutputStream())) {
            String requestLine=readLine(in);
            if (requestLine == null) return;
            String[] parts=requestLine.split(" ");
            if (parts.length < 2) { sendText(out,400,"Bad Request","Invalid request"); return; }
            String path=parts[1];
            Map<String,String> requestHeaders=new HashMap<>();
            String line;
            while ((line=readLine(in)) != null && !line.isEmpty()) {
                int colon=line.indexOf(':'); if (colon>0) requestHeaders.put(line.substring(0,colon).trim().toLowerCase(Locale.ROOT),line.substring(colon+1).trim());
            }
            if (path.equals("/health") || path.equals("/")) { sendText(out,200,"OK",provider+" local proxy running"); return; }
            if (path.equals("/start")) {
                String url=initialUrl, playlist=initialPlaylist;
                if (url == null || playlist == null) { sendText(out,502,"Bad Gateway","Initial playlist not prepared"); return; }
                initialUrl=null; initialPlaylist=null;
                sendPlaylist(out,200,rewritePlaylist(playlist,url)); return;
            }
            if (!path.startsWith("/proxy?")) { sendText(out,404,"Not Found","Not found"); return; }
            String target=queryValue(path.substring(path.indexOf('?')+1),"url");
            if (target.isEmpty() || !(target.startsWith("http://") || target.startsWith("https://"))) { sendText(out,400,"Bad Request","Invalid upstream URL"); return; }
            Map<String,String> headers=new HashMap<>(upstreamHeaders);
            String range=requestHeaders.get("range"); if (range != null) headers.put("Range",range);
            HttpURLConnection upstream=session.open(target,"GET",headers,null,20000,60000);
            int status=upstream.getResponseCode(); session.saveCookies(upstream);
            InputStream upstreamIn=(status>=200&&status<400)?upstream.getInputStream():upstream.getErrorStream();
            if (upstreamIn == null) { sendText(out,status,"Upstream", "Upstream response has no body"); upstream.disconnect(); return; }
            String contentType=upstream.getContentType(); if (contentType == null) contentType="application/octet-stream";
            boolean maybePlaylist=target.toLowerCase(Locale.ROOT).contains(".m3u8") || contentType.toLowerCase(Locale.ROOT).contains("mpegurl");
            byte[] prefix=readPrefix(upstreamIn,512);
            boolean sniffedPlaylist=new String(prefix,StandardCharsets.UTF_8).contains("#EXTM3U");
            if (maybePlaylist || sniffedPlaylist) {
                byte[] rest=readAll(upstreamIn); upstream.disconnect();
                byte[] data=new byte[prefix.length+rest.length]; System.arraycopy(prefix,0,data,0,prefix.length); System.arraycopy(rest,0,data,prefix.length,rest.length);
                String text=new String(data,StandardCharsets.UTF_8);
                if (text.contains("#EXTM3U")) { sendPlaylist(out,status,rewritePlaylist(text,upstream.getURL().toString())); return; }
                sendBytes(out,status,contentType,data,upstream); return;
            }
            long length=-1; try { String lengthHeader=upstream.getHeaderField("Content-Length"); if(lengthHeader!=null) length=Long.parseLong(lengthHeader); } catch(Exception ignored) {}
            String contentRange=upstream.getHeaderField("Content-Range");
            String acceptRanges=upstream.getHeaderField("Accept-Ranges");
            writeStatus(out,status);
            writeHeader(out,"Content-Type",contentType);
            if (contentRange != null) writeHeader(out,"Content-Range",contentRange);
            if (acceptRanges != null) writeHeader(out,"Accept-Ranges",acceptRanges);
            if (length >= 0) writeHeader(out,"Content-Length",String.valueOf(length));
            else writeHeader(out,"Transfer-Encoding","chunked");
            writeHeader(out,"Connection","close"); out.write("\r\n".getBytes(StandardCharsets.US_ASCII)); out.flush();
            if(prefix.length>0){ if(length<0){out.write(Integer.toHexString(prefix.length).getBytes(StandardCharsets.US_ASCII));out.write("\r\n".getBytes(StandardCharsets.US_ASCII));} out.write(prefix); if(length<0)out.write("\r\n".getBytes(StandardCharsets.US_ASCII)); }
            byte[] buffer=new byte[64*1024]; int n;
            while ((n=upstreamIn.read(buffer))!=-1) {
                if (length < 0) { out.write(Integer.toHexString(n).getBytes(StandardCharsets.US_ASCII)); out.write("\r\n".getBytes(StandardCharsets.US_ASCII)); }
                out.write(buffer,0,n);
                if (length < 0) out.write("\r\n".getBytes(StandardCharsets.US_ASCII));
                out.flush();
            }
            if (length < 0) out.write("0\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            upstreamIn.close(); upstream.disconnect(); out.flush();
        } catch (Exception e) {
            android.util.Log.e("ZAKARIA-TV",provider+" proxy request failed",e);
        }
    }

    private String rewritePlaylist(String text, String baseUrl) throws Exception {
        StringBuilder result=new StringBuilder();
        String[] lines=text.split("\\r?\\n",-1);
        Pattern uriPattern=Pattern.compile("URI=\\\"([^\\\"]+)\\\"");
        for (int i=0;i<lines.length;i++) {
            String original=lines[i]; String trimmed=original.trim();
            if (trimmed.isEmpty()) { result.append(original); }
            else if (trimmed.startsWith("#")) {
                Matcher m=uriPattern.matcher(original); StringBuffer b=new StringBuffer();
                while(m.find()) {
                    String absolute=new URL(new URL(baseUrl),m.group(1)).toString();
                    m.appendReplacement(b,Matcher.quoteReplacement("URI=\""+localUrl(absolute)+"\""));
                }
                m.appendTail(b); result.append(b);
            } else {
                String absolute=new URL(new URL(baseUrl),trimmed).toString(); result.append(localUrl(absolute));
            }
            if (i < lines.length-1) result.append('\n');
        }
        return result.toString();
    }

    private String localUrl(String url) throws Exception { return "/proxy?url="+URLEncoder.encode(url,"UTF-8"); }
    private static String queryValue(String query,String key) throws Exception {
        for(String part:query.split("&")) { int p=part.indexOf('='); if(p>=0 && part.substring(0,p).equals(key)) return URLDecoder.decode(part.substring(p+1),"UTF-8"); }
        return "";
    }
    private static String readLine(InputStream in) throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream(); int c; boolean got=false;
        while((c=in.read())!=-1) { got=true; if(c=='\n') break; if(c!='\r') out.write(c); }
        if(!got && out.size()==0) return null; return out.toString("UTF-8");
    }
    private static byte[] readPrefix(InputStream in,int max) throws Exception { ByteArrayOutputStream out=new ByteArrayOutputStream(); byte[] b=new byte[max]; while(out.size()<max){int n=in.read(b,0,max-out.size());if(n<0)break;out.write(b,0,n);}return out.toByteArray(); }
    private static byte[] readAll(InputStream in) throws Exception { try(InputStream x=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[16384];int n;while((n=x.read(b))!=-1)out.write(b,0,n);return out.toByteArray();} }
    private static void sendPlaylist(OutputStream out,int status,String body) throws Exception { sendBytes(out,status,"application/vnd.apple.mpegurl",body.getBytes(StandardCharsets.UTF_8),null); }
    private static void sendText(OutputStream out,int status,String reason,String body) throws Exception { sendBytes(out,status,"text/plain; charset=utf-8",body.getBytes(StandardCharsets.UTF_8),null); }
    private static void sendBytes(OutputStream out,int status,String type,byte[] body,HttpURLConnection ignored) throws Exception {
        writeStatus(out,status); writeHeader(out,"Content-Type",type); writeHeader(out,"Content-Length",String.valueOf(body.length)); writeHeader(out,"Cache-Control","no-cache"); writeHeader(out,"Connection","close"); out.write("\r\n".getBytes(StandardCharsets.US_ASCII)); out.write(body); out.flush();
    }
    private static void writeStatus(OutputStream out,int status) throws Exception { String reason=status==200?"OK":status==206?"Partial Content":status==404?"Not Found":status==400?"Bad Request":status==502?"Bad Gateway":"Upstream"; out.write(("HTTP/1.1 "+status+" "+reason+"\r\n").getBytes(StandardCharsets.US_ASCII)); }
    private static void writeHeader(OutputStream out,String name,String value) throws Exception { out.write((name+": "+value+"\r\n").getBytes(StandardCharsets.ISO_8859_1)); }
}
