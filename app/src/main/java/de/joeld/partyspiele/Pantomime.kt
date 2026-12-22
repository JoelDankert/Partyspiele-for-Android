package de.joeld.partyspiele

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.rememberUpdatedState
import android.os.SystemClock
import android.os.VibrationEffect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class PP { Word, Timer, Done }

private fun drawWords(): List<String> {
    val easy = if (Prefs.panSpicy.value) Words.pantomime + Words.pantomimeSpicy else Words.pantomime
    // Every included level is equally likely, so harder terms really show up.
    val levels = listOf(easy, Words.pantomimeMedium, Words.pantomimeHard).take(Prefs.panLevel.value.coerceIn(0, 2) + 1)
    val n = Prefs.panWords.value.coerceIn(1, 5)
    val out = linkedSetOf<String>()
    var guard = 0
    while (out.size < n && guard++ < 50) out += Draw.pick("pan", levels.random())
    return out.toList()
}

@Composable
fun PantomimeGame(onExit: () -> Unit) {
    val acc = Accents.pantomime
    var phase by remember { mutableStateOf(PP.Word) }
    var words by remember { mutableStateOf(drawWords()) }
    var guessed by remember { mutableStateOf(false) }
    var usedMs by remember { mutableLongStateOf(0L) }
    var settings by remember { mutableStateOf(false) }
    fun reset() {
        words = drawWords()
        phase = PP.Word
    }
    val wordCount = Prefs.panWords.value
    val level = Prefs.panLevel.value
    var drawnFor by remember { mutableStateOf(wordCount to level) }
    LaunchedEffect(wordCount, level) {
        if (phase == PP.Word && drawnFor != wordCount to level) words = drawWords()
        drawnFor = wordCount to level
    }
    BackHandler(phase != PP.Word) { if (phase == PP.Timer) phase = PP.Word else reset() }

    AnimatedContent(phase, Modifier.fillMaxSize(), transitionSpec = { phaseSwap() }, label = "pan") { p ->
        when (p) {
            PP.Word -> Column(
                Modifier.fillMaxSize().noRippleClick {
                    if (phase != PP.Word) return@noRippleClick
                    Sfx.play(Sfx.S.GO)
                    Sfx.haptic(VibrationEffect.EFFECT_HEAVY_CLICK)
                    phase = PP.Timer
                }.safeDrawingPadding(),
            ) {
                TopBar(tr(R.string.g_pantomime), onExit) { settings = true }
                Column(Modifier.weight(1f).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    WordCards(words, acc, Modifier.weight(1f))
                    Text(
                        tr(if (Prefs.panStopwatch.value) R.string.tap_to_start_watch else R.string.tap_to_start),
                        Modifier.padding(vertical = 18.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    SoftButton(tr(R.string.new_terms), icon = AppIcons.Refresh, onClick = { words = drawWords() })
                    Spacer(Modifier.height(12.dp))
                }
            }
            PP.Timer -> if (Prefs.panSmall.value) PanSmall(acc, words) { g, ms ->
                guessed = g
                usedMs = ms
                phase = PP.Done
            } else if (Prefs.panStopwatch.value) PanStopwatch(acc, words) { ms ->
                guessed = true
                usedMs = ms
                phase = PP.Done
            } else PanTimer(acc, words) { g, ms ->
                guessed = g
                usedMs = ms
                phase = PP.Done
            }
            PP.Done -> Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                TopBar(tr(R.string.g_pantomime), onExit) { settings = true }
                PanDone(Modifier.weight(1f), guessed, usedMs, words, acc) { reset() }
            }
        }
    }
    if (settings) {
        SettingsSheet(tr(R.string.g_pantomime), { settings = false }) {
            ChoiceRow(tr(R.string.difficulty), listOf(tr(R.string.easy), tr(R.string.medium), tr(R.string.hard)), Prefs.panLevel.value) { Prefs.panLevel.set(it) }
            SwitchRow(tr(R.string.small_timer), Prefs.panSmall.value) { Prefs.panSmall.set(it) }
            SwitchRow(tr(R.string.stopwatch), Prefs.panStopwatch.value) { Prefs.panStopwatch.set(it) }
            if (!Prefs.panStopwatch.value) StepperRow(tr(R.string.time), Prefs.panTime.value, 15, 180, 15, { "$it s" }) { Prefs.panTime.set(it) }
            if (Words.pantomimeSpicy.isNotEmpty()) SwitchRow(tr(R.string.spicy_terms), Prefs.panSpicy.value) { Prefs.panSpicy.set(it) }
            StepperRow(tr(R.string.term_count), Prefs.panWords.value, 1, 5) { Prefs.panWords.set(it) }
        }
    }
}

/** Full-screen timer button. No term is shown here. Gets loud and wild in the last 10 seconds. */
@Composable
private fun PanTimer(acc: Accent, words: List<String>, onEnd: (Boolean, Long) -> Unit) {
    val total = Prefs.panTime.value * 1000L
    var finished by remember { mutableStateOf(false) }
    var peek by remember { mutableStateOf(false) }
    val kick = remember { Animatable(0f) }
    val wobble = remember { Animatable(0f) }
    val flash = remember { Animatable(0f) }
    val spin = remember { Animatable(0f) }
    val flip = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun hit(s: Int, half: Boolean) {
        if (finished) return
        Sfx.play(Sfx.S.TICK, if (half) 0.55f else 1f, 1f + (10 - s) * 0.08f)
        Sfx.haptic(if (s <= 3 && !half) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_TICK)
        val strength = if (half) 0.5f else 1f
        scope.launch {
            kick.snapTo(strength)
            kick.animateTo(0f, spring(0.3f, 320f))
        }
        scope.launch {
            val dir = if ((0..1).random() == 0) -1f else 1f
            wobble.snapTo(dir * strength * (6f + (10 - s) * 1.6f))
            wobble.animateTo(0f, spring(0.22f, 260f))
        }
        if (s <= 5) scope.launch {
            flash.snapTo(0.5f * strength)
            flash.animateTo(0f, tween(420))
        }
    }

    val rem = countdown(
        total,
        !finished,
        Unit,
        onSecond = { s ->
            if (s in 1..10) {
                hit(s, false)
                if (s <= 5) scope.launch { delay(500); hit(s, true) }
            }
        },
    ) {
        finished = true
        Sfx.play(Sfx.S.END)
        Sfx.long()
        onEnd(false, total)
    }
    val frac = rem.toFloat() / total
    val secs = ((rem + 999) / 1000).toInt()
    // Every tick the number flips in; in the last 10 seconds it does a full spin.
    LaunchedEffect(secs) {
        if (finished) return@LaunchedEffect
        if (secs <= 10) {
            spin.snapTo(360f)
            spin.animateTo(0f, spring(0.6f, 260f))
        } else {
            flip.snapTo(90f)
            flip.animateTo(0f, spring(0.45f, 380f))
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .tapOrHold({ peek = it }) {
                // The start tap may be a double tap; that is not a guess yet.
                if (finished || total - rem < 700) return@tapOrHold
                finished = true
                Sfx.play(Sfx.S.WIN)
                Sfx.haptic(VibrationEffect.EFFECT_HEAVY_CLICK)
                onEnd(true, total - rem)
            },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(frac)
                .align(Alignment.BottomCenter)
                .background(acc.fill),
        )
        Box(Modifier.fillMaxSize().background(Color(0xFFFF1744).copy(alpha = flash.value)))
        // Same ink everywhere; the outline in the timer colour carries it over the empty part.
        OutlinedText(
            "$secs",
            acc.fill,
            28.dp,
            TextStyle(fontSize = 220.sp, fontWeight = FontWeight.Black),
            Modifier.align(Alignment.Center).graphicsLayer {
                val k = 1f + 0.45f * kick.value
                scaleX = k
                scaleY = k
                cameraDistance = 16f * density
                rotationX = flip.value
                rotationY = spin.value
                rotationZ = wobble.value
                translationX = wobble.value * 3f
            },
        )
        OutlinedText(
            tr(R.string.tap_guessed),
            acc.fill,
            10.dp,
            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 28.dp),
        )
        if (peek) Peek(words, acc)
    }
}

