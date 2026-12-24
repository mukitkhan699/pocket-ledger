#!/usr/bin/env bash
# Verify a locally signed Pocket Ledger release APK before installation.
set -euo pipefail

usage() {
  cat <<'EOF'
Usage: verify_signed_release.sh <signed-apk> [options]

Verifies a locally signed release APK with Android SDK apksigner and aapt2:
  - APK signature validity (modern APK Signature Scheme v2/v3)
  - applicationId, versionCode, versionName, minSdk and targetSdk match app/build.gradle
  - release APK is not debuggable
  - signing certificate SHA-256 fingerprint
  - APK SHA-256 checksum

Options:
  --cert-sha256 <hex>  Compare the signer certificate SHA-256 fingerprint with a
                       previously recorded value (64 hex chars; colons allowed).
  --sha256 <hex>       Compare the APK SHA-256 checksum with an expected value.
  -h, --help           Show this help.

Environment variables EXPECTED_CERT_SHA256 and EXPECTED_APK_SHA256 are also
accepted. No expected signing fingerprint is hardcoded; record the fingerprint
from sign_release_apk.sh and pass it here to enable comparison.
EOF
}

fail() {
  echo "error: $*" >&2
  exit 1
}

normalize_hex() {
  printf '%s' "$1" | tr -d '[:space:]:-' | tr 'A-F' 'a-f'
}

is_sha256_hex() {
  [ "${#1}" -eq 64 ] && printf '%s' "$1" | grep -Eq '^[0-9a-f]{64}$'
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

resolve_aapt2() {
  local sdk candidate
  for sdk in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" "$HOME/Android/Sdk" "$HOME/android-sdk" "/usr/lib/android-sdk" "/opt/android-sdk"; do
    [ -n "$sdk" ] && [ -d "$sdk/build-tools" ] || continue
    while IFS= read -r candidate; do
      if [ -x "$candidate/aapt2" ] && "$candidate/aapt2" version >/dev/null 2>&1; then
        printf '%s\n' "$candidate/aapt2"
        return 0
      fi
    done < <(find "$sdk/build-tools" -mindepth 1 -maxdepth 1 -type d -print 2>/dev/null | sort -Vr)
  done
  if command -v aapt2 >/dev/null 2>&1 && aapt2 version >/dev/null 2>&1; then
    command -v aapt2
    return 0
  fi
  return 1
}

if [ "${1:-}" = "-h" ] || [ "${1:-}" = "--help" ]; then
  usage
  exit 0
fi
if [ "$#" -lt 1 ]; then
  usage >&2
  exit 2
fi

APK="$1"
shift

EXPECTED_APK_SHA256="$(normalize_hex "${EXPECTED_APK_SHA256:-}")"
EXPECTED_CERT_SHA256="$(normalize_hex "${EXPECTED_CERT_SHA256:-}")"

while [ "$#" -gt 0 ]; do
  case "$1" in
    --cert-sha256)
      [ "$#" -ge 2 ] || fail "--cert-sha256 requires a value."
      EXPECTED_CERT_SHA256="$(normalize_hex "$2")"
      shift 2
      ;;
    --sha256)
      [ "$#" -ge 2 ] || fail "--sha256 requires a value."
      EXPECTED_APK_SHA256="$(normalize_hex "$2")"
      shift 2
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      fail "Unknown or misplaced argument: $1"
      ;;
  esac
done

[ -f "$APK" ] || fail "Signed APK not found: $APK"
[ -r "$APK" ] || fail "Signed APK is not readable: $APK"

if [ -n "$EXPECTED_APK_SHA256" ] && ! is_sha256_hex "$EXPECTED_APK_SHA256"; then
  fail "--sha256 must be a 64-character hex SHA-256 value."
fi
if [ -n "$EXPECTED_CERT_SHA256" ] && ! is_sha256_hex "$EXPECTED_CERT_SHA256"; then
  fail "--cert-sha256 must be a 64-character hex SHA-256 value."
