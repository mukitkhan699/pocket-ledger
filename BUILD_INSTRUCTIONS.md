# Pocket Ledger v1.0 — Build Instructions

## Build architecture

**All Android/Gradle builds, tests, APK generation and release validation run only in
GitHub Actions.** Do not run Gradle or the Gradle Wrapper locally. Local work is limited to
source editing, static inspection and Git operations.

The committed Gradle Wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`,
`gradle/wrapper/gradle-wrapper.properties`) is kept solely for GitHub Actions. Gradle 8.7,
JDK 17 and Android SDK 34 are configured on the GitHub-hosted runners.

## Run builds on GitHub Actions

Manual CI (unit tests, database migration tests and debug APK):

```bash
gh workflow run android-ci.yml --ref main
gh run watch
```

Production release workflow (`.github/workflows/android-release.yml`, manual dispatch or `v*` tag):

```bash
gh workflow run android-release.yml --ref main
gh run watch
```

Download workflow artifacts:

```bash
gh run download --name pocket-ledger-debug-apk
gh run download --name pocket-ledger-release-signed   # or pocket-ledger-release-UNSIGNED when signing secrets are absent
```

If signing secrets are unavailable, the release workflow uploads
`pocket-ledger-release-UNSIGNED` instead and clearly marks it **UNSIGNED**. Never distribute an
unsigned artifact as a signed release.

## Release signing secrets

All four repository secrets must be present for a signed production APK:

- `ANDROID_KEYSTORE_BASE64` — base64-encoded release keystore (`.jks` or `.keystore`).
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

The release workflow writes the decoded keystore to `$RUNNER_TEMP` with restricted permissions,
verifies it with `keytool`, uses it with the Gradle signing config, verifies the APK with
`apksigner`, generates a SHA-256 checksum, and deletes the temporary keystore in an `always()`
step. No signing credential is committed or printed.

## Workflow outputs

- **Android CI:** debug APK (`pocket-ledger-debug-apk`), unit test reports and migration test log.
- **Android Release:** package/version-verified release APK plus `.sha256` checksum
  (`pocket-ledger-release-signed` or `pocket-ledger-release-UNSIGNED`), unit test reports and
  migration test log. Failed runs also upload Gradle/verification logs.

## Version info

- Package: `com.zunari.pocketledger`
- versionCode: `1`
- versionName: `1.0.0`
- minSdk: `26`
- targetSdk / compileSdk: `34`
