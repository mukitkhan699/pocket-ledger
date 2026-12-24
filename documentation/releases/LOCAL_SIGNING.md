# Local Production Signing

Pocket Ledger uses **local production signing**: GitHub Actions builds and publishes an
**unsigned** release APK, and the release manager signs it on Kali Linux with a private
Android keystore that never leaves the local machine.

## Security boundary

- GitHub Actions builds the `release` variant with no signing configuration and **must not**
  receive a production keystore, alias, or password.
- `.github/workflows/android-release.yml` contains no signing-secret references. It runs the
  migration and unit tests, builds `app-release-unsigned.apk`, and fails if the APK is
  unexpectedly signed or has invalid package/version metadata.
- The workflow publishes an artifact named `pocket-ledger-release-unsigned` containing:
  - `pocket-ledger-release-unsigned.apk`
  - `pocket-ledger-release-unsigned.apk.sha256`
  - `pocket-ledger-release-unsigned.apk.metadata.txt` (package, version, SDK levels, checksum,
    signing state)
- `scripts/sign_release_apk.sh` signs the downloaded APK locally with Android SDK
  `apksigner`. Passwords are prompted with terminal echo disabled and passed through
  temporary environment variables (`--ks-pass env:...`, `--key-pass env:...`), never command
  line arguments or files.
- `scripts/verify_signed_release.sh` verifies the local signature, package metadata against
  `app/build.gradle`, certificate fingerprint, and APK checksum before installation.
- Never commit, paste into an issue, upload to GitHub, or store keystores and passwords in the
  repository. `.gitignore` excludes `*.jks`, `*.keystore`, `*.p12`, `*.pfx`, `*.pem`, `*.pk8`,
  `*.p8`, `*.bks`, `keystores/`, and `signing-keys/`.

## 1. Create the production keystore locally (once)

Run this **only on your local machine**, never in CI. Choose a strong unique password and
keep it out of shell history and repository files. The command prompts for passwords and
certificate identity fields interactively.

```bash
mkdir -p "$HOME/.pocket-ledger-keys"
chmod 700 "$HOME/.pocket-ledger-keys"

keytool -genkeypair -v \
  -keystore "$HOME/.pocket-ledger-keys/pocket-ledger-release.jks" \
  -alias pocket-ledger-release \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000 \
  -storetype PKCS12

chmod 600 "$HOME/.pocket-ledger-keys/pocket-ledger-release.jks"
```

Notes:

- Use an alias you will remember, or keep using `pocket-ledger-release` as shown in the
  signing command below.
- Do not pass passwords with `-storepass`, `-keypass`, `--ks-pass pass:...`, or similar
  options: command-line arguments can leak into shell history and process listings.
- Verify the keystore and record its certificate fingerprint:

```bash
keytool -list -v \
  -keystore "$HOME/.pocket-ledger-keys/pocket-ledger-release.jks" \
  -alias pocket-ledger-release
```

The `SHA256:` line in the certificate fingerprints output is the production signing
certificate fingerprint. Compare it with the fingerprint printed by
`scripts/sign_release_apk.sh`.

### Back up the keystore securely

- Keep at least two encrypted offline backups (for example, encrypted removable media or an
  encrypted archive in a secure location) separate from the working copy.
- Back up both the keystore file and its alias/password in a secure password manager.
- Test restoring the backup and confirm `keytool -list` can open it before relying on it.
- **Losing this keystore prevents future updates signed with this identity.** Android only
  accepts an in-place update when the new APK is signed with the same certificate. If the key
  is lost, you cannot update an installed copy signed by it; preserving data would require a
  user-controlled JSON backup and installing a differently signed/new-identity app.
- Never upload the keystore or passwords to GitHub, GitHub Actions secrets, CI artifacts, or
  unencrypted cloud storage.

## 2. Build and download the unsigned release APK

Trigger the release workflow on GitHub Actions and download the artifact:

```bash
gh workflow run android-release.yml --ref main
gh run list --workflow android-release.yml --limit 5
gh run watch <run-id>

mkdir -p "$HOME/Downloads/pocket-ledger-unsigned"
gh run download <run-id> \
  --name pocket-ledger-release-unsigned \
  --dir "$HOME/Downloads/pocket-ledger-unsigned"
```

Or download the artifact from the completed run in the GitHub Actions web UI
(**Actions → Android Release → run → Artifacts → `pocket-ledger-release-unsigned`**).

Verify the download before signing:

```bash
cd "$HOME/Downloads/pocket-ledger-unsigned"
sha256sum -c pocket-ledger-release-unsigned.apk.sha256
cat pocket-ledger-release-unsigned.apk.metadata.txt
```

Expected metadata includes:

