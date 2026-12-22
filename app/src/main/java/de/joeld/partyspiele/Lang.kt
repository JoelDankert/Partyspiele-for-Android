package de.joeld.partyspiele

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** App language: texts come from `values-*`, word lists from `assets/<code>`. */
object Lang {
    val names = listOf(
        "de" to "Deutsch", "en" to "English", "es" to "Español", "fr" to "Français",
        "it" to "Italiano", "pl" to "Polski", "pt" to "Português",
    )
    var res: Resources? by mutableStateOf(null)
        private set
    private var active = ""

    /** The chosen language, else the first supported system language, else English. */
    fun resolve(chosen: String, system: List<String>): String {
        val known = names.map { it.first }
        return chosen.takeIf { it in known } ?: system.firstOrNull { it in known } ?: "en"
    }

    fun init(c: Context) {
        val sys = Resources.getSystem().configuration.locales
        apply(c.applicationContext, resolve(Prefs.lang.value, List(sys.size()) { sys[it].language }))
    }

    fun choose(c: Context, code: String) {
        Prefs.setLang(code)
        init(c)
    }

    private fun apply(app: Context, code: String) {
        if (code == active) return
        val conf = Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(code)) }
        Words.load(app, code)
        Draw.scope = if (code == "de") "" else "$code:"
        res = app.createConfigurationContext(conf).resources
        if (active.isEmpty()) Prefs.loadCategories()
        active = code
    }
}

@Composable
fun tr(@StringRes id: Int, vararg args: Any): String {
    val r = Lang.res ?: return ""
    return if (args.isEmpty()) r.getString(id) else r.getString(id, *args)
}