fi

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd -- "$SCRIPT_DIR/.." && pwd)"
GRADLE_FILE="$REPO_ROOT/app/build.gradle"
[ -f "$GRADLE_FILE" ] || fail "Release configuration not found: $GRADLE_FILE"

PERMANENT_APPLICATION_ID="com.zunari.pocketledger"
GRADLE_NAMESPACE="$(sed -n "s/^[[:space:]]*namespace[[:space:]]*'\\([^']*\\)'.*/\\1/p" "$GRADLE_FILE" | head -n 1)"
GRADLE_APPLICATION_ID="$(sed -n 's/^[[:space:]]*applicationId[[:space:]]*"\([^"]*\)".*/\1/p' "$GRADLE_FILE" | head -n 1)"
EXPECTED_VERSION_CODE="$(sed -n 's/^[[:space:]]*versionCode[[:space:]]*\([0-9][0-9]*\).*/\1/p' "$GRADLE_FILE" | head -n 1)"
EXPECTED_VERSION_NAME="$(sed -n 's/^[[:space:]]*versionName[[:space:]]*"\([^"]*\)".*/\1/p' "$GRADLE_FILE" | head -n 1)"
EXPECTED_MIN_SDK="$(sed -n 's/^[[:space:]]*minSdk[[:space:]]*\([0-9][0-9]*\).*/\1/p' "$GRADLE_FILE" | head -n 1)"
EXPECTED_TARGET_SDK="$(sed -n 's/^[[:space:]]*targetSdk[[:space:]]*\([0-9][0-9]*\).*/\1/p' "$GRADLE_FILE" | head -n 1)"

[ "$GRADLE_NAMESPACE" = "$PERMANENT_APPLICATION_ID" ] || fail "Unexpected namespace in $GRADLE_FILE: ${GRADLE_NAMESPACE:-<missing>} (expected $PERMANENT_APPLICATION_ID)"
[ "$GRADLE_APPLICATION_ID" = "$PERMANENT_APPLICATION_ID" ] || fail "Unexpected applicationId in $GRADLE_FILE: ${GRADLE_APPLICATION_ID:-<missing>} (expected $PERMANENT_APPLICATION_ID)"
EXPECTED_PACKAGE="$PERMANENT_APPLICATION_ID"
[ -n "$EXPECTED_VERSION_CODE" ] || fail "Could not read versionCode from $GRADLE_FILE"
[ -n "$EXPECTED_VERSION_NAME" ] || fail "Could not read versionName from $GRADLE_FILE"
[ -n "$EXPECTED_MIN_SDK" ] || fail "Could not read minSdk from $GRADLE_FILE"
[ -n "$EXPECTED_TARGET_SDK" ] || fail "Could not read targetSdk from $GRADLE_FILE"

APKSIGNER="$(resolve_apksigner)" || fail "Android SDK apksigner not found. Install Android build-tools or set ANDROID_HOME/ANDROID_SDK_ROOT."
AAPT2="$(resolve_aapt2)" || fail "Android SDK aapt2 not found. Install Android build-tools or set ANDROID_HOME/ANDROID_SDK_ROOT."

if ! VERIFY_OUTPUT="$("$APKSIGNER" verify --verbose --print-certs "$APK" 2>&1)"; then
  printf '%s\n' "$VERIFY_OUTPUT" >&2
  fail "APK signature verification failed."
fi

printf '%s\n' "$VERIFY_OUTPUT"
if ! printf '%s\n' "$VERIFY_OUTPUT" | grep -Eq '^Verified using v[23] scheme.*: true$'; then
  fail "APK is not verified with a modern APK Signature Scheme v2/v3."
fi

CERT_SHA256="$(printf '%s\n' "$VERIFY_OUTPUT" | sed -n 's/^Signer #1 certificate SHA-256 digest: *\([0-9a-fA-F]*\).*/\1/p' | head -n 1)"
CERT_SHA256="$(normalize_hex "$CERT_SHA256")"
is_sha256_hex "$CERT_SHA256" || fail "Could not extract the signing certificate SHA-256 fingerprint."

BADGING="$("$AAPT2" dump badging "$APK")"
FIRST_LINE="${BADGING%%$'\n'*}"
PACKAGE="$(printf '%s\n' "$FIRST_LINE" | sed -n "s/^package: name='\([^']*\)'.*/\1/p")"
VERSION_CODE="$(printf '%s\n' "$FIRST_LINE" | sed -n "s/.* versionCode='\([^']*\)'.*/\1/p")"
VERSION_NAME="$(printf '%s\n' "$FIRST_LINE" | sed -n "s/.* versionName='\([^']*\)'.*/\1/p")"
MIN_SDK="$(printf '%s\n' "$BADGING" | sed -n "s/^sdkVersion:'\([^']*\)'.*/\1/p" | head -n 1)"
TARGET_SDK="$(printf '%s\n' "$BADGING" | sed -n "s/^targetSdkVersion:'\([^']*\)'.*/\1/p" | head -n 1)"

