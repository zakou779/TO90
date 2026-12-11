ZAKARIA TV ULTRA — FaselHD Auto Player
======================================

إعدادات المشروع الأصلية محفوظة دون تغيير:
- Package / namespace / applicationId: com.zkaria.tv
- Java + XML
- minSdk 23 / targetSdk 35
- compileSdk 36 / Build Tools 36.0.0
- Android Gradle Plugin 8.10.1
- Gradle 8.11.1
- JDK 21.0.10 (Temurin)
- Java sourceCompatibility / targetCompatibility = 17
- جميع وحدات Media3 على 1.5.1
- ملف GitHub Actions وطريقة البناء كما في ULTRA_FIXED_BUILD.

الوظائف:
- القنوات المباشرة والتصنيفات والبحث والمفضلة.
- مشغل Media3 الداخلي مع HLS وDASH وMP4 وPicture-in-Picture.
- مكتبة الأفلام والمسلسلات والأنمي والمواسم والحلقات.
- عند اختيار فيلم أو حلقة لا تظهر قائمة روابط السيرفرات؛ يظهر زر تشغيل واحد.
- عند الضغط على تشغيل، يجرب التطبيق المصادر تلقائياً ويجهز الروابط المباشرة.
- Media3 يجرب السيرفرات الجاهزة بالتتابع إذا فشل أحدها.
- إذا فشلت كل المصادر، يعرض أسماء السيرفرات التي تحتاج تحديثاً.
- لا يوجد مشغل ويب ولا فتح لمشغل خارجي.
- تم استبعاد Vidara/Vidaraa وLplaygo وLodynet وMxdorp وHyperwatching من تعريفات السيرفرات.

ملاحظات:
- وجود تعريف سيرفر لا يضمن عمله؛ بعض المواقع تعتمد على JavaScript أو POST أو جلسات/خطوات غير مكتملة في الالتقاط.
- لا يعرض التطبيق صفحة بديلة عند فشل الاستخراج؛ يسجل اسم السيرفر في تقرير الفشل.
- لم تتم إضافة Cookies أو رموز جلسات خاصة من سجلات الالتقاط.
- صلاحية روابط البث وواجهات الاستخراج تتغير بمرور الوقت.

طريقة البناء (لم تتغير):
1. افتح مجلد ZAKARIA_TV_ULTRA في بيئة Android.
2. استخدم JDK 21.0.10 وGradle 8.11.1 وAndroid SDK 36 وBuild Tools 36.0.0.
3. نفّذ: gradle --no-daemon --stacktrace clean assembleDebug
4. APK المتوقع: app/build/outputs/apk/debug/app-debug.apk

التحقق:
- سلامة الأرشيف وملفات JSON/XML يتم فحصها قبل التسليم.
- لم يتم تشغيل Gradle assembleDebug هنا؛ لا تعتبر هذه النسخة APK مبنياً أو مختبراً حتى ينجح البناء على جهازك أو GitHub Actions.
