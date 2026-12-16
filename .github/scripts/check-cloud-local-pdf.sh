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
args=("${tasks[@]}" --no-daemon -PofflinePreview=false -PpremiumCheckout=false -PcloudDeveloperTest=true -PproductionAds=false
    "-Pandroid.testInstrumentationRunnerArguments.class=$classes")
if gradle "${args[@]}" 2>&1 | tee "$tmp/gradle.log"; then exit 0; fi
if grep -q 'error_prone_annotations-2.11.0.jar.*429' "$tmp/gradle.log"; then
    source .github/scripts/cloud-ci-pinned-annotation.sh
    prepare_cloud_annotation_fallback "$tmp"
    gradle --init-script "$tmp/only-annotations.gradle" "${args[@]}"
else
    exit 1
fi
