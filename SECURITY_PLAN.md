# Siraj Reborn — Security & Cryptography Plan (`SECURITY_PLAN.md`)

> **Core Rule:** Never invent custom encryption algorithms. Never expose private keys or secrets in logs, source code, or unencrypted backups. Never claim E2EE is complete until audited protocol libraries pass test vectors and security review.
> **Shared Protocol Baseline:** `Siraj Reborn v1.1.0` (`com.moryjin.sirajreborn`) carries a copied version of `Siraj v6.1.0`'s `:core:security`, `SirajCloudClient`, and `SirajCallEngine` modules and connects to the same Supabase schema (`0001..0009` + shared hardening migration `0011`, plus Reborn-only additive migrations `0010` and `1001`).

---

## 1. Threat Model

Siraj Reborn shares the same threat model as `Siraj v6.1.0`:
1. **Local Device Compromise / Shoulder Surfing:** Unauthorized access to vaulted conversations, screenshots, unencrypted local token theft, and brute-force PIN guessing.
2. **Untrusted Network / MITM:** Passive eavesdropping on Wi-Fi/cellular networks and rogue peers on local Wi-Fi LANs.
3. **Cloud Backend Compromise / Cross-Tenant Leakage:** Unauthorized SQL access to other users' conversations, privilege escalation via `SECURITY DEFINER` RPCs, and API abuse.
4. **Backup Leakage & Tampering:** Exposure of conversation history if a backup file is shared or stored in cloud drives.

---

<div dir="rtl" align="right">

## 2. حدود البروتوكول المعروفة (`Known Protocol Limitations — C-04`)

توثّق هذه الفقرة الحالة الفعلية المثبتة في الكود (`core/security/.../SirajE2eeProtocol.kt` و`app/.../SirajViewModel.kt`) لـ `Siraj Reborn v1.1.0` (المطابقة لبروتوكول `Siraj v6.1.0`) دون أي ادعاءات تتجاوز الواقع:

1. **مصافحة `X3DH` أحادية الطلقة بدون `Double Ratchet`:**
   - يشتق `SirajE2eeProtocol.encryptMessage` سراً مشتركاً عبر `X25519` ضد `signedPreKey` الثابت للطرف الآخر (مع `OPK` اختياري) دون أي خطوة `DH Ratchet` دورية بين الرسائل.
2. **اشتقاق متماثل فقط (`Symmetric HKDF Chain Step`):**
   - تعتمد خطوة السلسلة الحالية (`deriveRatchetMessageKey(rootKey, chainIndex)`) على اشتقاق `HKDF-SHA256` متماثل من نفس `rootKey` دون تجديد غير متماثل للمفاتيح (`Asymmetric DH Ratchet`).
3. **مفاتيح `OPK` الخاصة لا تُحذف بعد فك التشفير (`C-04`):**
   - لا يحذف الكود (`SirajE2eeProtocol.kt:202-206`) المفتاح الخاص للـ `One-Time PreKey` من `oneTimePreKeyPrivs[opkId]` بعد فك التشفير، كما أن `peerBundleCache[peerHandle]` يعيد استخدام نفس الحزمة المخزّنة مؤقتاً طوال الجلسة.
4. **الأثر المباشر على `Forward Secrecy` و`Post-Compromise Security`:**
   - **لا توجد سرية أمامية حقيقية (`Forward Secrecy`):** إذا اختُرِق جهاز المستقبِل لاحقاً وكُشِفت مفاتيحه (`signedPreKey` ومفاتيح `OPK` غير المحذوفة)، فيمكن فك تشفير الرسائل المشفّرة السابقة التي سُجّلت على الخادم أو عبر الشبكة.
   - **لا يوجد تعافٍ تلقائي بعد الاختراق (`Post-Compromise Security`):** غياب `Double Ratchet` يعني أن اختراق حالة الجلسة لا يتعافى ذاتياً في الرسائل اللاحقة.
5. **حدود أمنية أخرى مشتركة مع `Siraj v6.1.0`:**
   - **سقوط صامت لنص خام (`C-03`):** يتراجع `sendMessage` صامتاً إلى نص خام عند فشل جلب حزمة المفاتيح، و`editMessage` يرسل النص المعدَّل كنص خام.
   - **منع الإعادة في الذاكرة فقط:** `ReplayWindowTracker` محفوظ في `LinkedHashMap` بالذاكرة (`512` مدخلاً فقط) ويُمسح عند إعادة تشغيل التطبيق.
   - **الأسطح غير المشفّرة طرفياً:** المجموعات، بايتات المرفقات في `siraj-media`، القصص، المنشورات، التعليقات، وقاعدة `Room` المحلية (`SQLCipher` غير مضاف بعد).
   - **تشوير مكالمات `WebRTC` (`C-05`):** بصمات `DTLS` غير موقّعة حالياً وتُبث عبر `Realtime Broadcast` دون قنوات خاصة بـ `RLS`.
   - **حدّ معدل `claim_peer_e2ee_bundle` في مهاجر `0011`:** يحدّ من استنزاف `OPK` الصادر من حساب واحد لكل `(caller, peer)` (`10` طلبات / `10` دقائق)، **لكنه لا يمنع هجمات الاستنزاف الموزَّعة متعددة الحسابات (`Sybil attacks`)**.
   - **قفل الخزينة (`VaultPinLockout`):** يستخدم حالياً مدة قفل ثابتة `30` ثانية معتمدة على `System.currentTimeMillis()` (وليس مضاعفة أسّية بعد).
6. **حدود إضافية خاصة بـ `Siraj Reborn v1.1.0`:**
   - **`View-Once` و`Vanish Mode` (`C-07`):** حالياً للعرض والإخفاء المحلي فقط؛ لا تحذفان الرسالة من خادم `Supabase` ولا من جهاز مستخدم `Siraj v6.1.0` أو قاعدة `Room` لدى الطرف الآخر.
   - **`RebornWireCodec`:** يفتقر حالياً إلى حقل `version`، وفرز أصوات استطلاعات المجموعات يميز دلوين فقط (`__me__` مقابل `__peer__`).
   - **مهاجر `0010` و`1001`:** `0010_siraj_reborn_messenger.sql` اختياري وغير مربوط بعد بـ `SirajCloudClient`، ويُحصَّن جدول `reborn_bubble_notes` عبر مهاجر `siraj-reborn` الحصري [`1001_reborn_bubble_notes_rls.sql`](supabase/migrations/1001_reborn_bubble_notes_rls.sql) (النطاق `1000+`).

</div>

---

## 3. Target Hardening Roadmap (Aligned with `Siraj`)

1. Replace the current one-shot X3DH + symmetric HKDF step with an independently audited **X3DH + Double Ratchet** implementation (or MLS for groups), deleting consumed OPKs immediately and persisting replay protection in `Room`.
2. Enforce fail-closed behavior on `E2EE` chats (remove silent plaintext fallback and plaintext `editMessage`).
3. Encrypt attachment bytes client-side (`AES-256-GCM`) before uploading to `siraj-media`.
4. Authenticate WebRTC `DTLS` signaling fingerprints and move signaling to RLS-gated Realtime Private Channels.
5. Migrate local `Room` storage to `SQLCipher` wrapped by Android Keystore without plaintext fallback.
