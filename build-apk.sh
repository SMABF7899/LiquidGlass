#!/usr/bin/env bash
set -euo pipefail
if [ -z "${ANDROID_HOME:-}" ] && [ -z "${ANDROID_SDK_ROOT:-}" ]; then
  echo "Set ANDROID_HOME to your Android SDK path first" >&2
  exit 1
fi
if [ -x ./gradlew ]; then
  GRADLE=./gradlew
else
  GRADLE=gradle
fi
"$GRADLE" :icon-engine:test :icon-processing:testDebugUnitTest :app:assembleDebug
ls -1 app/build/outputs/apk/debug/*.apk
