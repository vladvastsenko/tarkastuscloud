#!/usr/bin/env bash
set -u -o pipefail
tests=fi.vladi.valvontapoytakirja.CloudPhotoSystemLaunchTest
if [ "$DELIVERED_SOURCE" != true ]; then
  tests="$tests,fi.vladi.valvontapoytakirja.CloudPhotoReturnFlowTest"
fi
for attempt in 1 2 3; do
  gradle :app:connectedDebugAndroidTest --no-daemon -PofflinePreview=false -PpremiumCheckout=false -PcloudDeveloperTest=true -PproductionAds=false "-Pandroid.testInstrumentationRunnerArguments.class=$tests" 2>&1 | tee "$RUNNER_TEMP/cloud-native-photo-test.log"
  rc=${PIPESTATUS[0]}
  if [ "$rc" -eq 0 ] || ! grep -Fq 'status code 429' "$RUNNER_TEMP/cloud-native-photo-test.log"; then break; fi
  sleep "$((attempt * 15))"
done
adb logcat -d -s TarkastusPhoto:I AndroidRuntime:E | tee "$RUNNER_TEMP/cloud-native-photo-android.log"
if [ "$DELIVERED_SOURCE" = true ]; then
  test "$rc" -ne 0 &&
    grep -Fq 'Can only use lower 16 bits for requestCode' "$RUNNER_TEMP/cloud-native-photo-android.log"
else
  exit "$rc"
fi
