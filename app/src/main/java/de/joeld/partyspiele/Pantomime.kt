package de.joeld.partyspiele

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class PP { Choose, Show, Timer, Done }

private fun draw3(): List<String> {
    val pool = if (Prefs.panSpicy.value) Words.pantomime + Words.pantomimeSpicy else Words.pantomime
    val n = Prefs.panWords.value.coerceIn(1, 5)
    val out = mutableListOf<String>()
    var guard = 0
    while (out.size < n && out.size < pool.size && guard++ < 50) {
        val w = Draw.pick("pan", pool)
        if (w !in out) out += w
    }
    return out
}

@Composable
fun PantomimeGame(onExit: () -> Unit) {
    val acc = Accents.pantomime
    var phase by remember { mutableStateOf(PP.Choose) }
    var options by remember { mutableStateOf(draw3()) }
    var chosen by remember { mutableStateOf("") }
    var guessed by remember { mutableStateOf(false) }
    var usedMs by remember { mutableLongStateOf(0L) }
    var settings by remember { mutableStateOf(false) }
    fun reset() {
        options = draw3()
        phase = PP.Choose
    }
    val wordCount = Prefs.panWords.value
    LaunchedEffect(wordCount) { if (phase == PP.Choose && options.size != wordCount) options = draw3() }
    BackHandler(phase != PP.Choose) { if (phase == PP.Show) phase = PP.Choose else reset() }

    AnimatedContent(phase, Modifier.fillMaxSize(), transitionSpec = { phaseSwap() }, label = "pan") { p ->
        when (p) {
            PP.Choose -> Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                TopBar(tr(R.string.g_pantomime), onExit) { settings = true }
                PanChoose(
                    options,
                    acc,
                    Modifier.weight(1f),
                    onPick = { chosen = it; phase = PP.Show },
                    onReroll = { options = draw3() },
                )
            }
            PP.Show -> Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                TopBar(tr(R.string.g_pantomime), { phase = PP.Choose })
                Column(Modifier.weight(1f).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        tr(R.string.your_term),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.weight(1f).fillMaxWidth().playCard(acc.fill, Ink).padding(24.dp)) {
                        FitText(chosen, Modifier.fillMaxSize(), maxSize = 84.sp, minSize = 22.sp, color = Ink)
                    }
                    Spacer(Modifier.height(20.dp))
                    BigButton(tr(R.string.to_timer), acc) { phase = PP.Timer }
                    Spacer(Modifier.height(12.dp))
                }
            }
            PP.Timer -> PanTimer(acc) { g, ms ->
                guessed = g
                usedMs = ms
                phase = PP.Done
            }
            PP.Done -> Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                TopBar(tr(R.string.g_pantomime), onExit) { settings = true }
                PanDone(Modifier.weight(1f), guessed, usedMs, chosen, acc) { reset() }
            }
        }
    }
    if (settings) {
        SettingsSheet(tr(R.string.g_pantomime), { settings = false }) {
            StepperRow(tr(R.string.time), Prefs.panTime.value, 15, 180, 15, { "$it s" }) { Prefs.panTime.set(it) }
            if (Words.pantomimeSpicy.isNotEmpty()) SwitchRow(tr(R.string.spicy_terms), Prefs.panSpicy.value) { Prefs.panSpicy.set(it) }
            StepperRow(tr(R.string.term_count), Prefs.panWords.value, 1, 5) { Prefs.panWords.set(it) }
        }
    }
}

@Composable
private fun PanChoose(
    options: List<String>,
    acc: Accent,
    modifier: Modifier,
    onPick: (String) -> Unit,
    onReroll: () -> Unit,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Text(
            if (options.size == 1) tr(R.string.your_term) else tr(R.string.pick_term),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 14.dp),
        )
        options.forEachIndexed { i, w ->
            key(w) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .bouncy { onPick(w) }
                        .playCard(acc.fill, Ink)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    FitText(w, Modifier.fillMaxSize(), maxSize = 40.sp, color = Ink)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        SoftButton(tr(R.string.new_terms), icon = AppIcons.Refresh, onClick = onReroll)
        Spacer(Modifier.height(12.dp))
    }
}

/** Full-screen timer button. No term is shown here. Gets loud and wild in the last 10 seconds. */
@Composable
private fun PanTimer(acc: Accent, onEnd: (Boolean, Long) -> Unit) {
    val total = Prefs.panTime.value * 1000L
    var running by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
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
        running && !finished,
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
    LaunchedEffect(secs, running) {
        if (!running || finished) return@LaunchedEffect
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
            .noRippleClick {
                if (finished) return@noRippleClick
                if (!running) {
                    running = true
                    Sfx.play(Sfx.S.GO)
                    Sfx.haptic(VibrationEffect.EFFECT_HEAVY_CLICK)
                } else {
                    finished = true
                    Sfx.play(Sfx.S.WIN)
                    Sfx.haptic(VibrationEffect.EFFECT_HEAVY_CLICK)
                    onEnd(true, total - rem)
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(if (running) frac else 1f)
                .align(Alignment.BottomCenter)
                .background(acc.fill),
        )
        Box(Modifier.fillMaxSize().background(Color(0xFFFF1744).copy(alpha = flash.value)))
        if (!running) {
            Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(150.dp).clip(CircleShape).background(Ink),
                    contentAlignment = Alignment.Center,
                ) { Icon(AppIcons.Play, tr(R.string.start), tint = acc.fill, modifier = Modifier.size(84.dp)) }
                Spacer(Modifier.height(24.dp))
                Text(
                    tr(R.string.tap_to_start),
                    color = Ink,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(tr(R.string.n_seconds, secs), color = Ink.copy(alpha = 0.8f), style = MaterialTheme.typography.titleMedium)
            }
        } else {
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
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 28.dp),
            )
        }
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
private fun PanDone(modifier: Modifier, guessed: Boolean, usedMs: Long, word: String, acc: Accent, onNext: () -> Unit) {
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
            tr(R.string.term),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FitText(word, Modifier.fillMaxWidth(), maxSize = 32.sp, weight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        BigButton(tr(R.string.next_round), acc, onClick = onNext)
        Spacer(Modifier.height(12.dp))
    }
}
