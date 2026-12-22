package de.joeld.partyspiele

import android.os.VibrationEffect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class IP { Setup, Reveal, Play, Result }

private class ImpRound(
    val word: String,
    val hint: String,
    val cat: String,
    val imposters: Set<Int>,
    val starter: Int,
    val players: Int,
    val showHint: Boolean,
    val troll: Int,
)

fun maxImposters(n: Int) = maxOf(1, (n - 1) / 2)

const val TROLL_NONE = 0
const val TROLL_ALL = 1
const val TROLL_ZERO = 2
const val TROLL_EXTRA = 3

/** Picks a special round from percentages; roll is 0..99. */
fun trollMode(enabled: Boolean, roll: Int, all: Int, zero: Int, extra: Int): Int = when {
    !enabled -> TROLL_NONE
    roll < all -> TROLL_ALL
    roll < all + zero -> TROLL_ZERO
    roll < all + zero + extra -> TROLL_EXTRA
    else -> TROLL_NONE
}

@Composable
fun ImposterGame(onExit: () -> Unit) {
    val acc = Accents.imposter
    var phase by remember { mutableStateOf(IP.Setup) }
    var round by remember { mutableStateOf<ImpRound?>(null) }
    var idx by remember { mutableIntStateOf(0) }
    var settings by remember { mutableStateOf(false) }
    BackHandler(phase != IP.Setup) { phase = IP.Setup }

    fun start() {
        val cats = Words.imposter.filter { it.id in Prefs.impCats.value && (!it.spicy || Prefs.spicy.value) }
        if (cats.isEmpty()) return
        val pool = cats.flatMap { c -> c.entries.map { Triple(it.first, it.second, c.name) } }
        val e = Draw.pick("imp", pool)
        val n = Prefs.impPlayers.value
        val base = Prefs.impCount.value.coerceIn(1, maxImposters(n))
        val troll = trollMode(
            Prefs.impTroll.value, (0 until 100).random(),
            Prefs.trollAll.value, Prefs.trollNone.value, Prefs.trollExtra.value,
        )
        val k = when (troll) {
            TROLL_ALL -> n
            TROLL_ZERO -> 0
            TROLL_EXTRA -> (base + 1).coerceAtMost(n - 1)
            else -> base
        }
        val imps = (0 until n).shuffled().take(k).toSet()
        val hint = Prefs.impHint.value
        // Without a hint, an imposter opening the round is nearly hopeless.
        val starters = (0 until n).filter { hint || it !in imps }.ifEmpty { (0 until n).toList() }
        round = ImpRound(e.first, e.second, e.third, imps, starters.random(), n, hint, troll)
        idx = 0
        phase = IP.Reveal
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar("Imposter", onBack = { if (phase == IP.Setup) onExit() else phase = IP.Setup }, onSettings = { settings = true })
        // Snapshot the round with the phase so outgoing content never shows the next round's secrets.
        AnimatedContent(phase to round, Modifier.weight(1f), transitionSpec = { phaseSwap() }, label = "imp") { (p, r) ->
            when {
                p == IP.Setup || r == null -> ImpSetup(acc) { start() }
                p == IP.Reveal -> ImpReveal(r, idx, acc) { i ->
                    if (i == idx && phase == IP.Reveal) {
                        if (idx < r.players - 1) idx++ else phase = IP.Play
                    }
                }
                p == IP.Play -> ImpPlay(r, acc) { phase = IP.Result }
                else -> ImpResult(r, acc, onAgain = { start() }, onSetup = { phase = IP.Setup })
            }
        }
    }
    if (settings) {
        SettingsSheet("Imposter", { settings = false }) {
            SwitchRow("Hinweiswort für Imposter", Prefs.impHint.value) { Prefs.impHint.set(it) }
            StepperRow("Diskussionstimer", Prefs.impTimer.value, 0, 10, format = { if (it == 0) "Aus" else "$it min" }) {
                Prefs.impTimer.set(it)
            }
            SwitchRow("Überraschungsrunden", Prefs.impTroll.value) { Prefs.impTroll.set(it) }
            if (Prefs.impTroll.value) {
                StepperRow("Alle sind Imposter", Prefs.trollAll.value, 0, 30, 1, { "$it %" }, compact = true) { Prefs.trollAll.set(it) }
                StepperRow("Kein Imposter", Prefs.trollNone.value, 0, 30, 1, { "$it %" }, compact = true) { Prefs.trollNone.set(it) }
                StepperRow("Ein Imposter mehr", Prefs.trollExtra.value, 0, 30, 1, { "$it %" }, compact = true) { Prefs.trollExtra.set(it) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImpSetup(acc: Accent, onStart: () -> Unit) {
    val cats = Words.imposter.filter { !it.spicy || Prefs.spicy.value }
    val sel = Prefs.impCats.value
    val active = cats.filter { it.id in sel }
    val all = active.size == cats.size
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Panel {
                StepperRow("Spieler", Prefs.impPlayers.value, 3, 20) {
                    Prefs.impPlayers.set(it)
                    if (Prefs.impCount.value > maxImposters(it)) Prefs.impCount.set(maxImposters(it))
                }
                StepperRow("Imposter", Prefs.impCount.value, 1, maxImposters(Prefs.impPlayers.value)) { Prefs.impCount.set(it) }
            }
            Spacer(Modifier.height(24.dp))
            CategoryChips(cats.map { it.id to "${it.emoji}  ${it.name}" }, sel, acc) { Prefs.impCats.set(it) }
            Spacer(Modifier.height(16.dp))
        }
        BigButton(if (active.isEmpty()) "Kategorie wählen" else "Starten", acc, enabled = active.isNotEmpty(), onClick = onStart)
        Spacer(Modifier.height(12.dp))
    }
}

/** Shared category picker (Imposter and Wer bin ich): header with Alle/Keine and toggle chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryChips(items: List<Pair<String, String>>, sel: Set<String>, acc: Accent, onChange: (Set<String>) -> Unit) {
    val all = items.all { it.first in sel }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Kategorien",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (all) "Keine" else "Alle",
            color = acc.a,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.bouncy {
                onChange(if (all) sel - items.map { it.first }.toSet() else sel + items.map { it.first })
            }.padding(8.dp),
        )
    }
    Spacer(Modifier.height(8.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEachIndexed { i, (id, label) ->
            Chip(label, id in sel, acc, Modifier.popIn(i * 35)) { onChange(if (id in sel) sel - id else sel + id) }
        }
    }
}

@Composable
private fun Dots(n: Int, cur: Int, acc: Accent) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(n) { j ->
            Box(
                Modifier
                    .size(if (j == cur) 10.dp else 7.dp)
                    .clip(CircleShape)
                    .background(if (j <= cur) acc.a else MaterialTheme.colorScheme.surfaceContainerHighest),
            )
        }
    }
}

@Composable
private fun ImpReveal(r: ImpRound, idx: Int, acc: Accent, onNext: (Int) -> Unit) {
    AnimatedContent(
        idx,
        transitionSpec = {
            (slideInHorizontally(spring(0.85f, 380f)) { it } + fadeIn()) togetherWith
                (slideOutHorizontally(spring(0.85f, 380f)) { -it } + fadeOut())
        },
        label = "reveal",
    ) { i ->
        var seen by remember { mutableStateOf(false) }
        var held by remember { mutableStateOf(false) }
        val imp = i in r.imposters
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Spieler ${i + 1}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(10.dp))
            Dots(r.players, i, acc)
            Spacer(Modifier.height(20.dp))
            FlipCard(
                held,
                Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        held = true
                        Sfx.play(Sfx.S.FLIP)
                        Sfx.haptic(VibrationEffect.EFFECT_CLICK)
                        tryAwaitRelease()
                        held = false
                        // Only switch the front emoji once the card was actually shown.
                        seen = true
                    })
                },
                front = {
                    Box(
                        Modifier.fillMaxSize().clip(RoundedCornerShape(32.dp)).background(acc.brush),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (seen) "🙈" else "👆", fontSize = 72.sp)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Gedrückt halten",
                                color = Color.White,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                },
                back = {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(32.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (imp) {
                                Text("Du bist", style = MaterialTheme.typography.titleLarge)
                                Text("IMPOSTER", fontSize = 46.sp, fontWeight = FontWeight.Black, color = acc.a)
                                Spacer(Modifier.height(24.dp))
                                if (r.showHint) {
                                    Text("Hinweis", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    FitText(r.hint, Modifier.fillMaxWidth(), maxSize = 30.sp, weight = FontWeight.Bold)
                                } else {
                                    Text("Kein Hinweis", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                Text(r.cat, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                FitText(r.word, Modifier.fillMaxWidth(), maxSize = 40.sp)
                            }
                        }
                    }
                },
            )
            Spacer(Modifier.height(20.dp))
            BigButton(
                if (i < r.players - 1) "Weiter zu Spieler ${i + 2}" else "Alle bereit",
                acc,
                enabled = seen && !held,
            ) { onNext(i) }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ImpPlay(r: ImpRound, acc: Accent, onReveal: () -> Unit) {
    LaunchedEffect(Unit) {
        Sfx.play(Sfx.S.GO)
        Sfx.haptic(VibrationEffect.EFFECT_HEAVY_CLICK)
    }
    val total = Prefs.impTimer.value * 60_000L
    var over by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Text("Spieler", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.popIn(0))
        Text(
            "${r.starter + 1}",
            style = MaterialTheme.typography.displayLarge.copy(brush = acc.brush, fontSize = 150.sp, fontWeight = FontWeight.Black),
            modifier = Modifier.popIn(120),
        )
        Text("beginnt", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.popIn(240))
        if (total > 0) {
            val rem = countdown(total, !over, Unit, onSecond = { if (it in 1..5) Sfx.play(Sfx.S.TICK) }) {
                over = true
                Sfx.play(Sfx.S.END)
                Sfx.long()
            }
            val s = (rem + 999) / 1000
            Spacer(Modifier.height(32.dp))
            Text(
                if (over) "Zeit um!" else "%d:%02d".format(s / 60, s % 60),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = if (over) acc.a else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { rem.toFloat() / total },
                modifier = Modifier.fillMaxWidth(0.6f).height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = acc.a,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        }
        Spacer(Modifier.weight(1f))
        BigButton("Imposter aufdecken", acc, onClick = onReveal)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ImpResult(r: ImpRound, acc: Accent, onAgain: () -> Unit, onSetup: () -> Unit) {
    LaunchedEffect(Unit) {
        Sfx.play(Sfx.S.DRAMA)
        Sfx.haptic(VibrationEffect.EFFECT_HEAVY_CLICK)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        if (r.troll != TROLL_NONE) {
            Text(
                "ÜBERRASCHUNG",
                color = Color.White,
                fontWeight = FontWeight.Black,
                modifier = Modifier.popIn(0).clip(RoundedCornerShape(50)).background(acc.brush)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
        Text(
            when {
                r.troll == TROLL_ALL -> "Alle waren"
                r.imposters.isEmpty() -> "Es gab"
                r.imposters.size > 1 -> "Die Imposter waren"
                else -> "Der Imposter war"
            },
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.popIn(0),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                r.troll == TROLL_ALL -> "Imposter!"
                r.imposters.isEmpty() -> "keinen Imposter!"
                else -> r.imposters.sorted().joinToString(" & ") { "Spieler ${it + 1}" }
            },
            style = MaterialTheme.typography.displaySmall.copy(brush = acc.brush, fontWeight = FontWeight.Black),
            textAlign = TextAlign.Center,
            modifier = Modifier.popIn(450),
        )
        Spacer(Modifier.height(32.dp))
        Text(
            "Das Wort",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.popIn(900),
        )
        FitText(r.word, Modifier.fillMaxWidth().popIn(950), maxSize = 34.sp, weight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        BigButton("Neue Runde", acc, onClick = onAgain)
        Spacer(Modifier.height(10.dp))
        SoftButton("Zur Auswahl", onClick = onSetup)
        Spacer(Modifier.height(12.dp))
    }
}
