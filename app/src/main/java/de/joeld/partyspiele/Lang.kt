package de.joeld.partyspiele

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import java.util.Locale

internal enum class GameLanguage(val tag: String, val label: String, val locale: Locale) {
    GERMAN("de", "Deutsch", Locale.GERMAN),
    ENGLISH("en", "English", Locale.ENGLISH),
    ITALIAN("it", "Italiano", Locale.ITALIAN);

    fun asset(path: String = ""): String = if (path.isEmpty()) tag else "$tag/$path"

    fun format(text: String, vararg args: Any): String = String.format(locale, text, *args)

    companion object {
        fun fromTag(tag: String): GameLanguage? =
            entries.firstOrNull { it.tag == Locale.forLanguageTag(tag).language }

        fun resolve(chosen: String, system: List<String>): GameLanguage =
            fromTag(chosen) ?: system.firstNotNullOfOrNull(::fromTag) ?: GERMAN
    }
}

internal object AppLocale {
    private const val KEY = "app_locale"

    private fun prefs(context: Context) = context.getSharedPreferences("language", Context.MODE_PRIVATE)

    fun languageOf(context: Context): GameLanguage =
        GameLanguage.fromTag(context.resources.configuration.locales[0]?.toLanguageTag().orEmpty()) ?: GameLanguage.GERMAN

    fun choice(context: Context): GameLanguage? {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales[0]?.toLanguageTag()
        } else {
            prefs(context).getString(KEY, null)
        }
        return tag?.let(GameLanguage::fromTag)
    }

    fun localizedContext(base: Context): Context {
        val system = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            base.getSystemService(LocaleManager::class.java).systemLocales
        } else {
            base.resources.configuration.locales
        }
        val language = GameLanguage.resolve(choice(base)?.tag.orEmpty(), system.toLanguageTags().split(','))
        // Override only the locale, so orientation, dark mode and other settings still follow the device.
        return base.createConfigurationContext(Configuration().apply { setLocale(language.locale) })
    }

    fun choose(activity: MainActivity, language: GameLanguage?) {
        val tag = language?.tag.orEmpty()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // The platform persists the choice, syncs its App Languages screen and recreates the activity.
            activity.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            prefs(activity).edit().putString(KEY, tag).apply()
            activity.recreate()
        }
    }
}

@Composable
internal fun currentGameLanguage(): GameLanguage = AppLocale.languageOf(LocalContext.current)

@Composable
fun tr(@StringRes id: Int, vararg args: Any): String {
    val text = stringResource(id)
    return if (args.isEmpty()) text else currentGameLanguage().format(text, *args)
}
