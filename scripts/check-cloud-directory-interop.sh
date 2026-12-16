#!/usr/bin/env bash
set -euo pipefail
android="$(pwd)"
ios="$(realpath "$1")"
shift
reference="$android/app/src/test/resources/cloud-directory/records-v1.json"
cmp "$reference" "$ios/tests/fixtures/cloud-directory/records-v1.json"
(cd "$ios" && bash scripts/check_cloud_directory_transfer.sh)
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
python3 - "$ios/TarkastusCloud/Models/InspectionReport.swift" "$tmp/NativeCloudDirectory.swift" <<'PY'
import re
import sys
from pathlib import Path
src = Path(sys.argv[1]).read_text(encoding="utf-8")
blocks = []
for name in ("SignatureStroke", "SignaturePoint", "InspectorProfile",
             "CustomerProfile", "CustomerSite", "SiteFieldDefinition"):
    pattern = r"^struct " + name + r": Codable, Equatable \{.*?^\}"
    matches = re.findall(pattern, src, flags=re.MULTILINE | re.DOTALL)
    if len(matches) != 1:
        raise SystemExit(f"cannot identify the checked-in definition of {name}")
    blocks.append(matches[0])
Path(sys.argv[2]).write_text("import Foundation\n\n" + "\n\n".join(blocks) + "\n", encoding="utf-8")
PY
swiftc "$tmp/NativeCloudDirectory.swift" "$ios/TarkastusCloud/Migration/CloudDirectoryTransfer.swift" \
    "$android/tests/cloud-directory/KotlinToSwift.swift" -o "$tmp/kotlin-to-swift"
swift_output="$tmp/cloud-swift-records.json"
kotlin_output="$tmp/cloud-kotlin-records.json"
"$tmp/kotlin-to-swift" emit "$reference" "$swift_output"
test -s "$swift_output"
CLOUD_DIRECTORY_CONFORMANCE_IN="$swift_output" CLOUD_DIRECTORY_CONFORMANCE_OUT="$kotlin_output" "$@"
test -s "$kotlin_output"
echo "Verified: Kotlin validator decoded and normalized the actual Swift-emitted synthetic bytes."
"$tmp/kotlin-to-swift" verify "$reference" "$kotlin_output"
