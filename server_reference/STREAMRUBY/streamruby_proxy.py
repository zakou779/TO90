import requests
import re
import threading
from urllib.parse import urljoin, quote
from flask import Flask, Response, request, abort

EMBED = "https://stmruby.com/embed-00x10h5hp1sy.html"
HOST = "127.0.0.1"
PORT = 8788

UA = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
    "AppleWebKit/537.36 (KHTML, like Gecko) "
    "Chrome/124.0.0.0 Safari/537.36"
)

app = Flask(__name__)
session = requests.Session()
session.headers.update({"User-Agent": UA, "Accept": "*/*"})
lock = threading.RLock()
embed_url = EMBED
origin = "https://nuvorel.top"

def upstream_headers():
    return {
        "User-Agent": UA,
        "Referer": embed_url,
        "Origin": origin,
        "Accept": "*/*"
    }

def local_url(url):
    return "/proxy?url=" + quote(url, safe="")

def rewrite_playlist(text, base_url):
    output = []

    for line in text.splitlines():
        stripped = line.strip()

        if not stripped:
            output.append(line)
        elif stripped.startswith("#"):
            def replace_uri(match):
                absolute = urljoin(base_url, match.group(2))
                return match.group(1) + local_url(absolute) + match.group(3)

            line = re.sub(r'(URI=")([^"]+)(")', replace_uri, line)
            output.append(line)
        else:
            output.append(local_url(urljoin(base_url, stripped)))

    return "\n".join(output) + "\n"

def extract_stream():
    global embed_url, origin

    with lock:
        page = session.get(EMBED, timeout=30)
        page.raise_for_status()

        embed_url = page.url
        from urllib.parse import urlparse
        origin = urlparse(embed_url).scheme + "://" + urlparse(embed_url).netloc

        match = re.search(
            r'sources\s*:\s*\[\s*\{\s*file\s*:\s*["\']([^"\']+)',
            page.text,
            re.I
        )

        if not match:
            raise RuntimeError("لم يتم العثور على رابط StreamRuby")

        return match.group(1).replace("&amp;", "&")

@app.route("/")
def home():
    return '<h3>StreamRuby Local Proxy</h3><a href="/start">Open stream</a>'

@app.route("/start")
def start():
    try:
        master = extract_stream()

        with lock:
            r = session.get(master, headers=upstream_headers(), timeout=30)

        r.raise_for_status()

        if "#EXTM3U" not in r.text[:3000]:
            return Response("Invalid master playlist", status=502)

        return Response(
            rewrite_playlist(r.text, master),
            content_type="application/vnd.apple.mpegurl"
        )

    except Exception as e:
        return Response("START ERROR: " + str(e), status=502)

@app.route("/proxy")
def proxy():
    url = request.args.get("url", "")

    if not url.startswith(("https://", "http://")):
        abort(400)

    headers = upstream_headers()

    if "Range" in request.headers:
        headers["Range"] = request.headers["Range"]

    try:
        with lock:
            r = session.get(
                url,
                headers=headers,
                timeout=40,
                stream=True
            )

        status = r.status_code

        if status not in (200, 206):
            body = r.content
            r.close()
            return Response(body, status=status)

        content_type = r.headers.get(
            "Content-Type", "application/octet-stream"
        )

        if (
            "mpegurl" in content_type.lower()
            or url.lower().split("?")[0].endswith(".m3u8")
        ):
            body = r.content.decode("utf-8", errors="replace")
            r.close()

            return Response(
                rewrite_playlist(body, url),
                status=status,
                content_type="application/vnd.apple.mpegurl"
            )

        def generate():
            try:
                for chunk in r.iter_content(64 * 1024):
                    if chunk:
                        yield chunk
            finally:
                r.close()

        response = Response(
            generate(),
            status=status,
            content_type=content_type,
            direct_passthrough=True
        )

        for key in ("Content-Range", "Accept-Ranges"):
            if key in r.headers:
                response.headers[key] = r.headers[key]

        return response

    except Exception as e:
        return Response("PROXY ERROR: " + str(e), status=502)

if __name__ == "__main__":
    print("Preparing StreamRuby session...")
    try:
        extract_stream()
        print("StreamRuby session ready.")
        print("VLC URL: http://127.0.0.1:8788/start")
        app.run(host=HOST, port=PORT, threaded=True)
    except Exception as e:
        print("ERROR:", e)
