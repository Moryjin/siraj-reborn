<div dir="rtl" align="right">

# مصفوفة الاختبار اليدوي لمهاجري `0011` و`1001` (`RLS_TEST_MATRIX_0011.md` — `Siraj Reborn`)

> **الغرض:** التحقق العملي على بيئة اختبار معزولة (**staging / local Supabase فقط — لا تُنفّذ على الإنتاج قبل المراجعة**) باستخدام حسابين تجريبيين أساسيين (`Account A` و`Account B`) وحساب ثالث خارجي/محظور (`Account C`) بأن كل ثغرة من ثغرات المرحلة 0 أُغلقت بالكامل دون كسر أي مسار استخدام طبيعي.
> **ملاحظة الفصل بين المهاجرين:** مهاجر [`0011_security_rls_hardening.sql`](../supabase/migrations/0011_security_rls_hardening.sql) متطابق حرفياً بين `siraj` و`siraj-reborn`، بينما نُقل تقييد `public.reborn_bubble_notes` إلى مهاجر `siraj-reborn` الحصري [`1001_reborn_bubble_notes_rls.sql`](../supabase/migrations/1001_reborn_bubble_notes_rls.sql) (النطاق `1000+`، يشترط وجود `0010_siraj_reborn_messenger.sql`).
> **ملاحظة المعاملات:** لا تحتوي ملفات المهاجرات أو الـ `rollback` على `BEGIN`/`COMMIT` بداخلها؛ شغّلها عبر [`scripts/apply_migrations.sh`](../scripts/apply_migrations.sh) (`psql -1`) أو غلّفها يدوياً بـ `BEGIN; ... COMMIT;` في `Supabase SQL Editor` (راجع [`supabase/migrations/README.md`](../supabase/migrations/README.md)).

---

## 0. فحص ما قبل التطبيق وما بعده (`pg_policies` + `storage.buckets` + الأعمدة)

</div>

```sql
-- 1) جميع السياسات الفعلية على الجداول المعنية (أي سياسة قديمة مفتوحة بجانب الجديدة = ثغرة مفتوحة)
select schemaname, tablename, policyname, cmd, qual, with_check
from pg_policies
where (schemaname = 'storage' and tablename = 'objects')
   or (schemaname = 'public' and tablename in (
       'conversation_members', 'messages', 'profiles',
       'social_posts', 'social_comments', 'social_stories',
       'e2ee_bundle_claim_rate_limits', 'reborn_bubble_notes'
   ))
order by 1, 2, 3;

-- 2) التأكد أن siraj-media خاص (public = false)
select id, name, public, file_size_limit
from storage.buckets
where id = 'siraj-media';

-- 3) جرد المسارات القديمة تمهيداً لخطة إزالة الفرع الانتقالي (c) في 0012+
select count(*) as legacy_non_uuid_objects
from storage.objects
where bucket_id = 'siraj-media'
  and not public.is_valid_uuid((storage.foldername(name))[2]);
```

<div dir="rtl" align="right">

---

## 1. تجهيز حسابات الاختبار وأوامر `PostgREST` المباشرة (`curl` بمفتاح `anon` + `JWT`)

| الحساب | الدور في الاختبار | الإعداد المسبق |
| :--- | :--- | :--- |
| **`Account A`** (`uid_a`, `@user_a`, `JWT_A`) | مالك المجموعة ومُرسِل المرفق وصاحب المنشور والملاحظة | ينشئ محادثة `1:1` مع `B` (`conv_ab`)، ومجموعة خاصة (`grp_ab`) بصفته `owner`، ويرفع مرفقاً `uid_a/conv_ab/sample.jpg` وملفاً قديماً `uid_a/legacy_photo.jpg`، وينشر منشوراً `FOLLOWERS` وملاحظة في `reborn_bubble_notes` (إن طُبّق `0010`). |
| **`Account B`** (`uid_b`, `@user_b`, `JWT_B`) | طرف مشارك وعضو عادي (`member`) ومتابع لـ `A` | عضو في `conv_ab` و`grp_ab` (`role = 'member'`)، ويتابع `@user_a` في `user_follows`. |
| **`Account C`** (`uid_c`, `@user_c`, `JWT_C`) | مستخدم غريب / غير عضو / محظور | مسجّل (`authenticated`)، ليس عضواً في `conv_ab` أو `grp_ab`، ولا يتابع `@user_a`، ثم يُحظر من `A` في `user_blocks`. |

</div>

