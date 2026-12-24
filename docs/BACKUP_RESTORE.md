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

Active rows (`deleted = 0`) are exported. A soft-deleted category is also included when an active
transaction still references it, so that transaction can be restored with its relationship intact.
The profile row is included for completeness; restore maps it to the local user ID. Backups created
by version 1 of the app may still contain `meal_settings` and `meal_entries`; those tables are
ignored by the current restore.

Restore semantics:

- The file must contain a `tables` object. A declared `format` must be version 1; legacy files
  without that field are still accepted. The exported `app` and `user_id` fields are informational;
  rows are remapped to the local user ID, so a backup can be restored into a new local install on
  the same device.
- Each backup covers the currently selected local profile. Switch profiles in Settings to back up
  their records separately.
- Rows are merged by primary key inside one database transaction; existing rows with the same ID
  are updated, missing rows are inserted. Rows not present in the backup are left untouched.
- All supported table arrays and row identifiers are validated before writing. Financial dates are
  validated as ISO dates/timestamps, and any malformed row or database constraint failure aborts
  the restore and rolls back all changes.
- Unknown legacy tables and columns are ignored for compatibility. Missing supported table arrays
  are rejected rather than treated as empty.
- JSON backups are limited to 10 MiB in UTF-8 bytes for both export and restore. Exports that exceed
  the import limit fail instead of producing an unusable backup.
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
- JSON is assembled in memory and is intended for personal finance data volumes within the 10 MiB
  limit.
