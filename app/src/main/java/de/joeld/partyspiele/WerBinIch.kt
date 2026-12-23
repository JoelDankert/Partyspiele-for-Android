package de.joeld.partyspiele

import android.os.SystemClock
import android.os.VibrationEffect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class HP { Decks, Ready, Play, Result }

private val Green = Color(0xFF7CCB95)
private val Orange = Color(0xFFF5B56E)

@Composable
fun WerBinIchGame(onExit: () -> Unit) {
    val acc = Accents.wbi
    var phase by remember { mutableStateOf(HP.Decks) }
    var deck by remember { mutableStateOf<Deck?>(null) }
    val results = remember { mutableStateListOf<Pair<String, Boolean>>() }
    var settings by remember { mutableStateOf(false) }
    BackHandler(phase != HP.Decks) { phase = HP.Decks }
    if (phase == HP.Ready || phase == HP.Play) LandscapeImmersive()

    AnimatedContent(phase, Modifier.fillMaxSize(), transitionSpec = { phaseSwap() }, label = "wbi") { p ->
        val d = deck
        when {
            p == HP.Decks || d == null -> Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                TopBar(tr(R.string.g_wbi), onExit) { settings = true }
                WbiSetup(acc) {
                    val chosen = Words.headsUp.filter { it.id in Prefs.wbiCats.value }
                    if (chosen.isNotEmpty()) {
                        deck = Deck("mix", "Mix", "", chosen.flatMap { it.words }.distinct())
                        results.clear()
                        phase = HP.Ready
                    }
                }
            }
            p == HP.Ready -> Box(Modifier.fillMaxSize()) {
                HeadsReady(acc) { phase = HP.Play }
                OverlayBack { phase = HP.Decks }
            }
            p == HP.Play -> Box(Modifier.fillMaxSize()) {
                HeadsPlay(d, acc, onResult = { w, ok -> results += w to ok }) { phase = HP.Result }
                OverlayBack { phase = HP.Decks }
            }
            else -> HeadsResult(
                results.toList(),
                acc,
                onAgain = { results.clear(); phase = HP.Ready },
                onDecks = { phase = HP.Decks },
            )
        }
    }
    if (settings) {
        SettingsSheet(tr(R.string.g_wbi), { settings = false }) {
            ChoiceRow(tr(R.string.controls), listOf(tr(R.string.controls_tilt), tr(R.string.controls_tap)), if (Prefs.wbiTouch.value) 1 else 0) { Prefs.wbiTouch.set(it == 1) }
            StepperRow(tr(R.string.round_time), Prefs.wbiTime.value, 30, 180, 15, { "$it s" }) { Prefs.wbiTime.set(it) }
        }
    }
}

