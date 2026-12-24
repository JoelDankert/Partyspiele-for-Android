package de.joeld.partyspiele

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class TeamGamesTest {
    private val assets = File("src/main/assets/de")

    @Test fun tabuCards() {
        val cards = WordParser.tabu(File(assets, "tabu.txt").readText())
        assertTrue("${cards.size}", cards.size >= 550)
        assertEquals(cards.size, cards.map { it.word.lowercase() }.toSet().size)
        cards.forEach { c ->
            assertEquals(c.word, 5, c.taboo.map { it.lowercase() }.toSet().size)
            assertTrue(c.word, (c.taboo + c.word).none { w -> w.isBlank() || w.any { it.isWhitespace() } })
            assertTrue(c.word, c.taboo.none { it.lowercase() in c.word.lowercase() || c.word.lowercase() in it.lowercase() })
        }
    }

    @Test fun spectra() {
        val s = WordParser.spectra(File(assets, "wellenlaenge.txt").readText())
        val spicy = WordParser.spectra(File("src/full/assets/de/wellenlaenge_spicy.txt").readText())
        assertTrue("${s.size}", s.size >= 480)
        assertTrue("${spicy.size}", spicy.size >= 120)
        // The same pair the other way round counts as a duplicate too.
        val twice = (s + spicy).groupBy { setOf(it.left.lowercase(), it.right.lowercase()) }.filter { it.value.size > 1 }
        assertTrue("$twice", twice.isEmpty())
        (s + spicy).forEach { assertTrue("$it", it.left.isNotBlank() && it.right.isNotBlank() && it.left != it.right) }
    }

    @Test fun tabuGivesBothTeamsEqualTurns() {
        val m = TabuMatch()
        m.finish(20, 20)
        assertNull(m.winner)
        assertEquals(1, m.team)
        m.finish(20, 20)
        assertNull(m.winner)
        m.finish(-1, 20)
        m.finish(3, 20)
        assertEquals(listOf(19, 23), m.scores)
        assertEquals(1, m.winner)
        m.reset()
        assertEquals(listOf(0, 0), m.scores)
        assertEquals(0, m.team)
    }

    @Test fun waveScoresByDistance() {
        assertEquals(listOf(4, 4, 3, 3, 2, 2, 0), listOf(0f, 4f, 4.1f, 12f, 12.1f, 20f, 20.1f).map { wavePoints(90f + it, 90f) })
        assertEquals(3, wavePoints(80f, 90f))
    }

    @Test fun waveSidePointAndCatchUp() {
        val m = WaveMatch()
        assertEquals(listOf(0, 0), m.scores)
        m.finish(3, true, 9)
        assertEquals(listOf(3, 1), m.scores)
        m.finish(0, true, 9)
        assertEquals(listOf(4, 1), m.scores)
        m.finish(3, false, 9)
        m.finish(4, true, 9) // bullseye: no side point, still behind, plays again
        assertEquals(listOf(7, 5), m.scores)
        assertTrue(m.bonus)
        assertEquals(1, m.team)
        m.finish(4, false, 9)
        assertEquals(1, m.winner)
        m.reset()
        assertEquals(listOf(0, 0), m.scores)
        assertTrue(m.fresh)
    }

    @Test fun waveHeadStart() {
        val m = WaveMatch(true)
        assertEquals(listOf(0, 1), m.scores)
        assertTrue(m.fresh)
        m.headStart(false)
        assertEquals(listOf(0, 0), m.scores)
        m.finish(3, false, 9)
        m.headStart(true)
        assertEquals("running game keeps its score", listOf(3, 0), m.scores)
        m.reset()
        assertEquals(listOf(0, 1), m.scores)
        assertTrue(m.fresh)
    }

    @Test fun waveDrawGoesToSuddenDeath() {
        val m = WaveMatch()
        m.finish(2, false, 5) // 2:0
        m.finish(4, false, 5) // 2:4
        m.finish(3, true, 5) // 5:5
        assertNull(m.winner)
        m.finish(3, false, 5) // 5:8, team 1 still has its turn
        assertNull(m.winner)
        assertEquals(0, m.team)
        m.finish(4, false, 5) // 9:8
        assertEquals(0, m.winner)
    }

    @Test fun waveAngleFollowsTheFinger() {
        assertEquals(0f, waveAngle(-10f, -0.0001f), 0.1f)
        assertEquals(90f, waveAngle(0f, -10f), 0.01f)
        assertEquals(45f, waveAngle(-10f, -10f), 0.01f)
        assertEquals(135f, waveAngle(10f, -10f), 0.01f)
        assertEquals(0f, waveAngle(-10f, 5f), 0f)
        assertEquals(180f, waveAngle(10f, 5f), 0f)
    }

    @Test fun pantomimeTimerCountsTerms() {
        val m = PanMatch()
        m.finish(3, 5)
        m.finish(2, 5)
        assertEquals(listOf(3, 2), m.scores)
        m.finish(2, 5)
        assertNull("team 2 still has its turn", m.winner)
        m.finish(1, 5)
        assertEquals(0, m.winner)
    }

    @Test fun pantomimeStopwatchRewardsTheFasterTeam() {
        val m = PanMatch()
        m.finishWatch(12_300, 2)
        assertEquals(12_300L, m.beat)
        assertEquals(listOf(0, 0), m.scores)
        assertFalse(m.fresh)
        m.finishWatch(9_000, 2)
        assertEquals(listOf(0, 1), m.scores)
        assertEquals(12_300L to 9_000L, m.times)
        m.finishWatch(8_000, 2)
        m.finishWatch(8_000, 2)
        assertEquals(listOf(0, 1), m.scores)
        m.finishWatch(9_000, 2)
        m.finishWatch(7_000, 2)
        assertEquals(1, m.winner)
        m.reset()
        assertTrue(m.fresh && m.beat == null && m.times == null)
    }
}
