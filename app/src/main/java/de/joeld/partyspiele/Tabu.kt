package de.joeld.partyspiele

import android.os.SystemClock
import android.os.VibrationEffect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch

/** [toString] is the word, it identifies the card in [Draw]. */
class TabuCard(val word: String, val taboo: List<String>) {
    override fun toString() = word
}

/** [MISSED] is the card that was still open when the time ran out. */
enum class TabuResult(val points: Int) { RIGHT(1), SKIPPED(0), TABOO(-1), MISSED(0) }

private enum class TP { Ready, Play, Done }

@Composable
fun TabuGame(onExit: () -> Unit) {
    val acc = Accents.tabu
    val match = Matches.tabu
    val free = Prefs.tabuFree.value
    var phase by remember { mutableStateOf(TP.Ready) }
    var results by remember { mutableStateOf(emptyList<Pair<TabuCard, TabuResult>>()) }
    var settings by remember { mutableStateOf(false) }
    fun back() {
        when (phase) {
            TP.Ready -> onExit()
            TP.Play -> phase = TP.Ready
            TP.Done -> {
                if (!free) match.finish(results.sumOf { it.second.points }, Prefs.tabuGoal.value)
                phase = TP.Ready
            }
        }
    }
    BackHandler(phase != TP.Ready) { back() }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(tr(R.string.g_tabu), { back() }, if (phase == TP.Ready) ({ settings = true }) else null)
        AnimatedContent(phase, Modifier.weight(1f), transitionSpec = { phaseSwap() }, label = "tabu") { p ->
            when (p) {
                TP.Ready -> if (free) FreeReady(acc, tr(R.string.tabu_free_how)) {
                    results = emptyList()
                    phase = TP.Play
                } else TeamReady(match, acc, tr(R.string.tabu_turn, match.team + 1), tr(R.string.tabu_how)) {
                    results = emptyList()
                    phase = TP.Play
                }
                TP.Play -> TabuPlay(acc, free, results, { results = results + it }) { if (phase == TP.Play) phase = TP.Done }
                TP.Done -> TabuDone(acc, free, results, { i, r -> results = results.mapIndexed { n, x -> if (n == i) x.first to r else x } }) { back() }
            }
        }
    }
    if (settings) {
        SettingsSheet(tr(R.string.g_tabu), { settings = false }) {
            StepperRow(tr(R.string.round_time), Prefs.tabuTime.value, 30, 180, 15, { "$it s" }) { Prefs.tabuTime.set(it) }
            StepperRow(tr(R.string.tabu_skips), Prefs.tabuSkips.value, 0, 10) { Prefs.tabuSkips.set(it) }
            SwitchRow(tr(R.string.wave_free), Prefs.tabuFree.value) { Prefs.tabuFree.set(it) }
            if (!Prefs.tabuFree.value) StepperRow(tr(R.string.points_to_win), Prefs.tabuGoal.value, 5, 50, 5) { Prefs.tabuGoal.set(it) }
        }
    }
}

private val Buzzed = Color(0xFFEE7F74)

