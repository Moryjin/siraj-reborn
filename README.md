<div align="center">

<img src="website/assets/icon.png" alt="Siraj Reborn v2.0.0 Icon" width="112" height="112" />

<h1>Siraj Reborn — سراج ريبورن (<code>v2.0.0</code>)</h1>

<p><strong>إصدار «النبض الحي v2.0» · خلفيات Mesh Gradient متنفسة 60fps · جزيئات تأثيرات الهدايا والقلوب والاحتفال والنار · سحب للرد نابضي وانفجار قلب بالضغط المزدوج · شعلة استمرارية المحادثة · رسائل مخفية <code>||Spoiler||</code> · نافذة فيديو <code>PiP</code> مغناطيسية ورادار <code>LAN</code> · متطابق <code>38/38</code> مع <a href="https://github.com/Moryjin/siraj">Siraj v7.0.0</a></strong></p>

<p>
  <a href="https://github.com/Moryjin/siraj-reborn/releases/latest"><img src="https://img.shields.io/badge/Download_APK-v2.0.0-0084FF?style=for-the-badge&logo=android&logoColor=white" alt="Download APK v2.0.0" /></a>
  <a href="https://moryjin.github.io/siraj-reborn/"><img src="https://img.shields.io/badge/Website-Live_Preview-7C3AED?style=for-the-badge&logo=githubpages&logoColor=white" alt="Static UI Preview" /></a>
  <a href="https://github.com/Moryjin/siraj-reborn/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/Moryjin/siraj-reborn/ci.yml?branch=main&style=for-the-badge&label=Kotlin%20CI&color=22C55E" alt="CI Status" /></a>
  <img src="https://img.shields.io/badge/Kotlin-2.1.20-7C3AED?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Siraj_Parity-38%2F38_Synced-22C55E?style=for-the-badge" alt="Shared Parity 38/38" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-0F172A?style=for-the-badge" alt="MIT License" /></a>
</p>

<p>
  <a href="https://github.com/Moryjin/siraj-reborn/releases/latest"><strong>تحميل الإصدار v2.0.0 (APK / AAB)</strong></a> ·
  <a href="https://moryjin.github.io/siraj-reborn/"><strong>الموقع التعريفي</strong></a> ·
  <a href="README_EN.md"><strong>English README</strong></a> ·
  <a href="https://github.com/Moryjin/siraj"><strong>المشروع الشقيق Siraj</strong></a>
</p>

<br />

<img src="docs/images/siraj-reborn-hero-banner.png" alt="Siraj Reborn v1.2.0 Electric Pulse Messenger Hero Banner" width="100%" />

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

## الجديد في `Siraj Reborn v2.0.0` (إصدار النبض الحي)

- **خلفيات ثيمات `Mesh Gradient` متنفسة (`60fps`)**: تدرّج حي يتنفس خلف المحادثة بألوان كل ثيم من ثيمات `Reborn` الثمانية.
- **محرّك جزيئات تأثيرات الرسائل (`60fps`)**: فتح الهدايا المغلّفة بالاهتزاز اللمسي، قلوب واحتفالات وجمر نار متصاعدة، وغبار نجوم للرسائل المخفية (`SpoilerParticleVeil` + `||spoiler||`).
- **سحب للرد نابضي + انفجار ❤️ بالضغط المزدوج**: حركة سحب بفيزياء نابضية مع عتبة لمسية، وتفاعل قلب نابض وسط الفقاعة عند النقر المزدوج.
- **شعلة استمرارية المحادثة (`🔥 Streak`)**: شارة تلقائية تظهر في رأس المحادثة عند التواصل لأيام متتالية.
- **مزايا `Siraj v7.0.0` مدمجة بالكامل**: نافذة مكالمات فيديو `PiP` مغناطيسية قابلة للسحب، هالة صوت للمكالمات، ورادار السونار الحي لغرف `LAN` مع بقاء التطابق الأمني `38/38 SHA-256` سليماً 100%.

---

## نظرة عامة على `Siraj Reborn v2.0.0` والتوافق الفعلي مع `Siraj v7.0.0`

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
