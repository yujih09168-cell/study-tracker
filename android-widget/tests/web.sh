#!/usr/bin/env bash
# Disposable test phone, local study page, no account or external data.
set -eu
export PATH="$ANDROID_HOME/platform-tools:$PATH"
adb shell settings put system screen_off_timeout 600000
adb shell dumpsys package com.android.chrome | grep 'versionName=' | head
python3 -m http.server 8010 --bind 127.0.0.1 > /tmp/http-log 2>&1 &
server=$!
trap 'kill "$server"; tail /tmp/http-log' EXIT
adb reverse tcp:8010 tcp:8010
adb shell 'echo "chrome --disable-fre --no-first-run --no-default-browser-check" > /data/local/tmp/chrome-command-line'
adb shell am set-debug-app --persistent com.android.chrome
adb shell am force-stop com.android.chrome
adb shell am start -W -a android.intent.action.VIEW -d http://127.0.0.1:8010/index.html -p com.android.chrome
adb forward tcp:9222 localabstract:chrome_devtools_remote
sleep 5
adb shell locksettings set-disabled false
node android-widget/tests/web.cjs
