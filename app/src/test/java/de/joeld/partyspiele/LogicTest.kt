package de.joeld.partyspiele

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TiltDetectorTest {
    private fun run(d: TiltDetector, vararg zs: Float) = zs.map { d.feed(it) }.filter { it != TiltDetector.NONE }

    @Test fun startsUnarmedUntilNeutral() {
        // Lying flat on a table (screen up) must not trigger anything.
        assertEquals(emptyList<Int>(), run(TiltDetector(), *FloatArray(30) { 9.8f }))
    }

    @Test fun tiltDownIsCorrectOnce() {
        val d = TiltDetector()
        val stream = FloatArray(10) { 0.3f } + FloatArray(20) { -9f }
        assertEquals(listOf(TiltDetector.DOWN), run(d, *stream))
    }

    @Test fun tiltUpIsSkipAndRearmsAfterNeutral() {
        val d = TiltDetector()
        val stream = FloatArray(10) { 0f } + FloatArray(15) { 9f } + FloatArray(15) { 0.5f } + FloatArray(15) { -9f }
        assertEquals(listOf(TiltDetector.UP, TiltDetector.DOWN), run(d, *stream))
    }

    @Test fun smallWobbleDoesNothing() {
        val d = TiltDetector()
        val stream = FloatArray(60) { i -> if (i % 2 == 0) 3.5f else -3.5f }
        assertEquals(emptyList<Int>(), run(d, *stream))
    }
}

class TrollModeTest {
    @Test fun distribution() {
        val modes = (0 until 100).map { trollMode(true, it, 5, 5, 10) }
        assertEquals(5, modes.count { it == TROLL_ALL })
        assertEquals(5, modes.count { it == TROLL_ZERO })
        assertEquals(10, modes.count { it == TROLL_EXTRA })
        assertEquals(80, modes.count { it == TROLL_NONE })
    }

    @Test fun disabledNeverTrolls() {
        assertTrue((0 until 100).all { trollMode(false, it, 30, 30, 30) == TROLL_NONE })
    }
}

class ContentTest {
    private val assets = File("src/main/assets")
    private val langs = Lang.names.map { it.first }

    @Test fun adultListsStayOutOfTheSharedAssets() {
        assertTrue(assets.walk().none { "spicy" in it.name })
    }

    @Test fun imposterCategories() = langs.forEach { lang ->
        val root = File(assets, lang)
        val full = File("src/full/assets", lang)
        val cats = (File(root, "imposter").listFiles()!! + File(full, "imposter").listFiles()!!).sorted().map { WordParser.category(it.readText()) }
        assertTrue("zu wenige Kategorien: ${cats.size}", cats.size >= 10)
        assertTrue(cats.any { it.spicy })
        assertEquals(cats.size, cats.map { it.id }.toSet().size)
        cats.forEach { c ->
            assertTrue("${c.id}: ${c.entries.size}", c.entries.size >= 25)
            assertEquals("Duplikate in ${c.id}", c.entries.size, c.entries.map { it.first.lowercase() }.toSet().size)
            c.entries.forEach { (w, h) ->
                assertTrue("$w ohne Hinweis", h.isNotBlank())
                val wl = w.lowercase()
                val hl = h.lowercase()
                assertFalse("Hinweis verrät $w ($h)", wl.contains(hl) || hl.contains(wl))
            }
        }
    }

    @Test fun pools() = langs.forEach { lang ->
        val root = File(assets, lang)
        val full = File("src/full/assets", lang)
        val pan = WordParser.lines(File(root, "pantomime.txt").readText())
        assertTrue("pantomime ${pan.size}", pan.size >= 150)
        assertEquals(pan.size, pan.map { it.lowercase() }.toSet().size)
        val wwe = WordParser.lines(File(root, "wwe.txt").readText())
        val spicy = WordParser.lines(File(full, "wwe_spicy.txt").readText())
        assertTrue("wwe ${wwe.size}", wwe.size >= 120)
        assertTrue("spicy ${spicy.size}", spicy.size >= 40)
        (wwe + spicy).forEach { assertTrue("Frage ohne ?: $it", it.endsWith("?")) }
        val bomb = listOf(File(root, "bombe.txt"), File(full, "bombe_spicy.txt")).flatMap { WordParser.lines(it.readText()) }
        assertTrue("bombe ${bomb.size}", bomb.size >= 230)
        assertEquals(bomb.size, bomb.map { it.lowercase() }.toSet().size)
        bomb.forEach { assertTrue("zu lang: $it", it.length <= 55) }
        assertEquals((wwe + spicy).size, (wwe + spicy).map { it.lowercase() }.toSet().size)
        val decks = (File(root, "headsup").listFiles()!! + File(full, "headsup").listFiles()!!).sorted().map { WordParser.deck(it.readText()) }
        assertTrue(decks.size >= 8)
        decks.forEach { d ->
            assertTrue("${d.id}: ${d.words.size}", d.words.size >= 40)
            assertEquals("Duplikate in ${d.id}", d.words.size, d.words.map { it.lowercase() }.toSet().size)
        }
    }

