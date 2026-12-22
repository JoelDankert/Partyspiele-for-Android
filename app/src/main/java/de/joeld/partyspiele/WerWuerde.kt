package de.joeld.partyspiele

import android.os.VibrationEffect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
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
    val spicy = Prefs.spicy.value
    val pool = remember(spicy) { if (spicy) Words.wwe + Words.wweSpicy else Words.wwe }
    val history = remember(spicy) { mutableStateListOf(Draw.pick("wwe", pool)) }
    var pos by remember(spicy) { mutableIntStateOf(0) }
    var counting by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun next() {
        if (counting) return
        if (pos == history.lastIndex) history += Draw.pick("wwe", pool)
        pos++
        Sfx.play(Sfx.S.SWOOSH)
        Sfx.haptic(VibrationEffect.EFFECT_TICK)
    }

    fun prev() {
        if (counting || pos == 0) return
        pos--
        Sfx.play(Sfx.S.SWOOSH)
        Sfx.haptic(VibrationEffect.EFFECT_TICK)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            TopBar("Wer würde eher", onExit) { settings = true }
            AnimatedContent(
                pos,
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                transitionSpec = {
                    val fwd = targetState > initialState
                    (slideInHorizontally(spring(0.8f, 360f)) { if (fwd) it else -it } + fadeIn()) togetherWith
                        (slideOutHorizontally(spring(0.8f, 360f)) { if (fwd) -it else it } + fadeOut())
                },
                label = "q",
            ) { p ->
                QuestionCard(
                    history[p],
                    acc,
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = drag.value
                            rotationZ = drag.value / 45f
                        }
                        .pointerInput(pool) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        val d = drag.value
                                        when {
                                            d < -150f -> { drag.snapTo(0f); next() }
                                            d > 150f && pos > 0 -> { drag.snapTo(0f); prev() }
                                            else -> drag.animateTo(0f, spring(0.6f, 400f))
                                        }
                                    }
                                },
                                onDragCancel = { scope.launch { drag.animateTo(0f) } },
                            ) { ch, dx ->
                                ch.consume()
                                scope.launch { drag.snapTo(drag.value + dx) }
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
                        .bouncy(enabled = pos > 0) { prev() }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .graphicsLayer { alpha = if (pos > 0) 1f else 0.35f },
                    contentAlignment = Alignment.Center,
                ) { Icon(AppIcons.Back, "Vorherige Frage", tint = MaterialTheme.colorScheme.onSurface) }
                if (Prefs.wweCount.value) SoftButton("3 · 2 · 1", Modifier.weight(1f)) { counting = true }
                BigButton("Nächste", acc, Modifier.weight(1f)) { next() }
            }
        }
        if (counting) CountOverlay("Zeigt!") { counting = false }
    }
    if (settings) {
        SettingsSheet("Wer würde eher", { settings = false }) {
            SwitchRow("3-2-1-Countdown", Prefs.wweCount.value) { Prefs.wweCount.set(it) }
        }
    }
}

@Composable
private fun QuestionCard(q: String, acc: Accent, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(34.dp)).background(acc.brush).padding(28.dp)) {
        Text(
            "Wer würde eher …",
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.TopStart),
        )
        FitText(q, Modifier.fillMaxSize().padding(top = 36.dp), maxSize = 31.sp, color = Color.White, weight = FontWeight.ExtraBold)
    }
}
