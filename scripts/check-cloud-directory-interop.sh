#!/usr/bin/env bash
set -euo pipefail
android="$(pwd)"
ios="$(realpath "$1")"
kotlin_output="$(realpath "$2")"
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
"$tmp/kotlin-to-swift" "$reference" "$kotlin_output"
