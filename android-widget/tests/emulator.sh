#!/usr/bin/env bash
set -eu
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
image='system-images;android-35;google_apis;x86_64'
sdkmanager "emulator" "$image" >/dev/null
# Limit KVM access to the ephemeral CI runner account.
if [ ! -w /dev/kvm ]; then
  if command -v setfacl >/dev/null; then
    sudo setfacl -m "u:$(whoami):rw" /dev/kvm
  else
    sudo chown "$(whoami)" /dev/kvm
  fi
fi
export ANDROID_USER_HOME="$HOME/.android"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
echo no | avdmanager create avd -n studia -k "$image" -d pixel_6 --force
if [ ! -f "$ANDROID_AVD_HOME/studia.ini" ]; then
  ini=$(find "$HOME" -type f -name studia.ini -print -quit)
  if [ -n "$ini" ]; then export ANDROID_AVD_HOME="$(dirname "$ini")"; fi
fi
avdmanager list avd
"$ANDROID_HOME/emulator/emulator" -list-avds
mkdir -p phone
"$ANDROID_HOME/emulator/emulator" -avd studia -no-audio -no-window -no-boot-anim -no-snapshot -gpu swiftshader_indirect -no-metrics > /tmp/studia-emulator.log 2>&1 &
pid=$!
trap 'adb emu kill || true' EXIT
adb start-server
for i in $(seq 120); do
    if ! kill -0 "$pid"; then tail -50 /tmp/studia-emulator.log; exit 1; fi
    if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; then break; fi
    sleep 2
done
adb shell getprop ro.build.version.release
adb shell input keyevent 82
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb install android-widget/out/Studia-Widget.apk
case "${TEST_KIND:-notification}" in
    notification) python3 -u android-widget/tests/phone.py ;;
    browser) bash android-widget/tests/web.sh ;;
    widget) python3 -u android-widget/tests/widget.py ;;
    *) echo 'Unknown test'; exit 1 ;;
esac
