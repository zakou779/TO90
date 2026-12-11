import re
import requests
import threading

from flask import Flask, request, Response
from urllib.parse import urljoin, urlencode
from jsbeautifier.unpackers import packer

EMBED = "https://down.vidtube.one/tvl9vkhqq6l2.html"
BASE = "http://127.0.0.1:8790"

app = Flask(__name__)
session = requests.Session()
lock = threading.Lock()

session.headers.update({
    "User-Agent": "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36",
    "Referer": EMBED,
    "Origin": "https://down.vidtube.one"
})


def extract_master():
    print("[1] Opening VidTube...")
    page = session.get(EMBED, timeout=30)
    page.raise_for_status()

    scripts = re.findall(
        r"<script\b[^>]*>(.*?)</script\s*>",
        page.text,
        re.I | re.S
    )

    for script in scripts:
        if "eval(function(p,a,c,k,e,d)" not in script:
            continue

        try:
            packer.detect(script)
            decoded = packer.unpack(script)

            match = re.search(
                r'file\s*:\s*["\'](https?://[^"\']+\.m3u8[^"\']*)',
                decoded
            )

            if match:
                return match.group(1)

        except Exception as e:
            print("[Decode error]", repr(e))

    raise Exception("VidTube M3U8 not found")


def proxy_url(url):
    return BASE + "/proxy?" + urlencode({"url": url})


def rewrite_playlist(content, base_url):
    output = []

    for line in content.splitlines():
        stripped = line.strip()

        if not stripped:
            output.append(line)
            continue

        # Rewrite URI attributes in HLS tags
        if stripped.startswith("#"):
            def replace_uri(match):
                original = match.group(2)
                absolute = urljoin(base_url, original)
                return 'URI="' + proxy_url(absolute) + '"'

            line = re.sub(
                r'URI="([^"]+)"',
                lambda m: replace_uri(
                    type("M", (), {"group": lambda self, n: (
                        "URI=" if n == 1 else m.group(1)
                    )})()
                ),
                line
            )
            output.append(line)
        else:
            absolute = urljoin(base_url, stripped)
            output.append(proxy_url(absolute))

    return "\n".join(output) + "\n"


@app.route("/")
def home():
    return """
    ZAKOU VIDTUBE PROXY
    <br>
    <a href="/start">START STREAM</a>
    """


@app.route("/health")
def health():
    return {"status": "running", "server": "VidTube"}


@app.route("/start")
def start():
    try:
        with lock:
            master = extract_master()
            print("[2] Master extracted")

            r = session.get(master, timeout=30)
            r.raise_for_status()

        if "#EXTM3U" not in r.text:
            return "Invalid master playlist", 502

        print("[3] Master playlist OK")

        rewritten = rewrite_playlist(r.text, r.url)

        return Response(
            rewritten,
            content_type="application/vnd.apple.mpegurl"
        )

    except Exception as e:
        print("[START ERROR]", repr(e))
        return str(e), 500


@app.route("/proxy")
def proxy():
    target = request.args.get("url")

    if not target or not target.startswith("https://"):
        return "Invalid URL", 400

    try:
        headers = {}

        if request.headers.get("Range"):
            headers["Range"] = request.headers["Range"]

        r = session.get(
            target,
            headers=headers,
            timeout=45
        )

        print(
            "[PROXY]",
            r.status_code,
            r.headers.get("Content-Type"),
            target[:100]
        )

        content_type = r.headers.get("Content-Type", "")

        # Detect nested HLS playlists
        is_playlist = (
            ".m3u8" in r.url.lower()
            or "#EXTM3U" in r.text[:500]
            or "mpegurl" in content_type.lower()
        )

        if is_playlist and r.status_code == 200:
            content = rewrite_playlist(r.text, r.url)

            return Response(
                content,
                status=200,
                content_type="application/vnd.apple.mpegurl"
            )

        response = Response(
            r.content,
            status=r.status_code,
            content_type=content_type or "application/octet-stream"
        )

        for key in ["Content-Range", "Accept-Ranges"]:
            if key in r.headers:
                response.headers[key] = r.headers[key]

        return response

    except Exception as e:
        print("[PROXY ERROR]", repr(e))
        return str(e), 502


if __name__ == "__main__":
    print("=" * 45)
    print("       ZAKOU VIDTUBE PROXY")
    print("=" * 45)
    print("VLC: http://127.0.0.1:8790/start")

    app.run(
        host="127.0.0.1",
        port=8790,
        threaded=True
    )
