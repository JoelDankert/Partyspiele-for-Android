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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun WerWuerdeGame(onExit: () -> Unit) {
    val acc = Accents.wwe
    val spicy = Prefs.spicy.value
    val pool = remember(spicy) { if (spicy) Words.wwe + Words.wweSpicy else Words.wwe }
    var card by remember(spicy) { mutableStateOf(0 to Draw.pick("wwe", pool)) }
    var counting by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun next() {
        if (counting) return
        card = (card.first + 1) to Draw.pick("wwe", pool)
        Sfx.play(Sfx.S.SWOOSH)
        Sfx.haptic(VibrationEffect.EFFECT_TICK)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            TopBar("Wer würde eher", onExit) { settings = true }
            AnimatedContent(
                card,
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                transitionSpec = {
                    (slideInHorizontally(spring(0.8f, 360f)) { it } + fadeIn()) togetherWith
                        (slideOutHorizontally(spring(0.8f, 360f)) { -it } + fadeOut())
                },
                label = "q",
            ) { (_, q) ->
                QuestionCard(
                    q,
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
                                        if (abs(drag.value) > 150f) {
                                            drag.snapTo(0f)
                                            next()
                                        } else {
                                            drag.animateTo(0f, spring(0.6f, 400f))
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
            Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
        Text(
            q,
            color = Color.White,
            fontSize = 31.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}
