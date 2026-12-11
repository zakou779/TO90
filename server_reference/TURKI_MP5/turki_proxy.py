import re
import requests
from flask import Flask, Response, redirect, request
from urllib.parse import urljoin, quote, unquote

app = Flask(__name__)

EMBED = "https://mp5.okhd.site/embed-zez3odkcyz2l.html"
API = "https://mawdhou3.com/scrapefinal/turki.php"

HEADERS = {
    "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/141.0.0.0 Safari/537.36",
    "Referer": EMBED,
}

session = requests.Session()
session.headers.update(HEADERS)


def extract_stream():
    r = session.get(API, params={"api": EMBED}, timeout=30)
    r.raise_for_status()

    match = re.search(
        r'''file\s*:\s*["'](https?://[^"']+\.m3u8[^"']*)''',
        r.text
    )

    if not match:
        match = re.search(
            r'''https?://[^"'\s<>]+\.m3u8[^"'\s<>]*''',
            r.text
        )

    if not match:
        raise Exception("لم يتم العثور على رابط M3U8")

    return match.group(1)


def local_url(url, is_playlist=False):
    route = "/playlist" if is_playlist else "/segment"
    return route + "?url=" + quote(url, safe="")


def rewrite_playlist(text, base_url):
    output = []

    for line in text.splitlines():
        stripped = line.strip()

        if not stripped:
            output.append(line)
            continue

        if stripped.startswith("#"):
            # Rewrite URI="..." inside encryption keys and maps
            def replace_uri(match):
                original = match.group(2)
                absolute = urljoin(base_url, original)
                is_m3u8 = ".m3u8" in absolute.lower()
                return 'URI="' + local_url(absolute, is_m3u8) + '"'

            line = re.sub(
                r'URI="([^"]*)"',
                lambda m: replace_uri(
                    type("M", (), {"group": lambda self, n: (
                        "URI=" if n == 1 else m.group(1)
                    )})()
                ),
                line
            )
            output.append(line)
            continue

        absolute = urljoin(base_url, stripped)
        is_playlist = ".m3u8" in absolute.lower()
        output.append(local_url(absolute, is_playlist))

    return "\n".join(output) + "\n"


@app.route("/")
def home():
    return "ZAKOU TURKI PROXY RUNNING"


@app.route("/start")
def start():
    try:
        print("[+] Extracting fresh Turki stream...")
        master = extract_stream()
        print("[+] Fresh stream extracted")
        return redirect(local_url(master, True))
    except Exception as e:
        print("[ERROR]", e)
        return Response(str(e), status=502)


@app.route("/playlist")
def playlist():
    url = request.args.get("url")
    if not url:
        return "Missing URL", 400

    try:
        r = session.get(url, timeout=30)
        if r.status_code != 200:
            return Response(r.content, status=r.status_code)

        rewritten = rewrite_playlist(r.text, r.url)

        return Response(
            rewritten,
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
        r = session.get(
            url,
            headers=headers,
            stream=True,
            timeout=(20, 60)
        )

        excluded = {
            "content-encoding", "transfer-encoding",
            "connection", "content-length"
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
            headers=response_headers
        )

    except Exception as e:
        print("[SEGMENT ERROR]", e)
        return Response(str(e), status=502)


if __name__ == "__main__":
    print("=" * 45)
    print("       ZAKOU TURKI LOCAL PROXY")
    print("=" * 45)
    app.run(host="127.0.0.1", port=8791, threaded=True)
