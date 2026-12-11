import requests
import re
from urllib.parse import urljoin

EMBED = "https://stmruby.com/embed-00x10h5hp1sy.html"

s = requests.Session()
UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"

s.headers.update({
    "User-Agent": UA,
    "Accept": "*/*"
})

print("[1] Opening StreamRuby...")
page = s.get(EMBED, timeout=30)
print("PAGE:", page.status_code)
print("FINAL:", page.url)

page.raise_for_status()

match = re.search(
    r'sources\s*:\s*\[\s*\{\s*file\s*:\s*["\']([^"\']+)',
    page.text,
    re.I
)

if not match:
    print("Stream URL not found")
    raise SystemExit

master = match.group(1).replace("&amp;", "&")
headers = {
    "User-Agent": UA,
    "Referer": page.url,
    "Origin": "https://nuvorel.top",
    "Accept": "*/*"
}

print("\n[2] Stream URL extracted")

def playlist(url, name):
    print(f"\n[{name}]")
    r = s.get(url, headers=headers, timeout=30)
    print("HTTP:", r.status_code)
    print("TYPE:", r.headers.get("Content-Type"))
    print("SIZE:", len(r.content))

    if r.status_code != 200 or "#EXTM3U" not in r.text[:3000]:
        print("FAILED:", r.text[:300])
        return None

    lines = [
        x.strip() for x in r.text.splitlines()
        if x.strip() and not x.strip().startswith("#")
    ]
    print("LINKS:", len(lines))
    return lines

lines = playlist(master, "MASTER PLAYLIST")
if not lines:
    raise SystemExit

media = urljoin(master, lines[0])

if "#EXT-X-STREAM-INF" in s.get(
    master, headers=headers, timeout=30
).text:
    media_url = media
else:
    media_url = master

media_lines = playlist(media_url, "MEDIA PLAYLIST")
if not media_lines:
    raise SystemExit

segment = urljoin(media_url, media_lines[0])

print("\n[4] Testing first segment...")
r = s.get(
    segment,
    headers={**headers, "Range": "bytes=0-1023"},
    timeout=30,
    stream=True
)

print("SEGMENT HTTP:", r.status_code)
print("SEGMENT TYPE:", r.headers.get("Content-Type"))
print("RESULT:", "ACCESSIBLE" if r.status_code in (200, 206) else "FAILED")
r.close()

with open("StreamRuby_result.txt", "w") as f:
    f.write(master)

print("\nSaved: StreamRuby_result.txt")
print("COOKIES:", len(s.cookies))