@Composable
private fun TabuPlay(acc: Accent, free: Boolean, results: List<Pair<TabuCard, TabuResult>>, onResult: (Pair<TabuCard, TabuResult>) -> Unit, onEnd: () -> Unit) {
    var card by remember { mutableStateOf(Draw.pick("tabu", Words.tabu)) }
    var finished by remember { mutableStateOf(false) }
    var last by remember { mutableStateOf(0L) }
    var buzzed by remember { mutableStateOf<TabuCard?>(null) }
    val kick = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val rem = countdown(Prefs.tabuTime.value * 1000L, !finished, Unit, onSecond = { s ->
        if (s in 1..10) {
            Sfx.play(Sfx.S.TICK, 1f, 1f + (10 - s) * 0.08f)
            Sfx.haptic(if (s <= 3) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_TICK)
            scope.launch {
                kick.snapTo(1f)
                kick.animateTo(0f, spring(0.4f, 320f))
            }
        }
    }) {
        finished = true
        onResult(card to TabuResult.MISSED)
        Sfx.play(Sfx.S.END)
        Sfx.long()
        onEnd()
    }
    val secs = ((rem + 999) / 1000).toInt()
    val left = Prefs.tabuSkips.value - results.count { it.second == TabuResult.SKIPPED }

    fun next(r: TabuResult) {
        val now = SystemClock.elapsedRealtime()
        // A double tap must not judge the next card as well.
        if (finished || now - last < 400) return
        last = now
        Sfx.play(when (r) { TabuResult.RIGHT -> Sfx.S.CORRECT; TabuResult.SKIPPED -> Sfx.S.SWOOSH; else -> Sfx.S.SKIP })
        Sfx.haptic(if (r == TabuResult.TABOO) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_CLICK)
        onResult(card to r)
        buzzed = if (r == TabuResult.TABOO) card else null
        card = Draw.pick("tabu", Words.tabu)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(
                if (secs < 60) "$secs" else "${secs / 60}:${(secs % 60).toString().padStart(2, '0')}",
                Modifier.weight(1f).graphicsLayer {
                    val k = 1f + 0.25f * kick.value
                    scaleX = k
                    scaleY = k
                    transformOrigin = TransformOrigin(0f, 0.5f)
                },
                color = if (secs <= 10) acc.text else cs.onBackground,
                fontSize = 60.sp,
                lineHeight = 62.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                if (free) tr(R.string.n_guessed, results.count { it.second == TabuResult.RIGHT }) else tr(R.string.n_points, results.sumOf { it.second.points }),
                Modifier.padding(bottom = 8.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(10.dp))
        AnimatedContent(
            card,
            Modifier.weight(1f).zIndex(1f),
            transitionSpec = {
                if (initialState !== buzzed) phaseSwap()
                // The buzzed card stays on top while it drops off the screen.
                else ((fadeIn(tween(240, 140)) + scaleIn(tween(260, 140), initialScale = 0.94f)) togetherWith fadeOut(tween(80, 440)))
                    .apply { targetContentZIndex = -1f } using SizeTransform(clip = false)
            },
            label = "card",
        ) { c ->
            val fall by transition.animateFloat({ tween(520, easing = LinearEasing) }, label = "fall") {
                if (it == EnterExitState.PostExit && c === buzzed) 1f else 0f
            }
            Column(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        // A short jolt upwards, then it tips over and falls.
                        val jolt = (fall / 0.2f).coerceAtMost(1f)
                        val drop = ((fall - 0.2f) / 0.8f).coerceAtLeast(0f)
                        transformOrigin = TransformOrigin(0.15f, 0.9f)
                        translationY = size.height * (1.5f * drop * drop - 0.03f * jolt)
                        translationX = size.width * 0.12f * drop
                        rotationZ = -4f * jolt + 34f * drop * drop
                    }
                    .bouncy(sound = false) { if (c === card) next(TabuResult.TABOO) }
                    .playCard(lerp(acc.fill, Buzzed, (fall / 0.15f).coerceAtMost(1f)), Ink).padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FitText(c.word, Modifier.fillMaxWidth().weight(1.3f), maxSize = 60.sp, minSize = 24.sp, color = Ink)
                HorizontalDivider(Modifier.padding(horizontal = 8.dp), 2.dp, Ink)
                c.taboo.forEach {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(it, color = Ink, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SoftButton(tr(R.string.tabu_buzz), Modifier.weight(1f), sound = false) { next(TabuResult.TABOO) }
            SoftButton(if (left > 0) tr(R.string.tabu_skip_n, left) else tr(R.string.skip), Modifier.weight(1f), enabled = left > 0, sound = false) {
                next(TabuResult.SKIPPED)
            }
        }
        Spacer(Modifier.height(10.dp))
        BigButton(tr(R.string.right), acc, sound = false) { next(TabuResult.RIGHT) }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun TabuDone(acc: Accent, free: Boolean, results: List<Pair<TabuCard, TabuResult>>, onFix: (Int, TabuResult) -> Unit, onNext: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val sum = if (free) results.count { it.second == TabuResult.RIGHT } else results.sumOf { it.second.points }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(tr(R.string.time_up), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(if (sum > 0 && !free) "+$sum" else "$sum", Modifier.popIn(), color = acc.text, fontSize = 96.sp, lineHeight = 98.sp, fontWeight = FontWeight.Black)
        if (free) Text(tr(if (sum == 1) R.string.one_guessed else R.string.many_guessed), color = cs.onSurfaceVariant)
        else if (results.isNotEmpty()) Text(tr(R.string.tabu_fix), color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            results.forEachIndexed { i, (card, r) ->
                val right = r == TabuResult.RIGHT
                Row(
                    Modifier.fillMaxWidth()
                        .bouncy(enabled = !free) { onFix(i, TabuResult.entries[(r.ordinal + 1) % TabuResult.entries.size]) }
                        .playCard(if (right) acc.fill else cs.surfaceContainerHigh, if (right) Ink else cs.onSurfaceVariant)
                        .padding(horizontal = 22.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val color = if (right) Ink else cs.onSurface
                    Text(card.word, Modifier.weight(1f), color = color, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        tr(when (r) { TabuResult.RIGHT -> if (free) R.string.was_guessed else R.string.tabu_right; TabuResult.SKIPPED -> R.string.was_skipped; TabuResult.MISSED -> R.string.was_missed; TabuResult.TABOO -> if (free) R.string.g_tabu else R.string.tabu_minus }),
                        color = color,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        BigButton(tr(if (free) R.string.next_round else R.string.take_points), acc, onClick = onNext)
        Spacer(Modifier.height(12.dp))
    }
}
