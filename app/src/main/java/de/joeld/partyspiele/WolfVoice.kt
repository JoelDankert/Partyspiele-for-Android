package de.joeld.partyspiele

import android.content.Context
import android.media.MediaPlayer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

internal const val NOBODY_DIED = 99
internal const val DIED_NIGHT = 100 // + player number
internal const val DIED_ALSO = 200 // + player number

/** [out] are the players (index) eliminated by the step that led to [phase]. */
internal fun cues(previous: WolfPhase?, phase: WolfPhase, out: List<Int> = emptyList()): List<Int> = buildList {
    if (previous == WolfPhase.HEAL && phase == WolfPhase.POISON) return@buildList
    when (previous) {
        null, WolfPhase.NIGHT_READY -> add(0)
        WolfPhase.SEER -> add(2)
        WolfPhase.WOLVES -> add(4)
        WolfPhase.HEAL, WolfPhase.POISON -> add(6)
        else -> Unit
    }
    if (lastOrNull() in listOf(2,4,6) && phase in listOf(WolfPhase.DAWN,WolfPhase.HUNTER,WolfPhase.OVER)) {
        add(7)
        if (out.isEmpty()) add(NOBODY_DIED)
        out.forEachIndexed { n, i -> add((if (n == 0) DIED_NIGHT else DIED_ALSO) + i + 1) }
    }
    if (previous == WolfPhase.HUNTER) out.forEach { add(DIED_ALSO + it + 1) }
    when (phase) {
        WolfPhase.MATCH -> add(20)
        // Cupid taps the lovers and sleeps, then the lovers wake up and see each other.
        WolfPhase.PAIR -> addAll(listOf(30, 21, 22, 31))
        WolfPhase.SEER -> add(1)
        WolfPhase.WOLVES -> add(3)
        WolfPhase.HEAL, WolfPhase.POISON -> add(5)
        WolfPhase.DISCUSS -> add(8)
        WolfPhase.VOTE -> add(9)
        WolfPhase.HUNTER -> add(10)
        WolfPhase.NIGHT_READY -> add(11)
        WolfPhase.OVER -> add(12)
        else -> Unit
    }
}

/** Silence after a line, long enough for what the players do meanwhile. */
internal fun pauseAfter(cue: Int): Long = when (cue) {
    30 -> 9000L
    22 -> 5000L
    0 -> 3000L
    2, 4, 6, 21, 31 -> 1900L
    in NOBODY_DIED..DIED_ALSO + 99 -> 900L
    else -> 300L
}

internal class WolfVoice(private val context: Context, private val language: GameLanguage) {
    private var player: MediaPlayer? = null
    private var pending: CompletableDeferred<Boolean>? = null
    suspend fun say(cue: Int): Boolean {
        close()
        val done = CompletableDeferred<Boolean>()
        pending = done
        val p = MediaPlayer()
        player = p
        return try {
            context.assets.openFd(language.asset("narrator/$cue.ogg")).use {
                p.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            p.setOnErrorListener { _, _, _ -> done.complete(false); true }
            p.setOnCompletionListener { done.complete(true) }
            p.setOnPreparedListener { if (player === it) it.start() }
            p.prepareAsync()
            withTimeoutOrNull(25000) { done.await() } == true
        } catch (_: java.io.IOException) { false }
        finally { if (player === p) close() }
    }
    fun close() {
        pending?.complete(false)
        pending = null
        player?.release()
        player = null
    }
}
