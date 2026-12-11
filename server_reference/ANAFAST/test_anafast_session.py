import requests
import re

EMBED = "https://anafast.cyou/embed-amod77fmoy0q.html"

UA = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
    "AppleWebKit/537.36 (KHTML, like Gecko) "
    "Chrome/124.0.0.0 Safari/537.36"
)

s = requests.Session()
s.headers.update({
    "User-Agent": UA,
    "Accept": "*/*"
})

print("[1] Opening Anafast...")
page = s.get(EMBED, timeout=30)
print("PAGE:", page.status_code)
page.raise_for_status()

match = re.search(
    r'file\s*:\s*["\'](https?://[^"\']+)',
    page.text,
    re.I
)

if not match:
    print("No stream found in page")
    exit()

url = match.group(1).replace("&amp;", "&")

print("\n[2] Extracted link:")
print(url)

print("\n[3] Testing with same session...")

headers = {
    "Referer": EMBED,
    "Origin": "https://anafast.cyou",
    "User-Agent": UA,
    "Accept": "*/*"
}

r = s.get(url, headers=headers, timeout=30)

print("STATUS:", r.status_code)
print("TYPE:", r.headers.get("Content-Type"))
print("FINAL URL:", r.url[:300])
print("COOKIES:", len(s.cookies))

if r.status_code == 200 and "#EXTM3U" in r.text[:3000]:
    print("\n[SUCCESS] Valid M3U8")
    with open("Anafast_result.txt", "w") as f:
        f.write(url)
    print("Saved Anafast_result.txt")
else:
    print("\n[FAILED] Playlist not accessible")
    print("Response:")
    print(r.text[:700])
