"""Drop-in movie proxy patch for the supplied ZAKOU IPTV Flask server.

Keep the existing proxy_live() implementation unchanged. This patch makes VOD
requests follow the origin's HTTP redirect and preserve Content-Type, byte ranges,
Content-Length and Content-Range instead of forcing MKV/MP4 bytes into MPEG-TS.
"""

import mimetypes
import urllib.request
import urllib.error
from flask import request, Response, stream_with_context


def movie_http_proxy(origin_url):
    headers = {
        "User-Agent": ("Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 "
                       "Chrome/120.0 Mobile Safari/537.36"),
        "Accept": "*/*",
        "Connection": "keep-alive",
    }
    # Forward byte-range requests so VLC/Media3 can seek without downloading
    # the complete movie. urllib follows normal HTTP redirects automatically.
    client_range = request.headers.get("Range")
    if client_range:
        headers["Range"] = client_range

    upstream_request = urllib.request.Request(origin_url, headers=headers, method="GET")
    try:
        upstream = urllib.request.urlopen(upstream_request, timeout=45)
    except urllib.error.HTTPError as exc:
        # Preserve valid partial/error responses (notably 206 and 416).
        upstream = exc
    except Exception as exc:
        return Response("Upstream movie request failed: " + str(exc), status=502,
                        content_type="text/plain; charset=utf-8")

    status_code = getattr(upstream, "status", None) or upstream.getcode() or 200
    response_headers = {}
    for key in ("Content-Type", "Content-Length", "Content-Range", "Accept-Ranges",
                "Last-Modified", "ETag", "Cache-Control"):
        value = upstream.headers.get(key)
        if value:
            response_headers[key] = value
    if "Content-Type" not in response_headers:
        guessed, _ = mimetypes.guess_type(origin_url)
        response_headers["Content-Type"] = guessed or "application/octet-stream"
    response_headers["Access-Control-Allow-Origin"] = "*"
    response_headers["Cache-Control"] = response_headers.get("Cache-Control", "no-store")

    def generate():
        try:
            while True:
                chunk = upstream.read(256 * 1024)
                if not chunk:
                    break
                yield chunk
        finally:
            try:
                upstream.close()
            except Exception:
                pass

    return Response(stream_with_context(generate()), status=status_code,
                    headers=response_headers, direct_passthrough=True)


# Replace the old proxy_movie() route's final yt_proxy(...) return with:
#
#     origin = build_origin_url('vod', sid, ext)
#     return movie_http_proxy(origin)
#
# Do not change proxy_live(): live channels keep their existing yt-dlp TS path.
#
# In HOME_HTML openModal(), replace the VOD assignment:
#     playUrl = item.original_url;
# with:
#     playUrl = `${base}/movie/TT/TT/${item.id}.${item.ext || 'mp4'}`;
#
# This routes browser/VLC/app requests through the byte-range-preserving endpoint.

# Full replacement route (copy into the existing Flask script after the helper):
#
# @app.route('/movie/<user>/<pwd>/<path:filename>')
# def proxy_movie(user, pwd, filename):
#     if user != LOCAL_USER or pwd != LOCAL_PASS:
#         return 'Unauthorized', 401
#     sid = valid_id(filename)
#     if not sid:
#         return 'Invalid ID', 400
#     ext = filename.rsplit('.', 1)[-1]
#     return movie_http_proxy(build_origin_url('vod', sid, ext))
