#!/usr/bin/env bash
set +e
gradle :app:connectedDebugAndroidTest --no-daemon -PofflinePreview=false -PpremiumCheckout=false -PcloudDeveloperTest=true -PproductionAds=false -Pandroid.testInstrumentationRunnerArguments.class=fi.vladi.valvontapoytakirja.CloudPhotoReturnFlowTest
rc=$?
if [ "$BASELINE" = true ]; then
  test "$rc" -ne 0 && grep -R -Fq 'Report editor closed after external activity restoration' app/build/outputs/androidTest-results
else
  test "$rc" -eq 0
fi
