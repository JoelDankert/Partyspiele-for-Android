package de.joeld.partyspiele

import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import android.os.SystemClock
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
import kotlinx.coroutines.delay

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
        val cats = Words.imposter.filter { it.id in Prefs.impCats.value }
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
        TopBar(tr(R.string.g_imposter), onBack = { if (phase == IP.Setup) onExit() else phase = IP.Setup }, onSettings = { settings = true })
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
        SettingsSheet(tr(R.string.g_imposter), { settings = false }) {
            SwitchRow(tr(R.string.imp_hint_setting), Prefs.impHint.value) { Prefs.impHint.set(it) }
            SwitchRow(tr(R.string.imp_show_cat), Prefs.impShowCat.value) { Prefs.impShowCat.set(it) }
            SwitchRow(tr(R.string.imp_surprise), Prefs.impTroll.value) { Prefs.impTroll.set(it) }
            if (Prefs.impTroll.value) {
                StepperRow(tr(R.string.imp_all), Prefs.trollAll.value, 0, 30, 1, { "$it %" }, compact = true) { Prefs.trollAll.set(it) }
                StepperRow(tr(R.string.imp_none), Prefs.trollNone.value, 0, 30, 1, { "$it %" }, compact = true) { Prefs.trollNone.set(it) }
                StepperRow(tr(R.string.imp_extra), Prefs.trollExtra.value, 0, 30, 1, { "$it %" }, compact = true) { Prefs.trollExtra.set(it) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImpSetup(acc: Accent, onStart: () -> Unit) {
    val cats = Words.imposter
    val sel = Prefs.impCats.value
    val active = cats.filter { it.id in sel }
    val all = active.size == cats.size
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Panel {
                StepperRow(tr(R.string.players), Prefs.impPlayers.value, 3, 20) {
                    Prefs.impPlayers.set(it)
                    if (Prefs.impCount.value > maxImposters(it)) Prefs.impCount.set(maxImposters(it))
                }
                StepperRow(tr(R.string.imposters), Prefs.impCount.value, 1, maxImposters(Prefs.impPlayers.value)) { Prefs.impCount.set(it) }
            }
            Spacer(Modifier.height(24.dp))
            CategoryChips(cats.map { it.id to it.name }, sel, acc) { Prefs.impCats.set(it) }
            Spacer(Modifier.height(16.dp))
        }
        BigButton(if (active.isEmpty()) tr(R.string.pick_category) else tr(R.string.start), acc, enabled = active.isNotEmpty(), onClick = onStart)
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
            tr(R.string.categories),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (all) tr(R.string.none) else tr(R.string.all),
            color = acc.text,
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
            Chip(label, id in sel, acc, Modifier.popIn(i * 20)) { onChange(if (id in sel) sel - id else sel + id) }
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
                    .background(if (j <= cur) acc.text else MaterialTheme.colorScheme.surfaceContainerHighest),
            )
        }
    }
}

