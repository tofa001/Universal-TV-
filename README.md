# UNIVERSAL PLAYER — IPTV Player (Android & Android TV)

تطبيق **UNIVERSAL PLAYER** لمشاهدة القنوات التلفزيونية المباشرة والأفلام والمسلسلات عبر الإنترنت مع دعم **Xtream Codes** و**قوائم M3U / M3U8** ودليل البرامج الإلكتروني **EPG** والرقابة الأبوية **Parental Control**، ومهيأ للعمل على **Android TV** و**الهواتف والأجهزة اللوحية**.

## المزايا الرئيسية | Features
- **Xtream Codes API**: تحميل سريع للقنوات والفئات (Live TV / Movies / Series) مع معلومات الاشتراك وتاريخ الانتهاء.
- **M3U / M3U8 & XMLTV EPG**: استيراد القوائم عبر رابط URL أو ملف محلي أو نص مباشر، مع جدول برامج زمني تفاعلي.
- **Media3 ExoPlayer**: تشغيل سلس لبثوث HLS وMPEG-TS وVOD مع تغيير أبعاد الشاشة وقائمة تنقل سريعة بالريموت.
- **الرقابة الأبوية (Parental Control)**: قفل الفئات الحساسة أو المخصصة برمز PIN مكوّن من 4 أرقام.
- **توافق Android TV**: دعم Android TV Leanback Launcher، وشعار TV Banner، والتنقل بأزرار الريموت (D-Pad).

---

## طريقة الرفع على GitHub وتحميل ملف APK للتلفزيون

### 1. الرفع على GitHub
- من قائمة **الإعدادات / التصدير** في AI Studio اختر **Push to GitHub** (أو قم بتنزيل المشروع كـ ZIP ورفعه إلى مستودعك على GitHub).

### 2. بناء وتحميل ملف APK تلقائياً من GitHub
بعد رفع الكود إلى GitHub، سيعمل ملف `.github/workflows/build-apk.yml` تلقائياً:
1. افتح المستودع على GitHub ثم انتقل إلى تبويب **Actions**.
2. اختر أحدث تشغيل لـ **Build UNIVERSAL PLAYER APK**.
3. من قسم **Artifacts** بالأسفل حمّل ملف **`UNIVERSAL-PLAYER-APK`** (يحتوي على `UNIVERSAL-PLAYER-android-tv.apk`).
*(اختيارياً: عند إنشاء Tag مثل `v1.0.0`، سيتم نشر ملف APK مباشرة في صفحة **Releases** لسهولة تنزيله عبر متصفح التلفزيون أو تطبيق Downloader).*

### 3. التثبيت على جهاز Android TV
- **عبر USB أو تطبيق Send Files to TV / Downloader**: انقل ملف `UNIVERSAL-PLAYER-android-tv.apk` إلى التلفزيون وقم بتثبيته (مع تفعيل "التثبيت من مصادر غير معروفة").
- **أو عبر ADB**:
  ```bash
  adb connect <TV_IP_ADDRESS>:5555
  adb install -r UNIVERSAL-PLAYER-android-tv.apk
  ```

