# Database Schema

## Local SQLite

Database: `pocket_ledger.db` (schema version 2). Money is stored as integer **minor units**
(poisha) in `*_minor` columns. Timestamps are UTC ISO-8601 strings with millisecond precision.
Soft deletes use `deleted = 0/1`.

| Table | Purpose | Key columns |
| --- | --- | --- |
| `profiles` | One row per local account | `id` (= user ID), `user_id` unique, `email`, `full_name` |
| `categories` | Income/expense categories | `id`, `user_id`, `name`, `type`, `icon`, `color`, `is_default`, `is_food` |
| `transactions` | Income/expense records | `type`, `category_id`, `amount_minor`, `occurred_at` |
| `loans` | Money borrowed or lent | `direction`, `person_name`, `principal_minor`, `loan_date` |
| `loan_repayments` | Repayments against a loan | `loan_id`, `amount_minor`, `repayment_date` |
| `user_settings` | Theme and preferences | `theme`, `auto_sync_enabled`, `last_sync_at` |
| `sync_metadata` | Pull cursor per table | `user_id`, `table_name`, `last_pulled_at` |
| `sync_queue` | Pending local changes | `table_name`, `record_id`, `attempts`, `last_error` |
| `sync_conflicts` | Conflict audit log | `table_name`, `record_id`, `local_payload`, `server_payload` |

Constraints and indexes:

- Foreign keys are enabled; `profiles` is the local account root and all user tables cascade from it.
- `transactions.category_id` is `ON DELETE SET NULL`.
- `loan_repayments.loan_id` is `ON DELETE CASCADE`.
- Unique active rows: category name per user.
- Query indexes cover user/date, user/type, category, loan, and repayment lookups.
- DAO upserts update the existing row and only insert when absent. This avoids SQLite
  `INSERT OR REPLACE` deleting and re-inserting rows, which would trigger cascades.

## Cloud PostgreSQL (Supabase)

The cloud schema mirrors the local tables with these differences:

- IDs are `uuid`; `user_id` references `auth.users(id)`.
- Money is `numeric(12,2)` (`amount`, `principal`).
- Booleans are real `boolean` columns (`deleted`, `is_default`, `is_food`, `auto_sync_enabled`).
- Dates are `date`; timestamps are `timestamptz`.
- `updated_at` is set by a server trigger, so the server clock wins during conflict detection.
- Partial unique indexes match the local active-row uniqueness rules.
- RLS restricts every row to `auth.uid() = user_id`.

The full DDL is in [`supabase/migrations/0001_init.sql`](../supabase/migrations/0001_init.sql).
[`supabase/migrations/0002_remove_meals.sql`](../supabase/migrations/0002_remove_meals.sql) removes
the retired Hostel Meals tables and columns from cloud projects created with version 1.

## Schema migrations

- **Version 1 → 2 (local):** `DatabaseHelper.onUpgrade` rebuilds `transactions` without
  `meal_entry_id` and `user_settings` without `notifications_enabled`, drops the
  `meal_settings` and `meal_entries` tables, and removes their stale sync queue/metadata rows.
  Existing transactions, categories, loans, repayments, profiles, and preferences are copied
  forward in place; no database is deleted or reset. Transactions created by the retired meal
  feature remain as ordinary transactions.
- **Cloud:** apply `0001_init.sql`, then `0002_remove_meals.sql` on new projects. Existing
  projects only need `0002_remove_meals.sql`.

## Money and dates

- `Money` parses and formats BDT, stores minor units, and uses `BigDecimal` with `HALF_UP`.
- `DateUtils` uses `Asia/Dhaka` for local day boundaries and `en-BD` for display.
- A transaction's `occurred_at` is an instant; reports group by its Dhaka local date.
- Loan dates are stored as `yyyy-MM-dd` local dates.

## Default seed data

Default income and expense categories are inserted per user with deterministic IDs;
fresh accounts receive a single `Food` expense category marked `is_food = 1`. Existing
categories (including any created by earlier versions) are preserved. The `is_food` flag on a
category opts it into the Reports "Food spending" total.