/** Printed corner like on a playing card: player number above the game's symbol. */
@Composable
private fun CardIndex(n: Int, acc: Accent, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$n", fontSize = 36.sp, lineHeight = 36.sp, fontWeight = FontWeight.Black, color = acc.text)
        ArtImage(acc.art, acc.text, MaterialTheme.colorScheme.surfaceContainerLowest, 28.dp)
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
            Text(tr(R.string.player_n, i + 1), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(10.dp))
            Dots(r.players, i, acc)
            Spacer(Modifier.height(20.dp))
            FlipCard(
                held,
                // Above its siblings: the turning card swings over the button below.
                Modifier.zIndex(1f).weight(1f).fillMaxWidth().pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        held = true
                        Sfx.play(Sfx.S.FLIP)
                        Sfx.haptic(VibrationEffect.EFFECT_CLICK)
                        val t0 = SystemClock.elapsedRealtime()
                        tryAwaitRelease()
                        held = false
                        Sfx.play(Sfx.S.UNFLIP)
                        // A short accidental touch never turned the card far enough to read it.
                        if (SystemClock.elapsedRealtime() - t0 < 300) return@detectTapGestures
                        // Only switch the front emoji once the card was actually shown.
                        seen = true
                    })
                },
                front = {
                    Box(
                        Modifier.fillMaxSize().playCard(acc.fill, Ink),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ArtImage(acc.art, Ink, acc.fill, 150.dp)
                            Spacer(Modifier.height(24.dp))
                            Text(
                                if (seen) tr(R.string.look_again) else tr(R.string.hold),
                                color = Ink,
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
                            .playCard(MaterialTheme.colorScheme.surfaceContainerLowest, acc.text)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CardIndex(i + 1, acc, Modifier.align(Alignment.TopStart))
                        CardIndex(i + 1, acc, Modifier.align(Alignment.BottomEnd).graphicsLayer { rotationZ = 180f })
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (imp) {
                                Text(tr(R.string.you_are), style = MaterialTheme.typography.titleLarge)
                                FitText(tr(R.string.imposter_caps), Modifier.fillMaxWidth(), maxSize = 60.sp, color = acc.text)
                                Spacer(Modifier.height(24.dp))
                                if (r.showHint) {
                                    Text(tr(R.string.hint), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    FitText(r.hint, Modifier.fillMaxWidth(), maxSize = 30.sp, weight = FontWeight.Bold)
                                } else {
                                    Text(tr(R.string.no_hint), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                if (Prefs.impShowCat.value) {
                                    Text(r.cat, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(8.dp))
                                }
                                FitText(r.word, Modifier.fillMaxWidth(), maxSize = 60.sp)
                            }
                        }
                    }
                },
            )
            Spacer(Modifier.height(20.dp))
            BigButton(
                if (i < r.players - 1) tr(R.string.to_player, i + 2) else tr(R.string.all_ready),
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
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Text(tr(R.string.player), style = MaterialTheme.typography.headlineSmall)
        Text(
            "${r.starter + 1}",
            style = MaterialTheme.typography.displayLarge.copy(color = acc.text, fontSize = 190.sp, lineHeight = 190.sp, fontWeight = FontWeight.Black),
            modifier = Modifier.popIn(),
        )
        Text(tr(R.string.begins), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.weight(1f))
        BigButton(tr(R.string.reveal), acc, sound = false, onClick = onReveal)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ImpResult(r: ImpRound, acc: Accent, onAgain: () -> Unit, onSetup: () -> Unit) {
    val names = r.imposters.sorted().map { tr(R.string.player_n, it + 1) }.joinToString(" & ")
    LaunchedEffect(Unit) {
        Sfx.play(Sfx.S.DRAMA)
        delay(Sfx.DRAMA_HIT_MS.toLong())
        Sfx.haptic(VibrationEffect.EFFECT_HEAVY_CLICK)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        if (r.troll != TROLL_NONE) {
            Text(
                tr(R.string.surprise),
                color = Ink,
                fontWeight = FontWeight.Black,
                modifier = Modifier.popIn(Sfx.DRAMA_HIT_MS).clip(RoundedCornerShape(6.dp)).background(acc.fill)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
        Text(
            when {
                r.troll == TROLL_ALL -> tr(R.string.res_all)
                r.imposters.isEmpty() -> tr(R.string.res_none)
                r.imposters.size > 1 -> tr(R.string.res_many)
                else -> tr(R.string.res_one)
            },
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                r.troll == TROLL_ALL -> tr(R.string.res_all2)
                r.imposters.isEmpty() -> tr(R.string.res_none2)
                else -> names
            },
            style = MaterialTheme.typography.displayMedium.copy(color = acc.text, fontWeight = FontWeight.Black),
            textAlign = TextAlign.Center,
            modifier = Modifier.popIn(Sfx.DRAMA_HIT_MS),
        )
        Spacer(Modifier.height(32.dp))
        Text(
            tr(R.string.the_word),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FitText(r.word, Modifier.fillMaxWidth(), maxSize = 34.sp, weight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        BigButton(tr(R.string.new_round), acc, onClick = onAgain)
        Spacer(Modifier.height(10.dp))
        SoftButton(tr(R.string.to_setup), onClick = onSetup)
        Spacer(Modifier.height(12.dp))
    }
}
