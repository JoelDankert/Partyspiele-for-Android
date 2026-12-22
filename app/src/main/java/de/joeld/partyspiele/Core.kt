package de.joeld.partyspiele

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs

class Category(val id: String, val name: String, val emoji: String, val spicy: Boolean, val entries: List<Pair<String, String>>)
class Deck(val id: String, val name: String, val emoji: String, val words: List<String>)

/** Asset text format: optional header line `# id|Name|Emoji|spicy`, then one entry per line. */
object WordParser {
    fun lines(text: String): List<String> =
        text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("//") }

    private fun header(text: String): List<String> =
        text.lines().first { it.trim().startsWith("#") }.trim().removePrefix("#").split("|").map { it.trim() }

    fun category(text: String): Category {
        val h = header(text)
        val entries = lines(text).map {
            val p = it.split("|")
            p[0].trim() to p.getOrElse(1) { "" }.trim()
        }
        return Category(h[0], h[1], h[2], h.getOrNull(3) == "1", entries)
    }

    fun deck(text: String): Deck {
        val h = header(text)
        return Deck(h[0], h[1], h[2], lines(text))
    }
}

object Words {
    var imposter: List<Category> = emptyList(); private set
    var headsUp: List<Deck> = emptyList(); private set
    var pantomime: List<String> = emptyList(); private set
    var pantomimeSpicy: List<String> = emptyList(); private set
    var wwe: List<String> = emptyList(); private set
    var wweSpicy: List<String> = emptyList(); private set

    fun load(c: Context) {
        if (imposter.isNotEmpty()) return
        val am = c.assets
        fun read(p: String) = am.open(p).bufferedReader().use { it.readText() }
        imposter = am.list("imposter").orEmpty().sorted().map { WordParser.category(read("imposter/$it")) }
        headsUp = am.list("headsup").orEmpty().sorted().map { WordParser.deck(read("headsup/$it")) }
        pantomime = WordParser.lines(read("pantomime.txt"))
        pantomimeSpicy = WordParser.lines(read("pantomime_spicy.txt"))
        wwe = WordParser.lines(read("wwe.txt"))
        wweSpicy = WordParser.lines(read("wwe_spicy.txt"))
    }
}

/** Draws without repetition per key until the pool is exhausted. */
object Draw {
    private val used = HashMap<String, MutableSet<String>>()
    fun <T> pick(key: String, pool: List<T>): T {
        val u = used.getOrPut(key) { HashSet() }
        var free = pool.filter { it.toString() !in u }
        if (free.isEmpty()) { u.clear(); free = pool }
        val x = free.random()
        u += x.toString()
        return x
    }
}

/**
 * Heads-up tilt detection from the z axis of gravity (screen normal).
 * Held upright at the forehead z≈0. Screen towards floor: z<0 → DOWN (correct).
 * Screen towards ceiling: z>0 → UP (skip). Re-arms only after returning to neutral.
 */
class TiltDetector(
    private val trigger: Float = 6.5f,
    private val neutralBand: Float = 4f,
    private val smoothing: Float = 0.35f,
) {
    companion object { const val NONE = 0; const val DOWN = 1; const val UP = -1 }

    private var z = 0f
    private var started = false
    private var armed = false
    val neutral: Boolean get() = started && abs(z) < neutralBand

    fun feed(rawZ: Float): Int {
        z = if (!started) { started = true; rawZ } else z + smoothing * (rawZ - z)
        if (!armed) {
            if (abs(z) < neutralBand) armed = true
            return NONE
        }
        return when {
            z < -trigger -> { armed = false; DOWN }
            z > trigger -> { armed = false; UP }
            else -> NONE
        }
    }
}

object Prefs {
    internal lateinit var sp: SharedPreferences

    class B(private val key: String, def: Boolean) {
        var value by mutableStateOf(def)
            private set
        internal fun load() { value = sp.getBoolean(key, value) }
        fun set(v: Boolean) { value = v; sp.edit().putBoolean(key, v).apply() }
    }

    class I(private val key: String, def: Int) {
        var value by mutableStateOf(def)
            private set
        internal fun load() { value = sp.getInt(key, value) }
        fun set(v: Int) { value = v; sp.edit().putInt(key, v).apply() }
    }

    class S(private val key: String) {
        var value by mutableStateOf(emptySet<String>())
            private set
        internal fun load(def: Set<String>) { value = sp.getStringSet(key, null)?.toSet() ?: def }
        fun set(v: Set<String>) { value = v; sp.edit().putStringSet(key, v).apply() }
    }

    val sound = B("sound", true)
    val vibe = B("vibe", true)
    val impPlayers = I("imp_players", 5)
    val impCount = I("imp_count", 1)
    val impHint = B("imp_hint", true)
    val impCats = S("imp_cats")
    val impTroll = B("imp_troll", true)
    val trollAll = I("troll_all", 5)
    val trollNone = I("troll_none", 5)
    val trollExtra = I("troll_extra", 10)
    val panTime = I("pan_time", 60)
    val panWords = I("pan_words", 3)
    val panSpicy = B("pan_spicy", false)
    val wweSpicy = B("wwe_spicy", false)
    val wweCount = B("wwe_count", true)
    val wbiTime = I("wbi_time", 60)
    val wbiCats = S("wbi_cats")

    fun init(c: Context) {
        sp = c.applicationContext.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        listOf(sound, vibe, impHint, wweCount, impTroll, panSpicy, wweSpicy).forEach { it.load() }
        listOf(impPlayers, impCount, panTime, panWords, wbiTime, trollAll, trollNone, trollExtra).forEach { it.load() }
        impCats.load(Words.imposter.filter { !it.spicy }.map { it.id }.toSet())
        wbiCats.load(Words.headsUp.map { it.id }.filter { it != "spicy" }.toSet())
    }
}

object Sfx {
    enum class S(val res: Int) {
        TAP(R.raw.tap), FLIP(R.raw.flip), SWOOSH(R.raw.swoosh), CORRECT(R.raw.correct), SKIP(R.raw.skip),
        TICK(R.raw.tick), GO(R.raw.go), END(R.raw.end), WIN(R.raw.win), DRAMA(R.raw.drama),
    }

    private var pool: SoundPool? = null
    private val ids = IntArray(S.entries.size)
    private var vib: Vibrator? = null

    fun init(c: Context) {
        if (pool != null) return
        val app = c.applicationContext
        val p = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
        S.entries.forEach { ids[it.ordinal] = p.load(app, it.res, 1) }
        pool = p
        vib = app.getSystemService(Vibrator::class.java)
    }

    fun play(s: S, vol: Float = 1f, rate: Float = 1f) {
        if (Prefs.sound.value) pool?.play(ids[s.ordinal], vol, vol, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    fun tap() { play(S.TAP, 0.7f); haptic(VibrationEffect.EFFECT_TICK) }

    fun haptic(effect: Int) {
        if (Prefs.vibe.value) runCatching { vib?.vibrate(VibrationEffect.createPredefined(effect)) }
    }

    fun long() {
        if (Prefs.vibe.value) runCatching { vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 180, 90, 320), -1)) }
    }
}
