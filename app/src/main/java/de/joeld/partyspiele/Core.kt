package de.joeld.partyspiele

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.random.Random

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

    fun tabu(text: String): List<TabuCard> = lines(text).map { l ->
        val (word, taboo) = l.split("|")
        TabuCard(word.trim(), taboo.split(",").map { it.trim() })
    }

    fun spectra(text: String): List<Spectrum> = lines(text).map { l ->
        val (left, right) = l.split("|")
        Spectrum(left.trim(), right.trim())
    }

    fun deck(category: Category): Deck = Deck(
        category.id, category.name, category.emoji, category.entries.map { it.first }
    )
}

/** Game pools from the active language, with optional 18+ pools in the full flavor. */
object Words {
    var imposter: List<Category> by mutableStateOf(emptyList()); private set
    var headsUp: List<Deck> by mutableStateOf(emptyList()); private set
    var pantomime: List<String> by mutableStateOf(emptyList()); private set
    var pantomimeMedium: List<String> by mutableStateOf(emptyList()); private set
    var pantomimeHard: List<String> by mutableStateOf(emptyList()); private set
    var pantomimeSpicy: List<String> by mutableStateOf(emptyList()); private set
    var tabu: List<TabuCard> by mutableStateOf(emptyList()); private set
    var wave: List<Spectrum> by mutableStateOf(emptyList()); private set
    var waveSpicy: List<Spectrum> by mutableStateOf(emptyList()); private set
    var wwe: List<String> by mutableStateOf(emptyList()); private set
    var wweSpicy: List<String> by mutableStateOf(emptyList()); private set
    var bombe: List<String> by mutableStateOf(emptyList()); private set
    var bombeSpicy: List<String> by mutableStateOf(emptyList()); private set

    internal fun load(c: Context, language: GameLanguage) {
        val am = c.assets
        fun read(p: String) = am.open(language.asset(p)).bufferedReader().use { it.readText() }
        // The 18+ lists are only part of the "full" flavor.
        val root = am.list(language.asset()).orEmpty().toSet()
        fun optional(p: String) = if (p in root) WordParser.lines(read(p)) else emptyList()
        imposter = am.list(language.asset("imposter")).orEmpty().sorted().map { WordParser.category(read("imposter/$it")) }
        headsUp = imposter.map(WordParser::deck)
        pantomime = WordParser.lines(read("pantomime.txt"))
        pantomimeMedium = WordParser.lines(read("pantomime_medium.txt"))
        pantomimeHard = WordParser.lines(read("pantomime_hard.txt"))
        pantomimeSpicy = optional("pantomime_spicy.txt")
        tabu = WordParser.tabu(read("tabu.txt"))
        wave = WordParser.spectra(read("wellenlaenge.txt"))
        waveSpicy = if ("wellenlaenge_spicy.txt" in root) WordParser.spectra(read("wellenlaenge_spicy.txt")) else emptyList()
        wwe = WordParser.lines(read("wwe.txt"))
        wweSpicy = optional("wwe_spicy.txt")
        bombe = WordParser.lines(read("bombe.txt"))
        bombeSpicy = optional("bombe_spicy.txt")
    }
}

/** Draws without repetition per key until the pool is exhausted; remembered across app starts. */
object Draw {
    private const val RECENT = 40
    private val used = HashMap<String, MutableSet<String>>()
    private val recent = HashMap<String, ArrayDeque<String>>()
    internal var language = GameLanguage.GERMAN
    internal var load: (String) -> Set<String> = { emptySet() }
    internal var save: (String, Set<String>) -> Unit = { _, _ -> }

    fun <T> pick(name: String, pool: List<T>): T = pick(name, listOf(pool), 1).first()