private fun clock(secs: Int): String =
    if (secs < 60) "$secs" else "${secs / 60}:${(secs % 60).toString().padStart(2, '0')}"

/** The terms stay visible; the clock (timer or stopwatch) is a card of its own below them. */
@Composable
private fun PanSmall(acc: Accent, words: List<String>, onEnd: (Boolean, Long) -> Unit) {
    val watch = remember { Prefs.panStopwatch.value }
    val total = remember { Prefs.panTime.value * 1000L }
    val start = remember { SystemClock.elapsedRealtime() }
    var finished by remember { mutableStateOf(false) }
    var up by remember { mutableStateOf(0) }
    val kick = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val rem = countdown(total, !watch && !finished, Unit, onSecond = { s ->
        if (s in 1..10) {
            Sfx.play(Sfx.S.TICK, 1f, 1f + (10 - s) * 0.08f)
            Sfx.haptic(if (s <= 3) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_TICK)
            scope.launch { kick.snapTo(1f); kick.animateTo(0f, spring(0.3f, 320f)) }
        }
    }) {
        finished = true
        Sfx.play(Sfx.S.END)
        Sfx.long()
        onEnd(false, total)
    }
    if (watch) LaunchedEffect(finished) {
        while (!finished) {
            val ms = SystemClock.elapsedRealtime() - start
            up = (ms / 1000).toInt()
            delay(1000 - ms % 1000)
        }
    }
    Column(
        Modifier.fillMaxSize().noRippleClick {
            val ms = SystemClock.elapsedRealtime() - start
            // The start tap may be a double tap; that is not a guess yet.
            if (finished || ms < 700) return@noRippleClick
            finished = true
            Sfx.play(Sfx.S.WIN)
            Sfx.haptic(VibrationEffect.EFFECT_HEAVY_CLICK)
            onEnd(true, ms.coerceAtMost(if (watch) ms else total))
        }.safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WordCards(words, acc, Modifier.weight(1f))
        Spacer(Modifier.height(12.dp))
        val cs = MaterialTheme.colorScheme
        Box(Modifier.fillMaxWidth().height(120.dp).playCard(cs.surfaceContainerHigh, cs.onSurface), contentAlignment = Alignment.Center) {
            Text(
                clock(if (watch) up else ((rem + 999) / 1000).toInt()),
                Modifier.graphicsLayer { val k = 1f + 0.25f * kick.value; scaleX = k; scaleY = k },
                color = cs.onSurface,
                fontSize = 68.sp,
                lineHeight = 72.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
        }
        Text(
            tr(R.string.tap_guessed_small),
            Modifier.padding(vertical = 14.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

/** Counts up without a limit until someone taps. */
@Composable
private fun PanStopwatch(acc: Accent, words: List<String>, onEnd: (Long) -> Unit) {
    val start = remember { SystemClock.elapsedRealtime() }
    var secs by remember { mutableStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var peek by remember { mutableStateOf(false) }
    val flip = remember { Animatable(0f) }
    LaunchedEffect(finished) {
        while (!finished) {
            val ms = SystemClock.elapsedRealtime() - start
            secs = (ms / 1000).toInt()
            delay(1000 - ms % 1000)
        }
    }
    LaunchedEffect(secs) {
        if (secs == 0) return@LaunchedEffect
        flip.snapTo(90f)
        flip.animateTo(0f, spring(0.45f, 380f))
    }
    Box(
        Modifier.fillMaxSize().background(acc.fill).tapOrHold({ peek = it }) {
            val ms = SystemClock.elapsedRealtime() - start
            // The start tap may be a double tap; that is not a guess yet.
            if (finished || ms < 700) return@tapOrHold
            finished = true
            Sfx.play(Sfx.S.WIN)
            Sfx.haptic(VibrationEffect.EFFECT_HEAVY_CLICK)
            onEnd(ms)
        },
    ) {
        Text(
            clock(secs),
            Modifier.align(Alignment.Center).graphicsLayer { cameraDistance = 16f * density; rotationX = flip.value },
            color = Ink,
            fontSize = if (secs < 60) 220.sp else if (secs < 600) 150.sp else 115.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            tr(R.string.tap_guessed),
            Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 28.dp),
            color = Ink,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (peek) Peek(words, acc)
    }
}

/** Tap, or hold to peek. Letting go after a hold is not a tap. */
private fun Modifier.tapOrHold(onHold: (Boolean) -> Unit, onTap: () -> Unit): Modifier = composed {
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    pointerInput(Unit) {
        detectTapGestures(
            onPress = { try { tryAwaitRelease() } finally { hold(false) } },
            onLongPress = { hold(true) },
            onTap = { tap() },
        )
    }.semantics { onClick { tap(); true } }
}

@Composable
private fun WordCards(words: List<String>, acc: Accent, modifier: Modifier) {
    Column(modifier.fillMaxWidth()) {
        words.forEachIndexed { i, w ->
            if (i > 0) Spacer(Modifier.height(12.dp))
            Box(Modifier.weight(1f).fillMaxWidth().playCard(acc.fill, Ink).padding(20.dp)) {
                FitText(w, Modifier.fillMaxSize(), maxSize = if (words.size == 1) 84.sp else 44.sp, minSize = 20.sp, color = Ink)
            }
        }
    }
}

/** Covers the running clock with the terms. */
@Composable
private fun Peek(words: List<String>, acc: Accent) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(20.dp)) {
        WordCards(words, acc, Modifier.fillMaxSize())
    }
}

/** Ink text on a thick rounded outline. */
@Composable
private fun OutlinedText(text: String, outline: Color, width: Dp, style: TextStyle, modifier: Modifier) {
    val stroke = with(LocalDensity.current) { Stroke(width.toPx(), join = StrokeJoin.Round) }
    val st = LocalTextStyle.current.merge(style)
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(text, color = outline, style = st.copy(drawStyle = stroke), modifier = Modifier.clearAndSetSemantics { })
        Text(text, color = Ink, style = st)
    }
}

@Composable
private fun PanDone(modifier: Modifier, guessed: Boolean, usedMs: Long, words: List<String>, acc: Accent, onNext: () -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Text(
            if (guessed) tr(R.string.guessed) else tr(R.string.time_up),
            style = MaterialTheme.typography.displayLarge.copy(color = acc.text, fontSize = 76.sp, lineHeight = 80.sp, fontWeight = FontWeight.Black),
            modifier = Modifier.popIn(),
        )
        if (guessed) {
            Text(
                tr(R.string.in_seconds, ((usedMs + 500) / 1000).toInt()),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(28.dp))
        Text(
            tr(if (words.size == 1) R.string.term else R.string.terms),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        words.forEach { FitText(it, Modifier.fillMaxWidth(), maxSize = 32.sp, weight = FontWeight.Bold) }
        Spacer(Modifier.weight(1f))
        BigButton(tr(R.string.next_round), acc, onClick = onNext)
        Spacer(Modifier.height(12.dp))
    }
}