```bash
# [N-03b] محاولة إدراج مباشر في conversation_members بواسطة Account C (يجب أن تفشل 403 / RLS violation)
curl -i -X POST "<SUPABASE_URL>/rest/v1/conversation_members" \
  -H "apikey: <ANON_KEY>" \
  -H "Authorization: Bearer <JWT_C>" \
  -H "Content-Type: application/json" \
  -d '{"conversation_id":"<conv_ab>","user_id":"<uid_c>","role":"owner"}'

# [N-11b] محاولة Account C أو Account B تعديل رسالة أرسلها Account A (يجب أن تفشل / 0 صفوف)
curl -i -X PATCH "<SUPABASE_URL>/rest/v1/messages?id=eq.<msg_by_A>" \
  -H "apikey: <ANON_KEY>" \
  -H "Authorization: Bearer <JWT_C>" \
  -H "Content-Type: application/json" \
  -H "Prefer: return=representation" \
  -d '{"body":"tampered_by_third_party"}'

# [N-12b] اختبار حدّ المعدل على claim_peer_e2ee_bundle (الطلبات 1..10 تنجح، والطلب 11 يرفض P0001)
for i in $(seq 1 11); do
  echo "=== Claim attempt $i ==="
  curl -s -w "\nHTTP %{http_code}\n" -X POST "<SUPABASE_URL>/rest/v1/rpc/claim_peer_e2ee_bundle" \
    -H "apikey: <ANON_KEY>" \
    -H "Authorization: Bearer <JWT_B>" \
    -H "Content-Type: application/json" \
    -d '{"p_peer_handle":"user_a"}'
done

# [N-12c] التأكد أن جدول العدادات e2ee_bundle_claim_rate_limits مغلق عن PostgREST (401/403 permission denied)
curl -i -X GET "<SUPABASE_URL>/rest/v1/e2ee_bundle_claim_rate_limits" \
  -H "apikey: <ANON_KEY>" \
  -H "Authorization: Bearer <JWT_B>"

# [P-09b] الانضمام إلى مجموعة برمز دعوة بحروف صغيرة (يجب أن يطابق GRP-ABC123 وينجح)
curl -i -X POST "<SUPABASE_URL>/rest/v1/rpc/join_group_by_invite" \
  -H "apikey: <ANON_KEY>" \
  -H "Authorization: Bearer <JWT_B>" \
  -H "Content-Type: application/json" \
  -d '{"p_invite_code":"grp-abc123"}'
```

<div dir="rtl" align="right">

---

## 2. الاختبارات السلبية (إثبات إغلاق الثغرات — يجب أن **تفشل / تُرجع 0 صفوف**)