    /**
     * Draws [n] different entries. Pools that still have unused entries are equally likely;
     * nothing repeats before every pool is used up, and the newest entries stay out of the new round.
     */
    fun <T> pick(name: String, pools: List<List<T>>, n: Int): List<T> {
        // Keep the original German preference keys for existing installs.
        val key = if (language == GameLanguage.GERMAN) name else "${language.tag}:$name"
        val u = used.getOrPut(key) { load(key).toMutableSet() }
        val last = recent.getOrPut(key) { ArrayDeque() }
        val all = pools.flatten().map { it.toString() }.toSet()
        val out = LinkedHashMap<String, T>()
        repeat(n.coerceAtMost(all.size)) {
            fun free() = pools.map { p -> p.filter { it.toString() !in u && it.toString() !in out } }.filter { it.isNotEmpty() }
            var free = free()
            if (free.isEmpty()) {
                // Only these pools start over; other categories keep their history.
                u.removeAll(all)
                val hold = last.filter { it in all }.takeLast(all.size / 4)
                u += hold
                free = free()
                u.removeAll(hold.toSet())
                if (free.isEmpty()) free = free()
            }
            val x = free.random().random()
            out[x.toString()] = x
            u += x.toString()
            last.remove(x.toString())
            last += x.toString()
            if (last.size > RECENT) last.removeFirst()
        }
        save(key, u.toSet())
        return out.values.toList()
    }

    internal fun forget() {
        used.clear()
        recent.clear()
    }
}

/**
 * Heads-up tilt detection from the z axis of gravity (screen normal).
 * Held upright at the forehead z≈0. Screen towards floor: z<0 → DOWN (correct).
 * Screen towards ceiling: z>0 → UP (skip). Re-arms only after returning to neutral.
 */
class TiltDetector {
    companion object {
        const val NONE = 0
        const val DOWN = 1
        const val UP = -1
        private const val TRIGGER = 29f // degrees relative to the resting angle
        private const val CENTER = 16f
    }

    private var last = -1L
    private var angle = 0f
    private var rest: Float? = null
    private var centerSince = -1L
    private var candidate = NONE
    private var candidateSince = 0L
    private var armed = false
    var neutral = false
        private set

    // Milliseconds from the sensor clock, not the arrival time of a batch.
    fun feed(z: Float, gravity: Float, now: Long): Int {
        if (now <= last) return NONE
        if (gravity !in 7.4f..12.2f || !z.isFinite()) {
            candidate = NONE
            centerSince = -1L
            neutral = false
            return NONE
        }
        val raw = Math.toDegrees(kotlin.math.asin((z / gravity).coerceIn(-1f, 1f)).toDouble()).toFloat()
        val dt = now - last
        if (last < 0 || dt > 250) {
            angle = raw
            rest = null
            armed = false
            centerSince = -1L
            candidate = NONE
        } else {
            angle += (raw - angle) * (1f - kotlin.math.exp(-dt / 30f))
        }
        last = now
        val offset = angle - (rest ?: 0f)
        neutral = abs(angle) <= 27f && abs(raw - angle) < 6f
        if (!armed) {
            val centered = if (rest == null) neutral else abs(offset) <= CENTER && abs(raw - angle) < 7f
            if (!centered) centerSince = -1L
            else if (centerSince < 0) centerSince = now
            else if (now - centerSince >= 100) {
                if (rest == null) rest = angle
                armed = true
            }
            return NONE
        }
        // Follow slow posture drift, never chase a deliberate tilt.
        if (abs(offset) < 12f && neutral) rest = rest!! + offset * (1f - kotlin.math.exp(-dt / 1300f))
        val direction = when {
            offset <= -TRIGGER -> DOWN
            offset >= TRIGGER -> UP
            else -> NONE
        }
        if (direction != candidate) {
            candidate = direction
            candidateSince = now
        }
        if (direction == NONE || now - candidateSince < 35) return NONE
        armed = false
        centerSince = -1L
        candidate = NONE
        return direction
    }
}

/** Categories that existed before new ones were tracked. */
private val IMP_V1 = setOf("essen", "tiere", "orte", "berufe", "dinge", "sport", "filme", "promis", "marken", "laender", "anlaesse")
private val WBI_V1 = setOf("promis", "figuren", "filme", "tiere", "berufe", "essen", "musik", "scharade", "orte", "marken", "alltag")

