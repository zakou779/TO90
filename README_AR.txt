ZAKARIA TV - GitHub Actions Ready
=================================
Package: com.zakaria.studio
namespace: com.zakaria.studio
applicationId: com.zakaria.studio

تم تجهيز ملف app/build.gradle ليتوافق مع نظام الرفع/البناء المذكور:
- Android Gradle Plugin 8.5.0 (يوفره root build.gradle الذي ينشئه تطبيق الرفع)
- Gradle 8.10.2
- Android SDK platform 34
- Build Tools 34.0.0
- Java 17

المسارات:
app/src/main/AndroidManifest.xml
app/src/main/java/com/zakaria/studio/MainActivity.java
app/src/main/java/com/zakaria/studio/PlayerActivity.java

طريقة الاستخدام مع تطبيقك:
1) ارفع محتويات هذا المجلد إلى جذر GitHub repository.
2) تطبيق الرفع الذي أرسلته ينشئ root settings.gradle و root build.gradle وملف workflow تلقائياً.
3) تأكد أن GitHub Actions يثبت Gradle 8.10.2 قبل تنفيذ أمر gradle wrapper إذا كان workflow يستعمل wrapper.
4) افتح Actions لمتابعة البناء وتنزيل APK من Artifacts أو Releases حسب workflow.

ملاحظة مهمة:
- أضفت workflow مستقلاً للبناء. لكن تطبيق الرفع المذكور يستبدل workflow بهذا الملف عند الرفع؛ لذلك سيستخدم workflow الموجود في كود التطبيق لا هذا الملف.
- لا أستطيع ضمان نجاح البناء قبل تشغيله فعلياً على GitHub Actions.
- لا تضع GitHub Personal Access Token داخل ملفات المشروع أو تنشره. التوكن الذي ظهر في المحادثة يجب إلغاؤه واستبداله.

تم تطوير هذا التطبيق بكل فخر من قبل زكريا.
