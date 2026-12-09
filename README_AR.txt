ZKARIA TV - نسخة مهيأة لبيئة Code On The Go وGitHub Actions
===========================================================

اسم التطبيق: Zkaria TV
Package / namespace / applicationId: com.zkaria.tv

إعدادات البناء:
- Code On The Go 26.41 على Android
- Android SDK: android-36
- Build Tools: 36.0.0
- Java الموجود في بيئتك: 21.0.10
- توافق مصدر Java داخل المشروع: Java 17
- Android Gradle Plugin: 8.10.1
- Gradle: 8.11.1
- compileSdk: 36
- targetSdk: 35
- minSdk: 23

إصلاح مشكلة المشغل:
- إضافة media3-exoplayer-hls لتشغيل HLS وملفات m3u8.
- توحيد إصدارات مكتبات Media3 كلها على 1.5.1.
- رفع compileSdk إلى 36 لأن مكتبة Media3 1.5.1 تتطلب API 35 أو أحدث.
- الإبقاء على HTTP وHTTPS لأن بعض روابط البث قد تستخدم HTTP.

مهم عند استخدام Code On The Go:
1) فك ضغط المشروع.
2) افتح مجلد ZAKARIA_TV كمشروع Gradle من داخل Code On The Go.
3) تأكد أن SDK 36 وBuild Tools 36.0.0 مثبتان.
4) دع التطبيق يقوم بمزامنة Gradle ثم نفّذ assembleDebug.

مهم عند استخدام GitHub:
1) ارفع محتويات مجلد ZAKARIA_TV إلى جذر المستودع، وليس مجلد ZAKARIA_TV كطبقة إضافية.
2) افتح Actions.
3) بعد نجاح البناء حمّل Zkaria-TV-debug-APK من Artifacts.

ملاحظات:
- لم أغيّر API الخاص بالقنوات أو بنية استجابة البيانات.
- تشغيل القنوات يعتمد أيضاً على صلاحية API وروابط البث وتوفرها.
- لم أتمكن من تنفيذ بناء APK فعلي داخل هذه الجلسة؛ إعدادات البناء عُدّلت لتطابق بيئتك، ويجب اختبار المزامنة والبناء في Code On The Go أو GitHub Actions.
- لا تضع مفاتيح API أو كلمات المرور أو GitHub Tokens داخل ملفات Java.

تم تطوير التطبيق بكل فخر من قبل زكريا.
