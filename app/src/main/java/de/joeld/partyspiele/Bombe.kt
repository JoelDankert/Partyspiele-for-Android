package de.joeld.partyspiele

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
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
import kotlin.random.Random

private enum class BP { Ready, Run, Boom }

/** Hidden fuse length; tolerates a minimum above the maximum. */
fun fuseMs(minS: Int, maxS: Int, r: Random = Random): Long =
    r.nextLong(minOf(minS, maxS) * 1000L, maxOf(minS, maxS) * 1000L + 1)

/** Milliseconds until the next tick: slow at first, frantic at the end. */
fun tickGap(progress: Float): Long {
    val p = progress.coerceIn(0f, 1f)
    return (900 - 680 * p * p).toLong()
}

@Composable
fun BombeGame(onExit: () -> Unit) {
    val acc = Accents.bombe
    var phase by remember { mutableStateOf(BP.Ready) }
    var category by remember { mutableStateOf("") }
    var fuse by remember { mutableStateOf(0L) }
    var settings by remember { mutableStateOf(false) }
    BackHandler(phase != BP.Ready) { phase = BP.Ready }

    fun start() {
        val pool = if (Prefs.bombSpicy.value) Words.bombe + Words.bombeSpicy else Words.bombe
        category = Draw.pick("bombe", pool)
        fuse = fuseMs(Prefs.bombMin.value, Prefs.bombMax.value)
        Sfx.play(Sfx.S.GO)
        Sfx.haptic(VibrationEffect.EFFECT_HEAVY_CLICK)
        phase = BP.Run
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar(
            tr(R.string.g_bomb),
            onBack = { if (phase == BP.Ready) onExit() else phase = BP.Ready },
            onSettings = if (phase == BP.Run) null else ({ settings = true }),
        )
        AnimatedContent(phase to category, Modifier.weight(1f), transitionSpec = { phaseSwap() }, label = "bombe") { (p, c) ->
            when (p) {
                BP.Ready -> BombReady(acc) { start() }
                BP.Run -> BombRun(c, fuse, acc) { if (phase == BP.Run) phase = BP.Boom }
                BP.Boom -> BombBoom(c, acc) { start() }
            }
        }
    }
    if (settings) {
        SettingsSheet(tr(R.string.g_bomb), { settings = false }) {
            StepperRow(tr(R.string.bomb_min), Prefs.bombMin.value, 5, 90, 5, { "$it s" }) {
                Prefs.bombMin.set(it)
                if (Prefs.bombMax.value < it) Prefs.bombMax.set(it)
            }
            StepperRow(tr(R.string.bomb_max), Prefs.bombMax.value, 5, 120, 5, { "$it s" }) {
                Prefs.bombMax.set(it)
                if (Prefs.bombMin.value > it) Prefs.bombMin.set(it)
            }
            if (Words.bombeSpicy.isNotEmpty()) SwitchRow(tr(R.string.spicy_cats), Prefs.bombSpicy.value) { Prefs.bombSpicy.set(it) }
        }
    }
}

@Composable
private fun BombReady(acc: Accent, onStart: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        ArtImage(acc.art, acc.text, MaterialTheme.colorScheme.background, 170.dp)
        Spacer(Modifier.height(24.dp))
        Text(
            tr(R.string.bomb_how),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        Spacer(Modifier.weight(1f))
        BigButton(tr(R.string.ignite), acc, sound = false, onClick = onStart)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun BombRun(category: String, fuse: Long, acc: Accent, onBoom: () -> Unit) {
    val boom by rememberUpdatedState(onBoom)
    val kick = remember { Animatable(0f) }
    val tilt = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        var elapsed = 0L
        var nextTick = 600L
        var side = 1f
        var last = withFrameMillis { it }
        while (elapsed < fuse) {
            val now = withFrameMillis { it }
            // No frames in the background, so the fuse pauses there instead of blowing up on return.
            elapsed += (now - last).coerceIn(0L, 100L)
            last = now
            if (elapsed >= nextTick && elapsed < fuse) {
                val p = elapsed.toFloat() / fuse
                nextTick = elapsed + tickGap(p)
                side = -side
                val dir = side
                Sfx.play(Sfx.S.TICK, 0.7f + 0.3f * p, (if (dir > 0) 1f else 0.9f) + 0.35f * p)
                Sfx.haptic(if (p > 0.75f) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK)
                launch { kick.snapTo(0.4f + 0.6f * p); kick.animateTo(0f, spring(0.4f, 420f)) }
                launch { tilt.snapTo(dir * (4f + 12f * p)); tilt.animateTo(0f, spring(0.3f, 320f)) }
            }
        }
        boom()
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.weight(1f).fillMaxWidth().playCard(acc.fill, Ink).padding(24.dp),
        ) {
            FitText(category, Modifier.fillMaxSize(), maxSize = 64.sp, color = Ink)
        }
        ArtImage(
            acc.art,
            acc.text,
            MaterialTheme.colorScheme.background,
            130.dp,
            Modifier.padding(vertical = 28.dp).graphicsLayer {
                val k = 1f + 0.22f * kick.value
                scaleX = k
                scaleY = k
                rotationZ = tilt.value
            },
        )
    }
}

@Composable
private fun BombBoom(category: String, acc: Accent, onNext: () -> Unit) {
    val shake = remember { Animatable(0f) }
    val flash = remember { Animatable(1f) }
    // The phone is changing hands right now: ignore taps for a moment.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        Sfx.play(Sfx.S.BOOM)
        Sfx.long()
        launch { shake.snapTo(1f); shake.animateTo(0f, spring(0.12f, 900f)) }
        launch { flash.animateTo(0f, tween(450)) }
        delay(900)
        ready = true
    }
    Box(Modifier.fillMaxSize().graphicsLayer { translationX = shake.value * 26.dp.toPx() }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1f))
            ArtImage(Art.Boom, acc.text, Color.Transparent, 170.dp, Modifier.popIn())
            Spacer(Modifier.height(12.dp))
            Text(
                tr(R.string.boom),
                style = MaterialTheme.typography.displayLarge.copy(color = acc.text, fontSize = 84.sp, lineHeight = 88.sp, fontWeight = FontWeight.Black),
                modifier = Modifier.popIn(60),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                tr(R.string.bomb_loser),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                category,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            BigButton(tr(R.string.next_round), acc, enabled = ready, sound = false, onClick = onNext)
            Spacer(Modifier.height(12.dp))
        }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = flash.value }.background(Color.White))
    }
}
