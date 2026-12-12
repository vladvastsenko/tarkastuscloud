# Tarkastus Cloud

## Premium without a Tarkastus account

Cloud opens directly after language and the guide reminder. Google Play buys/restores
`tarkastus_cloud_premium` (base plan `monthly`); the app does not load Firebase or register
a Tarkastus account. A completed purchase must be signed by Play and acknowledged.
Enable actual checkout explicitly with `-PpremiumCheckout=true` and the Cloud Play
Console public RSA key in `-PcloudPlayLicenseKey=...`. Configure the matching
subscription/base plan and a Play test track before exercising purchase, restore and refund.
Private signed debug builds use `-PcloudDeveloperTest=true -PpremiumCheckout=false`:
no signup, real payment or production ads. Do not distribute that build in Play.

A confirmed online purchase provides up to seven days of local offline work, not
a promise that the subscription remains active for seven more days. A completed
Play check with no active purchase revokes it; network failures do not extend it.
Drive needs a fresh online entitlement and Android file picker grants. Users choose
the shared and personal folders again after upgrading from the retired account flow;
ordinary reports and photos stay on the device. Shared folders expose only finished
PDFs; the offline installation trial does not unlock Drive. Local personal ZIP is
available in Free. Old Firebase server source remains historical and unmodified;
no server accounts or data are removed by this update.



Independent Android project. Source baseline: valvontapoytakirja/auth-registration, 80f845a203da9ed0484ce597426a5f9b10156756 (0.6.24-test).

Import in progress. No APK build until explicitly requested. Separate Firebase configuration required.
