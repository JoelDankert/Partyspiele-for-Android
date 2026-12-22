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
        r.next(); r.attack(4); r.next(); r.next(); r.vote(emptyMap()); r.next()
        assertEquals(WOLVES,r.phase)
        r.attack(0); assertEquals(setOf(0,2),r.eliminated.toSet())
    }
    @Test fun mixedPairWinsAlone() {
        val r = WolfRound(listOf(CUPID, WOLF, VILLAGER, VILLAGER), parity = true)
        r.link(0,1); r.next(); r.attack(2); r.next(); r.next(); r.vote(mapOf(3 to 3))
        assertEquals(WolfWinner.LOVERS,r.winner)
    }
    @Test fun simultaneousDeathDoesNotDoubleCount() {
        val r = WolfRound(listOf(CUPID,WOLF,WITCH,VILLAGER,VILLAGER))
        r.link(0,4); r.next(); r.attack(4); r.heal(false); r.poison(0)
        assertEquals(2,r.eliminated.size)
    }
}
