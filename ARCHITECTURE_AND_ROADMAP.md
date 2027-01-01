# 🗺️ خارطة طريق وهيكلة مشروع تطبيق «جيبي» (Jaibi)

> **التطبيق:** جيبي (Jaibi) — ميزانيتك اليومية بلهجة أهل الموصل القح («قال وقلت»)
> **التصميم والإعداد:** سيف محي الدين
> **الإصدار الحالي:** `v4.1` (`versionCode: 7`, `versionName: 4.1.0`)
> **معرّف الحزمة (Package ID):** `com.qal.mosulbudget`
> **المستودع (GitHub):** `smttlb/qal-mosul-budget`

هذا الدليل مكتوب خصيصاً لك حتى تفهم كل سطر ومكوّن داخل المشروع، وتگدر تعدّل أو تطوّر أو تضيف أي ميزة بالمستقبل بسهولة وبدون ما تكسر شي.

---

## 1. الفلسفة المعمارية (كيف يعمل التطبيق؟)

التطبيق مبني بهيكلة **Hybrid Native-Shell + Zero-Dependency Web Engine** (غلاف أندرويد أصلي خفيف جداً + محرك واجهة ومنطق يعمل 100% أوفلاين داخل `WebView`):

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                    تطبيق أندرويد الأصلي (Java 11)                       │
│  MainActivity.java  │  QalWidgetProvider.java  │  QalFileProvider.java  │
│  • مايكروفون فوري بدون نافذة Google القديمة (Headless SpeechRecognizer) │
│  • تسجيل صوت خام AAC لـ Gemini AI (MediaRecorder)                       │
│  • كاميرا ومعرض الفواتير (Camera Intent + FileProvider)                 │
│  • اهتزاز لمسي (Haptic) + حفظ ملفات (SAF) + مشاركة (Share Sheet)       │
│  • ودجت الشاشة الرئيسية السريع (مايك + حاسبة + فواتير)                 │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │  @JavascriptInterface (window.QalAndroid)
                                │  + Callbacks (window.onNative*)