@Composable
private fun WbiSetup(acc: Accent, onStart: () -> Unit) {
    val sel = Prefs.wbiCats.value
    val active = Words.headsUp.filter { it.id in sel }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(8.dp))
            CategoryChips(Words.headsUp.map { it.id to it.name }, sel, acc) { Prefs.wbiCats.set(it) }
            Spacer(Modifier.height(16.dp))
        }
        BigButton(if (active.isEmpty()) tr(R.string.pick_category) else tr(R.string.start), acc, enabled = active.isNotEmpty(), onClick = onStart)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun HeadsReady(acc: Accent, onGo: () -> Unit) {
    // Touch controls need no forehead position, so the countdown starts right away.
    val touch = Prefs.wbiTouch.value
    var counting by remember { mutableStateOf(touch) }
    var since by remember { mutableLongStateOf(0L) }
    if (!touch) TiltSensor { _, neutral ->
        if (!counting) {
            if (neutral) {
                val now = SystemClock.elapsedRealtime()
                if (since == 0L) since = now else if (now - since > 700) counting = true
            } else {
                since = 0L
            }
        }
    }
    Box(Modifier.fillMaxSize().background(acc.fill), contentAlignment = Alignment.Center) {
        if (counting) {
            CountOverlay(tr(R.string.go), finalMs = 450, dim = false, onDone = onGo)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ArtImage(acc.art, Ink, acc.fill, 110.dp)
                Spacer(Modifier.height(16.dp))
                Text(tr(R.string.to_forehead), color = Ink, fontSize = 48.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun HeadsPlay(deck: Deck, acc: Accent, onResult: (String, Boolean) -> Unit, onEnd: () -> Unit) {
    val total = Prefs.wbiTime.value * 1000L
    val touch = Prefs.wbiTouch.value
    val key = "wbi_${deck.id}"
    var word by remember { mutableStateOf(Draw.pick(key, deck.words)) }
    var flash by remember { mutableIntStateOf(0) }
    var over by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val rem = countdown(total, !over, Unit, onSecond = {
        if (it in 1..5) {
            Sfx.play(Sfx.S.TICK, rate = 1f + (5 - it) * 0.1f)
            Sfx.haptic(VibrationEffect.EFFECT_TICK)
        }
    }) {
        over = true
        // The open word counts as not guessed; during the flash it has already been judged.
        if (flash == 0) onResult(word, false)
        Sfx.play(Sfx.S.END)
        Sfx.long()
        onEnd()
    }
    fun judge(ok: Boolean) {
        if (flash == 0 && !over) {
            onResult(word, ok)
            if (ok) score++
            flash = if (ok) 1 else -1
            Sfx.play(if (ok) Sfx.S.CORRECT else Sfx.S.SKIP)
            Sfx.haptic(if (ok) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_DOUBLE_CLICK)
            scope.launch {
                delay(750)
                word = Draw.pick(key, deck.words)
                flash = 0
            }
        }
    }
    if (!touch) TiltSensor { ev, _ -> if (ev != TiltDetector.NONE) judge(ev == TiltDetector.DOWN) }
    val overlay by animateColorAsState(
        when (flash) {
            1 -> Green
            -1 -> Orange
            else -> Green.copy(alpha = 0f)
        },
        tween(140),
        label = "flash",
    )
    val shown = when (flash) {
        1 -> tr(R.string.right)
        -1 -> tr(R.string.skip)
        else -> word
    }
    val secs = ((rem + 999) / 1000).toInt()
    Box(Modifier.fillMaxSize().background(acc.fill)) {
        Box(Modifier.fillMaxSize().background(overlay))
        Row(
            Modifier.align(Alignment.TopStart).padding(start = 80.dp, top = 16.dp).height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) {
                Icon(AppIcons.Check, tr(R.string.was_guessed), tint = acc.fill, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text("$score", color = Ink, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
        }
        Text(
            "$secs",
            color = if (secs <= 5) Color(0xFFA32A22) else Ink,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.TopEnd).padding(28.dp),
        )
        AnimatedContent(
            shown,
            Modifier.fillMaxSize().padding(horizontal = if (touch) 96.dp else 48.dp, vertical = 76.dp),
            transitionSpec = { (scaleIn(spring(0.5f, 500f), initialScale = 0.6f) + fadeIn()) togetherWith fadeOut(tween(80)) },
            label = "word",
        ) { s ->
            FitText(s, Modifier.fillMaxSize(), maxSize = 120.sp, minSize = 24.sp, color = Ink)
        }
        if (touch) Row(Modifier.fillMaxSize()) {
            TapHalf(AppIcons.Close, tr(R.string.skip), Alignment.CenterStart) { judge(false) }
            TapHalf(AppIcons.Check, tr(R.string.right), Alignment.CenterEnd) { judge(true) }
        }
    }
}

/** Half of the screen as an invisible button, with only a small symbol at its outer edge. */
@Composable
private fun RowScope.TapHalf(icon: ImageVector, label: String, side: Alignment, onTap: () -> Unit) {
    Box(
        Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = label }.noRippleClick(onTap)
            .windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal = 28.dp),
        contentAlignment = side,
    ) { Icon(icon, null, tint = Ink, modifier = Modifier.size(36.dp)) }
}

@Composable
private fun HeadsResult(results: List<Pair<String, Boolean>>, acc: Accent, onAgain: () -> Unit, onDecks: () -> Unit) {
    val score = results.count { it.second }
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        Sfx.play(Sfx.S.WIN)
        anim.animateTo(score.toFloat(), tween(900))
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(tr(R.string.result), onDecks)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${anim.value.roundToInt()}",
                style = MaterialTheme.typography.displayLarge.copy(color = acc.text, fontSize = 130.sp, lineHeight = 130.sp, fontWeight = FontWeight.Black),
            )
            Text(
                if (score == 1) tr(R.string.one_guessed) else tr(R.string.many_guessed),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(results) { _, (w, ok) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(ButtonShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(26.dp).clip(CircleShape).background(if (ok) Green else Orange),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (ok) AppIcons.Check else AppIcons.Close,
                            if (ok) tr(R.string.was_guessed) else tr(R.string.was_missed),
                            tint = Ink,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        w,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SoftButton(tr(R.string.categories), Modifier.weight(1f), onClick = onDecks)
            BigButton(tr(R.string.again), acc, Modifier.weight(1f), onClick = onAgain)
        }
    }
}

/** Back arrow over the full-screen landscape game. */
@Composable
private fun BoxScope.OverlayBack(onBack: () -> Unit) {
    Box(
        Modifier
            .align(Alignment.TopStart)
            .padding(16.dp)
            .size(48.dp)
            .bouncy(onClick = onBack)
            .clip(CircleShape)
            .background(Ink.copy(alpha = 0.1f)),
        contentAlignment = Alignment.Center,
    ) { Icon(AppIcons.Back, tr(R.string.back), tint = Ink) }
}
