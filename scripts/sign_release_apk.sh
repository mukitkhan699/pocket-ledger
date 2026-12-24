#!/usr/bin/env bash
# Sign a GitHub Actions-built unsigned release APK locally with a private keystore.
# The keystore and passwords must stay on the local machine and never enter Git or CI.
set -euo pipefail
umask 077

usage() {
  cat <<'EOF'
Usage: sign_release_apk.sh <unsigned-apk> <keystore-path> <key-alias> [output-dir]

Signs the unsigned release APK using the installed Android SDK apksigner and a
local private keystore, then verifies the result.

  <unsigned-apk>  Path to the unsigned APK downloaded from GitHub Actions.
  <keystore-path> Path to the local keystore (.jks/.keystore/.p12).
  <key-alias>     Alias of the private signing key inside the keystore.
  [output-dir]    Directory for pocket-ledger-release-signed.apk (default: .).

Passwords are prompted securely with terminal echo disabled. They are passed to
apksigner through temporary environment variables, never command-line arguments,
and are never printed or written to disk. Press Enter at the key password prompt
to reuse the keystore password.

Output: <output-dir>/pocket-ledger-release-signed.apk
The unsigned source APK is never modified.
EOF
}

fail() {
  echo "error: $*" >&2
  exit 1
}

resolve_apksigner() {
  local sdk candidate
  for sdk in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" "$HOME/Android/Sdk" "$HOME/android-sdk" "/usr/lib/android-sdk" "/opt/android-sdk"; do
    [ -n "$sdk" ] && [ -d "$sdk/build-tools" ] || continue
    while IFS= read -r candidate; do
      if [ -x "$candidate/apksigner" ] && "$candidate/apksigner" --version >/dev/null 2>&1; then
        printf '%s\n' "$candidate/apksigner"
        return 0
      fi
    done < <(find "$sdk/build-tools" -mindepth 1 -maxdepth 1 -type d -print 2>/dev/null | sort -Vr)
  done
  if command -v apksigner >/dev/null 2>&1 && apksigner --version >/dev/null 2>&1; then
    command -v apksigner
    return 0
  fi
  return 1
}

prompt_secret() {
  local prompt="$1"
  local var_name="$2"
  local value=""
  [ -t 0 ] || fail "An interactive terminal is required to prompt for passwords."
  printf '%s' "$prompt" >&2
  IFS= read -r -s value
  printf '\n' >&2
  printf -v "$var_name" '%s' "$value"
}

if [ "${1:-}" = "-h" ] || [ "${1:-}" = "--help" ]; then
  usage
  exit 0
fi

if [ "$#" -lt 3 ] || [ "$#" -gt 4 ]; then
  usage >&2
  exit 2
fi

APK="$1"
KEYSTORE="$2"
ALIAS="$3"
OUT_DIR="${4:-.}"

[ -f "$APK" ] || fail "Unsigned APK not found: $APK"
[ -r "$APK" ] || fail "Unsigned APK is not readable: $APK"
[ -f "$KEYSTORE" ] || fail "Keystore not found: $KEYSTORE"
[ -r "$KEYSTORE" ] || fail "Keystore is not readable: $KEYSTORE"
[ -n "$ALIAS" ] || fail "Key alias must not be empty."

mkdir -p -- "$OUT_DIR" || fail "Could not create output directory: $OUT_DIR"
[ -w "$OUT_DIR" ] || fail "Output directory is not writable: $OUT_DIR"

OUTPUT="$OUT_DIR/pocket-ledger-release-signed.apk"
INPUT_REAL="$(realpath -m -- "$APK")"
OUTPUT_REAL="$(realpath -m -- "$OUTPUT")"
[ "$INPUT_REAL" != "$OUTPUT_REAL" ] || fail "Refusing to overwrite the input APK. Choose a different output directory."

APKSIGNER="$(resolve_apksigner)" || fail "Android SDK apksigner not found. Install Android build-tools or set ANDROID_HOME/ANDROID_SDK_ROOT."
SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"

