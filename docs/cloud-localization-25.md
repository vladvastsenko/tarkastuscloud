# Tarkastus Cloud: 25-language release gate

The Cloud selector and both Android modules use the same release set: EN, FI,
RU, ET, SV, NB, DA, IT, FR, ES, DE, PL, LT, LV, NL, PT, CS, SK, HU, RO, BG, HR,
SL, EL and UK. Bokmål is `nb` in Android and `no-NO` in Google Play metadata.
Portuguese UI uses European Portuguese. Language is not a country profile.

The expansion resources formerly staged under `localization/staged` now live
in the Android source sets. Runtime labels outside XML include the report
presets, standard/custom/combined PDF labels, photo categories, checklist
and measurements, follow-up, plan markup, PDF status, and cloud/backup/
subscription screens. Saved languages remain the same two-letter IDs;
choosing a UI language does not update saved PDF languages, dates, numeric
values, addresses, backups or existing exports. Cloud has no Icelandic
selector; existing unsupported document codes keep their previous fallback.

Run `python3 scripts/check-cloud-locales.py --require-all` to validate registry
and packaging parity, string keys, array counts, formatter arguments, PDF
caption dictionaries, and Play draft limits. The Suite CI also runs Android
instrumentation and keeps the reports and emulator screenshots. Testing pixels,
fonts and flows on an emulator does not replace checking a physical phone.

Google Play listing copy is a set of drafts. The localization work does not
publish it or a website, build a release APK/AAB, or change Premium, ads,
Firebase, Drive access or signing.