┌───────────────────────────────▼─────────────────────────────────────────┐
│              محرك الواجهة والذكاء المحلي (HTML5 / CSS3 / ES6+)          │
│                   android/assets/www/index.html                         │
│  • خط Cairo المتغيّر مدمج أوفلاين (fonts/Cairo.ttf)                     │
│  • 64 أيقونة فيكتور SVG Duotone (بدون إيموجيات النظام)                  │
│  • محلل اللهجة المصلاوية وتعدد الحركات (Multi-Item Parser)              │
│  • مصنّف ذكي 3 طبقات (قاموس شخصي متعلّم + جذور عربية + تقنية/هاردوير)  │
│  • حاسبة رياضية مدمجة (+ − × ÷ =) + نظام اقتراح إنشاء قسم جديد         │
│  • تخزين محلي كامل في localStorage (بدون سيرفر وبدون إيميل)             │
│  • اختياري: اتصال مباشر بـ Google Gemini 2.5 Flash للصوت والفواتير      │
└─────────────────────────────────────────────────────────────────────────┘
```

### ليش اخترنا هذه الهيكلة بالتحديد؟
1. **حجم APK خفيف جداً (~382 KB مع الخط بالكامل!):** لا يوجد Gradle ثقيل ولا مكتبات React/Flutter تضخم الحجم إلى 30–60 MB.
2. **يعمل 100% أوفلاين:** الخط `Cairo.ttf`، الـ CSS، الأيقونات الـ 64، الحاسبة، المحلل المصلاوي، والباك أب كلها مدمجة محلياً بدون أي CDN خارجي.
3. **أسرع بالتعديل والتطوير:** 95% من التعديلات (ألوان، شاشات، أقسام، ذكاء التصنيف، الحاسبة، الأنميشن) تتم في **ملف واحد فقط**: `android/assets/www/index.html`.
4. **بناء APK خلال 5 ثوانٍ:** عبر سكربت `build-apk.sh` مباشرة بأدوات Android SDK الرسمية (`aapt2`, `javac`, `d8`, `zipalign`, `apksigner`).

---

## 2. اللغات والأدوات والمكتبات المستخدمة

| الطبقة | اللغة / الأداة | التفاصيل والوظيفة |
|---|---|---|
| **غلاف أندرويد (Native Shell)** | **Java 11** + **Android SDK 35** (`minSdk 24`, Android 7.0+) | إدارة `WebView`، الصوت الأصلي، الكاميرا، الودجت، نظام الملفات، الاهتزاز. **لا توجد أي مكتبات خارجية (Zero Gradle/Maven dependencies)** — فقط مكتبات Android Framework القياسية. |
| **موارد أندرويد** | **Android XML** | تعريف الأيقونة التكيفية (`Adaptive Icon`)، تخطيط الودجت (`widget_quick_access.xml`)، ألوان وثيم النظام، وصلاحيات التطبيق (`AndroidManifest.xml`). |
| **الواجهة والتصميم** | **HTML5 + CSS3** (Custom Properties + Animations + Utility Classes مدمجة أوفلاين) | ثيم داكن/فاتح، كروت ثلاثية الأبعاد منزلقة، حاسبة مدمجة، استوديو صوتي، وشرارات حفظ (`CSS Keyframes`). بدون تحميل Tailwind أو Bootstrap من الإنترنت. |
| **المنطق والذكاء المحلي** | **Vanilla JavaScript (ES6+)** | بدون React/Vue/jQuery — كود نقي وسريع جداً يشمل المحلل المصلاوي، المصنّف الذكي، الحاسبة الآمنة، إدارة الحالة والباك أب. |
| **الخطوط** | **Google Fonts — Cairo Variable Font** (`Cairo.ttf`, ~585 KB) | مدمج محلياً داخل `assets/www/fonts/Cairo.ttf` و `web/fonts/Cairo.ttf` للأوزان `200..1000` (Bold / ExtraBold / Black). |
| **الأيقونات** | **64 أيقونة SVG Duotone مرسومة بالكود** (`VECTOR_ICONS`) | مصمّمة بأسلوب Fintech/Material Duotone داخل `index.html` بدون الاعتماد على إيموجيات النظام أو أي حزمة أيقونات خارجية. |
| **الذكاء الاصطناعي (اختياري)** | **Google Gemini 2.5 Flash REST API** | يُستدعى مباشرة عبر `fetch()` فقط عندما يضع المستخدم مفتاح Gemini المجاني (لتحليل صور الفواتير الطويلة + الصوت المباشر + التصنيف الذكي للكلمات النادرة). |
| **نسخة الويب (PWA)** | **Web Manifest + Service Worker** (`web/manifest.json`, `web/sw.js`) | تتيح تشغيل نفس التطبيق على المتصفح أو تثبيته كتطبيق ويب أوفلاين. |
| **أدوات البناء والتوقيع** | **Bash + Android Build-Tools 35** (`aapt2`, `javac`, `d8`, `zipalign`, `apksigner`, `keytool`) | بناء حزمة APK موقّعة بشهادة Release ثابتة (`v2 + v3 APK Signature Schemes`). |

---

## 3. هيكلية ملفات المشروع (File Tree)

```text
qal-mosul-budget/
├── README.md                              # واجهة المشروع التعريفية على GitHub
├── ARCHITECTURE_AND_ROADMAP.md            # هذا الملف — الدليل الشامل وخارطة الطريق
├── build-apk.sh                           # سكربت البناء والتوقيع التلقائي لملف الـ APK
│
├── android/                               # مشروع أندرويد الأصلي
│   ├── AndroidManifest.xml                # الصلاحيات (مايك، إنترنت، اهتزاز)، رقم الإصدار، الودجت، FileProvider
│   ├── assets/www/                        # قلب التطبيق الذي يفتحه WebView أوفلاين
│   │   ├── index.html                     # ★ الملف الرئيسي (الواجهة + التصميم + كل منطق JS)
│   │   └── fonts/Cairo.ttf                # خط Cairo المتغيّر أوفلاين
│   ├── src/com/qal/mosulbudget/
│   │   ├── MainActivity.java              # النشاط الرئيسي + جسر JavaScript (QalAndroid) + الصوت + الكاميرا
│   │   ├── QalWidgetProvider.java         # مزوّد الودجت الخارجي للشاشة الرئيسية (مايك، + حاسبة، فواتير)
│   │   └── QalFileProvider.java           # FileProvider خفيف لتمرير صور الكاميرا بأمان (بدون AndroidX)
│   └── res/
│       ├── drawable/                      # أيقونات الودجت وشعار جيبي (ic_launcher_fg/bg, ic_mic, ic_plus, ic_receipt...)
│       ├── layout/widget_quick_access.xml # تصميم الودجت العمودي للشاشة الرئيسية
│       ├── mipmap-anydpi-v26/             # الأيقونة التكيفية لأندرويد 8+
│       ├── mipmap-xxxhdpi/ic_launcher.png # أيقونة التطبيق عالية الدقة
│       ├── values/strings.xml             # اسم التطبيق «جيبي» واسم الودجت
│       ├── values/styles.xml              # ثيم الشاشة بدون شريط عنوان (NoActionBar)
│       └── xml/qal_widget_info.xml        # إعدادات أبعاد وتحديث الودجت
│
└── web/                                   # نسخة الويب / PWA (متطابقة مع android/assets/www)
    ├── index.html                         # نسخة الويب (مع ربط manifest.json)
    ├── fonts/Cairo.ttf                    # خط Cairo للويب
    ├── icon.svg                           # أيقونة التطبيق للويب
    ├── manifest.json                      # تعريف تطبيق الويب (PWA)
    └── sw.js                              # Service Worker للتخزين الأوفلاين (jaibi-cache-v4)
