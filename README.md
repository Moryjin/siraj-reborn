<div align="center">

<img src="website/assets/icon.png" alt="Siraj Reborn v1.1.0 Icon" width="112" height="112" />

<h1>Siraj Reborn — سراج ريبورن (<code>v1.1.0</code>)</h1>

<p><strong>واجهة مراسلة عربية بنمط مسنجر («Electric Pulse Messenger») مبنية بـ <code>Kotlin 2.1.20</code> و<code>Jetpack Compose</code>، وتتصل بنفس مخطط <code>Supabase</code> وبروتوكول <a href="https://github.com/Moryjin/siraj">Siraj v6.1.0</a></strong></p>

<p>
  <a href="https://moryjin.github.io/siraj-reborn/"><img src="https://img.shields.io/badge/Static_Preview-GitHub_Pages-0084FF?style=for-the-badge&logo=githubpages&logoColor=white" alt="Static UI Preview" /></a>
  <a href="https://github.com/Moryjin/siraj-reborn/releases/latest"><img src="https://img.shields.io/badge/Release-v1.1.0-EC4899?style=for-the-badge&logo=android&logoColor=white" alt="Release v1.1.0" /></a>
  <a href="https://github.com/Moryjin/siraj-reborn/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/Moryjin/siraj-reborn/ci.yml?branch=main&style=for-the-badge&label=Kotlin%20CI&color=22C55E" alt="CI Status" /></a>
  <img src="https://img.shields.io/badge/Kotlin-2.1.20-7C3AED?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Siraj_Schema-v6.1.0_Shared-22C55E?style=for-the-badge" alt="Shared Siraj v6.1.0 Schema" />
  <img src="https://img.shields.io/badge/Crypto-Tink_Primitives_(In_Hardening)-D97706?style=for-the-badge" alt="Tink Primitives In Hardening" />
</p>

<p>
  <a href="README_EN.md"><strong>Read in English</strong></a> ·
  <a href="https://moryjin.github.io/siraj-reborn/"><strong>المعاينة الثابتة للواجهة (بدون خادم)</strong></a> ·
  <a href="https://github.com/Moryjin/siraj-reborn/releases/latest"><strong>صفحة الإصدارات (v1.1.0 APK / AAB)</strong></a> ·
  <a href="https://github.com/Moryjin/siraj"><strong>المشروع الشقيق Siraj v6.1.0</strong></a>
</p>

<br />

<img src="docs/images/siraj-reborn-hero-banner.png" alt="Siraj Reborn v1.1.0 Electric Pulse Messenger Hero Banner" width="100%" />

</div>

<br />

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

<div dir="rtl" align="right">

