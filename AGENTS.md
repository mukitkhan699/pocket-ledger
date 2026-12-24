# Pocket Ledger Repository Instructions

## Build and Test Policy

**Never run Android Gradle tasks locally. All builds, tests and APK generation must run through GitHub Actions. Local source work is limited to source editing, static inspection and Git operations; the only post-build local step is manually signing the downloaded unsigned release APK with a local private keystore on Kali Linux.**

- Do not run `./gradlew`, `gradle`, `./gradlew assembleRelease`, `./gradlew assembleDebug`, `./gradlew testDebugUnitTest`, `./gradlew lintDebug`, or any other local Android/Gradle compilation or test command.
- Do not install a system Gradle or download Gradle distributions locally.
- Keep the committed Gradle Wrapper files intact for GitHub Actions: `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, and `gradle/wrapper/gradle-wrapper.properties`.
- Use GitHub Actions for all compilation, unit tests, database migration tests, unsigned APK generation, CI metadata/unsigned verification, checksums and release test reports:
  - `.github/workflows/android-ci.yml` for pull-request/push CI and debug APK builds.
  - `.github/workflows/android-release.yml` for unsigned production release builds (manual dispatch or `v*` tags).
- Production signing is local-only via `scripts/sign_release_apk.sh` using a private keystore kept outside the repository, with `scripts/verify_signed_release.sh` for local verification. Never put production signing secrets in GitHub Actions or upload the keystore/passwords to GitHub. Never commit, print or paste signing keystores, passwords, tokens or other credentials; `.gitignore` excludes keystore extensions.
- Do not upload or publish APKs to Samsung Galaxy Store automatically. Release artifacts are downloaded from GitHub Actions for manual signing, review and installation.
