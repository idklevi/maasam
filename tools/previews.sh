#!/bin/bash
# Repaints the widget picker's preview images. Needs one running emulator or device, or ANDROID_SERIAL.
set -e
cd "$(dirname "$0")/.."
app=io.github.idklevi.maasam
./gradlew -q installDebug
adb shell am start -W -n $app/.DevActivity > /dev/null
sleep 3
adb exec-out run-as $app tar -c -C files/previews . | tar -x -C app/src/main/res
