package de.joeld.partyspiele

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.core.view.WindowCompat
import androidx.core.graphics.drawable.toDrawable
import androidx.compose.ui.graphics.toArgb
import android.app.Activity
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.foundation.border
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import kotlinx.coroutines.delay
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding

/**
 * Centered text that shrinks until every single word fits on one line (no mid-word breaks)
 * and the whole text fits the available height.
 */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    maxSize: TextUnit,
    minSize: TextUnit = 14.sp,
    color: Color = Color.Unspecified,
    weight: FontWeight = FontWeight.Black,
) {
    val measurer = rememberTextMeasurer()
    val base = LocalTextStyle.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val maxW = constraints.maxWidth
        val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE
        val size = remember(text, maxW, maxH, maxSize) {
            var s = maxSize.value
            val words = text.split(' ', '\n').filter { it.isNotEmpty() }
            while (s > minSize.value) {
                val st = base.merge(TextStyle(fontSize = s.sp, lineHeight = (s * 1.12f).sp, fontWeight = weight))
                val longest = words.maxOfOrNull { measurer.measure(it, st, softWrap = false, maxLines = 1).size.width } ?: 0
                val full = measurer.measure(text, st, constraints = Constraints(maxWidth = maxW))
                if (longest <= maxW && full.size.height <= maxH) break
                s -= 2f
            }
            s.coerceAtLeast(minSize.value)
        }
        Text(
            text,
            color = color,
            fontSize = size.sp,
            lineHeight = (size * 1.12f).sp,
            fontWeight = weight,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalTextApi::class)
private fun cut(w: Int, width: Float, optical: Float) = Font(
    R.font.bricolage,
    FontWeight(w),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(w.coerceAtMost(800)),
        FontVariation.width(width),
        FontVariation.Setting("opsz", optical),
    ),
)

/** Normal width for reading, condensed poster cut for everything ExtraBold and up. */
private val Bricolage = FontFamily(
    cut(400, 100f, 14f), cut(500, 100f, 14f), cut(600, 100f, 14f), cut(700, 100f, 18f),
    cut(800, 75f, 48f), cut(900, 75f, 48f),
)

private val AppType = Typography().run {
    fun TextStyle.f() = copy(fontFamily = Bricolage)
    copy(
        displayLarge.f(), displayMedium.f(), displaySmall.f(),
        headlineLarge.f(), headlineMedium.f(), headlineSmall.f(),
        titleLarge.f(), titleMedium.f(), titleSmall.f(),
        bodyLarge.f(), bodyMedium.f(), bodySmall.f(),
        labelLarge.f(), labelMedium.f(), labelSmall.f(),
    )
}

private val Light = lightColorScheme(
    primary = Ink, onPrimary = Paper,
    background = Paper, onBackground = Ink, surface = Paper, onSurface = Ink, onSurfaceVariant = Color(0xFF6B6257),
    surfaceVariant = Color(0xFFEBE1CF), outline = Color(0xFF8C8172), outlineVariant = Color(0xFFDDD1BC),
    surfaceContainerLowest = Color(0xFFFFFCF5), surfaceContainerLow = Color(0xFFFFFAF0), surfaceContainer = Color(0xFFF2E9D8),
    surfaceContainerHigh = Color(0xFFEDE3D0), surfaceContainerHighest = Color(0xFFE6DBC6),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFF1E7D6), onPrimary = Ink,
    background = Color(0xFF1D1A17), onBackground = Color(0xFFF1E7D6), surface = Color(0xFF1D1A17), onSurface = Color(0xFFF1E7D6),
    onSurfaceVariant = Color(0xFFB8AC9A), surfaceVariant = Color(0xFF3A342E), outline = Color(0xFF8F8475), outlineVariant = Color(0xFF453E36),
    surfaceContainerLowest = Color(0xFF2C2722), surfaceContainerLow = Color(0xFF27231F), surfaceContainer = Color(0xFF2A2621),
    surfaceContainerHigh = Color(0xFF342F29), surfaceContainerHighest = Color(0xFF403A33),
)