```

> ⚠️ **ملاحظة مهمة عند التعديل:** المصدر الأساسي هو `android/assets/www/index.html`. بعد أي تعديل فيه، انسخه إلى `web/index.html` (مع إبقاء سطر `<link rel="manifest" href="manifest.json" />`) إذا كنت تريد بقاء نسخة الويب متزامنة.

---

## 4. الجسر بين Java و JavaScript (`MainActivity.java` ↔ `index.html`)

### أ) دوال يناديها JavaScript على أندرويد عبر `window.QalAndroid`:
| الدالة | الوظيفة |
|---|---|
| `QalAndroid.startHeadlessSpeech()` | يشغّل `SpeechRecognizer` بالخلفية بلهجة `ar-IQ` بدون إظهار نافذة Google التقليدية |
| `QalAndroid.stopHeadlessSpeech()` | يوقف الاستماع ويطلب النتيجة النهائية فوراً |
| `QalAndroid.cancelVoice()` | يلغي أي جلسة صوت أو تسجيل جارية |
| `QalAndroid.startAudioRecording()` | يبدأ تسجيل صوت خام `.m4a` لإرساله مباشرة إلى Gemini AI |
| `QalAndroid.stopAudioRecording()` | يوقف التسجيل ويحوّله إلى Base64 ويرسله لـ JS |
| `QalAndroid.captureReceiptCamera()` | يفتح كاميرا الهاتف لتصوير فاتورة ثم يصغّر الصورة ويرسلها لـ JS |
| `QalAndroid.pickReceiptGallery()` | يفتح معرض الصور لاختيار صورة فاتورة |
| `QalAndroid.haptic(ms)` | يعطي اهتزازاً لمسياً ناعماً بالمللي ثانية |
| `QalAndroid.exportFile(name, mime, content)` | يفتح نافذة الحفظ الرسمية في أندرويد (SAF) لحفظ JSON أو CSV |
| `QalAndroid.shareText(text)` | يفتح قائمة المشاركة (واتساب، تلگرام، إلخ) لمشاركة كشف الدين |
| `QalAndroid.setSystemTheme('dark'\|'light')` | يغيّر لون شريط الحالة وشريط التنقل في أندرويد ليطابق ثيم التطبيق |

### ب) دوال يناديها أندرويد على JavaScript (`Callbacks`):
- `window.onNativeVoiceState('listening' | 'recording_ai' | 'processing')`
- `window.onNativeVoiceRms(0..1)` — لتحريك الموجات الصوتية (Spectrum) والكرة الحية مع صوتك
- `window.onNativeVoicePartial(text)` — لعرض الكلام أثناء النطق لحظة بلحظة
- `window.onNativeSpeechHypotheses([h1, h2, ...])` — يرسل أفضل 5 احتمالات ويختار المحلل المصلاوي أدقها
- `window.onNativeAudioReady(base64, mimeType)` — يسلم الصوت المسجل لـ `processAudioWithGemini()`
- `window.onNativeVoiceError(message)` — يعرض سبب التوقف أو الخطأ
- `window.onNativeReceiptImage(base64, mimeType)` — يسلم صورة الفاتورة المضغوطة لـ `analyzeReceiptWithGemini()`
- `window.handleAndroidBack()` — يعالج زر الرجوع في أندرويد لإغلاق النوافذ المنبثقة بسلاسة
- إجراءات الودجت السريعة: `window.openVoiceSheet(true)`، `window.openManualSheet('expense')`، `window.openReceiptSheet()`

---

## 5. خريطة أقسام الكود داخل `android/assets/www/index.html`

لما تفتح `android/assets/www/index.html` بأي محرر (مثل VS Code)، الكود مقسّم بعناوين واضحة (`// ==================== ... ====================`):

