<div align="center">

<img src="website/assets/icon.png" alt="Siraj Reborn v3.0.0 Icon" width="112" height="112" />

<h1>Siraj Reborn — سراج ريبورن (<code>v3.0.0</code>)</h1>

<p><strong>إصدار «الزجاج السائل v3.0» · تصميم <code>Apple Liquid Glass</code> (مظلم ونهاري) · 100% خالٍ من <code>AI</code> · شريط تابلت تكيّفي · توقيع دائم <code>RSA-2048</code> · خلفيات Mesh Gradient 60fps وجزيئات الهدايا والقلوب والرسائل المخفية <code>||Spoiler||</code> · متطابق <code>37/37</code> مع <a href="https://github.com/Moryjin/siraj">Siraj v8.0.0</a></strong></p>

<p>
  <a href="https://github.com/Moryjin/siraj-reborn/releases/latest"><img src="https://img.shields.io/badge/Download_APK-v3.0.0-0084FF?style=for-the-badge&logo=android&logoColor=white" alt="Download APK v3.0.0" /></a>
  <a href="https://moryjin.github.io/siraj-reborn/"><img src="https://img.shields.io/badge/Website-Liquid_Glass_Live-7C3AED?style=for-the-badge&logo=githubpages&logoColor=white" alt="Live Liquid Glass Website" /></a>
  <a href="https://github.com/Moryjin/siraj-reborn/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/Moryjin/siraj-reborn/ci.yml?branch=main&style=for-the-badge&label=Kotlin%20CI&color=22C55E" alt="CI Status" /></a>
  <img src="https://img.shields.io/badge/Zero_AI-100%25_Pure_Privacy-22C55E?style=for-the-badge" alt="Zero AI" />
  <img src="https://img.shields.io/badge/Siraj_Parity-37%2F37_Synced-22C55E?style=for-the-badge" alt="Shared Parity 37/37" />
  <img src="https://img.shields.io/badge/Signing-Official_RSA--2048-38BDF8?style=for-the-badge" alt="Official Signing" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-0F172A?style=for-the-badge" alt="MIT License" /></a>
</p>

<p>
  <a href="https://github.com/Moryjin/siraj-reborn/releases/latest"><strong>تحميل الإصدار v3.0.0 (APK / AAB موقّع)</strong></a> ·
  <a href="https://moryjin.github.io/siraj-reborn/"><strong>الموقع التفاعلي</strong></a> ·
  <a href="README_EN.md"><strong>English README</strong></a> ·
  <a href="https://github.com/Moryjin/siraj"><strong>المشروع الشقيق Siraj v8.0.0</strong></a>
</p>

<br />

<img src="docs/images/siraj-reborn-v3-showcase.png" alt="Siraj Reborn v3.0.0 — لقطات حقيقية لوضعي الزجاج السائل المظلم والنهاري والتابلت" width="100%" />

</div>

<br />

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

<div dir="rtl" align="right">

> **بيان الشفافية والحدود التقنية (`v1.2.0`):**
> أُغلقت في `v1.2.0` جميع بنود التحصين والاعتمادية: جدولة الرسائل عبر `WorkManager` تعمل في الخلفية، استطلاعات متعددة المصوتين (`voterId`)، ترقيم إصدار `RebornWireCodec`، وتطابق كامل `38/38` مع نواة الأمان في `Siraj v6.2.0` (حذف `OPK`، منع السقوط الصامت، `SirajMediaCipher`، توقيع مكالمات `Ed25519`، و`Keystore` fail-closed). ومع ذلك تبقى الحدود التالية صريحة:
> 1. **`View-Once` و`Vanish Mode` معطّلان عمداً في الإرسال:** لأن التطبيق لا يدعم بعد حذفاً فورياً ومضموناً من الخادم ومن جهاز الطرف الآخر؛ أُوقف تفعيلهما لمنع أي شعور زائف بالأمان.
> 2. **حدود التشفير والمكالمات المشتركة مع `Siraj v6.2.0`:** مصافحة `X3DH` دون `Double Ratchet` بعد، لا `SQLCipher` لقاعدة `Room`، ومكالمات `WebRTC` صوتية فقط (`VideoTrack` لاحقاً). راجع [`SECURITY_PLAN.md`](SECURITY_PLAN.md).
> 3. **المهاجرات (`0010`, `0011`, `1001`):** الثيمات والألقاب وملاحظات الفقاعات محفوظة محلياً حالياً؛ مهاجر التحصين المشترك [`0011_security_rls_hardening.sql`](supabase/migrations/0011_security_rls_hardening.sql) متطابق حرفياً مع `siraj`، ومهاجر `reborn_bubble_notes` في [`1001_reborn_bubble_notes_rls.sql`](supabase/migrations/1001_reborn_bubble_notes_rls.sql).
> 4. **الموقع التعريفي (`website/index.html`):** المحاكي الموجود فيه معاينة واجهة محلية ثابتة لا تتصل بأي خادم.

