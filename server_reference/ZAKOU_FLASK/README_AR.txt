تصحيح تشغيل الأفلام في VLC
===========================

المشكلة في الكود الأصلي:
- مسار proxy_movie كان يستخدم yt-dlp ويعيد content_type=video/mp2t دائماً.
- هذا غير صحيح عندما يكون المصدر MKV أو MP4.
- yt-dlp stdout ليس مسار تمرير HTTP Range أصلياً للملف، وقد يسبب فشل seek أو عدم تعرف VLC على الحاوية.

الحل:
1. انسخ movie_http_proxy() من movie_range_proxy_patch.py إلى iptv_server.py.
2. داخل proxy_movie()، وبعد التحقق من اسم المستخدم وكلمة المرور وsid وext، استبدل return yt_proxy(...) بـ:
   origin = build_origin_url('vod', sid, ext)
   return movie_http_proxy(origin)
3. لا تغيّر proxy_live() ولا yt_proxy() المستخدم للقنوات.
4. في HOME_HTML، اجعل رابط الفيلم المحلي /movie/TT/TT/{id}.{ext} بدلاً من item.original_url.

بهذا يتبع urllib التحويل إلى نطاق المصدر، ويمرر Range ويحافظ على Content-Type الأصلي.
اختبر ذلك على فيلم تملك صلاحية الوصول إليه، وتحقق من استجابة 200 ثم 206 عند طلب Range.