/** New categories join only if everything known so far was selected; a deliberate narrower choice stays as it is. */
fun withNewCategories(saved: Set<String>?, known: Set<String>, def: Set<String>): Set<String> = when {
    saved == null -> def
    saved.containsAll(known) -> saved + (def - known)
    else -> saved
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
        operator fun getValue(owner: Any?, property: kotlin.reflect.KProperty<*>): Int = value
        operator fun setValue(owner: Any?, property: kotlin.reflect.KProperty<*>, v: Int) = set(v)
    }

    class S(private val key: String) {
        var value by mutableStateOf(emptySet<String>())
            private set
        internal fun load(def: Set<String>, firstKnown: Set<String>) {
            val known = sp.getStringSet(key + "_known", null)?.toSet() ?: firstKnown
            val old = sp.getStringSet(key, null)?.toSet()
            val available = def + "spicy"
            val kept = withNewCategories(old, known, def).intersect(available)
            value = if (!old.isNullOrEmpty() && kept.isEmpty()) def else kept
            sp.edit().putStringSet(key + "_known", def).putStringSet(key, value).apply()
        }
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
    val panSmall = B("pan_small", false)
    val panStopwatch = B("pan_stopwatch", false)
    /** 0 = easy, 1 = medium, 2 = hard; each level includes the ones below. */
    val panLevel = I("pan_level", 0)
    val panSpicy = B("pan_spicy", false)
    val wweSpicy = B("wwe_spicy", false)
    val wweCount = B("wwe_count", true)
    /** 0 = system, 1 = light, 2 = dark. */
    val theme = I("theme", 0)
    val bombMin = I("bomb_min", 15)
    val bombMax = I("bomb_max", 50)
    val bombSpicy = B("bomb_spicy", false)
    val impShowCat = B("imp_show_cat", false)
    val wbiTime = I("wbi_time", 60)
    /** Tap the screen halves instead of tilting the phone. */
    val wbiTouch = B("wbi_touch", false)
    val wbiCats = S("wbi_cats")
    val tabuTime = I("tabu_time", 60)
    val tabuSkips = I("tabu_skips", 3)
    val tabuGoal = I("tabu_goal", 20)
    val waveGoal = I("wave_goal", 10)
    val tabuFree = B("tabu_free", false)
    val panTeams = B("pan_teams", true)
    val panGoal = I("pan_goal", 10)
    val panWatchGoal = I("pan_watch_goal", 5)
    val waveSpicy = B("wave_spicy", false)
    val waveFree = B("wave_free", false)
    val waveHead = B("wave_head", true)
    val waveSide = B("wave_side", true)
    val wolfPlayers = I("wolf_players", 8)
    val wolfCount = I("wolf_count", 2)
    /** Bit mask of the enabled special roles. */
    val wolfRoles = I("wolf_roles", 7)

    fun init(c: Context) {
        sp = c.applicationContext.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        val seen = c.applicationContext.getSharedPreferences("seen", Context.MODE_PRIVATE)
        Draw.load = { seen.getStringSet(it, null).orEmpty() }
        Draw.save = { k, v -> seen.edit().putStringSet(k, v).apply() }
        listOf(sound, vibe, wbiTouch, impHint, wweCount, impTroll, tabuFree, panTeams, waveSpicy, waveFree, waveHead, waveSide, panSmall, panStopwatch, panSpicy, wweSpicy, bombSpicy, impShowCat).forEach { it.load() }
        listOf(impPlayers, impCount, panTime, panWords, panLevel, wbiTime, trollAll, trollNone, trollExtra, bombMin, bombMax, theme, tabuTime, tabuSkips, tabuGoal, waveGoal, panGoal, panWatchGoal, wolfPlayers, wolfCount, wolfRoles).forEach { it.load() }
    }

    /** Needs the loaded word lists. */
    fun loadCategories() {
        impCats.load(Words.imposter.filter { !it.spicy }.map { it.id }.toSet(), IMP_V1)
        wbiCats.load(Words.headsUp.map { it.id }.filter { it != "spicy" }.toSet(), WBI_V1)
    }
}