---

## الجديد في `Siraj Reborn v3.0.0` (إصدار الزجاج السائل · 100% Zero-AI)

- **حذف كامل بنسبة `100%` للذكاء الاصطناعي (`Zero-AI`)**: إزالة شاملة لـ `AI Studio` ومحرك وشاشات ومفاتيح الذكاء الاصطناعي مع بوابة تحقق آلي داخل `CI`.
- **تصميم `Apple Liquid Glass` المزدوج (مظلم + نهاري)**: هوية زجاجية سماوية-ياقوتية متلألئة مع انتقالات لونية سلسة، حواف انكسار ضوئية، وتباين `WCAG AA+`.
- **شريط تنقل تكيّفي للتابلت (`≥ 600dp NavigationRail`)**: واجهة تكيّفية أنيقة للشاشات الكبيرة مع حركات نابضية واستجابة لمسية دقيقة.
- **أيقونة بلورية جديدة كلياً وتوقيع دائم `RSA-2048`**: مميزة عن `Siraj` على شاشة الهاتف مع دعم معماريات شامل (`arm64-v8a` + `armeabi-v7a` + `x86_64`) وتطابق أمني `37/37 SHA-256` مع `Siraj v8.0.0`.
- **مزايا النبض الحي**: خلفيات `Mesh Gradient 60fps`، جزيئات الهدايا والقلوب والرسائل المخفية `||Spoiler||`، سحب للرد نابضي، شعلة الاستمرارية `🔥`، نافذة `PiP` مغناطيسية، ورادار `LAN`.

---

## نظرة عامة على `Siraj Reborn v3.0.0` والتوافق الفعلي مع `Siraj v8.0.0`

**سراج ريبورن (`com.moryjin.sirajreborn`)** تطبيق أندرويد مستقل يُثبّت بجانب **`Siraj` (`com.app.sirajmessenger`)** ويتصل بنفس مخطط `Supabase` (المهاجرات `0001..0009` + `0011` الاختياري للتحصين، مع إمكانية تغيير عنوان الخادم من الإعدادات).

| الميزة | السلوك الفعلي المثبت في كود `v1.2.0` | السلوك عند مستخدم `Siraj v6.2.0` |
| :--- | :--- | :--- |
| **هيكل واجهة مسنجر (`v1.2.0`)** | قائمة جانبية (`Drawer`)، `4` تبويبات بحركة لمسية وانتقالات `RTL` سلسة، فقاعات متدرّجة، شريط كتابة أحادي، وواجهة مستخدم خالية من المصطلحات التقنية. | خاص بواجهة `Reborn` ولا يغيّر المخطط المشترك. |
| **شريط النشطين والملاحظات الفقاعية (`24h`)** | محفوظة محلياً على الجهاز (`SirajStorage`). | لا تظهر الملاحظات المحلية لدى `Siraj v6.2.0`. |
| **8 ثيمات تدرّج وألقاب وتفاعل سريع** | محفوظة محلياً لكل محادثة؛ التفاعل الضخم يُرمّز عبر `RebornWireCodec` (`v=1`). | يظهر التفاعل كنص عربي مقروء؛ الثيمات والألقاب محلية. |
| **تأثيرات الرسائل (`Gift Wrap` / `Spoiler` / `Fire` / `Hearts` / `Confetti`)** | ترميز مرقّم الإصدار عبر `RebornWireCodec` يتحوّل إلى بطاقات تفاعلية في `Reborn`. | يظهر كنص عربي مسبوق بوسم مقروء مباشرة. |
| **استطلاعات الرأي (`Polls`)** | بطاقة استطلاع وتصويت متعددة المشاركين (`voterId`) مع فرز دقيق لكل مصوّت في المجموعات. | يظهر السؤال والخيارات والأصوات كرسائل نصية. |
| **`View-Once` و`Vanish Mode`** | **معطّلان في الإرسال** حتى يتوفر حذف خادمي وطرفي حقيقي. | — |
| **الرسائل المجدولة والتذكيرات** | مجدولة عبر `WorkManager` (`SirajScheduledMessageWorker`) وتعمل في الخلفية حتى بعد إغلاق التطبيق. | تُرسل كرسائل عادية في موعدها المحدد. |
| **ملصقات (`24`) وردود سريعة (`/`) وموقع وبطاقة صديق وملخّص محلي** | الملصقات والموقع والبطاقة عبر `RebornWireCodec`؛ الملخّص والإحصائيات تعمل محلياً على الرسائل المخزّنة دون اتصال. | تظهر الملصقات والموقع والبطاقة كنص عربي مقروء. |
| **الفقاعات العائمة وسرعة الصوت (`1x/1.5x/2x`)** | `Android Bubbles API` (`RebornBubbleHelper`) على `Android 11+` وتسريع محلي لتشغيل الصوتيات. | خاص بتجربة جهاز مستخدم `Reborn`. |