1. **`<style>` (الأسطر 1–595 تقريباً):**
   - تعريف خط `@font-face` لـ `Cairo.ttf` ومتغيرات الألوان للثيم الداكن `[data-theme="dark"]` والفاتح `[data-theme="light"]`.
   - كلاسات Layout أوفلاين (`.flex`, `.grid`, `.p-3`, ...).
   - أنميشن الكروت الثلاثية الأبعاد (`.hero-card`)، الكرة الوسطية (`.mic-orb`)، الحاسبة الكبيرة (`.calc-pad`, `.calc-key`)، شارات الفيكتور (`.vec-badge`)، وشرارات الحفظ (`#fxBurstLayer`, `.suggest-cat-bar`).
2. **`<body>` (الأسطر 596–1435 تقريباً):**
   - شاشة القفل (`#lockScreen`) + الترحيب (`#onboardingModal`).
   - الهيدر العلوي (الشعار، زر `+` الحاسبة، زر الفواتير، تبديل العملة، القفل).
   - التبويبات الـ 4: `#view-home` (الرئيسية)، `#view-categories` (الأقسام)، `#view-debts` (الديون)، `#view-settings` (الإعدادات).
   - شريط التنقل السفلي والكرة الوسطية (`#centerActionOrb`).
   - النوافذ المنزلقة (Sheets): الفقاعة السريعة (`#quickBubbleOverlay`)، قارئ الفواتير (`#receiptSheet`)، الاستوديو الصوتي (`#voiceSheet`)، إعدادات Gemini (`#aiVoiceSheet`)، شاشة الإدخال والحاسبة (`#manualSheet`)، الراتب (`#salarySheet`)، الديون (`#debtSheet`)، استوديو الأقسام والأيقونات (`#catSheet`)، سعر الصرف (`#rateSheet`)، المتكررات (`#recurringSheet`).
