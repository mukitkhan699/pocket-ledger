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
  dispatch and `v*` tags. Runs tests, builds the release APK **unsigned**, verifies package
  `com.zunari.pocketledger` / version `1.0.0` (versionCode `1`), fails if the APK is
  unexpectedly signed, generates SHA-256 checksum and metadata, and uploads the unsigned
  APK as `pocket-ledger-release-unsigned`. Production signing happens locally with your
  private keystore — see [Local signing](documentation/releases/LOCAL_SIGNING.md).

### Trigger and download

```bash
gh workflow run android-ci.yml --ref main
gh run watch
gh run download --name pocket-ledger-debug-apk

gh workflow run android-release.yml --ref main
gh run list --workflow android-release.yml
gh run watch
gh run download --name pocket-ledger-release-unsigned
```

On GitHub: **Actions → Android CI / Android Release → Run workflow**, then download artifacts
from the completed run. The release artifact contains
`pocket-ledger-release-unsigned.apk`, its `.sha256` checksum, and a `.metadata.txt` summary.
It is always **UNSIGNED** and must be signed locally before installation or distribution.

## Local production signing

GitHub Actions never receives the production keystore, alias, or passwords. On Kali Linux:

1. Download `pocket-ledger-release-unsigned` from a successful Android Release run and
   verify `sha256sum -c pocket-ledger-release-unsigned.apk.sha256`.
2. Sign locally with your private keystore:
   ```bash
   scripts/sign_release_apk.sh \
     ~/Downloads/pocket-ledger-unsigned/pocket-ledger-release-unsigned.apk \
     ~/.pocket-ledger-keys/pocket-ledger-release.jks \
     pocket-ledger-release \
     ~/Downloads/pocket-ledger-signed
   ```
3. Verify the result with `scripts/verify_signed_release.sh` and the fingerprint printed by
   the signing step.

Passwords are prompted securely and never stored in the repository. Never commit keystores,
passwords, `local.properties`, or tokens; `.gitignore` excludes common keystore extensions.
See [documentation/releases/LOCAL_SIGNING.md](documentation/releases/LOCAL_SIGNING.md) for
keystore creation, backup, signing, verification, fingerprint checks, and installation
safety.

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
- **Release APK unexpectedly signed** — CI must upload only an unsigned APK. Check
  `app/build.gradle` has no release signing configuration; the workflow fails rather than
  publishing a signed CI artifact.
- **Local signing fails** — Verify the APK is the unsigned CI artifact, the keystore path and
  alias are correct, `apksigner` is installed in Android SDK build-tools (or `ANDROID_HOME` is
  set), and the keystore/key passwords match. The unsigned source is never modified.
- **Need failure logs** — Download `ci-failure-logs` or `release-failure-logs` from the failed
  workflow run.

## Documentation

- [Build instructions](docs/BUILD_INSTRUCTIONS.md)
- [Local production signing](documentation/releases/LOCAL_SIGNING.md)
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
