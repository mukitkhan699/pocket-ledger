# Build Instructions

## Policy: GitHub Actions only

**Never run Android Gradle tasks locally.** All compilation, unit tests, database migration
tests, APK generation, signing and release verification must run through GitHub Actions.
Local work is limited to source editing, static inspection and Git operations.

The committed Gradle Wrapper (Gradle 8.7) is required by GitHub Actions; do not remove
`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, or
`gradle/wrapper/gradle-wrapper.properties`. Do not install system Gradle or download Gradle
distributions locally.

## Prerequisites for source work

- A text editor / Git / optional GitHub CLI (`gh`).
- No local JDK, Android SDK or Gradle installation is needed or used for builds.

## Supabase configuration

Cloud auth/sync is optional. Add GitHub repository secrets (or workspace `local.properties`
for reference only; it is gitignored and never used on CI):

```properties
SUPABASE_URL=https://YOUR_PROJECT.supabase.co
SUPABASE_ANON_KEY=YOUR_ANON_KEY
```

Without these values, Supabase auth/sync runs in local-only mode and does not contact
Supabase. The Explore news feed still uses HTTPS requests for RSS feeds and articles when
online.

## Run CI and builds in GitHub Actions

Continuous integration (`.github/workflows/android-ci.yml`) runs on every push and pull
request, and can be dispatched manually:

```bash
gh workflow run android-ci.yml --ref main
gh run list --workflow android-ci.yml
gh run watch
```

It validates the Gradle Wrapper, resolves dependencies, runs the Python SQLite migration
test and `testDebugUnitTest`, builds the debug APK, and uploads the debug APK plus test
reports.

Production release (`.github/workflows/android-release.yml`) runs on manual dispatch or a
`v*` tag:

```bash
gh workflow run android-release.yml --ref main
gh run list --workflow android-release.yml
gh run watch
```

It runs the migration test and unit tests, builds the release APK, verifies package ID
`com.pocketledger`, version `1.0.0` (versionCode `1`), minSdk 26 / targetSdk 34 and
non-debuggable status with `aapt2`, verifies the signature state with `apksigner`, generates
a SHA-256 checksum, and uploads the APK/checksum and test reports as artifacts.

## Download artifacts

```bash
gh run download --name pocket-ledger-debug-apk
gh run download --name pocket-ledger-release-signed
gh run download --name unit-test-reports
```

If the release signing secrets are missing, the upload is named
`pocket-ledger-release-UNSIGNED` and includes an explicit warning. Do not distribute an
unsigned APK as a signed release.

## Release signing secrets

Signing credentials are read only from GitHub repository secrets:

```text
ANDROID_KEYSTORE_BASE64
ANDROID_KEYSTORE_PASSWORD
ANDROID_KEY_ALIAS
ANDROID_KEY_PASSWORD
```

The workflow decodes the keystore into `$RUNNER_TEMP` with mode `600`, validates it with
`keytool`, passes the values only to the Gradle process environment, verifies signed output
with `apksigner`, and removes the temporary keystore in an `always()` step. Never commit or
print credentials.

## Verification scripts

- `scripts/test_db_migration.py` — run by GitHub Actions to apply the exact SQLite v1→v2
  migration and fresh-schema SQL from `DatabaseHelper.java` against in-memory SQLite.
- `scripts/verify_release_apk.sh` — run by the release workflow to verify package/version,
  SDK levels, non-debuggable status, and signed/unsigned state with `aapt2` and `apksigner`.

These scripts are CI-only. Do not run local Gradle tasks.
