#!/usr/bin/env bash
# CI-only release APK verification. Run by GitHub Actions, never locally for builds.
set -euo pipefail

APK="${1:?usage: verify_release_apk.sh <apk> <signed|unsigned> [sdk_root]}"
MODE="${2:?usage: verify_release_apk.sh <apk> <signed|unsigned> [sdk_root]}"
SDK_ROOT="${3:-${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}}"

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd -- "$SCRIPT_DIR/.." && pwd)"
GRADLE_FILE="$REPO_ROOT/app/build.gradle"
PERMANENT_APPLICATION_ID="com.zunari.pocketledger"

fail() {
  echo "::error title=Release APK verification failed::$*" >&2
  exit 1
}

[ -f "$APK" ] || fail "APK not found: $APK"
[ -d "$SDK_ROOT" ] || fail "Android SDK root not found: $SDK_ROOT"
[ -f "$GRADLE_FILE" ] || fail "Release configuration not found: $GRADLE_FILE"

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

BUILD_TOOLS="$(find "$SDK_ROOT/build-tools" -mindepth 1 -maxdepth 1 -type d -name '34.0.0' -print -quit 2>/dev/null || true)"
[ -n "$BUILD_TOOLS" ] || fail "Android build-tools 34.0.0 not found under $SDK_ROOT"

AAPT2="$BUILD_TOOLS/aapt2"
APKSIGNER="$BUILD_TOOLS/apksigner"
[ -x "$AAPT2" ] || fail "aapt2 not found at $AAPT2"
if [ ! -x "$APKSIGNER" ]; then
  APKSIGNER="$(command -v apksigner || true)"
fi
[ -n "$APKSIGNER" ] && [ -x "$APKSIGNER" ] || fail "apksigner not found"

BADGING="$("$AAPT2" dump badging "$APK")"
FIRST_LINE="${BADGING%%$'\n'*}"
PACKAGE="$(printf '%s\n' "$FIRST_LINE" | sed -n "s/^package: name='\([^']*\)'.*/\1/p")"
VERSION_CODE="$(printf '%s\n' "$FIRST_LINE" | sed -n "s/.* versionCode='\([^']*\)'.*/\1/p")"
VERSION_NAME="$(printf '%s\n' "$FIRST_LINE" | sed -n "s/.* versionName='\([^']*\)'.*/\1/p")"

[ "$PACKAGE" = "$EXPECTED_PACKAGE" ] || fail "Unexpected package ID: ${PACKAGE:-<missing>} (expected $EXPECTED_PACKAGE)"
[ "$VERSION_CODE" = "$EXPECTED_VERSION_CODE" ] || fail "Unexpected versionCode: ${VERSION_CODE:-<missing>} (expected $EXPECTED_VERSION_CODE)"
[ "$VERSION_NAME" = "$EXPECTED_VERSION_NAME" ] || fail "Unexpected versionName: ${VERSION_NAME:-<missing>} (expected $EXPECTED_VERSION_NAME)"
printf '%s\n' "$BADGING" | grep -q "^sdkVersion:'$EXPECTED_MIN_SDK'" || fail "Unexpected minSdkVersion (expected $EXPECTED_MIN_SDK)"
printf '%s\n' "$BADGING" | grep -q "^targetSdkVersion:'$EXPECTED_TARGET_SDK'" || fail "Unexpected targetSdkVersion (expected $EXPECTED_TARGET_SDK)"
if printf '%s\n' "$BADGING" | grep -q "^application-debuggable"; then
  fail "Release APK is marked debuggable"
fi

echo "APK metadata verified: package=$PACKAGE versionCode=$VERSION_CODE versionName=$VERSION_NAME minSdk=$EXPECTED_MIN_SDK targetSdk=$EXPECTED_TARGET_SDK"

case "$MODE" in
  signed)
    "$APKSIGNER" verify --verbose --print-certs "$APK"
    echo "APK signature verified by apksigner: SIGNED"
    ;;
  unsigned)
    if "$APKSIGNER" verify --verbose "$APK" >/dev/null 2>&1; then
      fail "APK unexpectedly has a valid signature; CI release artifacts must be unsigned"
    fi
    echo "apksigner confirmed the APK has no valid signature: UNSIGNED"
    ;;
  *)
    fail "Unknown signing mode: $MODE (expected signed or unsigned)"
    ;;
esac
