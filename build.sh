#!/usr/bin/env bash
# Builds and signs GboardOrigin-v<version>.apk. Keep skin.jks and skin.pass: updates need the same key.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"; SDK="${ANDROID_SDK_ROOT:-/opt/antigem/android-sdk}"
TOOLS="$SDK/build-tools/36.0.0"; ANDROID="$SDK/platforms/android-36/android.jar"; RES="$SDK/platforms/android-28/android.jar"
OUT="$ROOT/out"; VERSION="$(sed -n 's/.*versionName="\([^"]*\)".*/\1/p' "$ROOT/AndroidManifest.xml")"
API="$ROOT/lib/libxposed-api-102.jar"
BUNDLED=("$ROOT/lib/libxposed-service-102.jar" "$ROOT/lib/libxposed-interface-102.jar" "$ROOT/lib/hiddenapibypass-6.1.jar")
rm -rf "${OUT:?}"; mkdir -p "$OUT/classes" "$OUT/dex"
python3 "$ROOT/themes.py" "$ROOT/resources/assets"
aapt2 compile --dir "$ROOT/res" -o "$OUT/res.zip"
aapt2 link -o "$OUT/base.apk" --java "$OUT/gen" -I "$RES" --manifest "$ROOT/AndroidManifest.xml" "$OUT/res.zip"
printf 'package app.betterui.skin;\n\n/** Written by build.sh. */\nfinal class Version {\n    static final String NAME = "%s";\n\n    private Version() {\n    }\n}\n' \
  "$VERSION" > "$OUT/gen/app/betterui/skin/Version.java"
find "$ROOT/src" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -Xlint:all,-options,-processing,-serial,-classfile,-deprecation -source 17 -target 17 -encoding UTF-8 \
  -classpath "$ANDROID:$API:$(IFS=:; echo "${BUNDLED[*]}")" -d "$OUT/classes" @"$OUT/sources.txt"
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$TOOLS/d8" --release --min-api 31 --lib "$ANDROID" --classpath "$API" --output "$OUT/dex" @"$OUT/classes.txt" "${BUNDLED[@]}"
python3 "$ROOT/pack.py" "$OUT/base.apk" "$OUT/dex/classes.dex" "$ROOT/resources" "$OUT/unsigned.apk"
PASS="$ROOT/skin.pass"
if [[ ! -f "$ROOT/skin.jks" ]]; then
  (umask 077; od -An -N16 -tx1 /dev/urandom | tr -d ' \n' > "$PASS")
  keytool -genkeypair -keystore "$ROOT/skin.jks" -storepass:file "$PASS" -keypass:file "$PASS" -alias skin \
    -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=GboardOrigin'
fi
APK="$ROOT/GboardOrigin-v$VERSION.apk"
"$TOOLS/apksigner" sign --ks "$ROOT/skin.jks" --ks-pass "file:$PASS" --v4-signing-enabled false --out "$APK" "$OUT/unsigned.apk"
"$TOOLS/apksigner" verify --verbose "$APK" | grep -E 'Verifies|v[23] scheme'
ls -l "$APK"
