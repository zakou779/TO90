import requests
import re
from urllib.parse import urljoin

EMBED = "https://mp5.okhd.site/embed-zez3odkcyz2l.html"
API = "https://mawdhou3.com/scrapefinal/turki.php"

s = requests.Session()
s.headers.update({
    "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/141.0.0.0 Safari/537.36",
    "Referer": EMBED,
})

print("=" * 55)
print("       ZAKOU TURKI / MP5 TEST")
print("=" * 55)

try:
    print("\n[1] Extracting stream...")
    r = s.get(API, params={"api": EMBED}, timeout=30)
    print("API HTTP:", r.status_code)
    print("Response:", r.text[:1000])

    if r.status_code != 200:
        raise Exception("Extractor API failed")

    found = re.search(r'''file\s*:\s*["'](https?://[^"']+\.m3u8[^"']*)''', r.text)

    if not found:
        found = re.search(r'''https?://[^"'\s<>]+\.m3u8[^"'\s<>]*''', r.text)

    if not found:
        raise Exception("No M3U8 URL found")

    master = found.group(1) if hasattr(found, "group") else found
    if not isinstance(master, str):
        master = str(master)

    print("\n[2] M3U8 URL:")
    print(master)
    open("/data/data/com.termux/files/home/turki_master.txt", "w").write(master)

    print("\n[3] Testing master playlist...")
    r = s.get(master, timeout=30)
    print("MASTER HTTP:", r.status_code)
    print(r.text[:1200])

    if r.status_code != 200:
        raise Exception("Master playlist failed")

    playlist = r.text
    media_url = master

    variants = re.findall(r'(?m)^(?!#)(\S+\.m3u8[^\s]*)$', playlist)
    if variants:
        media_url = urljoin(master, variants[0])
        print("\n[4] Variant playlist:", media_url)
        r = s.get(media_url, timeout=30)
        print("MEDIA HTTP:", r.status_code)
        playlist = r.text
        if r.status_code != 200:
            raise Exception("Media playlist failed")

    lines = [
        x.strip() for x in playlist.splitlines()
        if x.strip() and not x.strip().startswith("#")
    ]

    if not lines:
        raise Exception("No media segments found")

    segment = urljoin(media_url, lines[0])
    print("\n[5] First segment:")
    print(segment)

    print("\n[6] Testing segment...")
    r = s.get(segment, headers={"Range": "bytes=0-1023"}, timeout=30)
    print("SEGMENT HTTP:", r.status_code)
    print("Content-Type:", r.headers.get("Content-Type"))
    print("Bytes received:", len(r.content))

    if r.status_code in (200, 206) and len(r.content) > 0:
        print("\n[SUCCESS] Turki extraction and segment test passed!")
        print("Saved URL: ~/turki_master.txt")
    else:
        print("\n[FAILED] Segment test did not pass.")

except Exception as e:
    print("\n[ERROR]", e)
