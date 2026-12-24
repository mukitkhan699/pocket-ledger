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

It runs the migration test and unit tests, builds the release APK **unsigned**, verifies
package ID `com.zunari.pocketledger`, version `1.0.0` (versionCode `1`), minSdk 26 /
targetSdk 34 and non-debuggable status with `aapt2`, confirms with `apksigner` that the APK is
unsigned, generates a SHA-256 checksum and metadata file, and uploads the unsigned APK,
checksum, metadata and test reports as artifacts. If the APK is unexpectedly signed, the
workflow fails.

The namespace and release application ID are permanently `com.zunari.pocketledger`; debug
builds use `com.zunari.pocketledger.debug`. Keep `versionName` at `1.0.0` for now. The
current `versionCode` remains `1`; every subsequent production release must increment it.

## Download artifacts

```bash
gh run download --name pocket-ledger-debug-apk
gh run download --name pocket-ledger-release-unsigned
gh run download --name unit-test-reports
```

The release artifact is always unsigned and includes
`pocket-ledger-release-unsigned.apk`, `.sha256`, and `.metadata.txt`. Never distribute an
unsigned APK as a production release.

## Local production signing (Kali Linux)

Sign the downloaded artifact locally using your private keystore. The keystore and passwords
never enter GitHub, the repository, or CI artifacts:

```bash
scripts/sign_release_apk.sh \
  ~/Downloads/pocket-ledger-unsigned/pocket-ledger-release-unsigned.apk \
  ~/.pocket-ledger-keys/pocket-ledger-release.jks \
  pocket-ledger-release \
  ~/Downloads/pocket-ledger-signed

scripts/verify_signed_release.sh \
  ~/Downloads/pocket-ledger-signed/pocket-ledger-release-signed.apk
```

See `documentation/releases/LOCAL_SIGNING.md` for keystore creation with `keytool`, secure
backup, signing prompts, fingerprint comparison, checksum verification and installation safety.

## Verification scripts

- `scripts/test_db_migration.py` — run by GitHub Actions to apply the exact SQLite v1→v3
  local-only migration (financial data preserved, sync tables removed) and fresh-schema SQL
  from `DatabaseHelper.java` against in-memory SQLite.
- `scripts/verify_release_apk.sh` — run by the release workflow to verify package/version,
  SDK levels, non-debuggable status, and unsigned/signed state with `aapt2` and `apksigner`.
- `scripts/sign_release_apk.sh` — local-only signing script using `apksigner` with secure
  password prompts, modern v2/v3 schemes, and post-sign verification.
- `scripts/verify_signed_release.sh` — local verification of a signed APK's signature,
  package/version metadata against `app/build.gradle`, certificate fingerprint and checksum.

Do not run local Gradle tasks. Local signing uses Android SDK `apksigner` only, after the APK
has been built by GitHub Actions.