@Composable
fun isDark(): Boolean = when (Prefs.theme.value) {
    1 -> false
    2 -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isDark()
    val act = LocalContext.current as? Activity
    // The system bars and window follow the chosen design, not only the system setting.
    if (act != null) SideEffect {
        act.window.setBackgroundDrawable((if (dark) Dark else Light).background.toArgb().toDrawable())
        WindowCompat.getInsetsController(act.window, act.window.decorView).run {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = AppType, content = content)
}

/** One flat pastel per game. [deep] is the same hue, dark enough for text on paper. */
class Accent(val fill: Color, val deep: Color, val art: Art) {
    /** Accent-coloured text on the app background. */
    val text: Color
        @Composable get() = if (isDark()) fill else deep
}

object Accents {
    val imposter = Accent(Color(0xFFF3A59D), Color(0xFF9E352E), Art.Imposter)
    val pantomime = Accent(Color(0xFFF9E28C), Color(0xFF75570A), Art.Pantomime)
    val wwe = Accent(Color(0xFFF8BFDA), Color(0xFF96376F), Art.WerWuerde)
    val wbi = Accent(Color(0xFFB4DC9C), Color(0xFF3A6826), Art.WerBinIch)
    val wolf = Accent(Color(0xFF9AC2EE), Color(0xFF2A5688), Art.Wolf)
    val tabu = Accent(Color(0xFFC9AEF0), Color(0xFF5F4196), Art.Tabu)
    val wave = Accent(Color(0xFF8FD8D0), Color(0xFF1A655F), Art.Wave)
    val bombe = Accent(Color(0xFFF8B97E), Color(0xFF8A4712), Art.Bombe)
}

object AppIcons {
    private fun icon(name: String, path: String) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black))
            .build()

    val Back = icon("back", "M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z")
    val Tune = icon("tune", "M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7zm14 4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z")
    val Refresh = icon("refresh", "M17.65,6.35C16.2,4.9 14.21,4 12,4c-4.42,0 -7.99,3.58 -7.99,8s3.57,8 7.99,8c3.73,0 6.84,-2.55 7.73,-6h-2.08c-0.82,2.33 -3.04,4 -5.65,4 -3.31,0 -6,-2.69 -6,-6s2.69,-6 6,-6c1.66,0 3.14,0.69 4.22,1.78L13,11h7V4l-2.35,2.35z")
    val Check = icon("check", "M9 16.17L5.53 12.7c-.39-.39-1.02-.39-1.41 0-.39.39-.39 1.02 0 1.41l4.18 4.18c.39.39 1.02.39 1.41 0L20.29 7.71c.39-.39.39-1.02 0-1.41-.39-.39-1.02-.39-1.41 0L9 16.17z")
    val Close = icon("close", "M18.3 5.71c-.39-.39-1.02-.39-1.41 0L12 10.59 7.11 5.7c-.39-.39-1.02-.39-1.41 0-.39.39-.39 1.02 0 1.41L10.59 12 5.7 16.89c-.39.39-.39 1.02 0 1.41.39.39 1.02.39 1.41 0L12 13.41l4.89 4.89c.39.39 1.02.39 1.41 0 .39-.39.39-1.02 0-1.41L13.41 12l4.89-4.89c.38-.38.38-1.02 0-1.4z")
    val Heart = icon("heart", "M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z")
    val Play = icon("play", "M8,5v14l11,-7z")
}

/**
 * Press feedback without ripple: springy scale, tap sound and haptic.
 * [instant] fires sound and haptic on touch-down like a real key; keep it off inside scrolling lists.
 */
fun Modifier.bouncy(enabled: Boolean = true, sound: Boolean = true, instant: Boolean = false, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed && enabled) 0.94f else 1f, spring(0.45f, 700f), label = "bouncy")
    if (sound && instant) {
        LaunchedEffect(src) { src.interactions.collect { if (it is PressInteraction.Press) Sfx.tap() } }
    }
    this
        .graphicsLayer { scaleX = s; scaleY = s }
        .clickable(interactionSource = src, indication = null, enabled = enabled) {
            if (sound && !instant) Sfx.tap()
            onClick()
        }
}

fun Modifier.noRippleClick(onClick: () -> Unit): Modifier = composed {
    clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
}

fun Modifier.popIn(delayMs: Int = 0): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        a.animateTo(1f, spring(0.55f, 320f))
    }
    graphicsLayer {
        val v = a.value
        alpha = v.coerceIn(0f, 1f)
        scaleX = 0.7f + 0.3f * v
        scaleY = 0.7f + 0.3f * v
    }
}

fun <S> AnimatedContentTransitionScope<S>.phaseSwap(): ContentTransform =
    (fadeIn(tween(240, 80)) + scaleIn(tween(260, 80), initialScale = 0.94f)) togetherWith fadeOut(tween(90))

