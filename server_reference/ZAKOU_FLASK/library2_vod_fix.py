"""Small safe patch helpers for the supplied ZAKOU Xtream Flask server.

Use this in the Flask server instead of routing VOD files through yt-dlp.
It does not extract protected content; it only follows the source server's
normal HTTP redirect and lets the browser/player request the media itself.
"""
from urllib.parse import urljoin
from flask import redirect


def resolve_final_url_fixed(url, timeout=12):
    """Resolve one normal HTTP redirect, including relative Location values."""
    import urllib.request
    import urllib.error

    class NoRedirect(urllib.request.HTTPRedirectHandler):
        def redirect_request(self, req, fp, code, msg, headers, newurl):
            return None

    req = urllib.request.Request(
        url,
        method="HEAD",
        headers={"User-Agent": "Mozilla/5.0", "Accept": "*/*"},
    )
    opener = urllib.request.build_opener(NoRedirect)
    try:
        with opener.open(req, timeout=timeout) as response:
            return response.geturl()
    except urllib.error.HTTPError as exc:
        if exc.code in (301, 302, 303, 307, 308):
            location = exc.headers.get("Location", "").strip()
            if location:
                return urljoin(url, location)
        return url
    except Exception:
        # The browser can still follow the original URL's redirect on GET.
        return url


def movie_redirect_response(user, pwd, filename, local_user, local_pass,
                            valid_id, build_origin_url):
    """Return a Flask redirect response for the VOD route."""
    if user != local_user or pwd != local_pass:
        return "Unauthorized", 401
    sid = valid_id(filename)
    if not sid:
        return "Invalid ID", 400
    ext = filename.rsplit(".", 1)[-1].lower() if "." in filename else "mp4"
    origin = build_origin_url("vod", sid, ext)
    return redirect(resolve_final_url_fixed(origin), code=302)


# In the original Flask file:
# 1) import redirect from flask.
# 2) Replace proxy_movie() body with:
#       return movie_redirect_response(
#           user, pwd, filename, LOCAL_USER, LOCAL_PASS,
#           valid_id, build_origin_url
#       )
# 3) Keep proxy_live() and yt_proxy() unchanged.
# 4) In api_call(), use literal '&' separators, not HTML '&amp;'.
# 5) Clamp limit/offset in api_channels() before slicing:
#       limit = max(1, min(int(request.args.get('limit', 200)), 500))
#       offset = max(0, int(request.args.get('offset', 0)))
