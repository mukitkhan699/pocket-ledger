# Database Schema

## Local SQLite

Database: `pocket_ledger.db` (schema version 3). Pocket Ledger is local-only: SQLite is the
sole source of truth and there is no cloud schema. Money is stored as integer **minor units**
(poisha) in `*_minor` columns. Timestamps are UTC ISO-8601 strings with millisecond precision.
Soft deletes use `deleted = 0/1`.

| Table | Purpose | Key columns |
| --- | --- | --- |
| `profiles` | One local device profile | `id` (= user ID), `user_id` unique, `email`, `full_name` |
| `categories` | Income/expense categories | `id`, `user_id`, `name`, `type`, `icon`, `color`, `is_default`, `is_food` |
| `transactions` | Income/expense records | `type`, `category_id`, `amount_minor`, `occurred_at` |
| `loans` | Money borrowed or lent | `direction`, `person_name`, `principal_minor`, `loan_date` |
| `loan_repayments` | Repayments against a loan | `loan_id`, `amount_minor`, `repayment_date` |
| `user_settings` | Local preferences | `theme` |

There are no `sync_metadata`, `sync_queue`, or `sync_conflicts` tables, and `user_settings`
stores only the local theme setting.

Constraints and indexes:

- Foreign keys are enabled; `profiles` is the local account root and all user tables cascade from it.
- `transactions.category_id` is `ON DELETE SET NULL`.
- `loan_repayments.loan_id` is `ON DELETE CASCADE`.
- Unique active rows: category name per user.
- Query indexes cover user/date, user/type, category, loan, and repayment lookups.
- DAO upserts update the existing row and only insert when absent. This avoids SQLite
  `INSERT OR REPLACE` deleting and re-inserting rows, which would trigger cascades.

## Schema migrations

- **Version 1 → 2 (local):** `DatabaseHelper.migrateToVersion2` rebuilds `transactions`
  without `meal_entry_id` and `user_settings` without `notifications_enabled`, drops the
  `meal_settings` and `meal_entries` tables, and removes their stale sync queue/metadata rows.
  Existing transactions, categories, loans, repayments, profiles, and preferences are copied
  forward in place; no database is deleted or reset. Transactions created by the retired meal
  feature remain as ordinary transactions.
- **Version 2 → 3 (local-only):** `DatabaseHelper.migrateToVersion3` rebuilds `user_settings`
  without `auto_sync_enabled` and `last_sync_at`, then drops `sync_metadata`, `sync_queue`,
  and `sync_conflicts`. All financial tables and their rows are preserved; no data is deleted
  or reset. After the migration the app operates entirely offline.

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
