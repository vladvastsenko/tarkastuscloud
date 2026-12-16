#!/usr/bin/env bash
set -euo pipefail
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
classes=fi.vladi.valvontapoytakirja.CloudLocalPdfSaveFlowTest
tasks=(:app:connectedDebugAndroidTest)
if [[ "$CLOUD_TEST_SDK" == 36 ]]; then
    classes+=,fi.vladi.valvontapoytakirja.CloudPlayOnlyFlowTest
    tasks+=(:app:testDebugUnitTest)
fi
args=(--no-daemon -PofflinePreview=false -PpremiumCheckout=false -PcloudDeveloperTest=true -PproductionAds=false)
fallback=()
run_gradle() {
    if gradle "${fallback[@]}" "${args[@]}" "$@" 2>&1 | tee "$tmp/gradle.log"; then return 0; fi
    if [[ ${#fallback[@]} == 0 ]] && grep -q 'error_prone_annotations-2.11.0.jar.*429' "$tmp/gradle.log"; then
        source .github/scripts/cloud-ci-pinned-annotation.sh
        prepare_cloud_annotation_fallback "$tmp"
        fallback=(--init-script "$tmp/only-annotations.gradle")
        gradle "${fallback[@]}" "${args[@]}" "$@"
    else
        return 1
    fi
}
# Old managed external-storage mounts establish runtime storage rights when a process
# starts. Grant before Android launches the runner/target instead of during a test.
if (( CLOUD_TEST_SDK <= 28 )); then
    run_gradle :app:installDebug
    adb shell pm grant fi.vladi.tarkastuscloud android.permission.READ_EXTERNAL_STORAGE
    adb shell pm grant fi.vladi.tarkastuscloud android.permission.WRITE_EXTERNAL_STORAGE
    adb shell am force-stop fi.vladi.tarkastuscloud
    adb shell ls -ld /sdcard /sdcard/Download || true
fi
run_gradle "${tasks[@]}" "-Pandroid.testInstrumentationRunnerArguments.class=$classes"