</div>

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

<div align="center">

## معرض واجهات النبض الكهربائي (`v1.2.0`)

<img src="docs/images/siraj-reborn-screens-showcase.png" alt="Siraj Reborn v1.2.0 Four-Screen Showcase" width="100%" />

</div>

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

<div dir="rtl" align="right">

## المعمارية المشتركة (`6` وحدات `Kotlin`)

</div>

```mermaid
flowchart LR
    S6["Siraj v6.2.0<br/>(com.app.sirajmessenger)"]
    SR["Siraj Reborn v1.2.0<br/>(com.moryjin.sirajreborn)<br/>Messenger UI + RebornWireCodec + Local Customizations"]
    SUPA[("Shared Supabase Schema<br/>0001..0009 + Shared 0011 + Reborn 0010 & 1001")]
    PROTO["Copied Shared Codebase Modules<br/>Tink Primitives (In Hardening) • WebRTC Audio<br/>Wi-Fi LAN • Bluetooth RFCOMM"]

    S6 <--> PROTO
    SR <--> PROTO
    PROTO <--> SUPA
```

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

<div dir="rtl" align="right">

## البناء والاختبار (`JDK 17` + `Android SDK 35`)

</div>

```bash
# تشغيل اختبارات الوحدات
./gradlew :core:model:test :core:common:test :core:security:testDebugUnitTest :core:database:testDebugUnitTest :app:testDebugUnitTest

# بناء حزم Release APK و AAB
./gradlew :app:assembleRelease :app:bundleRelease
```

<div dir="rtl" align="right">

## التحميل والمهاجرات والترخيص

- **أحدث إصدار (`v1.2.0`)**: راجع [صفحة الإصدارات](https://github.com/Moryjin/siraj-reborn/releases/latest) لتحميل `siraj-reborn-v1.2.0-kotlin.apk` أو `siraj-reborn-v1.2.0-play.aab`.
- **خطة الأمان والمهاجرات:** [`SECURITY_PLAN.md`](SECURITY_PLAN.md) (حدود البروتوكول المعروفة `C-04`) · [`supabase/migrations/README.md`](supabase/migrations/README.md) (نطاقات الترقيم `0001..0999` المشتركة و`1000+` الحصرية لـ `Reborn` وكيفية تغليف `BEGIN/COMMIT` في `SQL Editor`) · [`0011_security_rls_hardening.sql`](supabase/migrations/0011_security_rls_hardening.sql) · [`1001_reborn_bubble_notes_rls.sql`](supabase/migrations/1001_reborn_bubble_notes_rls.sql) · [`docs/RLS_TEST_MATRIX_0011.md`](docs/RLS_TEST_MATRIX_0011.md) · [`scripts/apply_migrations.sh`](scripts/apply_migrations.sh).
- **الرخصة والخصوصية:** مفتوح المصدر بموجب [`MIT License`](LICENSE)، وخالٍ من الإعلانات ومكتبات التتبع و`Google Play Services` / `Firebase`.

</div>
