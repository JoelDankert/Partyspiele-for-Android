package de.joeld.partyspiele

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TiltDetectorTest {
    private fun run(d: TiltDetector, vararg zs: Float) = zs.mapIndexed { i, z -> d.feed(z, 9.81f, i * 20L) }.filter { it != TiltDetector.NONE }

    @Test fun moderateNodsFromAngledForeheadWorkBothWays() {
        val d = TiltDetector()
        val stream = FloatArray(25) { 2.5f } + FloatArray(8) { -3.8f } +
            FloatArray(25) { 2.5f } + FloatArray(8) { 7.7f }
        assertEquals(listOf(TiltDetector.DOWN, TiltDetector.UP), run(d, *stream))
    }

    @Test fun quickTiltCountsEvenWithoutGoingFlat() {
        assertEquals(listOf(TiltDetector.DOWN), run(TiltDetector(), *FloatArray(15), *FloatArray(5) { -6f }))
    }

    @Test fun swingingThroughCenterDoesNotCountTwice() {
        val stream = FloatArray(20) + FloatArray(15) { -9f } + FloatArray(20) { 9f }
        assertEquals(listOf(TiltDetector.DOWN), run(TiltDetector(), *stream))
    }

    @Test fun sampleRateAndJoltsDoNotChangeScore() {
        for (step in listOf(5L, 10L, 20L, 40L, 50L)) {
            val d = TiltDetector()
            val events = (0L..1800L step step).map { ms ->
                val z = when (ms) {
                    300L -> 9.8f
                    in 400L..520L -> -13f
                    in 700L..850L -> 6.5f
                    in 1300L..1700L -> -7f
                    else -> 0f
                }
                d.feed(z, if (z == -13f) 16f else 9.81f, ms)
            }.filter { it != TiltDetector.NONE }
            assertEquals("step $step", listOf(TiltDetector.UP, TiltDetector.DOWN), events)
        }
    }

    @Test fun resumeFlatDoesNotScore() {
        val d = TiltDetector()
        run(d, *FloatArray(20))
        for (ms in 1000L..1700L step 20L) assertEquals(TiltDetector.NONE, d.feed(9.8f, 9.81f, ms))
    }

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
    private val lang = "de"

    @Test fun adultListsStayOutOfTheSharedAssets() {
        assertTrue(assets.walk().none { "spicy" in it.name })
    }

    @Test fun imposterCategories() {
        val root = File(assets, lang)
        val full = File("src/full/assets", lang)
        val cats = (File(root, "imposter").listFiles()!! + File(full, "imposter").listFiles()!!).sorted().map { WordParser.category(it.readText()) }
        assertTrue("zu wenige Kategorien: ${cats.size}", cats.size >= 10)
        assertTrue(cats.any { it.spicy })
        assertEquals(cats.size, cats.map { it.id }.toSet().size)
        cats.forEach { c ->
            val deck = WordParser.deck(c)
            assertEquals(c.id, deck.id)
            assertEquals(c.name, deck.name)
            assertEquals(c.entries.map { it.first }, deck.words)
            assertTrue("${c.id}: ${c.entries.size}", c.entries.size >= 160)
            assertEquals("Duplikate in ${c.id}", c.entries.size, c.entries.map { it.first.lowercase() }.toSet().size)
            c.entries.forEach { (w, h) ->
                assertTrue("$lang/${c.id}: $w", w.none { it.isWhitespace() || it == '/' })
                assertTrue("$w ohne Hinweis", h.isNotBlank() && h.none { it.isWhitespace() })
                val wl = w.lowercase()
                val hl = h.lowercase()
                assertFalse("Hinweis verrät $w ($h)", wl.contains(hl) || hl.contains(wl))
            }
        }
    }

    @Test fun pools() {
        val root = File(assets, lang)
        val full = File("src/full/assets", lang)
        val pan = WordParser.lines(File(root, "pantomime.txt").readText())
        assertTrue("pantomime ${pan.size}", pan.size >= 600)
        assertEquals(pan.size, pan.map { it.lowercase() }.toSet().size)
        val wwe = WordParser.lines(File(root, "wwe.txt").readText())
        val spicy = WordParser.lines(File(full, "wwe_spicy.txt").readText())
        assertTrue("wwe ${wwe.size}", wwe.size >= 800)
        assertTrue("spicy ${spicy.size}", spicy.size >= 300)
        (wwe + spicy).forEach { assertTrue("Frage ohne ?: $it", it.endsWith("?")) }
        val bomb = listOf(File(root, "bombe.txt"), File(full, "bombe_spicy.txt")).flatMap { WordParser.lines(it.readText()) }
        assertTrue("bombe ${bomb.size}", bomb.size >= 800)
        assertEquals(bomb.size, bomb.map { it.lowercase() }.toSet().size)
        bomb.forEach { assertTrue("zu lang: $it", it.length <= 55) }
        assertEquals((wwe + spicy).size, (wwe + spicy).map { it.lowercase() }.toSet().size)
    }

    @Test fun pantomimeUsesSingleWords() {
        val all = mutableSetOf<String>()
        for (f in listOf(File(assets, "de/pantomime.txt"), File(assets, "de/pantomime_medium.txt"), File(assets, "de/pantomime_hard.txt"), File("src/full/assets/de/pantomime_spicy.txt"))) {
            val words = WordParser.lines(f.readText())
            words.forEach { w -> assertTrue("doppelt: $w", all.add(w.lowercase())) }
            words.forEach { w -> assertTrue("${f.name}: $w", w.all { it.isLetter() }) }
        }
    }

    @Test fun noSeparateHeadsUpPool() {
        for (root in listOf(assets, File("src/full/assets"))) {
            assertFalse("Doppelter Wortpool", File(root, "de/headsup").walk().any { it.isFile })
        }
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

    @Test fun internationalCelebrities() {
        val imp = File(assets, "de/imposter").listFiles()!!.map { WordParser.category(it.readText()) }
        assertTrue("Promis fehlen", imp.any { it.id == "promis" })
        val targets = imp.single { it.id == "promis" }.entries.map { it.first }
        assertTrue(targets.containsAll(listOf("Beyoncé", "Messi", "Zendaya")))
    }

    @Test fun avoidLocalTitlesAndBrandsAcrossGames() {
        val local = setOf("Alarm für Cobra 11", "Sissi", "Kaufland", "Fielmann", "AOK", "Club-Mate", "Chio")
        for (root in listOf(assets, File("src/full/assets"))) {
            File(root, "de").walk().filter { it.isFile }.forEach { file ->
                file.forEachLine { assertFalse("${file.name}: $it", it.substringBefore('|') in local) }
            }
        }
    }

    @Test fun translatedGameListsMatchTheGermanRows() {
        fun texts(root: File) = root.walk().filter { it.extension == "txt" }.map { it.relativeTo(root).path }.toSet()
        fun layout(file: File) = WordParser.lines(file.readText()).map { line -> line.count { it == '|' } }
        // The 18+ lists exist in German and English only.
        for ((dir, languages) in listOf(assets to setOf("de", "en", "it"), File("src/full/assets") to setOf("de", "en"))) {
            assertEquals(languages, dir.listFiles()!!.filter { it.isDirectory }.map { it.name }.toSet())
            val de = File(dir, "de")
            for (other in languages - "de") {
                assertEquals(texts(de), texts(File(dir, other)))
                for (path in texts(de)) assertEquals("$other/$path", layout(File(de, path)), layout(File(dir, "$other/$path")))
            }
            assertFalse(dir.walk().any { "figuren" in it.name })
        }
        val cues = File(assets, "de/narrator").list()!!.toSet()
        for (other in listOf("en", "it")) assertEquals(cues, File(assets, "$other/narrator").list()!!.toSet())
    }

    @Test fun italianLists() {
        val root = File(assets, "it")
        val ids = File(assets, "de/imposter").listFiles()!!.map { WordParser.category(it.readText()).id }.toSet()
        val cats = File(root, "imposter").listFiles()!!.map { WordParser.category(it.readText()) }
        assertEquals(ids, cats.map { it.id }.toSet())
        for (c in cats) {
            assertEquals(c.id, c.entries.size, c.entries.map { it.first.lowercase() }.toSet().size)
            for ((w, h) in c.entries) {
                assertTrue("$w|$h", w.isNotBlank() && h.isNotBlank())
                assertFalse("$w|$h", w.lowercase().contains(h.lowercase()) || h.lowercase().contains(w.lowercase()))
            }
        }
        for (card in WordParser.tabu(File(root, "tabu.txt").readText())) assertEquals(card.word, 5, card.taboo.toSet().size)
        for (q in WordParser.lines(File(root, "wwe.txt").readText())) assertTrue(q, q.endsWith("?"))
        for (b in WordParser.lines(File(root, "bombe.txt").readText())) assertTrue(b, b.length <= 55)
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

class DrawOrderTest {
    @org.junit.Before fun clean() {
        Draw.load = { emptySet() }
        Draw.save = { _, _ -> }
        Draw.forget()
    }

    @Test fun wholeListComesBeforeAnyRepeat() {
        val pool = (1..200).toList()
        repeat(3) { assertEquals(pool.toSet(), List(200) { Draw.pick("r", pool) }.toSet()) }
    }

    @Test fun newRoundDoesNotStartWithTheLastWords() {
        val pool = (1..200).toList()
        repeat(30) {
            Draw.forget()
            val end = List(200) { Draw.pick("e", pool) }.takeLast(20)
            assertTrue(Draw.pick("e", pool) !in end)
        }
        repeat(20) { Draw.pick("one", listOf("a")) }
    }

    @Test fun smallLevelDoesNotRepeatWhileOthersAreFresh() {
        val levels = listOf((1..90).toList(), (101..110).toList())
        val drawn = List(20) { Draw.pick("p", levels, 5) }
        assertTrue(drawn.all { it.toSet().size == 5 })
        assertEquals(100, drawn.flatten().toSet().size)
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