| # | البند / المهاجر | المنفِّذ | العملية المختبرة (`SQL` / `REST`) | النتيجة المتوقعة |
| :-: | :---: | :---: | :--- | :--- |
| **N-01** | `C-01` (`0011`) | `Account C` | `GET /storage/v1/object/authenticated/siraj-media/<uid_a>/<conv_ab>/sample.jpg` | **`400`/`403`/`404` / `0` صفوف** (غير عضو في `conv_ab`). |
| **N-02** | `C-01` (`0011`) | `Account C` | محاولة رفع ملف داخل مجلد محادثة `conv_ab` بمسار `<uid_c>/<conv_ab>/fake.jpg` | **رفض RLS** (`new row violates row-level security policy`). |
| **N-02b** | `C-01` (`0011` — الفرع القديم) | `Account B` (أو `C`) | إرسال رسالة تحوي `media_url = '.../siraj-media/<uid_a>/legacy_photo.jpg'` (المرسل ليس `A`) ثم محاولة قراءة `<uid_a>/legacy_photo.jpg` | **`400`/`403`/`404` / `0` صفوف** لأن `m.sender_id::text <> (storage.foldername(name))[1]` — لم يعد الفرع الانتقالي قابلاً للاستغلال بالمنح الذاتي. |
| **N-03** | `C-02` (`0011`) | `Account B` | `PATCH /rest/v1/conversation_members` لتغيير `role` لنفسه إلى `owner` | **خطأ Trigger**: `Users cannot change their own conversation role`. |
| **N-03b** | `C-02` (`0011` — إدراج مباشر) | `Account C` | `POST /rest/v1/conversation_members` عبر `REST` بمفتاح `anon` + `JWT_C` | **رفض `403` / `RLS violation`** (لا توجد سياسة `INSERT`). |
| **N-04** | `C-02` (`0011`) | `Account B` | محاولة `B` (`member`) ترقية `C` أو تغيير دور `A` في `grp_ab` | **رفض RLS / Trigger**: `Only group owners or admins can modify member roles`. |
| **N-05** | `C-02` (`0011`) | `Account A` | `PATCH /rest/v1/profiles?id=eq.<uid_a>` بـ `{"verified":true}` | **خطأ Trigger**: `Users cannot modify their own verification badge`. |
| **N-06** | `C-02` (`0011`) | `Account A` | `PATCH /rest/v1/profiles?id=eq.<uid_a>` بـ `{"name_changed_at":null}` | **خطأ Trigger**: `Cannot clear or backdate name_changed_at`. |
| **N-07** | `C-06` (`0011`) | `Account B` | `POST /rest/v1/social_posts` بـ `author_id = uid_b` و`author_handle = '@user_a'` | **خطأ Trigger**: `Cannot spoof another user's author_handle`. |
| **N-08** | `C-06` (`0011`) | `Account B` | نفس محاولة الانتحال على `social_comments` و`social_stories` (بما في ذلك `author_id = null`) | **خطأ Trigger** (محمي بـ `is distinct from`). |
| **N-09** | `C-06` (`0011`) | `Account C` | `GET /rest/v1/social_comments?post_id=eq.<post_followers_by_A>` | **`0` صفوف**. |
| **N-10** | `H-08` (`0011`) | `Account A` | `PATCH /rest/v1/messages?id=eq.<expiring_msg_by_A>` بـ `{"expires_at":null}` أو تمديده | **خطأ Trigger**: `Cannot extend or remove expires_at on an expiring message`. |
| **N-11** | `H-08` (`0011`) | `Account A` | `PATCH /rest/v1/messages` لتعديل `created_at` أو `conversation_id` أو `client_msg_id` (أو تمرير `null`) | **خطأ Trigger**: `Immutable message metadata columns cannot be modified`. |
| **N-11b** | `H-08` (`0011` — طرف ثالث) | `Account C` و`Account B` | `PATCH /rest/v1/messages?id=eq.<msg_by_A>` عبر `REST` بمفتاح `anon` + `JWT_C`/`JWT_B` | **`0` صفوف** تحت `RLS` ومرفوض بحارس `guard_message_update()` (`Only the message sender can modify a message`). |
| **N-12** | `H-08` (`0011`) | `Account C` (محظور من `A`) | `POST /rest/v1/rpc/claim_peer_e2ee_bundle` بـ `{"p_peer_handle":"user_a"}` | **يرجع `null`** ولا يستهلك `OPK`. |
| **N-12b** | `H-08` (`0011` — حدّ المعدل) | `Account B` (غير محظور) | استدعاء `claim_peer_e2ee_bundle('user_a')` `11` مرة خلال `10` دقائق | المحاولات `1..10` تنجح؛ المحاولة `11` ترفع `Rate limit exceeded for E2EE prekey bundle claims` (`P0001`) دون استهلاك `OPK`. *(لا يمنع الهجمات متعددة الحسابات).* |
| **N-12c** | `H-08` (`0011` — جدول العداد) | `Account B` / `anon` | `GET /rest/v1/e2ee_bundle_claim_rate_limits` عبر `PostgREST` | **رفض `401`/`403` (`permission denied`)**. |
| **N-13** | `1001` (`reborn` فقط) | `Account C` (غريب أو محظور) | `GET /rest/v1/reborn_bubble_notes?user_id=eq.<uid_a>` (بعد تطبيق `0010` و`1001`) | **`0` صفوف** (لا يرى الغريب أو المحظور ملاحظات `A`). |
| **N-14** | `1001` (شرط `0010`) | مشغّل القاعدة | محاولة تطبيق `1001_reborn_bubble_notes_rls.sql` على قاعدة بدون `0010` | **فشل صريح آمن**: `Migration 1001 requires 0010_siraj_reborn_messenger.sql`. |

---

## 3. الاختبارات الإيجابية (إثبات عدم كسر الاستخدام الطبيعي — يجب أن **تنجح**)

