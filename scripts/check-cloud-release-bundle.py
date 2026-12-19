#!/usr/bin/env python3
"""Verify manifest identity and ELF load segment alignment from a Cloud bundle."""
import json
import struct
import sys
import xml.etree.ElementTree as ET
import zipfile

bundle, manifest_path, config_path = sys.argv[1:4]
version_code, version_name = sys.argv[4:] or ("19", "0.1.18")
android = "{http://schemas.android.com/apk/res/android}"
root = ET.parse(manifest_path).getroot()
app = root.find("application")
sdk = root.find("uses-sdk")
assert root.get("package") == "fi.vladi.tarkastuscloud"
assert root.get(android + "versionCode") == version_code
assert root.get(android + "versionName") == version_name
assert sdk.get(android + "minSdkVersion") == "26"
assert sdk.get(android + "targetSdkVersion") == "36"
assert app.get(android + "debuggable", "false") == "false"
assert app.get(android + "testOnly", "false") == "false"
assert app.get(android + "allowBackup") == "false"
assert app.get(android + "usesCleartextTraffic") == "false"
assert any(m.get(android + "name") == "com.google.android.gms.ads.APPLICATION_ID" and
           m.get(android + "value") == "ca-app-pub-5274592019802045~8397178305"
           for m in app.findall("meta-data"))

if version_code == "20":
    with open(config_path, encoding="utf-8") as file:
        dims = json.load(file)["optimizations"]["splitsConfig"]["splitDimension"]
    assert any(d.get("value") == "LANGUAGE" and d.get("negate") is True for d in dims), (
        "Play must install every language for offline or independent in-app switching"
    )

def verify_elf(data, name):
    assert data[:4] == b"\x7fELF" and data[4] == 2, name
    endian = {1: "<", 2: ">"}[data[5]]
    offset, = struct.unpack_from(endian + "Q", data, 32)
    size, count = struct.unpack_from(endian + "HH", data, 54)
    assert size >= 56 and count > 0 and offset + size * count <= len(data), name
    loads = 0
    for i in range(count):
        fields = struct.unpack_from(endian + "IIQQQQQQ", data, offset + i * size)
        kind, _, file_offset, vaddr, _, _, _, alignment = fields
        if kind == 1:  # PT_LOAD
            assert alignment >= 16384, (name, alignment)
            assert file_offset % 16384 == vaddr % 16384, name
            loads += 1
    assert loads, name

with zipfile.ZipFile(bundle) as z:
    libs = [n for n in z.namelist() if len(n.split("/")) >= 4
            and n.split("/")[1] == "lib" and n.endswith(".so")]
    abis = {n.split("/")[2] for n in libs}
    print("Bundle native ABIs:", ", ".join(sorted(abis)) or "(none)")
    if libs:
        with open(config_path, encoding="utf-8") as file:
            assert "PAGE_ALIGNMENT_16K" in file.read(), "Expected an AAB requesting 16 KB ZIP alignment"
        if "armeabi-v7a" in abis:
            assert "arm64-v8a" in abis, "32-bit ARM without matching 64-bit ARM"
        if "x86" in abis:
            assert "x86_64" in abis, "x86 without matching x86_64"
        for name in libs:
            if name.split("/")[2] in {"arm64-v8a", "x86_64"}:
                verify_elf(z.read(name), name)
                print("Verified 16 KB PT_LOAD alignment:", name)
print("Cloud package, API, version, production manifest and bundle alignment verified.")
