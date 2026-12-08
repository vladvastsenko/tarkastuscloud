"""Static Cloud locale checks; do not infer translation or PDF render quality."""
from collections import Counter
import argparse
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MODULES = ("app", "tarkastus")
CURRENT = frozenset("en fi sv nb da et lv lt ru fr es it de pl".split())
ADDITIONAL = frozenset("nl pt cs sk hu ro bg hr sl el uk".split())
TARGET = CURRENT | ADDITIONAL
QUANTITIES = {"zero", "one", "two", "few", "many", "other"}
FORMAT = re.compile(r"%%|%n|%(?:(\d+)\$)?([-#+ 0,(<]*)\d*(?:\.\d+)?([tT][a-zA-Z]|[bBhHsScCdoxXeEfgGaA])\b")

def check(condition, message):
    if not condition:
        raise ValueError(message)

def fields(text):
    """Match Java/Android formatter arguments, preserving multiplicity."""
    result = Counter()
    implicit, last = 0, None
    for match in FORMAT.finditer(text):
        if match[0] in ("%%", "%n"):
            continue
        index, flags, kind = match.groups()
        if "<" in flags:
            check(last is not None, f"invalid relative formatter in {text!r}")
            index = last
        elif index is not None:
            index = int(index)
        else:
            implicit += 1
            index = implicit
        last = index
        result[index, kind] += 1
    return result

def read_xml(path):
    root = ET.parse(path).getroot()
    check(root.tag == "resources", f"{path}: expected resources")
    result = {}
    for element in root:
        kind = element.tag
        if kind == "item":
            kind = element.get("type")
        if kind not in {"string", "string-array", "plurals"}:
            continue
        name = element.get("name")
        key = (kind, name)
        check(name and key not in result, f"{path}: missing or duplicate key {key}")
        if element.get("translatable") == "false":
            result[key] = None
        elif kind == "string":
            result[key] = {"value": "".join(element.itertext())}
        else:
            entries = {}
            for i, item in enumerate(element):
                quantity = item.get("quantity") if kind == "plurals" else i
                check(item.tag == "item" and quantity not in entries, f"{path}: bad item in {name}")
                entries[quantity] = "".join(item.itertext())
            if kind == "plurals":
                check("other" in entries and entries.keys() <= QUANTITIES, f"{path}: invalid plurals {name}")
            result[key] = entries
    return result

def compare(base, candidate, path):
    expected = {key for key, value in base.items() if value is not None}
    check(candidate.keys() == expected,
          f"{path}: missing {sorted(expected - candidate.keys())}; extra {sorted(candidate.keys() - expected)}")
    for key, variants in candidate.items():
        check(variants is not None, f"{path}: marked non-translatable: {key}")
        original = base[key]
        if key[0] != "plurals":
            check(variants.keys() == original.keys(), f"{path}: changed array length: {key}")
        for variant, value in variants.items():
            reference = original[variant] if variant in original else original["other"]
            check(not reference.strip() or bool(value.strip()), f"{path}: blank {key}/{variant}")
            check(fields(reference) == fields(value), f"{path}: formatter mismatch {key}/{variant}")
    return len(expected)

PLAY = {
    "en": "en-GB", "fi": "fi-FI", "ru": "ru-RU", "et": "et", "sv": "sv-SE",
    "nb": "no-NO", "da": "da-DK", "it": "it-IT", "fr": "fr-FR", "es": "es-ES",
    "de": "de-DE", "pl": "pl-PL", "lt": "lt", "lv": "lv",
    "nl": "nl-NL", "pt": "pt-PT", "cs": "cs-CZ", "sk": "sk", "hu": "hu-HU",
    "ro": "ro", "bg": "bg", "hr": "hr", "sl": "sl", "el": "el-GR", "uk": "uk",
}

def check_play_drafts():
    check(PLAY.keys() == TARGET, "Play drafts do not match expansion locales")
    base = ROOT / "docs/google-play/localization"
    limits = {"title.txt": 30, "short-description.txt": 80, "full-description.txt": 4000}
    for code, locale in PLAY.items():
        for filename, limit in limits.items():
            value = (base / locale / filename).read_text(encoding="utf-8").rstrip("\n")
            check(bool(value.strip()) and len(value) <= limit, f"Play {locale}/{filename}: {len(value)} chars")
        lines = (base / locale / "screenshot-headlines.txt").read_text(encoding="utf-8").splitlines()
        check(len(lines) == (5 if code in ADDITIONAL else 8) and all(line.strip() for line in lines),
              f"Play {locale}: missing screenshot headlines")
    print(f"Google Play: {len(PLAY)} draft locales, field limits and headline count verified")

