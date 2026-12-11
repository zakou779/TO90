import requests
import json
import re
from urllib.parse import urlparse

API = "https://mawdhou3.com/scrapefinal/earnvids.php"

UA = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
    "AppleWebKit/537.36 (KHTML, like Gecko) "
    "Chrome/141.0.0.0 Safari/537.36"
)

s = requests.Session()

def line():
    print("=" * 55)

def main():
    line()
    print("       ZAKOU HANERIX EXTRACTOR")
    line()

    embed = input("ضع رابط السيرفر Hanerix/Streamwish: ").strip()

    if not embed.startswith("http"):
        print("[-] رابط غير صحيح")
        return

    referer = "https://topcinemaa.vip/"

    headers = {
        "User-Agent": UA,
        "Referer": referer
    }

    # STEP 1
    print("\n[1] Downloading player HTML...")

    try:
        r = s.get(embed, headers=headers, timeout=30)
        print("HTTP:", r.status_code)
        r.raise_for_status()
        html = r.text

        print("HTML size:", len(html))

        with open("player.html", "w", encoding="utf-8") as f:
            f.write(html)

    except Exception as e:
        print("[-] PAGE ERROR:", e)
        return

    # STEP 2
    print("\n[2] Sending HTML to extractor API...")

    api_headers = {
        "User-Agent": "okhttp/5.0.0-alpha.6",
        "Content-Type": "application/x-www-form-urlencoded",
        "Accept": "application/json"
    }

    try:
        result = s.post(
            API,
            data={"content": html, "url": embed},
            headers=api_headers,
            timeout=60
        )

        print("API HTTP:", result.status_code)
        result.raise_for_status()

        data = result.json()

        print("\nAPI STATUS:", data.get("status"))

        urls = data.get("filtered_content", [])
        qualities = data.get("Quality", [])

        if not urls:
            print("[-] No stream found")
            print(json.dumps(data, indent=2))
            return

    except Exception as e:
        print("[-] API ERROR:", e)
        return

    # STEP 3
    print("\n[3] Extracted streams:")

    for i, url in enumerate(urls):
        quality = qualities[i] if i < len(qualities) else "Unknown"

        print("\nQuality:", quality)
        print("URL:", url)

    url = urls[0]

    with open("result.txt", "w", encoding="utf-8") as f:
        f.write(url)

    print("\n[+] Saved: result.txt")

    # STEP 4
    print("\n[4] Testing M3U8...")

    stream_headers = {
        "User-Agent": UA,
        "Referer": embed,
        "Origin": "https://" + urlparse(embed).netloc,
        "Accept": "*/*"
    }

    try:
        test = s.get(
            url,
            headers=stream_headers,
            timeout=30,
            stream=True
        )

        print("STREAM HTTP:", test.status_code)
        print("CONTENT TYPE:", test.headers.get("Content-Type"))
        print("SERVER:", test.headers.get("Server"))

        chunk = next(test.iter_content(2048), b"")

        if b"#EXTM3U" in chunk:
            print("[SUCCESS] Valid M3U8 playlist")
        else:
            print("[WARNING] M3U8 not confirmed")
            print("Response:", chunk[:300])

        test.close()

    except Exception as e:
        print("[-] STREAM ERROR:", e)

    line()
    print("TEST FINISHED")
    print("Files: player.html / result.txt")
    line()


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        print("\nStopped")
