import requests
import re
import json
from urllib.parse import urljoin

EMBED = "https://vidaraa.cc/e/7uTmCQKNleIl1"
API = "https://mawdhou3.com/scrapefinal/vidaara.php"

s = requests.Session()
headers = {
    "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/141.0.0.0 Safari/537.36"
}

print("=" * 55)
print("       ZAKOU VIDARAA EXTRACTOR TEST")
print("=" * 55)

try:
    print("\n[1] Downloading embed page...")
    page = s.get(EMBED, headers=headers, timeout=30)
    print("PAGE HTTP:", page.status_code)
    print("HTML SIZE:", len(page.text))

    if page.status_code != 200:
        raise Exception("Embed page failed")

    print("\n[2] Sending HTML to extractor API...")
    api = s.post(
        API,
        data={"content": page.text, "url": EMBED},
        headers={
            "User-Agent": "okhttp/5.0.0-alpha.6",
            "Content-Type": "application/x-www-form-urlencoded"
        },
        timeout=45
    )

    print("API HTTP:", api.status_code)
    print("API RESPONSE:", api.text[:1500])

    if api.status_code != 200:
        raise Exception("Extractor API failed")

    data = api.json()
    print("\nAPI STATUS:", data.get("status"))

    urls = data.get("filtered_content", [])
    if isinstance(urls, str):
        urls = [urls]

    master = next(
        (u for u in urls if ".m3u8" in u.lower()),
        None
    )

    if not master:
        raise Exception("No M3U8 URL found")

    print("\n[3] Extracted M3U8:")
    print(master)

    open(
        "/data/data/com.termux/files/home/vidaraa_master.txt",
        "w"
    ).write(master)

    print("\n[4] Testing master playlist...")
    r = s.get(master, headers=headers, timeout=30)
    print("MASTER HTTP:", r.status_code)
    print(r.text[:1200])

    if r.status_code != 200:
        raise Exception("Master playlist failed")

    media_url = r.url
    playlist = r.text

    variants = [
        x.strip() for x in playlist.splitlines()
        if x.strip() and not x.strip().startswith("#")
    ]

    if variants and ".m3u8" in variants[0].lower():
        media_url = urljoin(r.url, variants[0])
        print("\n[5] Variant playlist:", media_url)

        r = s.get(media_url, headers=headers, timeout=30)
        print("MEDIA HTTP:", r.status_code)

        if r.status_code != 200:
            raise Exception("Media playlist failed")

        playlist = r.text

    segments = [
        x.strip() for x in playlist.splitlines()
        if x.strip() and not x.strip().startswith("#")
    ]

    if not segments:
        raise Exception("No media segments found")

    segment = urljoin(media_url, segments[0])

    print("\n[6] First segment:")
    print(segment)

    r = s.get(
        segment,
        headers={**headers, "Range": "bytes=0-1023"},
        timeout=30
    )

    print("\nSEGMENT HTTP:", r.status_code)
    print("CONTENT TYPE:", r.headers.get("Content-Type"))
    print("BYTES:", len(r.content))

    if r.status_code in (200, 206) and r.content:
        print("\n[SUCCESS] Vidaraa extraction and segment test passed!")
        print("Saved: ~/vidaraa_master.txt")
    else:
        print("\n[FAILED] Segment test failed.")

except Exception as e:
    print("\n[ERROR]", str(e))
