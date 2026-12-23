package de.joeld.partyspiele

import de.joeld.partyspiele.WolfPhase.*

enum class WolfRole { VILLAGER, WOLF, SEER, WITCH, HUNTER, CUPID }
enum class WolfPhase { MATCH, PAIR, SEER, WOLVES, HEAL, POISON, DAWN, DISCUSS, VOTE, HUNTER, NIGHT_READY, OVER }
enum class WolfWinner { VILLAGE, WOLVES, LOVERS, DRAW }

/** Fewer wolves than half the group, but always one. */
fun maxWolves(players: Int): Int = ((players - 2) / 2).coerceAtLeast(1)

/** With three players the first victim already means parity; only witch or hunter can prevent that. */
fun endsAfterFirstNight(players: Int, roles: Collection<WolfRole>): Boolean =
    players == 3 && WolfRole.WITCH !in roles && WolfRole.HUNTER !in roles

/** A round for one moderator; player IDs are zero-based indices into [roles]. */
class WolfRound(roles: List<WolfRole>) {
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
            VOTE, POISON, HUNTER -> alive.toList()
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

    /** The group votes in person; [target] is the result, null if nobody leaves. */
    fun vote(target: Int?) {
        check(phase == VOTE)
        require(target == null || target in targets)
        resolve(listOfNotNull(target), NIGHT_READY)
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
        // Wolves win at parity, unless a living hunter can still take one along
        // or a wolf and a villager in love play against everyone else.
        val mixedLovers = pair.isNotEmpty() && alive.containsAll(pair) && pair.count { roles[it] == WolfRole.WOLF } == 1
        val parity = wolves >= villagers && !mixedLovers && !hasLiving(WolfRole.HUNTER)
        winner = when {
            alive.isEmpty() -> WolfWinner.DRAW
            alive == pair && wolves == 1 -> WolfWinner.LOVERS
            wolves == 0 -> WolfWinner.VILLAGE
            villagers == 0 || parity -> WolfWinner.WOLVES
            else -> null
        }
        phase = if (winner == null) continuation else OVER
    }
}