@Composable
fun BigButton(text: String, acc: Accent, modifier: Modifier = Modifier, enabled: Boolean = true, sound: Boolean = true, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier
            .fillMaxWidth()
            .height(62.dp)
            .bouncy(enabled = enabled, sound = sound, instant = true, onClick = onClick)
            .clip(ButtonShape)
            .background(if (enabled) cs.primary else cs.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (enabled) cs.onPrimary else cs.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun SoftButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, sound: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .height(62.dp)
            .bouncy(enabled = enabled, sound = sound, instant = true, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clip(ButtonShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun IconBtn(icon: ImageVector, desc: String, tint: Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).bouncy(instant = true, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = tint) }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, onSettings: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBtn(AppIcons.Back, tr(R.string.back), onClick = onBack)
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        if (onSettings != null) IconBtn(AppIcons.Tune, tr(R.string.settings), onClick = onSettings)
    }
}

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 18.dp, vertical = 4.dp),
        content = content,
    )
}

@Composable
fun Chip(text: String, selected: Boolean, acc: Accent, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier
            .bouncy(onClick = onClick)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) acc.fill else Color.Transparent)
            .border(1.5.dp, if (selected) acc.fill else cs.outlineVariant, RoundedCornerShape(10.dp))
            .padding(horizontal = 16.dp, vertical = 11.dp),
    ) {
        Text(
            text,
            color = if (selected) Ink else cs.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Stepper button; holding it keeps counting. */
@Composable
private fun RoundBtn(symbol: String, enabled: Boolean, up: Boolean, small: Boolean = false, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val active by rememberUpdatedState(enabled)
    val act by rememberUpdatedState(onClick)
    var repeated by remember { mutableStateOf(false) }
    val s by animateFloatAsState(if (pressed && enabled) 0.88f else 1f, spring(0.45f, 700f), label = "step")
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        repeated = false
        delay(420)
        while (active) {
            repeated = true
            Sfx.step(up)
            act()
            delay(85)
        }
    }
    Box(
        Modifier
            .size(if (small) 32.dp else 42.dp)
            .graphicsLayer { scaleX = s; scaleY = s }
            .clickable(interactionSource = src, indication = null, enabled = enabled) {
                if (!repeated) {
                    Sfx.step(up)
                    onClick()
                }
                repeated = false
            }
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .graphicsLayer { alpha = if (enabled) 1f else 0.35f },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol,
            style = if (small) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun StepperRow(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int = 1,
    format: (Int) -> String = { "$it" },
    compact: Boolean = false,
    onChange: (Int) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = if (compact) 3.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
            color = if (compact) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
            modifier = Modifier.weight(1f).padding(start = if (compact) 12.dp else 0.dp),
        )
        RoundBtn("−", value > min, false, compact) { onChange((value - step).coerceAtLeast(min)) }
        AnimatedContent(
            value,
            modifier = Modifier.width(if (compact) 60.dp else 86.dp),
            contentAlignment = Alignment.Center,
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
                } else {
                    (slideInVertically { -it } + fadeIn()) togetherWith (slideOutVertically { it } + fadeOut())
                }
            },
            label = "stepper",
        ) { v ->
            Text(
                format(v),
                style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        RoundBtn("+", value < max, true, compact) { onChange((value + step).coerceAtMost(max)) }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().noRippleClick { Sfx.toggle(!checked); onChange(!checked) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = { Sfx.toggle(it); onChange(it) })
    }
}

@Composable
fun ChoiceRow(label: String, options: List<String>, selected: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        ChoiceButtons(options, selected, onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceButtons(options: List<String>, selected: Int, onChange: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    FlowRow(Modifier.clip(ButtonShape).background(cs.surfaceContainerHigh).padding(4.dp)) {
        options.forEachIndexed { i, name ->
            val on = selected == i
            Box(
                Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (on) cs.primary else Color.Transparent)
                    .noRippleClick { if (!on) { Sfx.toggle(i == 1); onChange(i) } }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name,
                    color = if (on) cs.onPrimary else cs.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ThemeRow() =
    ChoiceRow(tr(R.string.design), listOf(tr(R.string.system), tr(R.string.light), tr(R.string.dark)), Prefs.theme.value) { Prefs.theme.set(it) }

@Composable
private fun LanguageRow() {
    val activity = LocalActivity.current as? MainActivity ?: return
    val choices = listOf(null) + GameLanguage.entries
    var selected by remember(activity) { mutableStateOf(AppLocale.choice(activity)) }
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(tr(R.string.language), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(6.dp))
        ChoiceButtons(listOf(tr(R.string.system)) + GameLanguage.entries.map { it.label }, choices.indexOf(selected)) {
            selected = choices[it]
            AppLocale.choose(activity, selected)
        }
    }
}

class SheetSpec(val title: String, val global: Boolean, val onDismiss: () -> Unit, val content: @Composable ColumnScope.() -> Unit)

/** In-app sheet host: no separate dialog window, so closing never moves window focus (no IME flash). */
object SheetHost {
    var spec by mutableStateOf<SheetSpec?>(null)
}

@Composable
fun SettingsSheet(title: String, onDismiss: () -> Unit, global: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val s = SheetSpec(title, global, onDismiss, content)
    SideEffect { SheetHost.spec = s }
    DisposableEffect(Unit) { onDispose { SheetHost.spec = null } }
}

@Composable
fun BoxScope.SheetOverlay() {
    val spec = SheetHost.spec
    val last = remember { arrayOfNulls<SheetSpec>(1) }
    if (spec != null) last[0] = spec
    val visible = spec != null
    BackHandler(visible) { spec?.onDismiss?.invoke() }
    AnimatedVisibility(visible, Modifier.matchParentSize(), enter = fadeIn(tween(180)), exit = fadeOut(tween(180))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).noRippleClick { SheetHost.spec?.onDismiss?.invoke() })
    }
    AnimatedVisibility(
        visible,
        Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically(spring(0.85f, 500f)) { it },
        exit = slideOutVertically(tween(200)) { it },
    ) {
        val sh = last[0] ?: return@AnimatedVisibility
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .noRippleClick { }
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 12.dp, bottom = 20.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
            )
            Spacer(Modifier.height(16.dp))
            Text(sh.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            sh.content(this)
            if (!sh.global) HorizontalDivider(Modifier.padding(vertical = 10.dp))
            SwitchRow(tr(R.string.sound), Prefs.sound.value) { Prefs.sound.set(it) }
            SwitchRow(tr(R.string.vibration), Prefs.vibe.value) { Prefs.vibe.set(it) }
            ThemeRow()
            if (sh.global) LanguageRow()
        }
    }
}

/** Frame-accurate countdown; returns remaining milliseconds. */
@Composable
fun countdown(
    totalMs: Long,
    running: Boolean,
    key: Any?,
    onSecond: (Int) -> Unit = {},
    onFinish: () -> Unit,
): Long {
    var remaining by remember(key) { mutableLongStateOf(totalMs) }
    val fin by rememberUpdatedState(onFinish)
    val sec by rememberUpdatedState(onSecond)
    LaunchedEffect(key, running) {
        if (!running || remaining <= 0L) return@LaunchedEffect
        val start = SystemClock.elapsedRealtime()
        val base = remaining
        var lastSec = ((base + 999) / 1000).toInt()
        while (true) {
            val r = (base - (SystemClock.elapsedRealtime() - start)).coerceAtLeast(0L)
            remaining = r
            val s = ((r + 999) / 1000).toInt()
            if (s != lastSec) { lastSec = s; sec(s) }
            if (r == 0L) { fin(); break }
            withFrameMillis { }
        }
    }
    return remaining
}

@Composable
fun FlipCard(
    flipped: Boolean,
    modifier: Modifier,
    front: @Composable BoxScope.() -> Unit,
    back: @Composable BoxScope.() -> Unit,
) {
    val rot by animateFloatAsState(if (flipped) 180f else 0f, spring(0.72f, 420f), label = "flip")
    val d = LocalDensity.current.density
    Box(modifier.graphicsLayer { rotationY = rot; cameraDistance = 14f * d }) {
        if (rot <= 90f) Box(Modifier.fillMaxSize(), content = front)
        else Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }, content = back)
    }
}

