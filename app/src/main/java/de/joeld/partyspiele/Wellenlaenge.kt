package de.joeld.partyspiele

import android.os.VibrationEffect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Two opposite ends of a scale. */
data class Spectrum(val left: String, val right: String)

/** Points for the distance between needle and target centre, both in degrees (0 = far left, 180 = far right). */
fun wavePoints(dial: Float, target: Float): Int = when {
    abs(dial - target) <= 4f -> 4
    abs(dial - target) <= 12f -> 3
    abs(dial - target) <= 20f -> 2
    else -> 0
}

/** Angle on the half circle for a touch at [x], [y] relative to the hub; below the hub it snaps to the nearer end. */
fun waveAngle(x: Float, y: Float): Float =
    if (y >= 0f) (if (x < 0f) 0f else 180f) else (180f - atan2(-y, x) * 180f / PI.toFloat()).coerceIn(0f, 180f)

private enum class WP { Ready, Clue, Guess, Side, Reveal }

private fun newTarget() = Random.nextInt(8, 173).toFloat()

@Composable
fun WaveGame(onExit: () -> Unit) {
    val acc = Accents.wave
    val match = Matches.wave
    // Just for fun: no teams, no points, works with two players.
    val free = Prefs.waveFree.value
    var phase by remember { mutableStateOf(WP.Ready) }
    var spectrum by remember { mutableStateOf(Words.wave.first()) }
    var target by remember { mutableStateOf(90f) }
    var dial by remember { mutableStateOf(90f) }
    var seen by remember { mutableStateOf(false) }
    var peek by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    var roundTeam by remember { mutableStateOf(0) }
    // Fixed at the reveal: the result is still fading out when the next target is drawn.
    var points by remember { mutableStateOf(0) }
    var sideHit by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }

    fun draw() {
        spectrum = Draw.pick("wave", if (Prefs.waveSpicy.value) Words.wave + Words.waveSpicy else Words.wave)
        target = newTarget()
        seen = false
    }
    fun start() {
        draw()
        dial = 90f
        peek = false
        open = false
        shown = false
        roundTeam = match.team
        phase = WP.Clue
    }
    fun reveal(right: Boolean?) {
        points = wavePoints(dial, target)
        sideHit = right != null && right == target > dial
        if (!free) match.finish(points, sideHit, Prefs.waveGoal.value)
        phase = WP.Reveal
    }
    BackHandler(phase != WP.Ready) { phase = WP.Ready }

    LaunchedEffect(phase) {
        if (phase != WP.Reveal) return@LaunchedEffect
        Sfx.play(Sfx.S.DRAMA)
        delay(Sfx.DRAMA_HIT_MS.toLong())
        open = true
        Sfx.haptic(VibrationEffect.EFFECT_HEAVY_CLICK)
        delay(750)
        shown = true
        if (points > 0) Sfx.play(if (points == 4) Sfx.S.WIN else Sfx.S.CORRECT)
        if (points == 4) Sfx.long()
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(tr(R.string.g_wave), { if (phase == WP.Ready) onExit() else phase = WP.Ready }, if (phase == WP.Ready) ({ settings = true }) else null)
        AnimatedContent(phase == WP.Ready, Modifier.weight(1f), transitionSpec = { phaseSwap() }, label = "wave") { ready ->
            if (ready && free) FreeReady(acc, tr(R.string.wave_free_how)) { start() }
            else if (ready) TeamReady(match, acc, tr(if (match.bonus) R.string.wave_again else R.string.wave_turn, match.team + 1), tr(R.string.wave_how) + if (match.fresh && match.scores[1] == 1) "\n\n" + tr(R.string.wave_head_why) else "") { start() }
            else Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.weight(1f), Arrangement.Center, Alignment.CenterHorizontally) {
                    AnimatedContent(if (phase == WP.Reveal && !shown) null else phase, transitionSpec = { phaseSwap() }, label = "head") { p ->
                        Column(Modifier.fillMaxWidth().height(150.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                            when (p) {
                                WP.Clue -> Head(tr(R.string.wave_clue), tr(R.string.wave_clue_how))
                                WP.Guess -> Head(if (free) tr(R.string.wave_guess) else tr(R.string.team_n, roundTeam + 1), tr(R.string.wave_guess_how))
                                WP.Side -> Head(tr(R.string.team_n, 2 - roundTeam), tr(R.string.wave_side_how))
                                WP.Reveal -> if (free) {
                                    Text(
                                        tr(when (points) {
                                            4 -> R.string.wave_free_4
                                            3 -> R.string.wave_free_3
                                            2 -> R.string.wave_free_2
                                            else -> R.string.wave_free_0
                                        }),
                                        Modifier.popIn(),
                                        color = acc.text,
                                        fontSize = 60.sp,
                                        lineHeight = 64.sp,
                                        fontWeight = FontWeight.Black,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        tr(R.string.wave_points, points),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                    )
                                } else {
                                    Text(if (points > 0) "+$points" else "0", Modifier.popIn(), color = acc.text, fontSize = 92.sp, lineHeight = 94.sp, fontWeight = FontWeight.Black)
                                    Text(
                                        if (sideHit && points != 4) tr(R.string.wave_side_hit, 2 - roundTeam) else tr(R.string.wave_for_team, roundTeam + 1),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                                else -> Unit
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    WaveDial(
                        target,
                        dial,
                        open = open || peek,
                        needle = phase != WP.Clue,
                        onDial = if (phase == WP.Guess) ({ dial = it }) else null,
                        onHold = if (phase == WP.Clue) ({ peek = it; if (it) seen = true }) else null,
                    )
                    Spacer(Modifier.height(14.dp))
                    AnimatedContent(spectrum, transitionSpec = { phaseSwap() }, label = "ends") { s ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            EndCard(s.left, Fan.first(), Modifier.weight(1f))
                            EndCard(s.right, Fan.last(), Modifier.weight(1f))
                        }
                    }
                }
                when (phase) {
                    WP.Clue -> {
                        SoftButton(tr(R.string.wave_other), icon = AppIcons.Refresh) { draw() }
                        Spacer(Modifier.height(10.dp))
                        BigButton(tr(R.string.wave_clue_done), acc, enabled = seen && !peek) { phase = WP.Guess }
                    }
                    WP.Guess -> BigButton(tr(R.string.wave_lock), acc) { if (Prefs.waveSide.value && !free) phase = WP.Side else reveal(null) }
                    WP.Side -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BigButton(tr(R.string.wave_left), acc, Modifier.weight(1f)) { if (phase == WP.Side) reveal(false) }
                        BigButton(tr(R.string.wave_right), acc, Modifier.weight(1f)) { if (phase == WP.Side) reveal(true) }
                    }
                    else -> BigButton(tr(if (free) R.string.next_round else R.string.next), acc, enabled = shown) { if (free) start() else phase = WP.Ready }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
    if (settings) {
        SettingsSheet(tr(R.string.g_wave), { settings = false }) {
            if (Words.waveSpicy.isNotEmpty()) SwitchRow(tr(R.string.spicy_scales), Prefs.waveSpicy.value) { Prefs.waveSpicy.set(it) }
            SwitchRow(tr(R.string.wave_free), Prefs.waveFree.value) { Prefs.waveFree.set(it) }
            if (!Prefs.waveFree.value) {
                StepperRow(tr(R.string.points_to_win), Prefs.waveGoal.value, 5, 30) { Prefs.waveGoal.set(it) }
                SwitchRow(tr(R.string.wave_head), Prefs.waveHead.value) {
                    Prefs.waveHead.set(it)
                    match.headStart(it)
                }
                SwitchRow(tr(R.string.wave_side_setting), Prefs.waveSide.value) { Prefs.waveSide.set(it) }
            }
        }
    }
}

@Composable
private fun Head(title: String, text: String) {
    Text(title, fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun EndCard(text: String, fill: Color, modifier: Modifier) {
    Box(modifier.height(92.dp).playCard(fill, Ink).padding(horizontal = 18.dp, vertical = 14.dp)) {
        FitText(text, Modifier.fillMaxSize(), maxSize = 28.sp, minSize = 13.sp, color = Ink)
    }
}

/** Flat pastel ribs from one end of the scale to the other. */
private val Fan: List<Color> = run {
    val stops = listOf(Color(0xFFF5B8B1), Color(0xFFF8CFA0), Color(0xFFF7E3A3), Color(0xFFBDDFC0), Color(0xFFA9DDD8), Color(0xFFB5D4EE))
    List(18) { i ->
        val p = i / 17f * (stops.size - 1)
        val k = p.toInt().coerceAtMost(stops.size - 2)
        lerp(stops[k], stops[k + 1], p - k)
    }
}

private class Zone(val from: Float, val to: Float, val points: Int, val color: Color)

private val Zones = listOf(
    Zone(-20f, -12f, 2, Color(0xFFF7DE9E)),
    Zone(-12f, -4f, 3, Color(0xFFF6B685)),
    Zone(-4f, 4f, 4, Color(0xFFEE8E84)),
    Zone(4f, 12f, 3, Color(0xFFF6B685)),
    Zone(12f, 20f, 2, Color(0xFFF7DE9E)),
)

/** Half-round dial. A paper fan hides the target and folds away when [open]. */
@Composable
fun WaveDial(
    target: Float,
    dial: Float,
    open: Boolean,
    needle: Boolean,
    onDial: ((Float) -> Unit)?,
    onHold: ((Boolean) -> Unit)?,
) {
    val fold by animateFloatAsState(if (open) 1f else 0f, tween(if (open) 620 else 220, easing = FastOutSlowInEasing), label = "fold")
    // A new target stays out of sight until the fan has closed over the old one.
    val closed by remember { derivedStateOf { fold == 0f } }
    val last = remember { floatArrayOf(target) }
    if (open || closed) last[0] = target
    val drawn = last[0]
    val angle by animateFloatAsState(dial, spring(0.75f, 1400f), label = "needle")
    val grow by animateFloatAsState(if (needle) 1f else 0f, spring(0.6f, 300f), label = "grow")
    val setDial by rememberUpdatedState(onDial)
    val setHold by rememberUpdatedState(onHold)
    val now by rememberUpdatedState(dial)
    val measurer = rememberTextMeasurer()
    val number = LocalTextStyle.current.merge(TextStyle(color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black))
    val seam = MaterialTheme.colorScheme.background
    val name = tr(R.string.wave_dial)

    fun move(to: Float) {
        // One soft notch every five degrees, like a real dial.
        if ((to / 5f).toInt() != (now / 5f).toInt()) {
            Sfx.play(Sfx.S.STEP, 0.35f, 0.85f + to / 180f * 0.4f)
            Sfx.haptic(VibrationEffect.EFFECT_TICK)
        }
        setDial?.invoke(to)
    }

    val input = when {
        onDial != null -> Modifier.pointerInput("dial") {
            val hub = Offset(size.width / 2f, size.height.toFloat())
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                move(waveAngle(down.position.x - hub.x, down.position.y - hub.y))
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed) break
                    c.consume()
                    move(waveAngle(c.position.x - hub.x, c.position.y - hub.y))
                }
            }
        }.semantics {
            contentDescription = name
            progressBarRangeInfo = ProgressBarRangeInfo(dial, 0f..180f)
            setProgress { setDial?.invoke(it.coerceIn(0f, 180f)); true }
        }
        onHold != null -> Modifier.pointerInput("hold") {
            detectTapGestures(onPress = {
                Sfx.play(Sfx.S.FLIP)
                Sfx.haptic(VibrationEffect.EFFECT_CLICK)
                setHold?.invoke(true)
                try {
                    tryAwaitRelease()
                } finally {
                    setHold?.invoke(false)
                }
                Sfx.play(Sfx.S.UNFLIP)
            })
        }.semantics { contentDescription = name }
        else -> Modifier
    }

    Canvas(Modifier.fillMaxWidth().aspectRatio(2f).then(input)) {
        val hub = Offset(size.width / 2f, size.height)
        val r = size.width * 0.495f
        fun arc(color: Color, from: Float, sweep: Float) =
            drawArc(color, 180f + from, sweep, true, Offset(hub.x - r, hub.y - r), Size(2 * r, 2 * r))
        fun at(deg: Float, dist: Float): Offset {
            val a = (180f + deg) * PI.toFloat() / 180f
            return Offset(hub.x + cos(a) * dist, hub.y + sin(a) * dist)
        }

        arc(Color(0xFFFFFCF5), 0f, 180f)
        if (fold > 0f) {
            for (z in Zones) {
                val a = (drawn + z.from).coerceIn(0f, 180f)
                val b = (drawn + z.to).coerceIn(0f, 180f)
                if (b > a) arc(z.color, a, b - a)
                val mid = drawn + (z.from + z.to) / 2f
                if (mid in 3f..177f) {
                    val t = measurer.measure("${z.points}", number)
                    rotate(mid - 90f, hub) { drawText(t, topLeft = Offset(hub.x - t.size.width / 2f, hub.y - r * 0.92f)) }
                }
            }
        }
        if (fold < 1f) {
            val rib = 180f / Fan.size * (1f - fold)
            Fan.forEachIndexed { i, c ->
                arc(c, i * rib, rib)
                if (i > 0) drawLine(seam, hub, at(i * rib, r), 1.5.dp.toPx())
            }
        }
        // Printed frame, as on every card.
        val inset = r - 8.dp.toPx()
        drawArc(
            Ink.copy(alpha = 0.45f), 180f, 180f, false,
            Offset(hub.x - inset, hub.y - inset), Size(2 * inset, 2 * inset),
            style = Stroke(1.5.dp.toPx()),
        )
        if (grow > 0.01f) {
            // Slim blade: wide at the hub, pointed at the rim.
            val tip = at(angle, r * 0.93f * grow)
            val side = at(angle + 90f, 6.dp.toPx()) - hub
            clipRect { drawPath(Path().apply {
                moveTo(hub.x + side.x, hub.y + side.y)
                lineTo(tip.x, tip.y)
                lineTo(hub.x - side.x, hub.y - side.y)
                close()
            }, Ink) }
            val knob = at(angle, r * 0.66f * grow)
            clipRect {
                drawCircle(Ink, 17.dp.toPx() * grow, knob)
                drawCircle(Accents.wave.fill, 9.dp.toPx() * grow, knob)
            }
        }
        // Half hub. Dial, needle and hub all stand on the bottom edge of the canvas.
        val h = size.width * 0.07f
        drawArc(Ink, 180f, 180f, true, Offset(hub.x - h, hub.y - h), Size(2 * h, 2 * h))
    }
}