- `signing=UNSIGNED`
- `package=com.zunari.pocketledger`
- `versionCode=1`
- `versionName=1.0.0`
- `minSdk=26`, `targetSdk=34`, `debuggable=false`

If `apksigner` in CI reports the APK is signed, or if any metadata check fails, the workflow
fails and does not upload a release artifact.

## 3. Sign locally on Kali Linux

Requirements:

- The repository checkout containing `scripts/sign_release_apk.sh`
- Android SDK build-tools with `apksigner` (`ANDROID_HOME`/`ANDROID_SDK_ROOT` set, or
  `apksigner` on `PATH`)
- Java (required by the `apksigner` wrapper)
- The local production keystore

From the repository root:

```bash
scripts/sign_release_apk.sh \
  "$HOME/Downloads/pocket-ledger-unsigned/pocket-ledger-release-unsigned.apk" \
  "$HOME/.pocket-ledger-keys/pocket-ledger-release.jks" \
  pocket-ledger-release \
  "$HOME/Downloads/pocket-ledger-signed"
```

The script:

1. Refuses to sign an already-signed APK or overwrite the unsigned source.
2. Prompts securely for the keystore password and key password (press Enter to reuse the
   keystore password).
3. Signs with modern APK Signature Scheme v2 and v3 (`v1` and `v4` disabled) using
   `apksigner`, and rejects debuggable APKs.
4. Runs `scripts/verify_signed_release.sh` on the signed temporary APK, enforcing the
   permanent package identity and release metadata before publishing the output.
5. Writes `<output-dir>/pocket-ledger-release-signed.apk` only after verification succeeds.
6. Prints the certificate SHA-256 fingerprint and signed APK SHA-256 checksum.
7. Verifies the unsigned source APK checksum is unchanged and deletes temporary files on
   failure.

Without the optional output directory, `pocket-ledger-release-signed.apk` is written to the
current directory.

## 4. Verify the signed APK locally

```bash
scripts/verify_signed_release.sh \
  "$HOME/Downloads/pocket-ledger-signed/pocket-ledger-release-signed.apk"
```

The script checks:

- valid APK signature using modern APK Signature Scheme v2/v3
- package/version/SDK metadata matches `app/build.gradle` (`com.zunari.pocketledger`,
  versionCode `1`, versionName `1.0.0`, minSdk `26`, targetSdk `34`)
- the APK is not debuggable
- prints the signer certificate SHA-256 fingerprint and APK SHA-256 checksum

It does not invent an expected signing fingerprint. Once you have recorded the fingerprint
from your production keystore, pass it explicitly to verify identity:

```bash
scripts/verify_signed_release.sh \
  "$HOME/Downloads/pocket-ledger-signed/pocket-ledger-release-signed.apk" \
  --cert-sha256 "<recorded-production-certificate-sha256>" \
  --sha256 "<signed-apk-sha256-if-you-recorded-it>"
```

The certificate fingerprint must match the one from `keytool -list -v` and from
`sign_release_apk.sh`. Record the signed APK checksum whenever you archive a release build.

## 5. Installation safety

Android accepts an **in-place update** only when all of the following are true:

1. **Identical application ID** (`com.zunari.pocketledger` for current builds).
2. **Matching signing certificate** — the installed app and new APK must be signed by the
   same production keystore/certificate (or a valid signing lineage).
3. **Higher `versionCode`** than the installed build.
4. **Valid APK signature** — unsigned or debug-signed builds cannot replace a production
   install.

Before installing on a device with an existing app, inspect what is installed:

```bash
adb shell pm list packages | grep -i pocketledger
adb shell dumpsys package com.zunari.pocketledger | grep -E 'versionCode|versionName|signatures|signingDetails'
```

- If the installed package is a different application ID (for example, a `.debug` variant),
  it is a separate app and cannot receive this update.
- **Do not automatically uninstall** the existing app or run `adb install -r` before checking
  compatibility. Uninstalling removes the app-private SQLite database, and this app disables
  OS backup/device transfer. If data must move between identities, export a JSON backup from
  the old app first and restore it in the new app (**Settings → Backup & restore**).
- Only after confirming matching application ID, matching certificate fingerprint, and a
  higher versionCode should you install as an update:

```bash
# Conditional: only after the three compatibility checks above pass.
adb install -r "$HOME/Downloads/pocket-ledger-signed/pocket-ledger-release-signed.apk"
```

For a fresh installation with no existing compatible app, a normal install is safe:

```bash
adb install "$HOME/Downloads/pocket-ledger-signed/pocket-ledger-release-signed.apk"
```

Current release configuration is versionName `1.0.0` and versionCode `1`. Keep the namespace
and release application ID at `com.zunari.pocketledger` (debug application ID:
`com.zunari.pocketledger.debug`). Every subsequent production release must increment
`versionCode` in `app/build.gradle` and use the same production keystore.
