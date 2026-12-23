#!/usr/bin/env bash
# CI-only release APK verification. Run by GitHub Actions, never locally.
set -euo pipefail

APK="${1:?usage: verify_release_apk.sh <apk> <signed|unsigned> [sdk_root]}"
MODE="${2:?usage: verify_release_apk.sh <apk> <signed|unsigned> [sdk_root]}"
SDK_ROOT="${3:-${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}}"

fail() {
  echo "::error title=Release APK verification failed::$*" >&2
  exit 1
}

[ -f "$APK" ] || fail "APK not found: $APK"
[ -d "$SDK_ROOT" ] || fail "Android SDK root not found: $SDK_ROOT"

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

[ "$PACKAGE" = "com.zunari.pocketledger" ] || fail "Unexpected package ID: ${PACKAGE:-<missing>} (expected com.zunari.pocketledger)"
[ "$VERSION_CODE" = "1" ] || fail "Unexpected versionCode: ${VERSION_CODE:-<missing>} (expected 1)"
[ "$VERSION_NAME" = "1.0.0" ] || fail "Unexpected versionName: ${VERSION_NAME:-<missing>} (expected 1.0.0)"
printf '%s\n' "$BADGING" | grep -q "^sdkVersion:'26'" || fail "Unexpected minSdkVersion (expected 26)"
printf '%s\n' "$BADGING" | grep -q "^targetSdkVersion:'34'" || fail "Unexpected targetSdkVersion (expected 34)"
if printf '%s\n' "$BADGING" | grep -q "^application-debuggable"; then
  fail "Release APK is marked debuggable"
fi

echo "APK metadata verified: package=$PACKAGE versionCode=$VERSION_CODE versionName=$VERSION_NAME minSdk=26 targetSdk=34"

case "$MODE" in
  signed)
    "$APKSIGNER" verify --verbose --print-certs "$APK"
    echo "APK signature verified by apksigner: SIGNED"
    ;;
  unsigned)
    if "$APKSIGNER" verify --verbose "$APK" >/dev/null 2>&1; then
      fail "APK unexpectedly has a valid signature even though signing secrets were unavailable"
    fi
    echo "apksigner confirmed the APK has no valid signature: UNSIGNED"
    ;;
  *)
    fail "Unknown signing mode: $MODE (expected signed or unsigned)"
    ;;
esac
