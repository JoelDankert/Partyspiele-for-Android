package de.joeld.partyspiele

import org.junit.Assert.*
import org.junit.Test
import de.joeld.partyspiele.WolfRole.*
import de.joeld.partyspiele.WolfPhase.*

class CupidTest {
    @Test fun secretPairOnceOnly() {
        val r = WolfRound(listOf(CUPID, WOLF, VILLAGER, VILLAGER, VILLAGER))
        assertThrows(IllegalArgumentException::class.java) { r.link(0,0) }
        r.link(0,2)
        assertEquals(2,r.partner(0)); assertNull(r.partner(1))
        r.next(); r.attack(4); r.next(); r.next(); r.vote(null); r.next()
        assertEquals(WOLVES,r.phase)
        r.attack(0); assertEquals(setOf(0,2),r.eliminated.toSet())
    }
    @Test fun mixedPairWinsAlone() {
        val r = WolfRound(listOf(CUPID, WOLF, VILLAGER, VILLAGER))
        r.link(0,1); r.next(); r.attack(2); r.next(); r.next(); r.vote(3)
        assertEquals(WolfWinner.LOVERS,r.winner)
    }
    @Test fun sameTeamLoversDoNotBlockParity() {
        val r = WolfRound(listOf(CUPID, WOLF, VILLAGER, VILLAGER))
        r.link(0,2); r.next(); r.attack(3); r.next(); r.next()
        assertNull(r.winner)
        r.vote(null); r.next(); r.attack(0)
        assertEquals(WolfWinner.WOLVES, r.winner)
    }
    @Test fun simultaneousDeathDoesNotDoubleCount() {
        val r = WolfRound(listOf(CUPID,WOLF,WITCH,VILLAGER,VILLAGER))
        r.link(0,4); r.next(); r.attack(4); r.heal(false); r.poison(0)
        assertEquals(2,r.eliminated.size)
    }
    @Test fun nightDeathsAreAnnounced() {
        assertEquals(listOf(6, 7, NOBODY_DIED), cues(POISON, DAWN))
        assertEquals(listOf(4, 7, 103, 205), cues(WOLVES, DAWN, listOf(2, 4)))
        assertEquals(listOf(4, 7, 101, 10), cues(WOLVES, WolfPhase.HUNTER, listOf(0)))
        assertEquals(listOf(208), cues(WolfPhase.HUNTER, DAWN, listOf(7)))
        for (n in listOf(NOBODY_DIED) + (1..20).flatMap { listOf(DIED_NIGHT + it, DIED_ALSO + it) })
            for (f in listOf("de", "en", "it")) assertTrue("$f $n", java.io.File("src/main/assets/$f/narrator/$n.ogg").length() > 5000)
    }

    @Test fun loversAreTappedThenWakeWhileCupidSleeps() {
        assertEquals(listOf(0, 20), cues(null, MATCH))
        assertEquals(listOf(30, 21, 22, 31), cues(MATCH, PAIR))
        assertEquals(listOf(1), cues(PAIR, WolfPhase.SEER))
        assertEquals(listOf(3), cues(PAIR, WOLVES))
        for (cue in cues(MATCH, PAIR)) for (f in listOf("de", "en", "it")) assertTrue(java.io.File("src/main/assets/$f/narrator/$cue.ogg").isFile)
        // Every language covers the same cues.
        val clips = listOf("de", "en", "it").map { java.io.File("src/main/assets/$it/narrator").list()!!.toSet() }
        assertEquals(clips[0], clips[1])
        assertEquals(clips[0], clips[2])
    }
}