3. **`<script>` (الأسطر 1438–نهاية الملف):**
   - **الثوابت والأيقونات:** `APP_VERSION`, `COLOR_PALETTES` (12 لون)، `VECTOR_ICONS` (64 أيقونة SVG)، `VECTOR_ICON_GROUPS` (6 مجموعات)، `LEGACY_TO_VECTOR` (تحويل الإيموجيات القديمة تلقائياً).
   - **الحالة والتخزين:** `STORAGE_KEY = 'qal_mosul_budget_v1'`، `DEFAULT_STATE`, `loadState()`, `saveState()`.
   - **الحركات والأنميشن:** `triggerSaveBurst()`, `animateHeroAmount()`, الكرة الوسطية (`centerActionOrb`).
   - **محرك الحاسبة:** `safeEvalMath()`, `calcKeyPress()`, `renderCalcDisplay()`.
   - **الذكاء المصلاوي والتصنيف (أهم جزء!):**
     - `SMART_DOMAIN_KB` — قاعدة المعرفة للأقسام (عربي + عراقي + إنكليزي + هاردوير وإلكترونيات).
     - `NEW_CATEGORY_TEMPLATES` + `suggestNewCategoryForText()` + `createSuggestedCategory()` — محرك اقتراح وإنشاء قسم جديد بلمسة وحدة.
     - `SMART_DOMAIN_PATTERNS` — تعابير Regex لقطع الإلكترونيات (`esp32`, `lm2596`, `12v`, `5a`) والأدوية (`500mg`).
     - `learnPhraseForCategory()` — قاموس شخصي يتعلم كلماتك تلقائياً.
     - `stripThousandsCommas()` + `normalizeArabic()` — توحيد الحروف العربية واللهجة المصلاوية وإزالة فواصل الآلاف (`50,000` → `50000`).
     - `detectCategoryDetailed()` — مصنّف ذكي بـ 4 مراحل مع حذف `ال` وتطابق الجذور.
     - `splitChunkByMultipleAmounts()` + `parseMoslawiUtterance()` — فصل عدة شغلات في جملة صوتية واحدة (حتى بدون كلمة `و`).
   - **الذكاء الاصطناعي (Gemini):** `analyzeReceiptWithGemini()`, `processAudioWithGemini()`, `classifyWithGeminiLive()`.
   - **الرسم والتحديث (Render Engine):** `renderAll()`, `renderHome()`, `renderCategoriesTab()`, `renderDebtsTab()`, `renderSettingsTab()`.
   - **إدارة الحركات والأقسام والباك أب:** `openManualSheet()`, `autoSuggestManualCategory()`, `saveManualTransaction()`, `openCategoryStudio()`, `exportBackupJSON()`, `importBackupJSON()`, `exportCSVStatement()`.

---

## 6. هيكلية البيانات المحفوظة (`localStorage`)

تُحفظ كل بياناتك محلياً في `localStorage` تحت المفتاح **`qal_mosul_budget_v1`** (⚠️ **لا تغيّر اسم هذا المفتاح أبداً** حتى ما تضيع بياناتك عند التحديث!):

```json
{
  "userName": "سيف",
  "onboarded": true,
  "theme": "dark",
  "latinDigits": true,
  "displayCurrency": "IQD",
  "usdRatePer100": 150000,
  "salary": 0,
  "salaryCurrency": "IQD",
  "salaryDay": 1,
  "autoSaveVoice": true,
  "voiceEngine": "builtin",
  "geminiApiKey": "",
  "pinEnabled": false,
  "pinCode": "",
  "categories": [
    {
      "id": "electronics",
      "type": "expense",
      "name": "إلكترونيات",
      "icon": "cpu",
      "colorId": "indigo",
      "limitIQD": 150000,
      "keywords": ["إلكترونيات", "esp32", "شاحن"]
    }
  ],
  "transactions": [
    {
      "id": "tx_1735689000000",
      "type": "expense",
      "amount": 10000,
      "currency": "IQD",
      "categoryId": "electronics",
      "desc": "esp32",
      "date": "2027-01-01",
      "source": "manual"
    }
  ],
  "debts": [
    {
      "id": "d_1735689000000",
      "dir": "to_me",
      "person": "مصطفى",
      "amount": 50,
      "currency": "USD",
      "paid": 0,
      "note": "نص ورقة",
      "dueDate": ""
    }
  ],
  "recurring": [],
  "learnedKeywords": { "بورد رافع": "electronics" },
  "snapshots": []
}
```

---

