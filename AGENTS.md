# Pocket Ledger Repository Instructions

## Build and Test Policy

**Never run Android Gradle tasks locally. All builds, tests and APK generation must run through GitHub Actions. Local work is limited to source editing, static inspection and Git operations.**

- Do not run `./gradlew`, `gradle`, `./gradlew assembleRelease`, `./gradlew assembleDebug`, `./gradlew testDebugUnitTest`, `./gradlew lintDebug`, or any other local Android/Gradle compilation or test command.
- Do not install a system Gradle or download Gradle distributions locally.
- Keep the committed Gradle Wrapper files intact for GitHub Actions: `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, and `gradle/wrapper/gradle-wrapper.properties`.
- Use the GitHub Actions workflows for all compilation, unit tests, database migration tests, APK generation, signing, signature verification, checksums and release validation:
  - `.github/workflows/android-ci.yml` for pull-request/push CI and debug APK builds.
  - `.github/workflows/android-release.yml` for production release builds (manual dispatch or `v*` tags).
- Signing credentials are read only from GitHub repository secrets. Never commit, print or paste signing keystores, passwords, tokens or other credentials.
- Do not upload or publish APKs to Samsung Galaxy Store automatically. Release artifacts are downloaded from GitHub Actions for manual review.
