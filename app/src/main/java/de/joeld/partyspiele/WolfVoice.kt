package de.joeld.partyspiele

import android.content.Context
import android.media.MediaPlayer
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

internal fun cues(previous: WolfPhase?, phase: WolfPhase): List<Int> = buildList {
    if (previous == WolfPhase.HEAL && phase == WolfPhase.POISON) return@buildList
    when (previous) {
        null, WolfPhase.NIGHT_READY -> add(0)
        WolfPhase.MATCH -> add(21)
        WolfPhase.PAIR -> add(0)
        WolfPhase.SEER -> add(2)
        WolfPhase.WOLVES -> add(4)
        WolfPhase.HEAL, WolfPhase.POISON -> add(6)
        else -> Unit
    }
    if (lastOrNull() in listOf(2,4,6) && phase in listOf(WolfPhase.DAWN,WolfPhase.HUNTER,WolfPhase.OVER)) add(7)
    when (phase) {
        WolfPhase.MATCH -> add(20)
        WolfPhase.PAIR -> add(22)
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

internal class WolfVoice(private val context: Context, private val locale: Locale) {
    private var player: MediaPlayer? = null
    private var pending: CompletableDeferred<Boolean>? = null
    suspend fun say(cue: Int): Boolean {
        close()
        val done = CompletableDeferred<Boolean>()
        pending = done
        val p = MediaPlayer()
        player = p
        return try {
            context.assets.openFd("narrator/${locale.language}/$cue.ogg").use {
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