## 7. دليل عملي: شلون تعدّل على التطبيق بنفسك؟

### 1) إضافة كلمات ذكية جديدة لقسم معيّن
- افتح `android/assets/www/index.html` وابحث عن `const SMART_DOMAIN_KB`.
- أضف الكلمات داخل مصفوفة القسم المطلوب (مثلاً `electronics` أو `bills` أو `transport`).
- أو من داخل التطبيق نفسه: اذهب لـ **الأقسام → اضغط أيقونة التعديل** وأضف كلماتك مباشرة بدون كتابة كود!

### 2) إضافة قالب اقتراح قسم جديد
- ابحث عن `const NEW_CATEGORY_TEMPLATES` وأضف سطراً جديداً بالشكل:
  ```js
  { name: 'اسم القسم', icon: 'wrench', colorId: 'amber', type: 'expense', triggers: ['كلمة1', 'كلمة2'] }
  ```

### 3) إضافة أيقونة فيكتور جديدة
- ابحث عن `const VECTOR_ICONS` وأضف مفتاحاً جديداً مع كود `<path .../>` داخل إطار `viewBox="0 0 24 24"`.
- ثم أضف اسم المفتاح داخل إحدى مجموعات `VECTOR_ICON_GROUPS` حتى تظهر في استوديو الأيقونات.

### 4) تغيير الألوان أو الثيم
- في بداية `<style>` ستجد متغيرات `:root` (الثيم الداكن) و `[data-theme="light"]` (الثيم الفاتح).
- لتغيير تدرجات ألوان الأقسام، ابحث عن `const COLOR_PALETTES`.

### 5) تحديث رقم الإصدار وبناء ملف APK جديد
1. عدّل `APP_VERSION` في `android/assets/www/index.html` (مثلاً `'v4.2'`).
2. ارفع `android:versionCode` (+1 دائماً) وعدّل `android:versionName` في `android/AndroidManifest.xml`.
3. عدّل اسم ملف الإخراج `OUT_APK` في `build-apk.sh`.
4. نفّذ أمر البناء:
   ```bash
   bash build-apk.sh
   ```
5. **مهم جداً للحفاظ على بياناتك عند التثبيت فوق النسخة القديمة:**
   - احتفظ بنفس `package="com.qal.mosulbudget"`.
   - احتفظ بنفس ملف التوقيع (`~/.qal-keystore/qal-release.keystore`) لأن أندرويد لا يسمح بالتحديث فوق التطبيق إذا تغيّر مفتاح التوقيع.

---

## 8. سجل تطور الإصدارات (Version History)