if "$APKSIGNER" verify "$APK" >/dev/null 2>&1; then
  fail "Input APK is already signed. Pass the unsigned APK downloaded from GitHub Actions."
fi

SOURCE_SHA256_BEFORE="$(sha256sum "$APK" | awk '{print $1}')"
TMP_DIR="$(mktemp -d "$OUT_DIR/.pocket-ledger-sign.XXXXXX")"
TMP_OUTPUT="$TMP_DIR/pocket-ledger-release-signed.apk"

cleanup() {
  rm -rf -- "$TMP_DIR"
}
trap cleanup EXIT

prompt_secret "Keystore password: " STORE_PASS
[ -n "$STORE_PASS" ] || fail "Keystore password must not be empty."
prompt_secret "Key password (press Enter to reuse keystore password): " KEY_PASS
if [ -z "$KEY_PASS" ]; then
  KEY_PASS="$STORE_PASS"
fi

echo "Signing APK with $APKSIGNER ..." >&2
if ! POCKET_LEDGER_KEYSTORE_PASSWORD="$STORE_PASS" \
     POCKET_LEDGER_KEY_PASSWORD="$KEY_PASS" \
     "$APKSIGNER" sign \
       --in "$APK" \
       --out "$TMP_OUTPUT" \
       --ks "$KEYSTORE" \
       --ks-key-alias "$ALIAS" \
       --ks-pass env:POCKET_LEDGER_KEYSTORE_PASSWORD \
       --key-pass env:POCKET_LEDGER_KEY_PASSWORD \
       --v1-signing-enabled false \
       --v2-signing-enabled true \
       --v3-signing-enabled true \
       --v4-signing-enabled false \
       --debuggable-apk-permitted false; then
  unset STORE_PASS KEY_PASS
  fail "Signing failed. Check the keystore path, alias, passwords and that the APK is a non-debuggable unsigned release."
fi
unset STORE_PASS KEY_PASS

[ -s "$TMP_OUTPUT" ] || fail "apksigner did not produce a signed APK."

SOURCE_SHA256_AFTER="$(sha256sum "$APK" | awk '{print $1}')"
[ "$SOURCE_SHA256_BEFORE" = "$SOURCE_SHA256_AFTER" ] || fail "Unsigned source APK changed unexpectedly during signing."

if ! VERIFY_OUTPUT="$("$APKSIGNER" verify --verbose --print-certs "$TMP_OUTPUT" 2>&1)"; then
  printf '%s\n' "$VERIFY_OUTPUT" >&2
  fail "Signed APK failed apksigner verification."
fi

if ! printf '%s\n' "$VERIFY_OUTPUT" | grep -Eq '^Verified using v[23] scheme.*: true$'; then
  printf '%s\n' "$VERIFY_OUTPUT" >&2
  fail "Signed APK is not verified with a modern v2/v3 signature scheme."
fi

CERT_SHA256="$(printf '%s\n' "$VERIFY_OUTPUT" | sed -n 's/^Signer #1 certificate SHA-256 digest: *\([0-9a-fA-F]*\).*/\1/p' | head -n 1)"
[ "${#CERT_SHA256}" -eq 64 ] || fail "Could not extract the signing certificate SHA-256 fingerprint."

bash "$SCRIPT_DIR/verify_signed_release.sh" "$TMP_OUTPUT"

mv -f -- "$TMP_OUTPUT" "$OUTPUT"
OUTPUT_SHA256="$(sha256sum "$OUTPUT" | awk '{print $1}')"

printf '%s\n' "$VERIFY_OUTPUT"
printf '\nSigned APK: %s\n' "$OUTPUT"
printf 'Certificate SHA-256 fingerprint: %s\n' "$CERT_SHA256"
printf 'APK SHA-256 checksum: %s\n' "$OUTPUT_SHA256"
printf 'Unsigned source APK unchanged (SHA-256: %s)\n' "$SOURCE_SHA256_BEFORE"
