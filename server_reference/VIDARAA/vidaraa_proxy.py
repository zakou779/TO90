import re
import requests
from flask import Flask, Response, redirect, request
from urllib.parse import urljoin, quote

app = Flask(__name__)

EMBED = "https://vidaraa.cc/e/7uTmCQKNleIl1"
API = "https://mawdhou3.com/scrapefinal/vidaara.php"

s = requests.Session()
s.headers.update({
    "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/141.0.0.0 Safari/537.36",
    "Referer": EMBED
})

def extract():
    page = s.get(EMBED, timeout=30)
    page.raise_for_status()

    r = s.post(
        API,
        data={"content": page.text, "url": EMBED},
        timeout=45
    )
    r.raise_for_status()

    data = r.json()
    if data.get("status") != "success":
        raise Exception("Vidaraa extraction failed")

    urls = data.get("filtered_content", [])
    master = next(
        (u for u in urls if ".m3u8" in u.lower()),
        None
    )

    if not master:
        raise Exception("No M3U8 found")

    return master

def local(url, playlist=False):
    path = "/playlist" if playlist else "/segment"
    return path + "?url=" + quote(url, safe="")

def rewrite(text, base):
    result = []

    for line in text.splitlines():
        value = line.strip()

        if not value:
            result.append(line)
            continue

        if value.startswith("#"):
            def replace(m):
                original = m.group(1)
                absolute = urljoin(base, original)
                is_playlist = ".m3u8" in absolute.lower()
                return 'URI="' + local(absolute, is_playlist) + '"'

            line = re.sub(r'URI="([^"]+)"', replace, line)
            result.append(line)
        else:
            absolute = urljoin(base, value)
            is_playlist = ".m3u8" in absolute.lower()
            result.append(local(absolute, is_playlist))

    return "\n".join(result) + "\n"

@app.route("/")
def home():
    return "ZAKOU VIDARAA PROXY RUNNING"

@app.route("/start")
def start():
    try:
        print("[+] Extracting fresh Vidaraa stream...")
        master = extract()
        print("[+] Stream extracted")
        return redirect(local(master, True))
    except Exception as e:
        print("[ERROR]", e)
        return Response(str(e), status=502)

@app.route("/playlist")
def playlist():
    url = request.args.get("url")
    if not url:
        return "Missing URL", 400

    try:
        r = s.get(url, timeout=30)
        r.raise_for_status()

        body = rewrite(r.text, r.url)
        return Response(
            body,
            content_type="application/vnd.apple.mpegurl",
            headers={"Cache-Control": "no-cache"}
        )
    except Exception as e:
        print("[PLAYLIST ERROR]", e)
        return Response(str(e), status=502)

@app.route("/segment")
def segment():
    url = request.args.get("url")
    if not url:
        return "Missing URL", 400

    headers = {}
    if request.headers.get("Range"):
        headers["Range"] = request.headers["Range"]

    try:
        r = s.get(url, headers=headers, stream=True, timeout=(20, 90))

        def generate():
            try:
                for chunk in r.iter_content(64 * 1024):
                    if chunk:
                        yield chunk
            finally:
                r.close()

        return Response(
            generate(),
            status=r.status_code,
            content_type="video/mp2t",
            headers={"Cache-Control": "no-cache"}
        )
    except Exception as e:
        print("[SEGMENT ERROR]", e)
        return Response(str(e), status=502)

if __name__ == "__main__":
    print("ZAKOU VIDARAA PROXY - PORT 8792")
    app.run(host="127.0.0.1", port=8792, threaded=True)
