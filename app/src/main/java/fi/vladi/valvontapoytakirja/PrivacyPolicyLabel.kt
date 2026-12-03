package fi.vladi.valvontapoytakirja

internal fun privacyPolicyLabel(language: String): String = when(language) {
    "fi" -> "Tietosuojaseloste"
    "sv" -> "Integritetspolicy"
    "nb" -> "Personvernerklæring"
    "da" -> "Privatlivspolitik"
    "et" -> "Privaatsuspoliitika"
    "lv" -> "Privātuma politika"
    "lt" -> "Privatumo politika"
    "ru" -> "Политика конфиденциальности"
    "fr" -> "Politique de confidentialité"
    "es" -> "Política de privacidad"
    "it" -> "Informativa sulla privacy"
    "de" -> "Datenschutzerklärung"
    "pl" -> "Polityka prywatności"
    else -> "Privacy policy"
}
