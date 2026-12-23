# Pocket Ledger

[![Android CI](https://github.com/mukitkhan699/pocket-ledger/actions/workflows/android-ci.yml/badge.svg?branch=main)](https://github.com/mukitkhan699/pocket-ledger/actions/workflows/android-ci.yml)
[![Android Release](https://github.com/mukitkhan699/pocket-ledger/actions/workflows/android-release.yml/badge.svg)](https://github.com/mukitkhan699/pocket-ledger/actions/workflows/android-release.yml)

A native Android (Java + XML) personal finance app for students, with offline-first SQLite
storage, optional Supabase auth/cloud sync, hostel meal tracking, loans, reports, and
JSON/CSV backup. Currency is BDT (`৳`) only.

## Highlights

- Offline-first: every write is local and queued for sync; the app works without an account.
- Dashboard with balance, monthly income/expense, meal totals, and recent transactions.
- Transactions with search, type/category/date filters, and daily net headers.
- Hostel meals: morning/lunch/dinner, planned/consumed/skipped states, automatic daily generation,
  and automatic linked expense transactions for consumed meals.
- Loans borrowed/lent with repayment tracking and outstanding balances.
- Reports by day/week/month/year with bar chart and category breakdown.
- Categories, themes, notifications, auto-sync, conflict log, and backup/restore.
- Supabase sync with deterministic IDs, tombstones, conflict detection, and WorkManager retries.

## Quick start

1. Install prerequisites from [docs/BUILD_INSTRUCTIONS.md](docs/BUILD_INSTRUCTIONS.md).
2. Build: `./gradlew assembleDebug` (or use the Gradle command in the build doc).
3. Install `app/build/outputs/apk/debug/app-debug.apk`.
4. The app starts in local-only mode. To enable cloud sync, follow
   [docs/SUPABASE_SETUP.md](docs/SUPABASE_SETUP.md).

## GitHub Actions builds

The project builds with the committed Gradle Wrapper (Gradle 8.7 for Android Gradle Plugin
8.5.2, JDK 17, Android SDK 34). A local or system Gradle installation is not required. All
CI builds run on GitHub-hosted `ubuntu-latest` runners.

### Continuous integration

Workflow: [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml)

It runs on every `push` and `pull_request`, and can be started manually from
**Actions → Android CI → Run workflow** (`workflow_dispatch`). It:

1. Sets up JDK 17 and the Android SDK (platform 34, build-tools 34.0.0).
2. Enables Gradle dependency caching with `gradle/actions/setup-gradle`.
3. Validates the Gradle Wrapper JAR and makes `./gradlew` executable.
4. Validates dependency resolution for the debug and release runtime classpaths.
5. Runs `./gradlew testDebugUnitTest`.
6. Builds `./gradlew assembleDebug`.
7. Uploads the APK and test reports as workflow artifacts, and preserves Gradle logs and
   build reports when a build fails.

The optional `SUPABASE_URL` and `SUPABASE_ANON_KEY` repository secrets are passed to the
build when present. Without them the app builds in local-only mode.

### Downloading APK artifacts

1. Open the repository on GitHub and go to **Actions**.
2. Select a successful **Android CI** run.
3. Scroll to **Artifacts** and download:
   - `pocket-ledger-debug-apk` — debug APK (`app-debug.apk`).
   - `unit-test-reports` — unit test HTML/XML reports.
   - `ci-failure-logs` — Gradle and build logs, uploaded when a job fails.

With the GitHub CLI you can download artifacts without opening the browser:

```bash
gh run download --name pocket-ledger-debug-apk
```

Extract the downloaded ZIP and install the APK with `adb install -r app-debug.apk`.

### Release builds

Workflow: [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml)

The release workflow runs on:

- Manual dispatch: **Actions → Android Release → Run workflow** (`workflow_dispatch`).
- Version tags matching `v*`, for example:

```bash
git tag v1.0.0
git push origin v1.0.0
```

It builds the release APK with `./gradlew assembleRelease` and uploads it as an artifact.

#### Required signing secrets

Release signing is optional. To produce a **signed** release APK, add all four of these
GitHub repository secrets under **Settings → Secrets and variables → Actions → New repository
secret**:

| Secret | Description |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Base64-encoded release keystore (`.jks` or `.keystore`). Generate it with `base64 -w0 release-keystore.jks` on Linux (macOS: `base64 -i release-keystore.jks`). |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password. |
| `ANDROID_KEY_ALIAS` | Signing key alias inside the keystore. |
| `ANDROID_KEY_PASSWORD` | Signing key password. |

Optional app configuration secrets:

| Secret | Description |
| --- | --- |
| `SUPABASE_URL` | Supabase project URL. If omitted, builds run in local-only mode. |
| `SUPABASE_ANON_KEY` | Supabase anon/publishable key. |

Never commit keystores, passwords, or signing credentials. The repository `.gitignore`
excludes `*.jks`, `*.keystore`, `.env`, and `local.properties`; the workflow decodes the
keystore into the temporary runner directory and removes it after the job.

When all signing secrets are present, the workflow signs the APK, verifies the signature
with `apksigner`, and uploads the artifact as `pocket-ledger-release-signed`.

When any signing secret is missing, the workflow emits a warning, writes a clear notice
to the job summary that **a signed release cannot be generated**, and uploads the result as
`pocket-ledger-release-UNSIGNED`. An unsigned APK is never labeled or published as a signed
release.

## Tests

```bash
./gradlew testDebugUnitTest
```

Unit tests cover money parsing/formatting, Dhaka date boundaries, and deterministic ID generation.

## Troubleshooting

- **`Permission denied: ./gradlew`** — Run `chmod +x ./gradlew` locally or on the runner.
  The workflows also run this step explicitly.
- **Gradle Wrapper validation failure** — Do not replace `gradle/wrapper/gradle-wrapper.jar`
  with a hand-made JAR. Regenerate wrapper files with `gradle wrapper --gradle-version 8.7`
  from a trusted Gradle installation, or restore the committed wrapper files.
- **Android SDK/platform errors** — The workflows install `platforms;android-34` and
  `build-tools;34.0.0` explicitly. Local builds need the same SDK plus `sdk.dir` in
  `local.properties`.
- **`aapt2` errors on ARM64 hosts** — Use an `aarch64` `aapt2` and pass
  `-Pandroid.aapt2FromMavenOverride=/path/to/aapt2`, as documented in
  [docs/BUILD_INSTRUCTIONS.md](docs/BUILD_INSTRUCTIONS.md). GitHub-hosted x86_64 runners do
  not need this override.
- **Dependency resolution failures** — Check that `google()` and `mavenCentral()` are
  reachable, then re-run the workflow. Dependency validation runs before the build so
  failures are isolated in the logs.
- **Signing fails with a keystore error** — Confirm `ANDROID_KEYSTORE_BASE64` encodes the
  complete keystore file on one line, and that the password and key alias match the
  keystore. Invalid keystore secrets fail the workflow instead of producing an unsigned
  artifact labeled as signed.
- **Unsigned release artifact** — One or more of the four signing secrets is missing. Add
  all four secrets and re-run the workflow; check the job summary for the missing secret
  names.
- **Need build details after a failure** — Download the `ci-failure-logs` or
  `release-failure-logs` artifact from the failed workflow run. Gradle console output is
  also preserved in the workflow step logs.

## Documentation

- [Build instructions](docs/BUILD_INSTRUCTIONS.md)
- [Supabase setup](docs/SUPABASE_SETUP.md)
- [Database schema](docs/DATABASE_SCHEMA.md)
- [Sync architecture](docs/SYNC_ARCHITECTURE.md)
- [Backup and restore](docs/BACKUP_RESTORE.md)