/** 3-2-1 overlay with a final call-out. */
@Composable
fun CountOverlay(finalText: String, finalMs: Long = 900, dim: Boolean = true, onDone: () -> Unit) {
    var v by remember { mutableIntStateOf(3) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        for (i in 3 downTo 1) {
            v = i
            Sfx.play(Sfx.S.TICK, rate = 1f + (3 - i) * 0.12f)
            Sfx.haptic(VibrationEffect.EFFECT_TICK)
            delay(700)
        }
        v = 0
        Sfx.play(Sfx.S.GO)
        Sfx.haptic(VibrationEffect.EFFECT_HEAVY_CLICK)
        delay(finalMs)
        done()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(if (dim) Color.Black.copy(alpha = 0.6f) else Color.Transparent)
            .noRippleClick { },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            v,
            transitionSpec = {
                (scaleIn(spring(0.5f, 400f), initialScale = 2.2f) + fadeIn()) togetherWith
                    (scaleOut(targetScale = 0.4f) + fadeOut(tween(120)))
            },
            label = "count",
        ) { x ->
            Text(
                if (x == 0) finalText else "$x",
                fontSize = if (x == 0) 76.sp else 170.sp,
                fontWeight = FontWeight.Black,
                color = if (dim) Color.White else Ink,
            )
        }
    }
}