    @Test fun everyLanguageHasTheSameCategories() {
        fun ids(lang: String) = listOf("src/main/assets", "src/full/assets").flatMap { b ->
            listOf("imposter", "headsup").flatMap { d -> File("$b/$lang/$d").list()!!.map { "$d/$it" } }
        }.toSet()
        langs.forEach { assertEquals(it, ids("de"), ids(it)) }
    }

    @Test fun pitchDriftVariesWithinRange() {
        val rnd = kotlin.random.Random(1)
        var last = 0f
        repeat(5000) {
            val d = Sfx.nextDrift(last, rnd)
            assertTrue(d in -1f..1f && kotlin.math.abs(d - last) >= 0.4f)
            last = d
        }
    }

    @Test fun languageFallback() {
        assertEquals("fr", Lang.resolve("fr", listOf("de")))
        assertEquals("de", Lang.resolve("", listOf("de", "en")))
        assertEquals("pl", Lang.resolve("", listOf("cs", "pl")))
        assertEquals("en", Lang.resolve("", listOf("ja")))
        assertEquals("en", Lang.resolve("xx", emptyList()))
    }

    @Test fun textsAreComplete() {
        fun strings(dir: String) = Regex("<string name=\"(\\w+)\"[^>]*>(.*?)</string>")
            .findAll(File("src/main/res/$dir/strings.xml").readText()).associate { it.groupValues[1] to it.groupValues[2] }
        val base = strings("values") - "app_name"
        val arg = Regex("%[ds]")
        langs.filter { it != "en" }.forEach { l ->
            val t = strings("values-$l")
            assertEquals(l, base.keys, t.keys)
            base.forEach { (k, v) -> assertEquals("$l/$k", arg.findAll(v).count(), arg.findAll(t.getValue(k)).count()) }
        }
    }
}

class DrawTest {
    @Test fun historySurvivesRestartAndResetsOnlyItsPool() {
        val disk = HashMap<String, Set<String>>()
        Draw.load = { disk[it].orEmpty() }
        Draw.save = { k, v -> disk[k] = v }
        Draw.forget()
        val a = listOf("a", "b", "c", "d")
        val first = List(2) { Draw.pick("t", a) }
        Draw.forget() // app restart
        val second = List(2) { Draw.pick("t", a) }
        assertEquals(a.toSet(), (first + second).toSet())
        Draw.pick("t", listOf("x", "y"))
        Draw.pick("t", a) // exhausted: starts over
        assertEquals(1, disk.getValue("t").count { it in a })
        assertEquals(1, disk.getValue("t").count { it in setOf("x", "y") })
        Draw.load = { emptySet() }
        Draw.save = { _, _ -> }
        Draw.forget()
    }
}

class BombeTest {
    @Test fun fuseStaysInRange() {
        repeat(500) { assertTrue(fuseMs(15, 50) in 15_000L..50_000L) }
        repeat(50) { assertTrue(fuseMs(40, 20) in 20_000L..40_000L) }
        assertEquals(30_000L, fuseMs(30, 30))
    }

    @Test fun ticksGetFaster() {
        val gaps = (0..10).map { tickGap(it / 10f) }
        assertEquals(gaps.sortedDescending(), gaps)
        assertEquals(900L, gaps.first())
        assertEquals(220L, gaps.last())
    }
}

class NewCategoriesTest {
    private val known = setOf("a", "b")
    private val def = setOf("a", "b", "c")

    @Test fun newOnesJoinOnlyAFullSelection() {
        assertEquals(def, withNewCategories(null, known, def))
        assertEquals(def, withNewCategories(known, known, def))
        assertEquals(def + "spicy", withNewCategories(known + "spicy", known, def))
        assertEquals(setOf("a"), withNewCategories(setOf("a"), known, def))
        assertEquals(setOf("a", "b"), withNewCategories(setOf("a", "b"), def, def))
    }
}