[ "$PACKAGE" = "$EXPECTED_PACKAGE" ] || fail "Unexpected applicationId: ${PACKAGE:-<missing>} (expected $EXPECTED_PACKAGE from app/build.gradle)"
[ "$VERSION_CODE" = "$EXPECTED_VERSION_CODE" ] || fail "Unexpected versionCode: ${VERSION_CODE:-<missing>} (expected $EXPECTED_VERSION_CODE from app/build.gradle)"
[ "$VERSION_NAME" = "$EXPECTED_VERSION_NAME" ] || fail "Unexpected versionName: ${VERSION_NAME:-<missing>} (expected $EXPECTED_VERSION_NAME from app/build.gradle)"
[ "$MIN_SDK" = "$EXPECTED_MIN_SDK" ] || fail "Unexpected minSdkVersion: ${MIN_SDK:-<missing>} (expected $EXPECTED_MIN_SDK from app/build.gradle)"
[ "$TARGET_SDK" = "$EXPECTED_TARGET_SDK" ] || fail "Unexpected targetSdkVersion: ${TARGET_SDK:-<missing>} (expected $EXPECTED_TARGET_SDK from app/build.gradle)"
if printf '%s\n' "$BADGING" | grep -q '^application-debuggable'; then
  fail "APK is marked debuggable; do not sign or install a debuggable build as a production release."
fi

if [ -n "$EXPECTED_CERT_SHA256" ] && [ "$CERT_SHA256" != "$EXPECTED_CERT_SHA256" ]; then
  fail "Signing certificate SHA-256 mismatch: expected $EXPECTED_CERT_SHA256, got $CERT_SHA256"
fi

APK_SHA256="$(sha256sum "$APK" | awk '{print $1}')"
if [ -n "$EXPECTED_APK_SHA256" ] && [ "$APK_SHA256" != "$EXPECTED_APK_SHA256" ]; then
  fail "APK SHA-256 mismatch: expected $EXPECTED_APK_SHA256, got $APK_SHA256"
fi

echo "APK metadata verified against app/build.gradle: package=$PACKAGE versionCode=$VERSION_CODE versionName=$VERSION_NAME minSdk=$MIN_SDK targetSdk=$TARGET_SDK debuggable=false"
echo "APK signature verified: SIGNED"
echo "Certificate SHA-256 fingerprint: $CERT_SHA256"
if [ -n "$EXPECTED_CERT_SHA256" ]; then
  echo "Certificate fingerprint comparison: MATCH"
else
  echo "Certificate fingerprint comparison: not supplied (pass --cert-sha256 <recorded-fingerprint> to compare)"
fi
echo "APK SHA-256 checksum: $APK_SHA256"
if [ -n "$EXPECTED_APK_SHA256" ]; then
  echo "APK checksum comparison: MATCH"
fi
