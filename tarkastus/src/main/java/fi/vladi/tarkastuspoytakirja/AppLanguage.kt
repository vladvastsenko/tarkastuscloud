package fi.vladi.tarkastuspoytakirja

import android.content.Context
import java.util.Locale

/** Device-local UI language, shared by both report activities. */
object AppLanguage {
    private const val PREFS = "tarkastus_cloud_language"
    private const val KEY = "ui_language"
    val options = listOf(
        "en" to "English", "fi" to "Suomi", "ru" to "Русский", "et" to "Eesti",
        "sv" to "Svenska", "nb" to "Norsk", "da" to "Dansk", "it" to "Italiano",
        "fr" to "Français", "es" to "Español", "de" to "Deutsch", "pl" to "Polski",
        "lt" to "Lietuvių", "lv" to "Latviešu",
        "nl" to "Nederlands",
        "pt" to "Português",
        "cs" to "Čeština",
        "sk" to "Slovenčina",
        "hu" to "Magyar",
        "ro" to "Română",
        "bg" to "Български",
        "hr" to "Hrvatski",
        "sl" to "Slovenščina",
        "el" to "Ελληνικά",
        "uk" to "Українська",
    )
    val supported = options.map { it.first }.toSet()
    fun label(code: String): String = options.firstOrNull { it.first == code }?.second ?: "English"

    fun flaggedLabel(code: String): String = "${when (code) {
        "en" -> "🇬🇧"; "fi" -> "🇫🇮"; "sv" -> "🇸🇪"; "nb" -> "🇳🇴"
        "da" -> "🇩🇰"; "et" -> "🇪🇪"; "lv" -> "🇱🇻"; "lt" -> "🇱🇹"
        "ru" -> "🇷🇺"; "fr" -> "🇫🇷"; "es" -> "🇪🇸"; "it" -> "🇮🇹"
        "de" -> "🇩🇪"; "pl" -> "🇵🇱"
        "nl" -> "🇳🇱"
        "pt" -> "🇵🇹"
        "cs" -> "🇨🇿"
        "sk" -> "🇸🇰"
        "hu" -> "🇭🇺"
        "ro" -> "🇷🇴"
        "bg" -> "🇧🇬"
        "hr" -> "🇭🇷"
        "sl" -> "🇸🇮"
        "el" -> "🇬🇷"
        "uk" -> "🇺🇦"
        else -> "🌐"
    }} ${label(code)}"

    fun selected(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "en")?.takeIf { it in supported } ?: "en"

    fun hasSelection(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).contains(KEY)

    fun save(context: Context, language: String) {
        require(language in supported)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, language).apply()
    }

    fun wrap(context: Context, language: String = selected(context)): Context {
        val configuration = android.content.res.Configuration(context.resources.configuration)
        val code = language
        configuration.setLocale(Locale.forLanguageTag(if (code == "pt") "pt-PT" else code))
        return context.createConfigurationContext(configuration)
    }
}
