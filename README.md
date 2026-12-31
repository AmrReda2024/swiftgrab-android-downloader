# SwiftGrab Pro — سويفت جراب برو 🚀

> **📥 تحميل التطبيق مباشرة (Direct APK Download — 2.5 MB, R8 Optimized, Android 8.0+):**
> **[SwiftGrab-v1.0.0-release.apk](https://github.com/AmrReda2024/swiftgrab-android-downloader/raw/main/releases/SwiftGrab-v1.0.0-release.apk)**
> - **Package:** `com.amrreda.swiftgrab` (`v1.0.0`, `minSdk 26`, `targetSdk 35`)
> - **SHA-256:** `01400071feee8ecdf719593fac98c25c60f8429a6796acb81441500cfcf65681`

**مدير تنزيلات أندرويد شامل، سهل، واحترافي** مبني بتقنيات Android الأصلية (**Kotlin + Jetpack Compose + Material 3 + Room + WorkManager + OkHttp + Biometric**).

**A comprehensive, intuitive, and pro-grade Native Android File Download Manager** built with **Kotlin, Jetpack Compose, Material 3, Room, WorkManager, OkHttp, and Biometric Auth**.

---

## المميزات الرئيسية (Arabic)

- **محرك تنزيل متعدد الاتصالات (Multi-Segment Engine)**: تقسيم الملفات إلى حتى **16 اتصال HTTP Range متوازٍ** مع كتابة آمنة بالخيوط عبر `FileChannel.write` وإيقاف مؤقت / استئناف حقيقي من نفس البايت بدون إعادة تحميل.
- **عرض حي للأجزاء المتوازية**: افتح تفاصيل الأجزاء داخل بطاقة كل مهمة لمراقبة تقدم كل جزء (`Seg 1..N`) والسرعة والوقت المتبقي (`ETA`).
- **متصفح ويب ذكي مدمج (Media Sniffer)**: تصفح أي موقع مع دعم وضع سطح المكتب والمفضلة، والتقاط روابط الفيديو والصوت والملفات تلقائياً مع تمرير `Cookies` و `Referer` و `User-Agent` للتنزيلات المحمية.
- **التنزيل الدُفعي (Batch Download)**: استخراج جميع الروابط من أي نص مُلصَق أو توليد سلاسل مرقمة وحرفية مثل `[01-10]` و `[a-e]` بضغطة واحدة.
- **اعتراض الروابط الذكي**: دعم قائمة المشاركة في أندرويد (`ACTION_SEND`)، وروابط الملفات المباشرة (`ACTION_VIEW`)، واكتشاف الروابط تلقائياً من الحافظة.
- **الجدولة والتنزيل الليلي (WorkManager)**: جدولة أي مهمة للبدء بعد وقت محدد، أو إضافتها إلى قائمة التنزيل الليلي التلقائي.
- **التحكم في السرعة والبيانات**: مُحدِّد سرعة عام (Token-Bucket Limiter)، حد أقصى للتنزيلات المتزامنة، ووضع **Wi-Fi فقط** مع إيقاف واستئناف تلقائي.
- **فحص سلامة الملفات (MD5 / SHA-256)**: حساب ومطابقة بصمتي `MD5` و `SHA-256` تلقائياً بعد انتهاء كل تنزيل، بالإضافة إلى أداة مستقلة في الإعدادات لفحص أي ملف على الجهاز.
- **الخزنة الخاصة (Private Vault)**: إخفاء الملفات الحساسة داخل مجلد معزول مزوّد بملف `.nomedia` ومحمي برمز **PIN** (مُشفَّر بخوارزمية `PBKDF2WithHmacSHA256`) وبصمة الإصبع/الوجه (`BiometricPrompt`) مع قفل تلقائي عند مغادرة التطبيق.
- **ثنائي اللغة بالكامل مع تبديل فوري (AR/EN)**: واجهة عربية كاملة من اليمين إلى اليسار (`RTL`) وإنجليزية (`LTR`) مع زر تبديل فوري، والوضع الداكن/الفاتح وألوان `Material You`.

---

## Key Features (English)

- **Multi-Segment HTTP Range Engine**: Splits large files into up to **16 parallel connections** using thread-safe positional `FileChannel.write`, supporting exact byte-offset pause/resume, automatic exponential-backoff retries, and transparent HTTP `200` single-stream fallback.
- **Live Per-Segment Progress Grid**: Expand any task card to inspect individual segment bars, live throughput, and ETA.
- **Built-in Smart Browser & Media Sniffer**: Browse sites with bookmarks & Desktop User-Agent toggle, capture HTML5 `<video>`/`<audio>`/`<source>` and direct file links, and forward `Cookies`, `Referer`, and `User-Agent` headers seamlessly.
- **Batch Downloader**: Extract multiple HTTP(S) URLs from pasted text or expand zero-padded numeric (`[01-12]`) and alphabetic (`[a-e]`) wildcard patterns.
- **Link Interception**: Handles Android Share (`ACTION_SEND`), direct file links (`ACTION_VIEW`), and smart clipboard URL prompts.
- **Scheduler & Night Queue (`WorkManager`)**: Schedule delayed downloads or queue tasks for an automatic off-peak night window.
- **Speed & Network Controls**: Thread-safe token-bucket global bandwidth limiter, max concurrent task queue, auto-retry policy, and **Wi-Fi Only** auto-pause/resume.
- **Integrity Verification (`MD5` / `SHA-256`)**: Single-pass streaming hash computation & verification on completed downloads, plus a standalone device file verifier in Settings.
- **Private PIN & Biometric Vault**: Stores private downloads in app-private storage (`filesDir/vault/.nomedia`), locked behind a salted `PBKDF2WithHmacSHA256` PIN and `BiometricPrompt`, with auto-lock on backgrounding.
- **Instant Bilingual UI (`AR` / `EN`)**: Native RTL Arabic & LTR English switching with zero flicker, Dark/Light/System themes, and optional Material You dynamic color.

---

## التثبيت على هاتف أندرويد (APK Installation)

1. افتح صفحة **[Releases](../../releases)** وحمّل ملف `SwiftGrab-v1.0.0-release.apk`.
2. افتح الملف على هاتفك الأندرويد (أندرويد 8.0 / API 26 أو أحدث).
3. اسمح بخيار **تثبيت التطبيقات من مصادر غير معروفة (Install unknown apps)** عند الطلب.

---

## البناء من الكود المصدري (Build from Source)

### Requirements
- JDK 17+ (JDK 21 supported)
- Android SDK (`compileSdk 35`, `minSdk 26`, `targetSdk 35`)

### Run Unit & MockWebServer Tests
```bash
./gradlew testDebugUnitTest
```

### Build Signed APK
```bash
./gradlew assembleDebug assembleRelease
```

The release build uses `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` if provided; otherwise it cleanly falls back to debug signing so contributors can build out of the box.

---

## Project Architecture

```text
app/src/main/java/com/amrreda/swiftgrab/
├── SwiftGrabApp.kt                 # DI container & notification channels
├── MainActivity.kt                 # AppCompatActivity + intents & clipboard
├── data/
│   ├── model/                      # DownloadCategory, DownloadStatus, ProbeResult
│   ├── local/                      # Room entities, TaskWithSegments, DAO, DB
│   ├── preferences/                # DataStore settings + PBKDF2 PIN hashing
│   └── repository/                 # MediaStore export, Vault move/export, FileProvider
├── engine/
│   ├── MultiSegmentDownloader.kt   # OkHttp probe + parallel Range downloader
│   ├── DownloadCoordinator.kt      # Concurrency queue, Wi-Fi guard, speed aggregator
│   ├── BandwidthLimiter.kt         # Token-bucket rate limiter
│   ├── ChecksumCalculator.kt       # Streaming MD5 + SHA-256 calculator
│   ├── FileCategoryDetector.kt     # RFC 5987 Content-Disposition & MIME detection
│   ├── BatchUrlGenerator.kt        # URL extractor & wildcard expander
│   └── MediaSniffer.kt             # Browser media/link sniffer & DOM scan script
├── service/
│   ├── DownloadForegroundService.kt # dataSync foreground service + live actions
│   └── DownloadSchedulerWorker.kt   # WorkManager timed & night-window worker
└── ui/
    ├── i18n/AppStrings.kt          # Full typed Arabic & English dictionaries
    ├── theme/                      # Material 3 Dark/Light + RTL/LTR Theme
    ├── viewmodel/                  # MainViewModel & VaultViewModel
    ├── components/                 # TaskCard, Add/Batch/Details bottom sheets
    └── screens/                    # Downloads, Browser, Vault, Settings, Root
```

---

## License

Built for Amr Reda Abdullatif (`com.amrreda.swiftgrab`). Feel free to use, study, and extend.
