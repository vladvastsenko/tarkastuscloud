# Tarkastus Cloud: 25-language release gate

Baseline: Cloud `ba6ab9f` (release/cloud-play-readiness), Pro `9c50354` (main, read-only). Cloud currently exposes `en fi ru et sv nb da it fr es de pl lt lv`. The user requested `nl pt cs sk hu ro bg hr sl el uk` in addition. Pro has Icelandic instead of Dutch; do not activate Icelandic in Cloud or touch Pro. The Android resource code for Bokmål remains `nb`; Google Play maps it to `no-NO`. Use European Portuguese for the new Portuguese copy.

## What is staged and what is not

- Inactive resource drafts under `localization/staged` are not packaged. Cross-check both modules (293 + 130 XML strings). For equivalent Pro translations, English source is identical for 416 keys; adapt the five Cloud-specific labels and two older-Android save strings instead of inheriting product names or behavior. All quoted reports must still be reviewed in context.
- Google Play copy (25 locales) is under `docs/google-play/localization`; no screenshots or listing have been published. Do not promise that the new locales are live.
- The custom PDF picker and app settings share the active locale registry. The selected PDF language remains stored separately, untouched by changing UI language.
- Cloud does not inherit Pro's country profile or statutory construction checks. Do not infer the report country from language. Use the explicitly chosen presentation locale only for formatted output; never rewrite persisted dates, decimal values, address fields, or backup metadata when the display locale changes.

## Checks before turning on new locales

1. Complete runtime labels beyond Android XML: standard PDF labels and report types, photo categories, checklist and measurement labels, follow-up, collection labels, plan editing/markup, freeform labels and template exchange, sign-in/account deletion, subscriptions, backup/Drive, first-launch and privacy. Review fallback strings individually and store technical term decisions. Verification of placeholder positions is not review of translation meaning.
2. Run `python3 scripts/check-cloud-locales.py` and the existing Plan audit CI. Activate only after testing; then `python3 scripts/check-cloud-locales.py --require-all` must succeed. Audit plural categories for languages whose resource strings currently hard-code counts; preserve numeric format signatures. Keep explicit locale independent of country.
3. Render regular, custom and combined PDFs on Android using the native renderer; verify actual headings, captions, combined-cover language independent of body, accents (Č/Ő/Ș/Ž), Bulgarian and Ukrainian Cyrillic (Ґ/Є/І/Ї) and Greek. Test long titles, photo captions, plan labels, signatures, repeated headers and page counts. Assert non-empty visible output and preserved report text, not just file existence. Source fields and existing PDFs must not change after switching UI language.
4. Restore historical ZIP, reopen and re-export an older report with and without a recorded PDF locale. Check ordinary, custom and combined reports. Emulator coverage does not replace testing phone/tablet/foldable: portrait/landscape, dark/light, large font and long Finnish/German/Hungarian strings.
5. After app verification, update only Cloud site and manual with all locale routes, FAQ, feature and Premium descriptions, privacy and account-deletion guidance. Validate lang tags, menu parity, localized links and EN fallback; leave shared Pro routes and pages alone. Published legal text must match actual app behavior.
6. No release APK/AAB or store publication from this work. No changes to trademarked product names, ads cadence, price, Premium, production Firebase, AdMob, UMP, Drive access or signing.
