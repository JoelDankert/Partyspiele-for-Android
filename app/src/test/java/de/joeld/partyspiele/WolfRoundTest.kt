package de.joeld.partyspiele

import org.junit.Assert.*
import org.junit.Test

class WolfRoundTest {
    private val wolf = WolfRole.WOLF
    private val villager = WolfRole.VILLAGER
    private val seer = WolfRole.SEER
    private val witch = WolfRole.WITCH
    private val hunter = WolfRole.HUNTER

    @Test fun seerStartsEachNightAndStandardTieEliminatesNobody() {
        val round = WolfRound(listOf(wolf, seer, villager, villager))
        assertEquals(1, round.night)
        assertEquals(WolfPhase.SEER, round.phase)
        assertEquals(listOf(0, 2, 3), round.targets)
        assertEquals(wolf, round.inspect(0))
        assertEquals(WolfPhase.WOLVES, round.phase)
        assertEquals(listOf(1, 2, 3), round.targets)
        round.attack(2)
        assertEquals(WolfPhase.DAWN, round.phase)
        assertEquals(listOf(2), round.eliminated)
        round.next()
        assertEquals(WolfPhase.DISCUSS, round.phase)
        round.next()
        round.vote(mapOf(0 to 1, 1 to 1))
        assertEquals(WolfPhase.NIGHT_READY, round.phase)
        assertTrue(round.eliminated.isEmpty())
        assertEquals(setOf(0, 1, 3), round.alive)
        round.next()
        assertEquals(2, round.night)
        assertEquals(WolfPhase.SEER, round.phase)
        assertNull(round.victim)
    }

    @Test fun witchCanSaveHerselfAndPoisonOnTheSameNightOnlyOnce() {
        val round = WolfRound(listOf(wolf, witch, villager, villager, villager))
        round.attack(1)
        assertEquals(WolfPhase.HEAL, round.phase)
        assertEquals(1, round.victim)
        round.heal(true)
        assertEquals(WolfPhase.POISON, round.phase)
        round.poison(2)
        assertEquals(WolfPhase.DAWN, round.phase)
        assertEquals(listOf(2), round.eliminated)
        assertTrue(1 in round.alive)
        assertFalse(round.healAvailable)
        assertFalse(round.poisonAvailable)
        openVote(round)
        round.vote(emptyMap())
        round.next()
        round.attack(3)
        assertEquals(WolfPhase.DAWN, round.phase)
        assertEquals(listOf(3), round.eliminated)
    }

    @Test fun unhealedAttackAndPoisonResolveSimultaneously() {
        val round = WolfRound(listOf(wolf, witch, villager, villager))
        round.attack(2)
        round.heal(false)
        assertTrue(round.healAvailable)
        assertTrue(2 in round.alive)
        round.poison(1)
        assertEquals(listOf(2, 1), round.eliminated)
        assertEquals(setOf(0, 3), round.alive)
        assertNull(round.winner)
    }

    @Test fun poisoningTheWolfVictimDoesNotDuplicateDeath() {
        val round = WolfRound(listOf(wolf, witch, villager))
        round.attack(2)
        round.heal(false)
        round.poison(2)
        assertEquals(listOf(2), round.eliminated)
    }

    @Test fun lastVillagerHunterCanForceDrawBeforeWolvesWin() {
        val round = WolfRound(listOf(wolf, hunter))
        round.attack(1)
        assertEquals(WolfPhase.HUNTER, round.phase)
        assertEquals(1, round.hunter)
        assertEquals(listOf(1), round.eliminated)
        assertEquals(listOf(0), round.targets)
        assertNull(round.winner)
        round.shoot(0)
        assertEquals(WolfWinner.DRAW, round.winner)
        assertEquals(WolfPhase.OVER, round.phase)
        assertEquals(listOf(0), round.eliminated)
        assertNull(round.hunter)
    }

    @Test fun poisonedHunterGetsOnlySurvivingTargetsAndReturnsToDawn() {
        val round = WolfRound(listOf(wolf, wolf, witch, hunter, villager))
        round.attack(4)
        round.heal(false)
        round.poison(3)
        assertEquals(WolfPhase.HUNTER, round.phase)
        assertEquals(listOf(4, 3), round.eliminated)
        assertEquals(listOf(0, 1, 2), round.targets)
        round.shoot(1)
        assertEquals(WolfPhase.DAWN, round.phase)
        assertEquals(listOf(1), round.eliminated)
    }

