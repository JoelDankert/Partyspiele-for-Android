package de.joeld.partyspiele

import de.joeld.partyspiele.WolfPhase.*

enum class WolfRole { VILLAGER, WOLF, SEER, WITCH, HUNTER, CUPID }
enum class WolfPhase { MATCH, PAIR, SEER, WOLVES, HEAL, POISON, DAWN, DISCUSS, VOTE, HUNTER, NIGHT_READY, OVER }
enum class WolfWinner { VILLAGE, WOLVES, LOVERS, DRAW }

/** A round for one moderator; player IDs are zero-based indices into [roles]. */
class WolfRound(roles: List<WolfRole>, private val runoff: Boolean = false, private val parity: Boolean = false) {
    val roles: List<WolfRole> = roles.toList()
    var alive: Set<Int> = this.roles.indices.toSet()
        private set
    private var pair = emptySet<Int>()
    fun partner(i: Int): Int? = if (i in pair) pair.firstOrNull { it != i } else null
    fun link(a: Int, b: Int) {
        check(phase == MATCH)
        require(a != b && a in alive && b in alive)
        pair = setOf(a,b)
        phase = PAIR
    }
    var phase: WolfPhase = if (WolfRole.CUPID in roles) MATCH else nightOpening()
        private set
    var night: Int = 1
        private set
    var victim: Int? = null
        private set
    var eliminated: List<Int> = emptyList()
        private set
    var winner: WolfWinner? = null
        private set
    var healAvailable: Boolean = WolfRole.WITCH in this.roles
        private set
    var poisonAvailable: Boolean = WolfRole.WITCH in this.roles
        private set
    private var healed = false
    private var runoffTargets: List<Int>? = null
    private val pendingHunters = ArrayDeque<Int>()
    private var afterHunter = DAWN
    val hunter: Int? get() = pendingHunters.firstOrNull()

    init {
        require(WolfRole.WOLF in this.roles && this.roles.any { it != WolfRole.WOLF }) {
            "A round requires both wolves and villagers"
        }
    }

    val targets: List<Int>
        get() = when (phase) {
            SEER -> alive.filter { roles[it] != WolfRole.SEER }
            WOLVES -> alive.filter { roles[it] != WolfRole.WOLF }
            HEAL -> listOfNotNull(victim)
            VOTE -> runoffTargets?.toList() ?: alive.toList()
            POISON, HUNTER -> alive.toList()
            else -> emptyList()
        }

    fun inspect(target: Int): WolfRole {
        check(phase == SEER)
        require(target in targets)
        phase = WOLVES
        return roles[target]
    }

    fun attack(target: Int) {
        check(phase == WOLVES)
        require(target in targets)
        victim = target
        healed = false
        when {
            hasLiving(WolfRole.WITCH) && healAvailable -> phase = HEAL
            hasLiving(WolfRole.WITCH) && poisonAvailable -> phase = POISON
            else -> finishNight()
        }
    }

    fun heal(use: Boolean) {
        check(phase == HEAL)
        if (use) {
            healAvailable = false
            healed = true
        }
        if (poisonAvailable) phase = POISON else finishNight()
    }

    fun poison(target: Int?) {
        check(phase == POISON)
        require(target == null || target in targets)
        if (target != null) poisonAvailable = false
        finishNight(target)
    }

    private fun finishNight(poisoned: Int? = null) {
        val attackDeath = if (healed) null else victim
        resolve(listOfNotNull(attackDeath, poisoned).distinct(), DAWN)
    }

    fun next() {
        phase = when (phase) {
            PAIR -> nightOpening()
            DAWN -> DISCUSS
            DISCUSS -> VOTE
            NIGHT_READY -> {
                night++
                victim = null
                eliminated = emptyList()
                nightOpening()
            }
            else -> error("Cannot advance $phase with next()")
        }
    }

    fun vote(tally: Map<Int, Int>) {
        check(phase == VOTE)
        val candidates = targets
        require(tally.all { (target, count) -> target in candidates && count >= 0 })
        val highest = tally.values.maxOrNull() ?: 0
        val leaders = if (highest > 0) candidates.filter { tally[it] == highest } else emptyList()
        if (runoff && runoffTargets == null && leaders.size > 1) {
            runoffTargets = leaders
            return
        }
        runoffTargets = null
        resolve(if (leaders.size == 1) leaders else emptyList(), NIGHT_READY)
    }

    private fun nightOpening(): WolfPhase = if (hasLiving(WolfRole.SEER)) SEER else WOLVES
    private fun hasLiving(role: WolfRole): Boolean = alive.any { roles[it] == role }

    fun shoot(target: Int) {
        check(phase == HUNTER)
        require(target in targets)
        pendingHunters.removeFirst()
        resolve(listOf(target), afterHunter)
    }

    private fun resolve(deaths: List<Int>, continuation: WolfPhase) {
        eliminated = (deaths + deaths.mapNotNull { partner(it) }).distinct().filter { it in alive }
        alive = alive - eliminated.toSet()
        pendingHunters.addAll(eliminated.filter { roles[it] == WolfRole.HUNTER })
        if (alive.isNotEmpty() && pendingHunters.isNotEmpty()) {
            afterHunter = continuation
            phase = HUNTER
            return
        }
        pendingHunters.clear()
        val wolves = alive.count { roles[it] == WolfRole.WOLF }
        val villagers = alive.size - wolves
        winner = when {
            alive.isEmpty() -> WolfWinner.DRAW
            alive == pair && wolves == 1 -> WolfWinner.LOVERS
            wolves == 0 -> WolfWinner.VILLAGE
            villagers == 0 || (parity && wolves >= villagers && !(alive.containsAll(pair) && pair.count { roles[it] == WolfRole.WOLF } == 1)) -> WolfWinner.WOLVES
            else -> null
        }
        phase = if (winner == null) continuation else OVER
    }
}
