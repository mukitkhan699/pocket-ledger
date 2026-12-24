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
gh run download --name pocket-ledger-release-unsigned
```

The release workflow builds and verifies an **unsigned** release APK, uploads it with a
SHA-256 checksum and metadata file as `pocket-ledger-release-unsigned`, and fails if the APK
is unexpectedly signed. Production signing is done locally on Kali Linux with your private
keystore; the keystore and passwords never enter GitHub Actions:

```bash
scripts/sign_release_apk.sh \
  ~/Downloads/pocket-ledger-unsigned/pocket-ledger-release-unsigned.apk \
  ~/.pocket-ledger-keys/pocket-ledger-release.jks \
  pocket-ledger-release \
  ~/Downloads/pocket-ledger-signed

scripts/verify_signed_release.sh \
  ~/Downloads/pocket-ledger-signed/pocket-ledger-release-signed.apk
```

Never commit, upload, or paste keystores and passwords. See
`documentation/releases/LOCAL_SIGNING.md` for keystore creation, secure backup, verification
and installation safety.

## Workflow outputs

- **Android CI:** debug APK (`pocket-ledger-debug-apk`), unit test reports and migration test log.
- **Android Release:** unsigned release APK, `.sha256` checksum and `.metadata.txt`
  (`pocket-ledger-release-unsigned`), unit test reports and migration test log. Failed runs
  also upload Gradle/verification logs.
- **Local signing:** `pocket-ledger-release-signed.apk` created only on your machine by
  `scripts/sign_release_apk.sh`; `scripts/verify_signed_release.sh` checks signature,
  package metadata, certificate fingerprint and checksum.

## Version info

- Package: `com.zunari.pocketledger`
- versionCode: `1`
- versionName: `1.0.0`
- minSdk: `26`
- targetSdk / compileSdk: `34`

The namespace and release application ID are permanently `com.zunari.pocketledger`; debug
builds use `com.zunari.pocketledger.debug`. Keep `versionName` at `1.0.0` for now. The
current `versionCode` remains `1`; every subsequent production release must increment it.