- **`v1.0` — «قال»:** النسخة الأولى باللهجة المصلاوية، راتب شهري واحد بديل الصناديق، ديون، باك أب، وودجت أندرويد.
- **`v2.0`:** محرك صوتي فوري مدمج (Headless `SpeechRecognizer` بدون نافذة Google) + دعم اختياري لـ Gemini AI + كروت ثلاثية الأبعاد منزلقة.
- **`v3.0` — «جيبي»:** الهوية الجديدة باسم «جيبي — تصميم وإعداد سيف محي الدين»، الكرة الوسطية المتحولة، الفقاعة السريعة، وقارئ الفواتير الذكي بالكاميرا.
- **`v3.1`:** نظام الإيرادات والراتب الكامل (`المصروفات` مقابل `الإيرادات`) + استوديو الأقسام.
- **`v3.2`:** الحاسبة الرياضية المدمجة (`+ − × ÷ = 000`) + محرك التصنيف التقني المتخصص (`esp32`, `buck`, `بورد رافع فولطية`) + التعلم الذاتي.
- **`v4.0`:** دمج خط `Cairo` المتغيّر 100% أوفلاين + 64 أيقونة فيكتور Duotone بدل إيموجيات الأندرويد + جعل الحاسبة الواجهة الأساسية + أنميشنات تفاعلية قوية.
- **`v4.1`:** إصلاح تعدد الحركات بالصوت بدون «و» وفواصل الآلاف (`كهرباء 4000 دينار بنزين 50,000`) + توجيه يدوي تلقائي فوري بالجذور العربية + اقتراح إنشاء قسم جديد بلمسة وحدة.
- **`v4.2`:** محرك تسجيل صوتي متواصل بأسلوب أطلس (`Continuous Live Dictation`) يكتب كلامك قدامك بدون تقطيع مهما أخذت نفس بين الأصناف، مع شريط عدّاد سكوت (2.1 ثانية) أو ضغطة إنهاء فورية.
- **`v4.3`:** إيقاف الحفظ الصوتي التلقائي افتراضياً + بطاقات مراجعة قابلة للتعديل قبل الحفظ (`تعديل الاسم/المبلغ/القسم + حذف + تأكيد وإضافة`).
- **`v4.4`:** توسيع مكتبة أيقونات الفيكتور إلى **160 أيقونة Duotone** مقسّمة إلى 12 مجموعة + شريط بحث فوري بالعربي والمصلاوي والإنجليزي + اختيار أيقونة تلقائي حسب اسم القسم.
- **`v4.5`:** إعادة تصميم بطاقات الحركات بأسلوب 2-Tier مريح للعين + تجميع يومي أنيق (`اليوم · 1 كانون الثاني` / `أمس`) مع مجموع اليوم.
- **`v5.0` (الحالي):** نظام **دورة الراتب الشهرية** (`getCycleInfo` + `computeFinancials`): سقوف الأقسام تتصفّر شهرياً تلقائياً مع أرشفة الأشهر السابقة، ترحيل اختياري للرصيد المتبقي (`rolloverBalance: true`) مع شارة «مدوّر من السابق» وخيار تفعيل/إيقاف بالإعدادات، وشريط تنقّل بين الأشهر (`السابق / الحالي / التالي`) في الرئيسية والأقسام.

---

## 9. خارطة الطريق المستقبلية (Roadmap المقترح للتطوير القادم)

أفكار ومراحل مقترحة تگدر تشتغل عليها بالإصدارات الجاية:

### منجز مؤخراً
- [x] **تعديل/تقسيم الحركة بالصوت قبل الحفظ (`v4.3`):** بطاقات مراجعة قابلة للتعديل قبل التأكيد.
- [x] **فلترة حسب الشهر السابق/الحالي + نظام دورة الراتب الشهرية (`v5.0`):** شريط تنقّل بين الأشهر وترحيل اختياري للرصيد.

### المرحلة القادمة (`v5.1+`)
- [ ] **بحث نصي شامل في كل الأشهر:** شريط بحث سريع في الرئيسية للبحث عن أي حركة عبر الأرشيف (مثل كل مشتريات `esp32` خلال السنة).
- [ ] **تقرير شهري بصري (Monthly Insights):** مقارنة صرف هذا الشهر بالشهر الماضي مع رسم بياني خطي وتنبيه ذكي عند اقتراب سقف أي قسم.
- [ ] **نسخ احتياطي سحابي تلقائي على Google Drive:** زر «باك أب مباشر على درايف» من الإعدادات بدل التصدير اليدوي.
- [ ] **تذكيرات تلقائية للديون والفواتير الشهرية:** إشعار محلي (Android Notification) قبل موعد استحقاق الدين أو يوم دفع المولدة والإنترنت.
- [ ] **أهداف ادخار (Savings Goals):** تخصيص هدف (مثلاً شراء جهاز أو سفر) مع شريط تقدم متحرك.
- [ ] **إحصائيات سنوية وتصدير PDF احترافي:** كشف حساب شهري/سنوي منسّق بالـ PDF جاهز للطباعة أو المشاركة.
- [ ] **دعم محافظ متعددة اختيارية (كاش / زين كاش / ماستر كارد):** لمتابعة الرصيد الموزع بين الجيب والبطاقة مع الحفاظ على بساطة الواجهة.
- [ ] **تشفير ملف الباك أب بكلمة سر اختيارية** لحماية الخصوصية عند حفظه خارج الجهاز.