    @Test fun votedOutHunterCanGiveVillageTheWin() {
        val round = WolfRound(listOf(wolf, hunter, villager, villager))
        round.attack(2)
        openVote(round)
        round.vote(mapOf(1 to 2))
        assertEquals(WolfPhase.HUNTER, round.phase)
        round.shoot(0)
        assertEquals(WolfWinner.VILLAGE, round.winner)
    }

    @Test fun hunterShotCanTriggerAnotherHunter() {
        val round = WolfRound(listOf(wolf, hunter, hunter, villager))
        round.attack(1)
        round.shoot(2)
        assertEquals(2, round.hunter)
        assertEquals(WolfPhase.HUNTER, round.phase)
        round.shoot(0)
        assertEquals(WolfWinner.VILLAGE, round.winner)
    }

    @Test fun runoffRestrictsTargetsToTiedLeadersAndOnlyHappensOnce() {
        val round = WolfRound(listOf(wolf, villager, villager, villager, villager), runoff = true)
        round.attack(4)
        openVote(round)
        round.vote(mapOf(0 to 2, 2 to 2, 1 to 0))
        assertEquals(WolfPhase.VOTE, round.phase)
        assertEquals(listOf(0, 2), round.targets)
        assertThrows(IllegalArgumentException::class.java) { round.vote(mapOf(1 to 1)) }
        round.vote(mapOf(0 to 2, 2 to 2))
        assertEquals(WolfPhase.NIGHT_READY, round.phase)
        assertEquals(emptyList<Int>(), round.eliminated)
        round.next()
        round.attack(3)
        openVote(round)
        round.vote(mapOf(0 to 1, 2 to 1))
        round.vote(mapOf(0 to 2, 2 to 1))
        assertEquals(WolfWinner.VILLAGE, round.winner)
    }

    @Test fun standardWolvesNeedAllVillagersGoneButParityVariantDoesNot() {
        val roles = listOf(wolf, villager, villager)
        val standard = WolfRound(roles)
        standard.attack(1)
        assertNull(standard.winner)
        openVote(standard)
        standard.vote(mapOf(2 to 1))
        assertEquals(WolfWinner.WOLVES, standard.winner)
        val variant = WolfRound(roles, parity = true)
        variant.attack(1)
        assertEquals(WolfWinner.WOLVES, variant.winner)
        assertEquals(WolfPhase.OVER, variant.phase)
    }

    @Test fun parityDoesNotPreemptHunterRetaliation() {
        val round = WolfRound(listOf(wolf, hunter, villager), parity = true)
        round.attack(1)
        assertEquals(WolfPhase.HUNTER, round.phase)
        assertNull(round.winner)
        round.shoot(0)
        assertEquals(WolfWinner.VILLAGE, round.winner)
    }

    @Test fun invalidActionsLeaveTheRoundUnchanged() {
        val round = WolfRound(listOf(wolf, seer, villager, witch, villager))
        assertThrows(IllegalArgumentException::class.java) { round.inspect(1) }
        assertThrows(IllegalStateException::class.java) { round.attack(2) }
        round.inspect(0)
        assertThrows(IllegalArgumentException::class.java) { round.attack(0) }
        assertNull(round.victim)
        round.attack(2)
        round.heal(false)
        assertThrows(IllegalArgumentException::class.java) { round.poison(-1) }
        assertTrue(round.poisonAvailable)
        round.poison(null)
        assertTrue(round.poisonAvailable)
        openVote(round)
        assertThrows(IllegalArgumentException::class.java) { round.vote(mapOf(2 to 1)) }
        assertThrows(IllegalArgumentException::class.java) { round.vote(mapOf(0 to -1)) }
        assertEquals(WolfPhase.VOTE, round.phase)
    }

    private fun openVote(round: WolfRound) {
        round.next()
        round.next()
        assertEquals(WolfPhase.VOTE, round.phase)
    }
}
