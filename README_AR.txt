ZAKARIA TV ULTRA — 3.0 + FaselHD Resolver
==========================================

هوية المشروع وإعداد البناء (محفوظة من نسخة ULTRA الأصلية):
- Package / namespace / applicationId: com.zkaria.tv
- Java + واجهات Java وموارد XML
- minSdk 23 / targetSdk 35
- compileSdk 36 / Build Tools 36.0.0
- Android Gradle Plugin 8.10.1
- Gradle 8.11.1
- JDK 21.0.10 (Temurin)
- Java sourceCompatibility / targetCompatibility = 17
- جميع وحدات Media3 على 1.5.1، بما فيها HLS وDASH
- ملف GitHub Actions وطريقة البناء لم يتغيرا عن نسخة ULTRA_FIXED_BUILD.

المزايا المحفوظة:
- القنوات المباشرة والتصنيفات والبحث والمفضلة.
- مشغل Media3 مع HLS وDASH وMP4 وPicture-in-Picture.
- مكتبة الأفلام والمسلسلات والأنمي، البحث والتفاصيل والمواسم والحلقات.
- إعدادات الجودة والسرعة والتشغيل التلقائي وملاءمة الشاشة.
- إعدادات WebView والحماية وذاكرة التخزين المؤقت.

الإضافات في هذه النسخة:
- إضافة تعريفات 70 سيرفر/مضيف من ملف الالتقاط المرفق إلى assets/server_hosts.json.
- إضافة ServerResolver لاستخراج روابط البث المباشر من استجابات HTTP/JSON عندما يكون مسار الاستخراج واضحاً.
- تمرير Referer وUser-Agent إلى Media3 عند الحاجة.
- عند عدم نجاح الاستخراج أو احتياج السيرفر إلى خطوات خاصة، يبقى WebView بديلاً بدلاً من اختراع طلبات أو بيانات POST.
- إزالة شاشة Xtream والخدمة المحلية وارتباطاتهما فقط.

ملاحظات التوافق:
- وجود 70 تعريفاً لا يعني أن كل المضيفين يعملون تلقائياً؛ بعضهم يحتاج JavaScript أو POST أو جلسة/خطوات إضافية، وتلك الحالات تفتح صفحة المشاهدة داخل WebView.
- صلاحية مواقع الاستخراج وروابط البث تتغير وقد تتوقف خارج سيطرة التطبيق.
- لم تتم إضافة Cookies أو رموز جلسات خاصة من سجلات الالتقاط إلى التطبيق.
- لا يتجاوز التطبيق DRM أو تسجيل الدخول أو حماية المواقع.

طريقة البناء (لم تتغير):
1. افتح مجلد ZAKARIA_TV_ULTRA في بيئة Android/Code On The Go.
2. استخدم JDK 21.0.10 وGradle 8.11.1 وAndroid SDK 36 وBuild Tools 36.0.0.
3. نفّذ: gradle --no-daemon --stacktrace clean assembleDebug
4. ملف APK المتوقع: app/build/outputs/apk/debug/app-debug.apk

حالة التحقق:
- تم فحص سلامة ZIP وبنية ملفات المشروع بعد التعديل.
- تم التحقق من JSON وXML ومن عدم وجود مراجع Xtream في ملفات التطبيق التنفيذية.
- تم الحفاظ على ملفات إعداد البناء وWorkflow كما هي دون تعديل.
- لم يتم تشغيل Gradle assembleDebug في بيئة إعداد هذا الأرشيف؛ لذلك لا أصفه بأنه APK مبني أو مختبر. نفّذ البناء في بيئتك، وإذا ظهر خطأ أرسل سطر compiler error الكامل.
