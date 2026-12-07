<div dir="rtl" align="right">

# مصفوفة الاختبار اليدوي لمهاجر `0011_security_rls_hardening.sql` (`RLS_TEST_MATRIX_0011.md`)

> **الغرض:** التحقق العملي على بيئة اختبار معزولة (**staging / local Supabase فقط — لا تُنفّذ على الإنتاج قبل المراجعة**) باستخدام حسابين تجريبيين أساسيين (`Account A` و`Account B`) وحساب ثالث خارجي/محظور (`Account C`) بأن كل ثغرة من ثغرات المرحلة 0 أُغلقت بالكامل دون كسر أي مسار استخدام طبيعي.

---

## 1. تجهيز حسابات الاختبار (على بيئة تجريبية معزولة فقط)

| الحساب | الدور في الاختبار | الإعداد المسبق |
| :--- | :--- | :--- |
| **`Account A`** (`uid_a`, `@user_a`) | مالك المجموعة ومُرسِل المرفق وصاحب المنشور | ينشئ محادثة `1:1` مع `B` (`conv_ab`)، ومجموعة خاصة (`grp_ab`) بصفته `owner`، ويرفع مرفقاً إلى `siraj-media` بالمسار `uid_a/conv_ab/sample.jpg`، وينشر منشوراً `FOLLOWERS` + منشوراً `PUBLIC`. |
| **`Account B`** (`uid_b`, `@user_b`) | طرف مشارك وعضو عادي (`member`) ومتابع لـ `A` | عضو في `conv_ab` و`grp_ab` (`role = 'member'`)، ويتابع `@user_a` في `user_follows`. |
| **`Account C`** (`uid_c`, `@user_c`) | مستخدم غريب / غير عضو / محظور | مسجّل (`authenticated`)، ليس عضواً في `conv_ab` أو `grp_ab`، ولا يتابع `@user_a`، ثم يُحظر من `A` في `user_blocks` لاختبار حالات الحظر. |

> **طريقة المحاكاة السريعة في `psql` (داخل معاملة `BEGIN; ... ROLLBACK;` دون تعديل دائم):**
> ```sql
> begin;
> set local role authenticated;
> select set_config('request.jwt.claims', '{"sub":"<UUID_HERE>","role":"authenticated"}', true);
> -- نفّذ استعلام الاختبار هنا
> rollback;
> ```

---

## 2. الاختبارات السلبية (إثبات إغلاق الثغرات — يجب أن **تفشل / تُرجع 0 صفوف**)

| # | البند المغلق | المنفِّذ | العملية المختبرة (`SQL` / `REST`) | النتيجة المتوقعة بعد `0011` |
| :-: | :---: | :---: | :--- | :--- |
| **N-01** | `C-01` | `Account C` | `SELECT name FROM storage.objects WHERE bucket_id = 'siraj-media' AND name = '<uid_a>/<conv_ab>/sample.jpg';` أو `GET /storage/v1/object/authenticated/siraj-media/...` | **`0` صفوف / `403/404`** (مرفوض تماماً؛ غير عضو). |
| **N-02** | `C-01` | `Account C` | محاولة رفع ملف داخل مجلد محادثة `conv_ab` عبر `INSERT INTO storage.objects (bucket_id, name)` بمسار `<uid_c>/<conv_ab>/fake.jpg` | **رفض RLS** (`new row violates row-level security policy`). |
| **N-03** | `C-02` | `Account B` | `UPDATE public.conversation_members SET role = 'owner' WHERE conversation_id = '<grp_ab>' AND user_id = '<uid_b>';` | **خطأ Trigger**: `Users cannot change their own conversation role`. |
| **N-04** | `C-02` | `Account B` | محاولة `B` (`member`) ترقية `C` أو تغيير دور `A` في `grp_ab` | **رفض RLS / Trigger**: `Only group owners or admins can modify member roles`. |
| **N-05** | `C-02` | `Account A` | `UPDATE public.profiles SET verified = true WHERE id = '<uid_a>';` | **خطأ Trigger**: `Users cannot modify their own verification badge`. |
| **N-06** | `C-02` | `Account A` | `UPDATE public.profiles SET name_changed_at = NULL WHERE id = '<uid_a>';` (بعد وجود قيمة سابقة) | **خطأ Trigger**: `Cannot clear or backdate name_changed_at`. |
| **N-07** | `C-06` | `Account B` | `INSERT INTO public.social_posts (author_id, author_name, author_handle, body) VALUES ('<uid_b>', 'A', '@user_a', 'منشور منتحل');` | **خطأ Trigger**: `Cannot spoof another user's author_handle`. |
| **N-08** | `C-06` | `Account B` | نفس محاولة الانتحال على `social_comments` و`social_stories` بمعرّف `@user_a` | **خطأ Trigger**: `Cannot spoof another user's author_handle`. |
| **N-09** | `C-06` | `Account C` | `SELECT * FROM public.social_comments WHERE post_id = '<post_followers_by_A>';` | **`0` صفوف** (تعليقات منشور المتابعين فقط محجوبة عن غير المتابع). |
| **N-10** | `H-08` | `Account A` | `UPDATE public.messages SET expires_at = NULL WHERE id = '<expiring_msg_by_A>';` أو تمديد `expires_at` لسنة قادمة | **خطأ Trigger**: `Cannot extend or remove expires_at on an expiring message`. |
| **N-11** | `H-08` | `Account A` | `UPDATE public.messages SET created_at = now() - interval '1 year', conversation_id = '<grp_ab>' WHERE id = '<msg_in_conv_ab>';` | **خطأ Trigger**: `Immutable message metadata columns cannot be modified`. |
| **N-12** | `H-08` | `Account C` (محظور من `A`) | `SELECT public.claim_peer_e2ee_bundle('user_a');` | **يرجع `NULL`** ولا يستهلك أي `One-Time PreKey` من `user_e2ee_prekeys`. |
| **N-13** | `0010` *(إن وُجد)* | `Account C` (غريب أو محظور) | `SELECT * FROM public.reborn_bubble_notes WHERE user_id = '<uid_a>';` | **`0` صفوف** (لا يرى الغريب أو المحظور ملاحظات `A`). |

