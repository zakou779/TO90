import requests
import re
from jsbeautifier.unpackers import packer

URL = "https://down.vidtube.one/tvl9vkhqq6l2.html"

s = requests.Session()
s.headers.update({
    "User-Agent": "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36",
    "Referer": URL
})

print("[1] Downloading VidTube page...")
r = s.get(URL, timeout=30)
print("HTTP:", r.status_code)
print("HTML:", len(r.text))

scripts = re.findall(
    r"<script\b[^>]*>(.*?)</script\s*>",
    r.text,
    re.I | re.S
)

found = False

for i, script in enumerate(scripts, 1):
    if "eval(function(p,a,c,k,e,d)" not in script:
        continue

    print(f"\n[2] Packed script #{i}")

    try:
        packer.detect(script)
        decoded = packer.unpack(script)
    except Exception as e:
        print("Unpack error:", repr(e))
        continue

    if not decoded:
        continue

    open(
        "/data/data/com.termux/files/home/vidtube_decoded.js",
        "w"
    ).write(decoded)

    urls = re.findall(r'https?://[^"\'\s<>]+', decoded)

    for link in urls:
        if any(x in link.lower() for x in [
            ".m3u8", "cdn", "stream"
        ]):
            print("\n[+] URL:", link)

    if ".m3u8" in decoded.lower():
        found = True
        print("\n[3] Relevant decoded lines:")

        for line in decoded.splitlines():
            if any(x in line.lower() for x in [
                "m3u8", "sources", "file:", "jwplayer"
            ]):
                print(line[:2000])

if not found:
    print("\nNo M3U8 decoded yet.")
    print("Decoded files, if any: ~/vidtube_decoded.js")

print("\nDONE")