> **⚠️ بيان شفافية وحدود تقنية صريحة (`v1.1.0` — قيد التحصين الأمني):**
> 1. **`View-Once` و`Vanish Mode` حالياً للعرض والإخفاء المحلي فقط (لا تحذف من الخادم ولا من جهاز الطرف الآخر):** تُرمَّز عبر `RebornWireCodec` كنص عربي مسبوق بوسم (`1️⃣ [مرة واحدة]` / `👻 [متلاشية]`) دون `expires_at` أو حذف سحابي؛ وتبقى محفوظة على خادم `Supabase` وتظهر كنص عادي مقروء لدى مستخدمي `Siraj v6.1.0` (بل وتبقى في قاعدة `Room` لدى مستخدم `Reborn` الآخر). لا تعتمد عليهما لإخفاء أسرار حساسة.
> 2. **الرسائل المجدولة والتذكيرات:** تعمل حالياً عبر حلقة مؤقّت داخل `SirajViewModel` (`delay(10_000L)`) **أثناء بقاء التطبيق مفتوحاً فقط**، ولا تُنفَّذ عند إغلاق التطبيق أو دخول النظام وضع `Doze` على أندرويد `12+` (مخطط لنقلها إلى `WorkManager`).
> 3. **حدود التشفير والوسائط والمكالمات (مشتركة مع `Siraj v6.1.0`):** يستخدم بدائيات `Google Tink 1.15.0` في مصافحة `X3DH` أحادية الطلقة مع اشتقاق `HKDF` متماثل لرسائل `1:1` عند جلب حزمة الطرف، **لكنه بلا `Double Ratchet` ولا يحذف مفاتيح `OPK` الخاصة بعد فك التشفير (`C-04` — ما يعني عدم تحقق `Forward Secrecy` أو `Post-Compromise Security`)**؛ كما يسقط صامتاً لنص خام عند فشل جلب المفاتيح، وتعديل الرسائل يُرسل نصاً خاماً، ولا يوجد `SQLCipher`؛ والوسائط (`siraj-media`) والمجموعات والقصص غير مشفّرة طرفياً؛ ومكالمات `WebRTC` **صوتية فقط** (لا `VideoTrack` ولا رنين والتطبيق مغلق ولا توقيع لبصمة `DTLS`). راجع [`SECURITY_PLAN.md`](SECURITY_PLAN.md).
> 4. **المهاجرات (`0010`, `0011`, `1001`):** مهاجر [`0010_siraj_reborn_messenger.sql`](supabase/migrations/0010_siraj_reborn_messenger.sql) اختياري **وغير مربوط بعد** في `SirajCloudClient` (الثيمات والألقاب وملاحظات الفقاعات محفوظة محلياً فقط حالياً). مهاجر التحصين المشترك [`0011_security_rls_hardening.sql`](supabase/migrations/0011_security_rls_hardening.sql) متطابق حرفياً مع `siraj`، بينما نُقل تقييد `reborn_bubble_notes` إلى مهاجر `siraj-reborn` الحصري [`1001_reborn_bubble_notes_rls.sql`](supabase/migrations/1001_reborn_bubble_notes_rls.sql) (النطاق `1000+`، يشترط وجود `0010`). راجع [`supabase/migrations/README.md`](supabase/migrations/README.md) ومصفوفة الاختبار [`docs/RLS_TEST_MATRIX_0011.md`](docs/RLS_TEST_MATRIX_0011.md).
> 5. **حماية السكرين شوت والـ `100` جملة ساخرة:** كشف لقطات الشاشة (`ScreenCaptureCallback`) يعمل على **`Android 14+` فقط** ويعرض **بطاقة محلية واحدة** عشوائية من أصل `100` جملة بعد أكثر من `3` محاولات — لا يرسل أي رسالة إلى الطرف الآخر عبر الشبكة.
> 6. **الموقع التعريفي (`website/index.html`):** المحاكي الموجود فيه **معاينة واجهة محلية ثابتة (`JS` محلي)** ولا يتصل بأي خادم.

---

## نظرة عامة على `Siraj Reborn v1.1.0` والتوافق الفعلي مع `Siraj v6.1.0`

**سراج ريبورن (`com.moryjin.sirajreborn`)** تطبيق أندرويد مستقل يُثبّت بجانب **`Siraj` (`com.app.sirajmessenger`)** ويتصل بنفس مخطط `Supabase` (المهاجرات `0001..0009` + `0011` الاختياري للتحصين، مع إمكانية تغيير عنوان الخادم من الإعدادات).

