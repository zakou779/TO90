import re
import requests
from urllib.parse import urljoin

EMBED = "https://vidspeed.cyou/embed-pnup6on9conm.html"

UA = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
    "AppleWebKit/537.36 (KHTML, like Gecko) "
    "Chrome/141.0.0.0 Safari/537.36"
)

s = requests.Session()
s.headers.update({
    "User-Agent": UA,
    "Referer": "https://google.com"
})

def base36(n):
    chars = "0123456789abcdefghijklmnopqrstuvwxyz"
    out = ""
    while n:
        out = chars[n % 36] + out
        n //= 36
    return out or "0"

print("=" * 50)
print("       ZAKOU VIDSPEED TEST")
print("=" * 50)

print("\n[1] Opening VidSpeed...")
r = s.get(EMBED, timeout=30)
print("PAGE:", r.status_code)

if r.status_code != 200:
    raise SystemExit("Embed page failed")

print("HTML SIZE:", len(r.text))

print("\n[2] Decoding JavaScript...")

pattern = r"\}\('(.+?)',(\d+),(\d+),'(.+?)'\.split\('\|'\)\)"
m = re.search(pattern, r.text, re.S)

if not m:
    raise SystemExit("Packed JavaScript not found")

code = m.group(1)
radix = int(m.group(2))
count = int(m.group(3))
words = m.group(4).split("|")

for i in range(count - 1, -1, -1):
    if i < len(words) and words[i]:
        code = re.sub(
            r"\b" + base36(i) + r"\b",
            lambda x, w=words[i]: w,
            code
        )

m3u8 = re.search(r'file:"(https?://[^"]+\.m3u8[^"]*)"', code)

if not m3u8:
    raise SystemExit("M3U8 link not found")

master = m3u8.group(1)
print("M3U8 FOUND:")
print(master)

s.headers.update({
    "Referer": r.url,
    "Origin": "https://vidspeed.cyou"
})

print("\n[3] Testing Master Playlist...")
a = s.get(master, timeout=30)
print("MASTER:", a.status_code)
print("TYPE:", a.headers.get("Content-Type"))
print("SIZE:", len(a.content))

if a.status_code != 200:
    raise SystemExit("Master playlist failed")

if "#EXTM3U" not in a.text:
    raise SystemExit("Invalid M3U8 response")

open("/data/data/com.termux/files/home/VidSpeed_master.m3u8",
     "w").write(a.text)

variants = [
    line.strip()
    for line in a.text.splitlines()
    if line.strip() and not line.startswith("#")
]

if not variants:
    raise SystemExit("No media playlist found")

media = urljoin(master, variants[0])

print("\n[4] Testing Media Playlist...")
b = s.get(media, timeout=30)
print("MEDIA:", b.status_code)
print("SIZE:", len(b.content))

if b.status_code != 200:
    raise SystemExit("Media playlist failed")

segments = [
    line.strip()
    for line in b.text.splitlines()
    if line.strip() and not line.startswith("#")
]

if not segments:
    raise SystemExit("No segments found")

segment = urljoin(media, segments[0])

print("\n[5] Testing First Video Segment...")
c = s.get(
    segment,
    headers={"Range": "bytes=0-1023"},
    timeout=30
)

print("SEGMENT:", c.status_code)
print("TYPE:", c.headers.get("Content-Type"))
print("SIZE:", len(c.content))

print("\n" + "=" * 50)
print("TEST FINISHED")
print("=" * 50)

if c.status_code in (200, 206):
    print("SEGMENT REQUEST SUCCESS")
else:
    print("SEGMENT REQUEST FAILED")

open(
    "/data/data/com.termux/files/home/VidSpeed_result.txt",
    "w"
).write(master)
print("Saved: ~/VidSpeed_result.txt")