---

## 3. الاختبارات الإيجابية (إثبات عدم كسر الاستخدام الطبيعي — يجب أن **تنجح**)

| # | المسار الطبيعي | المنفِّذ | العملية المختبرة | النتيجة المتوقعة بعد `0011` |
| :-: | :--- | :---: | :--- | :--- |
| **P-01** | تحميل مرفق محادثة مشتركة | `Account B` | قراءة وتوليد `signed URL` لمسار `<uid_a>/<conv_ab>/sample.jpg` | **نجاح (`1` صف / `200 OK`)** لأن `B` عضو في `conv_ab`. |
| **P-02** | رفع وإعادة رفع (`x-upsert`) مرفق | `Account A` | رفع ملف جديد وإعادة رفعه بـ `x-upsert: true` داخل `<uid_a>/<conv_ab>/` | **نجاح (`200 OK`)**. |
| **P-03** | توافق المرفقات القديمة (`Legacy`) | `Account A` و`B` | قراءة ملف قديم بمسار `<uid_a>/legacy_photo.jpg` (بدون `conv_uuid`) مشار إليه في `messages.media_url` داخل `conv_ab` | **نجاح** لـ `A` (المالك) ولـ `B` (عضو `conv_ab`)، و**فشل** (`0` صفوف) لـ `C`. |
| **P-04** | تفضيلات العضوية العادية | `Account B` | `UPDATE public.conversation_members SET muted = true, last_read_at = now() WHERE conversation_id = '<conv_ab>' AND user_id = '<uid_b>';` | **نجاح (`1` صف محدَّث)** دون تغيير `role`. |
| **P-05** | تعديل نص رسالة عادية | `Account A` | `UPDATE public.messages SET body = 'نص معدّل', edited_at = now() WHERE id = '<msg_by_A>';` | **نجاح (`1` صف محدَّث)**. |
| **P-06** | نشر منشور/تعليق/قصة باسمه الحقيقي | `Account B` | إدراج في `social_posts`, `social_comments`, `social_stories` بـ `author_id = uid_b` و`author_handle = '@user_b'` | **نجاح** مع ربط `author_name` تلقائياً بـ `profiles.display_name`. |
| **P-07** | قراءة تعليقات منشور `FOLLOWERS` | `Account B` (متابع لـ `A`) | `SELECT * FROM public.social_comments WHERE post_id = '<post_followers_by_A>';` | **نجاح** (تظهر التعليقات للمتابع والكاتب). |
| **P-08** | حذف تعليق أو قصة خاصة | `Account A` | `DELETE FROM public.social_stories WHERE id = '<story_by_A>';` | **نجاح (`1` صف محذوف)**. |
| **P-09** | إنشاء مجموعة جديدة بكود دعوة قوي | `Account A` | `SELECT public.create_siraj_group('مجموعة اختبار');` | **نجاح** وإرجاع كود `GRP-<16_HEX_CHARS>` (`64-bit`). |
| **P-10** | جلب حزمة `E2EE` لصديق غير محظور | `Account B` | `SELECT public.claim_peer_e2ee_bundle('user_a');` | **نجاح** وإرجاع الحزمة + `OPK`. |
| **P-11** | قراءة `reborn_bubble_notes` لصديق مشترك | `Account B` (عضو `conv_ab` مع `A`) | `SELECT * FROM public.reborn_bubble_notes WHERE user_id = '<uid_a>';` | **نجاح** (تظهر الملاحظات النشطة للمعارف غير المحظورين). |

---

## 4. اختبار التراجع (`Rollback Verification`)
1. طبّق `supabase/migrations/rollback/0011_security_rls_hardening.rollback.sql` على نفس قاعدة الاختبار.
2. تحقق من بقاء جميع الجداول والصفوف (`profiles`, `conversations`, `messages`, `social_posts`, `reborn_bubble_notes`) دون فقدان أي صف، ومن عدم وجود أخطاء في `psql -v ON_ERROR_STOP=1`.
3. أعد تطبيق `0011_security_rls_hardening.sql` للتأكد من كونه `idempotent` بالكامل.

</div>