/** Real CC0 recordings (wood, cards, switches), see NOTICE. */
object Sfx {
    /** [drift] is how far the pitch may wander per play, as a fraction (0.12 = about two semitones). */
    enum class S(val res: Int, val drift: Float) {
        TAP1(R.raw.tap1, 0.06f), TAP2(R.raw.tap2, 0.06f), TAP3(R.raw.tap3, 0.06f),
        TOGGLE(R.raw.toggle, 0.04f), STEP(R.raw.step, 0.05f),
        FLIP(R.raw.flip, 0.12f), UNFLIP(R.raw.unflip, 0.12f), SWOOSH(R.raw.swoosh, 0.12f),
        CORRECT(R.raw.correct, 0.06f), SKIP(R.raw.skip, 0.08f),
        // Small, so the rising countdowns keep rising.
        TICK(R.raw.tick, 0.02f),
        GO(R.raw.go, 0.05f), END(R.raw.end, 0.04f), WIN(R.raw.win, 0.04f),
        // Small, so the impact stays in sync with the reveal.
        DRAMA(R.raw.drama, 0.03f), BOOM(R.raw.boom, 0.1f),
    }

    /** Position of the impact inside the drama sound; the reveal is timed to it. */
    const val DRAMA_HIT_MS = 450

    private var pool: SoundPool? = null
    private val ids = IntArray(S.entries.size)
    private var vib: Vibrator? = null
    private var rich = false
    private var lastTap = 0
    private val lastDrift = FloatArray(S.entries.size)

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
        rich = Build.VERSION.SDK_INT >= 30 && vib?.areAllPrimitivesSupported(
            VibrationEffect.Composition.PRIMITIVE_CLICK,
            VibrationEffect.Composition.PRIMITIVE_TICK,
        ) == true
    }

    fun play(s: S, vol: Float = 1f, rate: Float = 1f) {
        if (!Prefs.sound.value) return
        val d = nextDrift(lastDrift[s.ordinal])
        lastDrift[s.ordinal] = d
        pool?.play(ids[s.ordinal], vol, vol, 1, 0, (rate * (1f + d * s.drift)).coerceIn(0.5f, 2f))
    }

    /** Random position in -1..1 that is always audibly away from the previous one. */
    fun nextDrift(last: Float, rnd: Random = Random): Float {
        while (true) {
            val d = rnd.nextFloat() * 2f - 1f
            if (abs(d - last) >= 0.4f) return d
        }
    }

    /** Alternating takes with slight pitch drift, like a real key: never the same sample twice in a row. */
    fun tap() {
        lastTap = (lastTap + (1..2).random()) % 3
        play(S.entries[lastTap], 0.8f + Random.nextFloat() * 0.2f)
        haptic(VibrationEffect.EFFECT_CLICK)
    }

    fun toggle(on: Boolean) {
        play(S.TOGGLE, 1f, if (on) 1.08f else 0.9f)
        haptic(if (on) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK)
    }

    fun step(up: Boolean) {
        play(S.STEP, 1f, if (up) 1.08f else 0.92f)
        haptic(VibrationEffect.EFFECT_TICK)
    }

    fun haptic(effect: Int) {
        if (!Prefs.vibe.value) return
        runCatching {
            vib?.vibrate((if (rich && Build.VERSION.SDK_INT >= 30) composed(effect) else null) ?: VibrationEffect.createPredefined(effect))
        }
    }

    @RequiresApi(30)
    private fun composed(effect: Int): VibrationEffect? {
        val click = VibrationEffect.Composition.PRIMITIVE_CLICK
        val tick = VibrationEffect.Composition.PRIMITIVE_TICK
        val c = VibrationEffect.startComposition()
        return when (effect) {
            VibrationEffect.EFFECT_TICK -> c.addPrimitive(tick, 0.6f)
            VibrationEffect.EFFECT_CLICK -> c.addPrimitive(click, 0.6f)
            VibrationEffect.EFFECT_HEAVY_CLICK -> c.addPrimitive(click, 1f).addPrimitive(tick, 0.5f, 35)
            else -> return null
        }.compose()
    }

    fun long() {
        if (Prefs.vibe.value) runCatching { vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 180, 90, 320), -1)) }
    }
}
