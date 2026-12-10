ZKARIA TV PRO 2.2 — CoGo / Android Studio
=========================================

المميزات:
- يحافظ على قسم القنوات المباشرة ومشغل Media3 الموجود في النسخة 2.1.
- إضافة مكتبة الأفلام والمسلسلات والأنمي اعتماداً على API المرفق.
- عرض الملصقات والصور والوصف.
- بحث، صفحات، تفاصيل الأفلام، مواسم المسلسلات والأنمي، وقائمة الحلقات.
- الروابط المباشرة (مثل HLS m3u8 و MP4) تفتح في مشغل Media3 الداخلي.
- الروابط التي تفتح صفحة موقع بدلاً من ملف فيديو تفتح في WebView داخل التطبيق.
- تصفية خفيفة لبعض نطاقات الإعلانات والمتتبعات الشائعة داخل WebView.

API المستعمل من ملف المستخدم:
Base: https://fashd.com/faselhd15/public/api
Movies: genres/movies/all/{TOKEN}?page={page}
Series: genres/series/all/{TOKEN}?page={page}
Anime: genres/animes/all/{TOKEN}?page={page}
Movie details: media/detail/{id}/{TOKEN}
Series details: series/show/{id}/{TOKEN}
Anime details: animes/show/{id}/{TOKEN}
Series season: series/season/{id}/{TOKEN}
Anime season: animes/seasons/{id}/{TOKEN}?page=1
Search: search/{query}|vide/{TOKEN}

ملاحظات مهمة:
1. تم الحفاظ على API القنوات: https://live.liatv.net/api
2. لا يمكن ضمان تشغيل كل رابط؛ بعض المواقع تمنع WebView أو تتطلب تسجيل دخول أو حماية DRM أو مشغلها الخاص.
3. فلترة الإعلانات ليست مانعاً شاملاً؛ لا تحذف كل الإعلانات، ولا تتجاوز حماية المواقع.
4. مفاتيح API وبيانات المصادقة الواردة في سكربت المستخدم مضمنة في التطبيق كما وردت. الأفضل نقلها إلى خادم وسيط خاص وعدم توزيعها علناً.
5. لم يتم اختبار اتصال API الحي أو بناء APK في بيئة CoGo هنا. افتح مجلد المشروع في CoGo ونفّذ Sync/Build؛ إذا ظهر خطأ أرسل سجل البناء كاملاً لإصلاحه.
6. استخدم الروابط والمحتوى الذي تملك حق الوصول إليه أو إذناً بعرضه.

Package: com.zkaria.tv
Version: 2.2
