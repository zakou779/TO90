import re
import requests
from flask import Flask, Response, request
from urllib.parse import urljoin, urlparse

EMBED = "https://vidspeed.cyou/embed-pnup6on9conm.html"
HOST = "127.0.0.1"
PORT = 8789

UA = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
    "AppleWebKit/537.36 (KHTML, like Gecko) "
    "Chrome/141.0.0.0 Safari/537.36"
)

app = Flask(__name__)

session = requests.Session()
session.headers.update({
    "User-Agent": UA,
    "Referer": "https://google.com"
})

master_url = None
embed_url = None
origin = None


def base36(n):
    chars = "0123456789abcdefghijklmnopqrstuvwxyz"
    out = ""
    while n:
        out = chars[n % 36] + out
        n //= 36
    return out or "0"


def extract_stream():
    global master_url, embed_url, origin

    print("[1] Opening VidSpeed...")

    r = session.get(EMBED, timeout=30)
    r.raise_for_status()

    embed_url = r.url
    origin = urlparse(embed_url).scheme + "://" + urlparse(embed_url).netloc

    print("[2] Decoding player...")

    pattern = r"\}\('(.+?)',(\d+),(\d+),'(.+?)'\.split\('\|'\)\)"
    m = re.search(pattern, r.text, re.S)

    if not m:
        raise Exception("Packed JavaScript not found")

    code = m.group(1)
    count = int(m.group(3))
    words = m.group(4).split("|")

    for i in range(count - 1, -1, -1):
        if i < len(words) and words[i]:
            code = re.sub(
                r"\b" + base36(i) + r"\b",
                lambda x, w=words[i]: w,
                code
            )

    found = re.search(
        r'file:"(https?://[^"]+\.m3u8[^"]*)"',
        code
    )

    if not found:
        raise Exception("M3U8 link not found")

    master_url = found.group(1)

    session.headers.update({
        "Referer": embed_url,
        "Origin": origin
    })

    print("[3] Stream extracted successfully")
    print("Origin:", origin)

    return master_url


def fetch(url, range_header=None):
    headers = {}

    if range_header:
        headers["Range"] = range_header

    return session.get(
        url,
        headers=headers,
        timeout=40,
        stream=True
    )


@app.route("/start")
def start():
    global master_url

    try:
        master_url = extract_stream()

        r = fetch(master_url)

        if r.status_code != 200:
            return "Master failed: " + str(r.status_code), 502

        content = r.content
        r.close()

        if b"#EXTM3U" not in content:
            return "Invalid M3U8", 502

        playlist = content.decode("utf-8-sig")

        lines = []

        for line in playlist.splitlines():
            line = line.strip()

            if not line:
                lines.append("")
            elif line.startswith("#"):
                # Rewrite URI attributes in encryption/key tags
                def replace_uri(match):
                    target = urljoin(master_url, match.group(1))
                    return 'URI="/proxy?url=' + requests.utils.quote(target, safe="") + '"'

                line = re.sub(
                    r'URI="([^"]+)"',
                    replace_uri,
                    line
                )
                lines.append(line)
            else:
                target = urljoin(master_url, line)
                lines.append(
                    "/proxy?url=" + requests.utils.quote(target, safe="")
                )

        return Response(
            "\n".join(lines) + "\n",
            content_type="application/vnd.apple.mpegurl"
        )

    except Exception as e:
        print("START ERROR:", repr(e))
        return "ERROR: " + str(e), 500


@app.route("/proxy")
def proxy():
    url = request.args.get("url")

    if not url:
        return "Missing URL", 400

    if urlparse(url).scheme not in ("http", "https"):
        return "Invalid URL", 400

    try:
        r = fetch(url, request.headers.get("Range"))

        content_type = r.headers.get(
            "Content-Type",
            "application/octet-stream"
        )

        if "mpegurl" in content_type.lower() or url.split("?")[0].endswith(".m3u8"):
            content = r.content
            r.close()

            if r.status_code != 200:
                return "Playlist error: " + str(r.status_code), 502

            text = content.decode("utf-8-sig")
            base = url
            lines = []

            for line in text.splitlines():
                line = line.strip()

                if not line:
                    lines.append("")
                elif line.startswith("#"):
                    def replace_uri(match):
                        target = urljoin(base, match.group(1))
                        return 'URI="/proxy?url=' + requests.utils.quote(target, safe="") + '"'

                    line = re.sub(
                        r'URI="([^"]+)"',
                        replace_uri,
                        line
                    )
                    lines.append(line)
                else:
                    target = urljoin(base, line)
                    lines.append(
                        "/proxy?url=" + requests.utils.quote(target, safe="")
                    )

            return Response(
                "\n".join(lines) + "\n",
                content_type="application/vnd.apple.mpegurl"
            )

        excluded = {
            "content-encoding",
            "content-length",
            "transfer-encoding",
            "connection"
        }

        response_headers = {
            k: v for k, v in r.headers.items()
            if k.lower() not in excluded
        }

        def generate():
            try:
                for chunk in r.iter_content(chunk_size=64 * 1024):
                    if chunk:
                        yield chunk
            finally:
                r.close()

        return Response(
            generate(),
            status=r.status_code,
            headers=response_headers,
            content_type=content_type
        )

    except Exception as e:
        print("PROXY ERROR:", repr(e))
        return "Proxy error: " + str(e), 502


if __name__ == "__main__":
    print("=" * 45)
    print("       ZAKOU VIDSPEED PROXY")
    print("=" * 45)
    print("VLC URL: http://127.0.0.1:8789/start")
    app.run(host=HOST, port=PORT, threaded=True)
