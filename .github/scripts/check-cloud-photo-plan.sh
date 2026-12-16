#!/usr/bin/env bash
set -euo pipefail
workspace=$(mktemp -d)
log="$workspace/gradle.log"
trap 'rm -rf "$workspace"' EXIT
source .github/scripts/cloud-ci-pinned-annotation.sh
args=()
classes=fi.vladi.valvontapoytakirja.CloudPhotoPlanPinFlowTest,fi.vladi.valvontapoytakirja.Android16PlanUiTest,fi.vladi.valvontapoytakirja.ScopedLocalBackupFlowTest
if [[ "${CLOUD_RUN_COMBINED:-0}" == 1 ]]; then
    classes+=,fi.vladi.valvontapoytakirja.CloudSiteFieldsFlowTest,fi.vladi.valvontapoytakirja.ReportCollectionFlowTest
fi
for attempt in 1 2 3; do
    set +e
    gradle "${args[@]}" :app:connectedDebugAndroidTest --no-daemon -PofflinePreview=true -PpremiumCheckout=false \
        -PproductionAds=false "-Pandroid.testInstrumentationRunnerArguments.class=$classes" 2>&1 | tee "$log"
    result=${PIPESTATUS[0]}
    set -e
    if [[ $result == 0 ]]; then exit 0; fi
    if [[ $attempt == 3 ]] || ! grep -Eq 'Received status code 429 from server|Too Many Requests' "$log"; then
        exit "$result"
    fi
    if [[ $attempt == 1 ]] && grep -Fq 'com/google/errorprone/error_prone_annotations/2.11.0/error_prone_annotations-2.11.0.jar' "$log"; then
        prepare_cloud_annotation_fallback "$workspace"
        args=(--init-script "$workspace/only-annotations.gradle")
    fi
    sleep $((attempt * 15))
done
