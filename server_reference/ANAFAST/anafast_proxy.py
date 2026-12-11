import requests
import re
import threading
from urllib.parse import urljoin, quote, unquote
from flask import Flask, Response, abort

EMBED = "https://anafast.cyou/embed-amod77fmoy0q.html"
HOST = "127.0.0.1"
PORT = 8787

UA = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
    "AppleWebKit/537.36 (KHTML, like Gecko) "
    "Chrome/124.0.0.0 Safari/537.36"
)

app = Flask(__name__)
session = requests.Session()
session.headers.update({
    "User-Agent": UA,
    "Accept": "*/*"
})

lock = threading.RLock()
master_url = None
embed_headers = {
    "Referer": EMBED,
    "Origin": "https://anafast.cyou",
    "User-Agent": UA,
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
            continue

        if stripped.startswith("#"):
            # Rewrite URI="..." attributes used by some HLS tags.
            def replace_uri(match):
                original = match.group(2)
                absolute = urljoin(base_url, original)
                return match.group(1) + local_url(absolute) + match.group(3)

            line = re.sub(
                r'(URI=")([^"]+)(")',
                replace_uri,
                line
            )
            output.append(line)
        else:
            absolute = urljoin(base_url, stripped)
            output.append(local_url(absolute))

    return "\n".join(output) + "\n"

def extract_master():
    global master_url
    with lock:
        page = session.get(EMBED, headers=embed_headers, timeout=30)
        page.raise_for_status()

        match = re.search(
            r'file\s*:\s*["\'](https?://[^"\']+)',
            page.text,
            re.I
        )
        if not match:
            raise RuntimeError("لم يتم العثور على رابط Anafast")

        master_url = match.group(1).replace("&amp;", "&")
        return master_url

@app.route("/")
def index():
    return """
    <h3>Anafast Local Proxy</h3>
    <p>Proxy is running.</p>
    <p><a href="/start">Extract and open stream</a></p>
    """

@app.route("/start")
def start():
    try:
        master = extract_master()
        return Response(
            rewrite_playlist(
                session.get(master, headers=embed_headers, timeout=30).text,
                master
            ),
            content_type="application/vnd.apple.mpegurl"
        )
    except Exception as e:
        return Response(str(e), status=502)

@app.route("/proxy")
def proxy():
    url = request_url()
    if not url.startswith(("https://", "http://")):
        abort(400)

    headers = dict(embed_headers)
    if "Range" in __import__("flask").request.headers:
        headers["Range"] = __import__("flask").request.headers["Range"]

    try:
        with lock:
            r = session.get(
                url,
                headers=headers,
                timeout=40,
                stream=True
            )

        if r.status_code not in (200, 206):
            body = r.content
            status = r.status_code
            r.close()
            return Response(body, status=status)

        content_type = r.headers.get(
            "Content-Type", "application/octet-stream"
        )
        status = r.status_code

        if "mpegurl" in content_type.lower() or url.lower().split("?")[0].endswith(".m3u8"):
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

        if r.headers.get("Content-Range"):
            response.headers["Content-Range"] = r.headers["Content-Range"]
        if r.headers.get("Accept-Ranges"):
            response.headers["Accept-Ranges"] = r.headers["Accept-Ranges"]

        return response

    except Exception as e:
        return Response(str(e), status=502)

def request_url():
    from flask import request
    return request.args.get("url", "")

if __name__ == "__main__":
    print("Opening Anafast and preparing local proxy...")
    try:
        extract_master()
        print("Anafast session ready.")
        print(f"Open in VLC: http://{HOST}:{PORT}/start")
        app.run(host=HOST, port=PORT, threaded=True)
    except Exception as e:
        print("ERROR:", e)
