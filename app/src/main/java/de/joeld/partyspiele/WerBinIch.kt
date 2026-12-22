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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class HP { Decks, Ready, Play, Result }

private val Green = Color(0xFF12B76A)
private val Orange = Color(0xFFF79009)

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
                TopBar("Wer bin ich", onExit) { settings = true }
                DeckGrid {
                    deck = it
                    results.clear()
                    phase = HP.Ready
                }
            }
            p == HP.Ready -> HeadsReady(acc) { phase = HP.Play }
            p == HP.Play -> HeadsPlay(d, acc, onResult = { w, ok -> results += w to ok }) { phase = HP.Result }
            else -> HeadsResult(
                results.toList(),
                acc,
                onAgain = { results.clear(); phase = HP.Ready },
                onDecks = { phase = HP.Decks },
            )
        }
    }
    if (settings) {
        SettingsSheet("Wer bin ich", { settings = false }) {
            StepperRow("Rundenzeit", Prefs.wbiTime.value, 30, 180, 15, { "$it s" }) { Prefs.wbiTime.set(it) }
        }
    }
}

@Composable
private fun DeckGrid(onPick: (Deck) -> Unit) {
    LazyVerticalGrid(
        GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(Words.headsUp) { i, d ->
            val a = Accents.all[i % Accents.all.size]
            Box(
                Modifier
                    .aspectRatio(0.95f)
                    .popIn((i % 6) * 40)
                    .bouncy { onPick(d) }
                    .clip(RoundedCornerShape(28.dp))
                    .background(a.brush)
                    .padding(18.dp),
            ) {
                Text(d.emoji, fontSize = 42.sp, modifier = Modifier.align(Alignment.TopStart))
                Column(Modifier.align(Alignment.BottomStart)) {
                    Text(d.name, color = Color.White, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black)
                    Text(
                        "${d.words.size} Begriffe",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeadsReady(acc: Accent, onGo: () -> Unit) {
    var counting by remember { mutableStateOf(false) }
    var since by remember { mutableLongStateOf(0L) }
    TiltSensor { _, neutral ->
        if (!counting) {
            if (neutral) {
                val now = SystemClock.elapsedRealtime()
                if (since == 0L) since = now else if (now - since > 700) counting = true
            } else {
                since = 0L
            }
        }
    }
    Box(Modifier.fillMaxSize().background(acc.brush), contentAlignment = Alignment.Center) {
        if (counting) {
            CountOverlay("Los!", finalMs = 450, dim = false, onDone = onGo)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("📱", fontSize = 64.sp)
                Spacer(Modifier.height(12.dp))
                Text("An die Stirn halten", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun HeadsPlay(deck: Deck, acc: Accent, onResult: (String, Boolean) -> Unit, onEnd: () -> Unit) {
    val total = Prefs.wbiTime.value * 1000L
    val key = "wbi_${deck.id}"
    var word by remember { mutableStateOf(Draw.pick(key, deck.words)) }
    var flash by remember { mutableIntStateOf(0) }
    var over by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val rem = countdown(total, !over, Unit, onSecond = { if (it in 1..5) Sfx.play(Sfx.S.TICK) }) {
        over = true
        Sfx.play(Sfx.S.END)
        Sfx.long()
        onEnd()
    }
    TiltSensor { ev, _ ->
        if (ev != TiltDetector.NONE && flash == 0 && !over) {
            val ok = ev == TiltDetector.DOWN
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
        1 -> "Richtig!"
        -1 -> "Weiter"
        else -> word
    }
    val secs = ((rem + 999) / 1000).toInt()
    Box(Modifier.fillMaxSize().background(acc.brush)) {
        Box(Modifier.fillMaxSize().background(overlay))
        Text(
            "✓ $score",
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.TopStart).padding(28.dp),
        )
        Text(
            "$secs",
            color = if (secs <= 5) Color(0xFFFFE066) else Color.White,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.TopEnd).padding(28.dp),
        )
        AnimatedContent(
            shown,
            Modifier.align(Alignment.Center).padding(horizontal = 48.dp),
            transitionSpec = { (scaleIn(spring(0.5f, 500f), initialScale = 0.6f) + fadeIn()) togetherWith fadeOut(tween(80)) },
            label = "word",
        ) { s ->
            val fs = when {
                s.length <= 10 -> 80.sp
                s.length <= 16 -> 62.sp
                s.length <= 24 -> 48.sp
                else -> 38.sp
            }
            Text(
                s,
                color = Color.White,
                fontSize = fs,
                lineHeight = fs * 1.1f,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
        }
    }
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
        TopBar("Ergebnis", onDecks)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${anim.value.roundToInt()}",
                style = MaterialTheme.typography.displayLarge.copy(brush = acc.brush, fontSize = 120.sp, fontWeight = FontWeight.Black),
            )
            Text(
                if (score == 1) "Begriff erraten" else "Begriffe erraten",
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
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (ok) "✓" else "✕", color = if (ok) Green else Orange, fontWeight = FontWeight.Black, fontSize = 18.sp)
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
            SoftButton("Kategorien", Modifier.weight(1f), onClick = onDecks)
            BigButton("Nochmal", acc, Modifier.weight(1f), onClick = onAgain)
        }
    }
}
