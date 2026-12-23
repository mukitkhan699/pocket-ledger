-- Pocket Ledger migration 0002: remove the Hostel Meals feature.
-- Apply after 0001_init.sql. Existing transactions, categories, loans,
-- repayments, profiles, and user settings are preserved.

begin;

drop index if exists public.ux_transactions_meal;
alter table public.transactions drop column if exists meal_entry_id;

alter table public.user_settings drop column if exists notifications_enabled;

drop table if exists public.meal_entries;
drop table if exists public.meal_settings;

commit;
