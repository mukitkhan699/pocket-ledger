# Pocket Ledger

[![Android CI](https://github.com/mukitkhan699/pocket-ledger/actions/workflows/android-ci.yml/badge.svg?branch=main)](https://github.com/mukitkhan699/pocket-ledger/actions/workflows/android-ci.yml)
[![Android Release](https://github.com/mukitkhan699/pocket-ledger/actions/workflows/android-release.yml/badge.svg)](https://github.com/mukitkhan699/pocket-ledger/actions/workflows/android-release.yml)

A native Android (Java + XML) personal finance app for students. It runs entirely offline:
all data is stored in a local SQLite database, which is the sole source of truth. There is no
login, no account, no cloud synchronization, and no Supabase dependency. Currency is BDT
(`৳`) only.

**Application ID:** `com.zunari.pocketledger`

## Highlights

- Fully offline/local-only: every write is local SQLite; the app works without internet or an account.
- Dashboard with balance, monthly income/expense, category breakdown, savings summary, and recent transactions.
- Transactions with search, type/category/date filters, and daily net headers.
- Loans borrowed/lent with repayment tracking and outstanding balances.
- Reports by day/week/month/year with bar chart and category breakdown.
- Categories (including optional food-spending tracking), themes, and backup/restore.
- JSON backup export and JSON restore, merging records by ID on this device only.

## Builds are GitHub Actions only

**Never run Android Gradle tasks locally.** All compilation, unit tests, database migration
tests, APK generation, signing and release validation run in GitHub Actions. Local work is
limited to source editing, static inspection and Git operations. The committed Gradle Wrapper
is retained only for the hosted runners.

Workflows:

- [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml) — push, pull request
  and manual dispatch. Validates the wrapper, sets up JDK 17 and Android SDK 34, resolves
  dependencies, runs the SQLite migration test and unit tests, builds the debug APK, and
  uploads the debug APK with test reports. It never produces a production release.
- [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml) — manual
  dispatch and `v*` tags. Runs tests, builds the release APK, verifies package
  `com.zunari.pocketledger` / version `1.0.0` (versionCode `1`), verifies signing state with
  `apksigner`, generates SHA-256 checksums, and uploads the APK, checksum and test reports.

### Trigger and download

```bash
gh workflow run android-ci.yml --ref main
gh run watch
gh run download --name pocket-ledger-debug-apk

gh workflow run android-release.yml --ref main
gh run list --workflow android-release.yml
gh run watch
gh run download --name pocket-ledger-release-signed
```

On GitHub: **Actions → Android CI / Android Release → Run workflow**, then download artifacts
from the completed run. If the release signing secrets are absent, the artifact is named
`pocket-ledger-release-UNSIGNED` and the run summary marks it **UNSIGNED**.

## Release signing secrets

Add these GitHub repository secrets under **Settings → Secrets and variables → Actions**:

| Secret | Description |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Base64-encoded release keystore (`.jks` or `.keystore`). |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password. |
| `ANDROID_KEY_ALIAS` | Signing key alias inside the keystore. |
| `ANDROID_KEY_PASSWORD` | Signing key password. |

Supabase is not used; no `SUPABASE_URL` or `SUPABASE_ANON_KEY` secrets exist.

Never commit keystores, passwords, `local.properties`, or tokens. The workflow decodes the
keystore into `$RUNNER_TEMP`, deletes it in an `always()` step, never prints secret values, and
verifies signed output with `apksigner`. An unsigned APK is never labeled as a signed release.

## Tests

Unit tests, SQLite v1→v3 migration tests and builds run automatically in GitHub Actions.
See the Actions run or download `unit-test-reports` / `release-test-reports`. There is no
local Gradle test command.

## Troubleshooting

- **Workflow fails at Android SDK setup** — The workflows locate `sdkmanager` under the
  runner's `ANDROID_HOME` and install `platforms;android-34` and `build-tools;34.0.0` directly.
  Check the step log for the resolved SDK path.
- **Gradle Wrapper validation failure** — Do not replace
  `gradle/wrapper/gradle-wrapper.jar`; restore the committed wrapper files.
- **Dependency resolution failures** — Check that `google()` and `mavenCentral()` are reachable
  from the runner, then re-run the workflow.
- **Signing fails with a keystore error** — Confirm all four signing secrets are present,
  `ANDROID_KEYSTORE_BASE64` encodes the complete keystore on one line, and the password/alias
  match. Invalid keystore secrets fail the workflow instead of producing a misleading artifact.
- **Unsigned release artifact** — One or more signing secrets is missing. Add all four secrets
  and re-run the release workflow; the run summary lists the missing names.
- **Need failure logs** — Download `ci-failure-logs` or `release-failure-logs` from the failed
  workflow run.

## Documentation

- [Build instructions](docs/BUILD_INSTRUCTIONS.md)
- [Database schema](docs/DATABASE_SCHEMA.md)
- [Backup and restore](docs/BACKUP_RESTORE.md)
- [Release audit](documentation/releases/v1.0.0-release-audit.md)

## Architecture and data migration

Pocket Ledger is now `com.zunari.pocketledger`, a local-only application. SQLite is the single
source of truth for transactions, categories, loans, repayments, and settings.

**Changing the application ID means data does not transfer automatically.** Existing
installations of the previous `com.pocketledger` app keep their private app data isolated;
Android does not share data between applications with different IDs, and this app never reads
or deletes the old application's data.

To move to the new app:

1. On the old `com.pocketledger` install, open **Settings → Backup & restore → Create JSON backup** and save the exported file somewhere safe (for example, copy it to another device or cloud storage yourself).
2. Install the new `com.zunari.pocketledger` app.
3. Open **Settings → Backup & restore → Restore from JSON** and select the exported file. Records are merged by ID; existing records with the same ID are updated.

This export/import step is user-controlled. The app does not offer automatic transfer, and no
data from the old app is deleted or overwritten during installation of the new one.

## Removed

Supabase SDK, Supabase client/config, Supabase URL and anon-key configuration, authentication
and session management, cloud sync workers/queues/conflict resolution, the Explore news feed,
network permissions (`INTERNET`, `ACCESS_NETWORK_STATE`), and all cloud-sync UI have been
removed. No remote backend was introduced.
