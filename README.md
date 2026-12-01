# UNIVERSAL TV — IPTV Player (Android & Android TV)

تطبيق **UNIVERSAL TV** لمشاهدة القنوات التلفزيونية المباشرة والأفلام والمسلسلات عبر الإنترنت مع دعم **Xtream Codes** و**قوائم M3U / M3U8** ودليل البرامج الإلكتروني **EPG** والرقابة الأبوية **Parental Control**، ومهيأ للعمل على **Android TV** و**الهواتف والأجهزة اللوحية**.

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
2. اختر أحدث تشغيل لـ **Build UNIVERSAL TV APK**.
3. من قسم **Artifacts** بالأسفل حمّل ملف **`UNIVERSAL-TV-APK`** (يحتوي على `UNIVERSAL-TV-android-tv.apk`).
*(اختيارياً: عند إنشاء Tag مثل `v1.0.0`، سيتم نشر ملف APK مباشرة في صفحة **Releases** لسهولة تنزيله عبر متصفح التلفزيون أو تطبيق Downloader).*

> **ملاحظة لتسجيل الدخول السحابي (Google Sign-In):** عند التصدير إلى GitHub، لا يتم رفع ملف `app/google-services.json` تلقائياً لحماية البيانات. لتفعيل **Remote Web Sync** مباشرة، يُفضّل تحميل ملف الـ APK من قائمة الإعدادات في **AI Studio** (جاهز ومربوط تلقائياً)، أو إضافة محتوى `app/google-services.json` كـ Secret في مستودع GitHub باسم `GOOGLE_SERVICES_JSON` مع تسجيل بصمة SHA-1.

### 3. التثبيت على جهاز Android TV
- **عبر USB أو تطبيق Send Files to TV / Downloader**: انقل ملف `UNIVERSAL-TV-android-tv.apk` إلى التلفزيون وقم بتثبيته (مع تفعيل "التثبيت من مصادر غير معروفة").
- **أو عبر ADB**:
  ```bash
  adb connect <TV_IP_ADDRESS>:5555
  adb install -r UNIVERSAL-TV-android-tv.apk
  ```

---

## بوابة الويب للإرسال عن بُعد (Remote Web Portal)

يحتوي المشروع على صفحة ويب جاهزة داخل مجلد `docs/index.html` لإرسال روابط **M3U** وأكواد **Xtream** عن بُعد إلى التلفزيون:

1. **تفعيل صفحة الويب عبر GitHub Pages**:
   - في مستودعك على GitHub، افتح **Settings → Pages**.
   - تحت **Build and deployment → Branch**، اختر **`main`** والمجلد **`/docs`** ثم اضغط **Save**.
   - بعد دقيقة سيظهر لك رابط الصفحة (مثل `https://<username>.github.io/<repo-name>/`).
2. **السماح للرابط في Firebase Console (خطوة واحدة مهمة لتسجيل الدخول)**:
   - افتح [Firebase Console](https://console.firebase.google.com/) واختر المشروع.
   - انتقل إلى **Authentication → Settings → Authorized domains → Add domain** وأضف دومين GitHub Pages (`<username>.github.io`).
3. **الربط والاستخدام**:
   - في تطبيق **UNIVERSAL TV** على التلفزيون، افتح **Remote Web Sync** وسجّل الدخول بحساب Google.
   - افتح صفحة الويب من هاتفك أو حاسوبك، وسجّل الدخول **بنفس حساب Google**، وأرسل رابط M3U أو أكواد Xtream لتصل للتلفزيون فوراً!

