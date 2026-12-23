# Backup and Restore

Backup is available from **Settings → Backup & restore**. Files are written through Android's
Storage Access Framework, so no storage permission is required.

## JSON backup (full restore)

`BackupManager.exportJson` writes a UTF-8 JSON document:

```json
{
  "app": "Pocket Ledger",
  "format": 1,
  "exported_at": "2026-11-04T02:00:00.000Z",
  "user_id": "…",
  "tables": {
    "profiles": [ … ],
    "categories": [ … ],
    "transactions": [ … ],
    "loans": [ … ],
    "loan_repayments": [ … ],
    "user_settings": [ … ]
  }
}
```

Only active rows (`deleted = 0`) are exported. The profile row is also included for completeness;
restore maps it to the local user ID. Backups created by version 1 of the app may still
contain `meal_settings` and `meal_entries`; those tables are ignored by the current restore.

Restore semantics:

- The file must contain a `tables` object. The exported `app`, `format`, and `user_id` fields are
  informational; rows are remapped to the local user ID, so a backup can be restored into a new
  local install on the same device.
- Rows are merged by primary key inside one database transaction; existing rows with the same ID
  are updated, missing rows are inserted. Rows not present in the backup are left untouched.
- Rows that violate a database constraint (for example a missing referenced row) are skipped.
- Restore is purely local: nothing is uploaded, and no cloud sync is triggered.
- Backup/restore does not delete local rows that are absent from the backup.

## CSV export (transactions only)

`BackupManager.exportTransactionsCsv` writes a spreadsheet-friendly file with columns:

`id, occurred_at, date_local, type, category, description, notes, amount_bdt`

Amounts are plain decimal BDT values. CSV export is read-only and cannot be imported by the app.
Fields containing commas, quotes, or newlines are quoted and escaped.

## Limitations

- Backup/restore includes `profiles`, `categories`, `transactions`, `loans`,
  `loan_repayments`, and `user_settings`. There are no `sync_queue`, `sync_metadata`, or
  `sync_conflicts` tables in the current schema.
- Deleted (tombstoned) rows are not exported.
- Restore does not delete rows that exist locally but are absent from the backup.
- A backup created by version 1 may contain retired meal tables and columns; unknown tables and
  columns are ignored while supported rows are restored.
- Large databases are processed in memory; this is intended for personal finance data volumes.
