#!/usr/bin/env bash
# Android SDK command-line build. No project plugins or network permissions.
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?set ANDROID_HOME}}"
platform="$sdk/platforms/android-35/android.jar"
bt="$sdk/build-tools/35.0.0"
if [[ ! -f "$platform" || ! -x "$bt/d8" ]]; then
  "$sdk/cmdline-tools/latest/bin/sdkmanager" "platforms;android-35" "build-tools;35.0.0"
fi
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp"/{classes,tests,gen,dex} out
javac --release 8 -encoding UTF-8 -d "$tmp/tests" src/Snapshot.java tests/SnapshotTest.java
java -cp "$tmp/tests" com.yujih09168.studia.timer.SnapshotTest
"$bt/aapt2" compile --dir res -o "$tmp/res.zip"
"$bt/aapt2" link -o "$tmp/shell.apk" -I "$platform" --manifest AndroidManifest.xml \
    --java "$tmp/gen" --min-sdk-version 26 --target-sdk-version 35 "$tmp/res.zip"
javac --release 8 -encoding UTF-8 -cp "$platform" -d "$tmp/classes" \
    src/*.java "$tmp"/gen/com/yujih09168/studia/timer/R.java
jar cf "$tmp/code.jar" -C "$tmp/classes" .
"$bt/d8" --release --lib "$platform" --min-api 26 --output "$tmp/dex" "$tmp/code.jar"
zip -jq "$tmp/shell.apk" "$tmp/dex/classes.dex"
"$bt/zipalign" -f 4 "$tmp/shell.apk" "$tmp/aligned.apk"
# Test signing only. Future releases can specify a persistent keystore outside the project.
if [[ -z "${WIDGET_KEYSTORE:-}" ]]; then
    WIDGET_KEYSTORE="$tmp/test.jks"
    export WIDGET_STORE_PASSWORD="$(openssl rand -hex 24)"
    keytool -genkeypair -keystore "$WIDGET_KEYSTORE" -alias studia-widget -keyalg RSA -keysize 3072 \
        -validity 10000 -storepass:env WIDGET_STORE_PASSWORD -keypass:env WIDGET_STORE_PASSWORD \
        -dname "CN=Studia Timer Test"
fi
apk=out/Studia-Widget.apk
"$bt/apksigner" sign --ks "$WIDGET_KEYSTORE" --ks-pass env:WIDGET_STORE_PASSWORD --out "$apk" "$tmp/aligned.apk"
"$bt/apksigner" verify --verbose --print-certs "$apk"
"$bt/aapt2" dump badging "$apk" > "$tmp/info"
grep -E '^(package:|sdkVersion:|targetSdkVersion:|launchable-activity:)' "$tmp/info"
grep -E '^uses-permission' "$tmp/info"
if [[ $(grep -c '^uses-permission' "$tmp/info") != 1 ]] || ! grep -q "^uses-permission: name='android.permission.POST_NOTIFICATIONS'" "$tmp/info"; then
    echo "Expected only the notification permission"; exit 1
fi
unzip -tq "$apk"
sha256sum "$apk"