def main(require_all):
    source = ROOT / "tarkastus/src/main/java/fi/vladi/tarkastuspoytakirja/AppLanguage.kt"
    registry = source.read_text(encoding="utf-8").split("val options", 1)[1].split("val supported", 1)[0]
    codes = re.findall(r'"([a-z]{2})"\s+to\s+"', registry)
    active = set(codes)
    check(len(codes) == len(active) and CURRENT <= active <= TARGET, f"invalid active locale registry: {codes}")
    check(not require_all or active == TARGET, f"activation incomplete: {sorted(TARGET - active)}")
    invariant_strings = {"app_name", "pro", "settings_logo", "report_inspector_title", "inspector_heading_localized"}
    for module in MODULES:
        root = ROOT / module / "src/main/res"
        names = ("strings.xml", "cloud_locale_ui.xml", "trial_strings.xml") if module == "app" else ("strings.xml", "cloud_locale_ui.xml")
        for filename in names:
            base = read_xml(root / "values" / filename)
            english = read_xml(root / "values-en" / filename)
            for language in sorted(TARGET - {"fi"}):
                packaged = root / f"values-{language}" / filename
                check(packaged.is_file() == (language in active), f"{packaged}: packaging disagrees with locale registry")
                if language in active:
                    values = read_xml(packaged)
                    compare(base, values, packaged)
                    if language in ADDITIONAL:
                        unchanged = [key for key, value in values.items()
                                     if key[0] == "string" and key[1] not in invariant_strings and value == english.get(key)]
                        check(not unchanged, f"{packaged}: unexpected unchanged English strings: {unchanged}")
            print(f"{module}/{filename}: {len(base)} base keys, {len(active)} packaged locales")
    base = ROOT / "app/src/main/java/fi/vladi/valvontapoytakirja"
    dictionaries = (("CustomReportLabels.kt", 36), ("CustomPhotoLayout.kt", 4), ("CustomTemplateTransfer.kt", 3))
    for filename, count in dictionaries:
        source = (base / filename).read_text(encoding="utf-8")
        rows = re.findall(r'"([a-z]{2})"\s+to\s+"([^"\n]*\|[^"\n]*)"', source)
        entries = dict(rows)
        check(len(rows) == len(entries) and active <= entries.keys() <= TARGET,
              f"{filename}: active locale coverage mismatch")
        check(all(len(v.split("|")) == count for v in entries.values()), f"{filename}: wrong field count")
    pdf_dir = ROOT / "tarkastus/src/main/java/fi/vladi/tarkastuspoytakirja/pdf"
    legacy = (pdf_dir / "PdfLabels.kt").read_text(encoding="utf-8")
    keys = set(re.findall(r'^        "([^"]+)" to listOf\(', legacy, re.M))
    extra = (pdf_dir / "AdditionalCloudPdfCaptions.kt").read_text(encoding="utf-8")
    rows = re.findall(r'^        "([a-z]{2})" to mapOf\(\n([\s\S]*?)^        \),$', extra, re.M)
    check(frozenset(l for l, _ in rows) == ADDITIONAL and len(rows) == len(ADDITIONAL),
          "PDF caption languages incomplete")
    for language, data in rows:
        names = re.findall(r'^            "([^"]+)" to "[^"]+",$', data, re.M)
        check(set(names) == keys and len(names) == len(keys), f"PDF captions for {language} incomplete")
    print(f"Standard PDF: {len(keys)} captions available for {len(rows)} additional locales")
    shared = pdf_dir.parent
    bundle = (shared / "ReportCollectionLabels.kt").read_text(encoding="utf-8")
    bundle_rows = re.findall(r'^    "([a-z]{2})" to "([^"]+)",?$', bundle, re.M)
    check(len(bundle_rows) == len(TARGET) and {code for code, _ in bundle_rows} == TARGET,
          "combined PDF locale coverage incomplete")
    check(all(len(x.split("|")) == 14 and all(x.split("|")) for _, x in bundle_rows),
          "combined PDF label count")
    for filename, mapper, size in [
        ("PlanLabels.kt", "PlanLabels", 9),
        ("PlanEditLabels.kt", "PlanEditLabels", 4),
        ("PlanEditLabels.kt", "PlanCardLabels", 4),
    ]:
        source = (shared / "plans" / filename).read_text(encoding="utf-8")
        rows = re.findall(r'^    "([a-z]{2})"(?:, "no")? -> ' + mapper + r'\((.+)\)$', source, re.M)
        # English is the default branch; it must never count as a pending translation.
        check(len(rows) == len(TARGET - {"en"}) and {code for code, _ in rows} == TARGET - {"en"},
              f"{mapper}: incomplete locale coverage")
        check(all(len(re.findall(r'"[^"]+"', fields)) == size for _, fields in rows),
              f"{mapper}: wrong field count")
    print("Combined PDF and plan labels available for all 25 locales")
    check_play_drafts()
    print("Static locale checks passed; semantic review and native PDF/device rendering are separate.")

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--require-all", action="store_true", help="fail unless all 25 languages are active")
    try:
        main(parser.parse_args().require_all)
    except (ValueError, ET.ParseError, OSError) as exc:
        sys.exit(str(exc))