| # | المسار الطبيعي | المنفِّذ | العملية المختبرة | النتيجة المتوقعة |
| :-: | :--- | :---: | :--- | :--- |
| **P-01** | تحميل مرفق محادثة مشتركة | `Account B` | قراءة وتوليد `signed URL` لمسار `<uid_a>/<conv_ab>/sample.jpg` | **نجاح (`200 OK`)**. |
| **P-02** | رفع وإعادة رفع (`x-upsert`) مرفق | `Account A` | رفع ملف جديد وإعادة رفعه بـ `x-upsert: true` داخل `<uid_a>/<conv_ab>/` | **نجاح (`200 OK`)**. |
| **P-03** | توافق المرفقات القديمة المشروعة (`Legacy`) | `Account A` و`B` | `Account A` يرسل رسالة في `conv_ab` تحوي `media_url` لمسار `<uid_a>/legacy_photo.jpg` (الرافع = المرسل)، ثم يقرؤها `A` و`B` | **نجاح** لـ `A` و`B`، و**فشل** (`0` صفوف) لـ `C`. |
| **P-04** | تفضيلات العضوية العادية | `Account B` | `PATCH /rest/v1/conversation_members` لتعديل `muted = true` أو `last_read_at` لصفه | **نجاح (`1` صف محدَّث)** دون تغيير `role`. |
| **P-05a** | تعديل نص رسالة المرسل | `Account A` | `PATCH /rest/v1/messages?id=eq.<msg_by_A>` لتعديل `body` و`edited_at` | **نجاح (`1` صف محدَّث)**. |
| **P-05b** | الحذف للجميع والحذف الكامل للرسالة | `Account A` | (1) `PATCH` بتعيين `deleted_for_everyone = true, body = ''`؛ (2) `DELETE /rest/v1/messages?id=eq.<msg_by_A_2>` | **نجاح** في الحالتين. |
| **P-05c** | التفاعلات وإيصالات القراءة من الطرف الآخر | `Account B` | (1) `POST`/`DELETE /rest/v1/message_reactions` على رسالة `A`؛ (2) `POST /rest/v1/rpc/mark_conversation_read` لـ `conv_ab` | **نجاح** (غير متأثر بحارس `guard_message_update()`). |
| **P-06** | نشر منشور/تعليق/قصة بهوية صحيحة | `Account B` | إدراج في `social_posts`, `social_comments`, `social_stories` بـ `author_id = uid_b` و`author_handle = '@user_b'` | **نجاح** مع ربط `author_name` بـ `profiles.display_name`. |
| **P-07** | قراءة تعليقات منشور `FOLLOWERS` | `Account B` (متابع لـ `A`) | `GET /rest/v1/social_comments?post_id=eq.<post_followers_by_A>` | **نجاح**. |
| **P-08** | حذف تعليق أو قصة خاصة | `Account A` | `DELETE /rest/v1/social_stories?id=eq.<story_by_A>` و`social_comments` | **نجاح (`1` صف محذوف)**. |
| **P-09a** | إنشاء مجموعة برمز دعوة تلقائي | `Account A` | `POST /rest/v1/rpc/create_siraj_group` بـ `{"p_title":"مجموعة اختبار"}` | **نجاح** وإرجاع `GRP-<16_HEX_CHARS>` (بـ `gen_random_uuid()`). |
| **P-09b** | رمز دعوة مخصّص بحروف صغيرة + انضمام بحروف صغيرة | `Account A` ثم `Account B` | (1) `create_siraj_group('مجموعة مخصّصة', '', false, 'grp-abc123')`؛ (2) `join_group_by_invite('grp-abc123')` | (1) يُرجع `GRP-ABC123`؛ (2) ينضم `B` بنجاح. |
| **P-10** | جلب حزمة `E2EE` لصديق غير محظور | `Account B` | `claim_peer_e2ee_bundle('user_a')` ضمن حد `10` محاولات/`10` دقائق | **نجاح** وإرجاع الحزمة + `OPK` دون أي تغيير بالبنية. |
| **P-11** | قراءة `reborn_bubble_notes` لصديق مشترك (`1001`) | `Account B` (عضو `conv_ab`) | `GET /rest/v1/reborn_bubble_notes?user_id=eq.<uid_a>` (بعد `0010` و`1001`) | **نجاح** (تظهر للمعارف غير المحظورين). |

---

## 4. اختبار التراجع (`Rollback Verification`)
1. نفّذ `supabase/migrations/rollback/1001_reborn_bubble_notes_rls.rollback.sql` (إن طُبّق `1001`) ثم `supabase/migrations/rollback/0011_security_rls_hardening.rollback.sql` داخل معاملات منفصلة (`psql -1` أو `BEGIN; ... COMMIT;` يدوياً).
2. تحقق من بقاء جميع الجداول والصفوف دون فقدان أي صف، ومن إمكانية إعادة تطبيق `0011` و`1001` بنجاح (`idempotent`).

</div>
