package de.joeld.partyspiele

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

internal fun cues(previous: WolfPhase?, phase: WolfPhase): List<Int> = buildList {
    if (previous == WolfPhase.HEAL && phase == WolfPhase.POISON) return@buildList
    when (previous) {
        null, WolfPhase.NIGHT_READY -> add(0)
        WolfPhase.SEER -> add(2)
        WolfPhase.WOLVES -> add(4)
        WolfPhase.HEAL, WolfPhase.POISON -> add(6)
        else -> Unit
    }
    if (lastOrNull() in listOf(2,4,6) && phase in listOf(WolfPhase.DAWN,WolfPhase.HUNTER,WolfPhase.OVER)) add(7)
    when (phase) {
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
    private var engine: TextToSpeech? = null
    private var sequence = 0
    private suspend fun connect(pkg: String?): Boolean {
        val ready = CompletableDeferred<Boolean>()
        val t = TextToSpeech(context, { ready.complete(it == TextToSpeech.SUCCESS) }, pkg)
        engine = t
        if (withTimeoutOrNull(6000) { ready.await() } != true || t.setLanguage(locale) < 0) return false
        val local = t.voices.orEmpty().filter { it.locale.language == locale.language && !it.isNetworkConnectionRequired }
        if (local.isNotEmpty()) {
            val chosen = local.firstOrNull { it.name.contains("male", true) && !it.name.contains("female", true) } ?: local.firstOrNull { it == t.voice } ?: local.first()
            t.voice = chosen
        }
        return t.voice?.isNetworkConnectionRequired != true
    }
    private suspend fun speak(text: String): Boolean {
        val t = engine ?: return false
        val id = (++sequence).toString()
        val done = CompletableDeferred<Boolean>()
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) { if (utteranceId == id) done.complete(true) }
            @Deprecated("Legacy TTS callback")
            override fun onError(utteranceId: String?) { if (utteranceId == id) done.complete(false) }
        })
        if (t.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.ERROR) return false
        return withTimeoutOrNull(25000) { done.await() } == true
    }
    suspend fun say(text: String): Boolean {
        val preferred = "io.github.joeldankert.phonontts"
        if (engine == null && !connect(preferred)) close()
        if (speak(text)) return true
        close()
        if (connect(null) && speak(text)) return true
        close()
        return false
    }
    fun close() { engine?.stop(); engine?.shutdown(); engine = null }
}
