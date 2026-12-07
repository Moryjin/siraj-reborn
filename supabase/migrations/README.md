<div dir="rtl" align="right">

# دليل المهاجرات (`supabase/migrations/README.md`)

## 1. نظام ترقيم المهاجرات وعزل `Siraj Reborn`

تستخدم قاعدة البيانات المشتركة بين `Siraj` و`Siraj Reborn` ترقيماً رباعي الأرقام (`[0-9][0-9][0-9][0-9]_*.sql`) مرتباً تصاعدياً بـ `LC_ALL=C sort`:

| النطاق | المالك | الوصف والقاعدة |
| :--- | :--- | :--- |
| **`0001` – `0999`** | **مشترك (`siraj` + `siraj-reborn`)** | مخطط `Siraj` الأساسي ومهاجرات التحصين المشتركة. **مهاجر `0011_security_rls_hardening.sql` وملف التراجع الخاص به متطابقان حرفياً (بايت-لبايت) في المستودعين.** *(باستثناء `0010_siraj_reborn_messenger.sql` التاريخي الاختياري في `siraj-reborn` الذي يُترك دون تعديل التزاماً بقاعدة عدم تعديل المهاجرات القديمة).* |
| **`1000` – `9999`** | **حصري لـ `siraj-reborn`** | محجوز بالكامل للمهاجرات الإضافية الخاصة بجداول `Siraj Reborn` فقط (مثل `1001_reborn_bubble_notes_rls.sql` الذي يشترط وجود `0010_siraj_reborn_messenger.sql` ولا يوجد في مستودع `siraj`). |

- سكربت [`scripts/apply_migrations.sh`](../../scripts/apply_migrations.sh) يلتقط حصرياً النمط `[0-9][0-9][0-9][0-9]_*.sql` ويفرزه بـ `LC_ALL=C sort`، مما يضمن تشغيل `0001..0011` قبل `1001+` تلقائياً، واستبعاد أي ملفات مجمّعة (`APPLY_ALL_*.sql`) أو ملفات `rollback/`.
- جدول التتبع `public.siraj_schema_migrations` محمي بـ `Row Level Security (RLS)` مع سحب جميع الصلاحيات عن `public` و`anon` و`authenticated` لمنع ظهوره عبر `PostgREST`.

---

## 2. المعاملات (`BEGIN` / `COMMIT`) والتنفيذ اليدوي عبر `Supabase SQL Editor`

لا تحتوي ملفات المهاجرات (`0011` و`1001`) ولا ملفات الـ `rollback` على عبارات `BEGIN;` / `COMMIT;` بداخلها، وذلك حتى يتمكّن `scripts/apply_migrations.sh` من تنفيذ كل مهاجر وتسجيله في `siraj_schema_migrations` داخل **معاملة `psql -1` ذرّية واحدة**.

### أ) التشغيل عبر `scripts/apply_migrations.sh` (موصى به في البيئات التجريبية / `CI`)

</div>

```bash
# 1. معاينة الترتيب دون تنفيذ أي SQL
DRY_RUN=1 ./scripts/apply_migrations.sh

# 2. قاعدة بيانات سبق تطبيق 0001..0010 عليها يدوياً (تسجيل baseline ثم تطبيق 0011+ فقط)
DRY_RUN=1 BASELINE_UPTO=0010 ./scripts/apply_migrations.sh
BASELINE_UPTO=0010 DATABASE_URL="postgres://..." ./scripts/apply_migrations.sh

# 3. قاعدة بيانات جديدة من الصفر
DATABASE_URL="postgres://..." ./scripts/apply_migrations.sh
```

<div dir="rtl" align="right">

### ب) اللصق اليدوي في `Supabase SQL Editor`

عند لصق `0011_security_rls_hardening.sql` أو `1001_reborn_bubble_notes_rls.sql` أو أي ملف `rollback` يدوياً في `Supabase SQL Editor`، **غلّف محتوى الملف يدوياً داخل معاملة واحدة** كما يلي لضمان التراجع الكامل عند حدوث أي خطأ:

</div>

```sql
begin;

-- الصق هنا كامل محتوى 0011_security_rls_hardening.sql (أو ملف rollback)

commit;
```

<div dir="rtl" align="right">

> **قبل أي تطبيق:** راجع مصفوفة الاختبار اليدوي [`docs/RLS_TEST_MATRIX_0011.md`](../../docs/RLS_TEST_MATRIX_0011.md) وتحقّق من استعلامات `pg_policies` و`storage.buckets` على بيئة تجريبية أولاً.

</div>