| الميزة | السلوك الفعلي المثبت في كود `v1.1.0` | السلوك عند مستخدم `Siraj v6.1.0` |
| :--- | :--- | :--- |
| **هيكل واجهة مسنجر (`v1.1.0`)** | قائمة جانبية (`Drawer`)، `4` تبويبات (`الدردشات`, `القصص`, `المكالمات`, `الأشخاص`)، فقاعات متدرّجة، شريط كتابة أحادي، وشاشة تفاصيل `ⓘ`. | خاص بواجهة `Reborn` ولا يغيّر المخطط المشترك. |
| **شريط النشطين والملاحظات الفقاعية (`24h`)** | محفوظة محلياً على الجهاز (`SirajStorage`)؛ جدول `reborn_bubble_notes` في `0010` اختياري وغير مربوط بالعميل حالياً. | لا تظهر الملاحظات المحلية لدى `Siraj v6.1.0`. |
| **8 ثيمات تدرّج وألقاب وتفاعل سريع** | محفوظة محلياً لكل محادثة؛ التفاعل الضخم يُرمّز عبر `RebornWireCodec` (`⚡ [تفاعل]`). | يظهر التفاعل كنص عربي مقروء؛ الثيمات والألقاب محلية. |
| **تأثيرات الرسائل (`Gift Wrap` / `Spoiler` / `Fire` / `Hearts` / `Confetti`)** | ترميز نصي عبر `RebornWireCodec` (لا يحتوي على حقل `version` بعد) يتحوّل إلى بطاقات في `Reborn`. | يظهر كنص عربي مسبوق بوسم مثل `🎁 [هدية] ...` (مقروء مباشرة). |
| **استطلاعات الرأي (`Polls`)** | بطاقة استطلاع وتصويت عبر `RebornWireCodec` (`📊 [استطلاع|...]`) — مع قيد معروف: فرز الأصوات الحالي يميز طرفين فقط (`__me__` مقابل `__peer__`) في المجموعات. | يظهر السؤال والخيارات والأصوات كرسائل نصية. |
| **`View-Once` و`Vanish Mode`** | **إخفاء/مسح محلي على جهاز المستخدم فقط** — لا تحذف الرسائل من `Supabase` ولا من جهاز الطرف الآخر. | تظهر كنص عادي دائم (`1️⃣ [مرة واحدة] ...` / `👻 [متلاشية] ...`). |
| **الرسائل المجدولة والتذكيرات** | حلقة `ViewModel` (`delay(10_000L)`) تعمل **أثناء فتح التطبيق فقط** (ليست `WorkManager` ولا `AlarmManager` بعد). | تُرسل كرسائل عادية عند تحقق وقتها أثناء فتح التطبيق. |
| **ملصقات (`24`) وردود سريعة (`/`) وموقع وبطاقة صديق وملخّص محلي** | الملصقات والموقع والبطاقة عبر `RebornWireCodec`؛ الملخّص والإحصائيات تعمل محلياً على الرسائل المخزّنة دون اتصال. | تظهر الملصقات والموقع والبطاقة كنص عربي مقروء. |
| **الفقاعات العائمة وسرعة الصوت (`1x/1.5x/2x`)** | `Android Bubbles API` (`RebornBubbleHelper`) على `Android 11+` وتسريع محلي لتشغيل الصوتيات. | خاص بتجربة جهاز مستخدم `Reborn`. |

</div>

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

<div align="center">

## معرض واجهات النبض الكهربائي (`v1.1.0`)

<img src="docs/images/siraj-reborn-screens-showcase.png" alt="Siraj Reborn v1.1.0 Four-Screen Showcase" width="100%" />

</div>

<p align="center"><img src="docs/images/divider-pulse.svg" alt="" width="100%" /></p>

<div dir="rtl" align="right">

## المعمارية المشتركة (`6` وحدات `Kotlin`)

</div>

```mermaid
flowchart LR
    S6["Siraj v6.1.0<br/>(com.app.sirajmessenger)"]
    SR["Siraj Reborn v1.1.0<br/>(com.moryjin.sirajreborn)<br/>Messenger UI + RebornWireCodec + Local Customizations"]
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

- **أحدث إصدار (`v1.1.0`)**: راجع [صفحة الإصدارات](https://github.com/Moryjin/siraj-reborn/releases/latest) لتحميل `siraj-reborn-v1.1.0-kotlin.apk` أو `siraj-reborn-v1.1.0-play.aab`.
- **خطة الأمان والمهاجرات:** [`SECURITY_PLAN.md`](SECURITY_PLAN.md) (حدود البروتوكول المعروفة `C-04`) · [`supabase/migrations/README.md`](supabase/migrations/README.md) (نطاقات الترقيم `0001..0999` المشتركة و`1000+` الحصرية لـ `Reborn` وكيفية تغليف `BEGIN/COMMIT` في `SQL Editor`) · [`0011_security_rls_hardening.sql`](supabase/migrations/0011_security_rls_hardening.sql) · [`1001_reborn_bubble_notes_rls.sql`](supabase/migrations/1001_reborn_bubble_notes_rls.sql) · [`docs/RLS_TEST_MATRIX_0011.md`](docs/RLS_TEST_MATRIX_0011.md) · [`scripts/apply_migrations.sh`](scripts/apply_migrations.sh).
- **الرخصة والخصوصية:** مفتوح المصدر بموجب [`MIT License`](LICENSE)، وخالٍ من الإعلانات ومكتبات التتبع و`Google Play Services` / `Firebase`.

</div>
