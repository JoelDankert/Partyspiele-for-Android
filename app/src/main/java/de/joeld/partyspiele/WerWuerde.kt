package de.joeld.partyspiele

import android.os.VibrationEffect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun WerWuerdeGame(onExit: () -> Unit) {
    val acc = Accents.wwe
    val spicy = Prefs.wweSpicy.value
    val pool = remember(spicy) { if (spicy) Words.wwe + Words.wweSpicy else Words.wwe }
    val history = remember(spicy) { mutableStateListOf(Draw.pick("wwe", pool)) }
    var pos by remember(spicy) { mutableIntStateOf(0) }
    var counting by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    val drag = remember { Animatable(0f) }
    val enter = remember { Animatable(1f) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    /** Card flies out (left = next, right = previous), the new one pops in from behind. */
    fun go(dir: Int) {
        if (busy || counting || (dir < 0 && pos == 0)) return
        busy = true
        Sfx.play(Sfx.S.SWOOSH, rate = if (dir > 0) 1f else 0.88f)
        Sfx.haptic(VibrationEffect.EFFECT_CLICK)
        scope.launch {
            drag.animateTo(-dir * 1500f, tween(190, easing = FastOutLinearInEasing))
            if (dir > 0) {
                if (pos == history.lastIndex) history += Draw.pick("wwe", pool)
                pos++
            } else {
                pos--
            }
            enter.snapTo(0f)
            drag.snapTo(0f)
            busy = false
            enter.animateTo(1f, spring(0.55f, 450f))
        }
    }

    fun next() = go(1)
    fun prev() = go(-1)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            TopBar(tr(R.string.g_wwe), onExit) { settings = true }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                QuestionCard(
                    history[pos],
                    acc,
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = drag.value
                            rotationZ = drag.value / 40f
                            val s = 0.88f + 0.12f * enter.value
                            scaleX = s
                            scaleY = s
                            alpha = enter.value.coerceIn(0f, 1f)
                        }
                        .pointerInput(pool) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        val d = drag.value
                                        when {
                                            d < -150f -> next()
                                            d > 150f && pos > 0 -> prev()
                                            else -> drag.animateTo(0f, spring(0.55f, 500f))
                                        }
                                    }
                                },
                                onDragCancel = { scope.launch { drag.animateTo(0f) } },
                            ) { ch, dx ->
                                ch.consume()
                                // No previous card: pull right only against resistance.
                                val k = if (pos == 0 && drag.value + dx > 0f) 0.25f else 1f
                                if (!busy) scope.launch { drag.snapTo(drag.value + dx * k) }
                            }
                        }
                        .bouncy(sound = false) { next() },
                )
            }
            Row(
                Modifier.padding(20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(62.dp)
                        .bouncy(enabled = pos > 0, sound = false) { prev() }
                        .clip(ButtonShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .graphicsLayer { alpha = if (pos > 0) 1f else 0.35f },
                    contentAlignment = Alignment.Center,
                ) { Icon(AppIcons.Back, tr(R.string.prev_question), tint = MaterialTheme.colorScheme.onSurface) }
                if (Prefs.wweCount.value) SoftButton("3 · 2 · 1", Modifier.weight(1f)) { counting = true }
                BigButton(tr(R.string.next), acc, Modifier.weight(1f), sound = false) { next() }
            }
        }
        if (counting) CountOverlay(tr(R.string.point)) { counting = false }
    }
    if (settings) {
        SettingsSheet(tr(R.string.g_wwe), { settings = false }) {
            if (Words.wweSpicy.isNotEmpty()) SwitchRow(tr(R.string.spicy_questions), Prefs.wweSpicy.value) { Prefs.wweSpicy.set(it) }
            SwitchRow(tr(R.string.countdown321), Prefs.wweCount.value) { Prefs.wweCount.set(it) }
        }
    }
}

@Composable
private fun QuestionCard(q: String, acc: Accent, modifier: Modifier) {
    Box(modifier.playCard(acc.fill, Ink).padding(28.dp)) {
        Text(
            tr(R.string.wwe_lead),
            color = Ink.copy(alpha = 0.8f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.TopStart),
        )
        FitText(q, Modifier.fillMaxSize().padding(top = 36.dp), maxSize = 44.sp, color = Ink, weight = FontWeight.ExtraBold)
    }
}
