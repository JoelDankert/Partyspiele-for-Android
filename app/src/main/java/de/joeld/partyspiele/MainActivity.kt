package de.joeld.partyspiele

import androidx.compose.foundation.layout.BoxWithConstraints
import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val language = AppLocale.languageOf(this)
        Prefs.init(this)
        Words.load(this, language)
        Draw.language = language
        Prefs.loadCategories()
        Sfx.init(this)
        setContent { AppTheme { App() } }
    }
}

enum class Screen { Home, Imposter, Pantomime, WerWuerde, WerBinIch, Bombe, Werwolf, Tabu, Wellenlaenge, Support }

@Composable
fun App() {
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    BackHandler(screen != Screen.Home) { screen = Screen.Home }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
      Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            screen,
            transitionSpec = {
                if (targetState != Screen.Home) {
                    (slideInHorizontally(tween(320)) { it / 4 } + fadeIn(tween(260))) togetherWith
                        (fadeOut(tween(160)) + scaleOut(tween(220), targetScale = 0.95f))
                } else {
                    (fadeIn(tween(240)) + scaleIn(tween(260), initialScale = 0.95f)) togetherWith
                        (slideOutHorizontally(tween(260)) { it / 4 } + fadeOut(tween(180)))
                }
            },
            label = "nav",
        ) { s ->
            val home = { screen = Screen.Home }
            when (s) {
                Screen.Home -> Home { screen = it }
                Screen.Imposter -> ImposterGame(home)
                Screen.Pantomime -> PantomimeGame(home)
                Screen.WerWuerde -> WerWuerdeGame(home)
                Screen.WerBinIch -> WerBinIchGame(home)
                Screen.Bombe -> BombeGame(home)
                Screen.Tabu -> TabuGame(home)
                Screen.Wellenlaenge -> WaveGame(home)
                Screen.Werwolf -> WerwolfGame(home)
                Screen.Support -> SupportScreen(home)
            }
        }
        SheetOverlay()
      }
    }
}

private class GameInfo(val screen: Screen, val name: String, val tag: String, val acc: Accent)

@Composable
fun Home(onOpen: (Screen) -> Unit) {
    var settings by remember { mutableStateOf(false) }
    val games = listOf(
        // Secret roles, then guessing, then quick rounds. Neighbours always contrast in colour.
        GameInfo(Screen.Imposter, tr(R.string.g_imposter), tr(R.string.tag_imposter), Accents.imposter),
        GameInfo(Screen.Werwolf, tr(R.string.wolf_title), tr(R.string.wolf_tagline), Accents.wolf),
        GameInfo(Screen.Pantomime, tr(R.string.g_pantomime), tr(R.string.tag_pantomime), Accents.pantomime),
        GameInfo(Screen.Tabu, tr(R.string.g_tabu), tr(R.string.tag_tabu), Accents.tabu),
        GameInfo(Screen.WerBinIch, tr(R.string.g_wbi), tr(R.string.tag_wbi), Accents.wbi),
        GameInfo(Screen.WerWuerde, tr(R.string.g_wwe), tr(R.string.tag_wwe), Accents.wwe),
        GameInfo(Screen.Wellenlaenge, tr(R.string.g_wave), tr(R.string.tag_wave), Accents.wave),
        GameInfo(Screen.Bombe, tr(R.string.g_bomb), tr(R.string.tag_bomb), Accents.bombe),
    )
    val safe = WindowInsets.safeDrawing
    val navBottom = safe.asPaddingValues().calculateBottomPadding()
    Column(
        Modifier.fillMaxSize()
            .windowInsetsPadding(safe.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 20.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                tr(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f),
            )
            IconBtn(AppIcons.Heart, tr(R.string.support), Accents.imposter.text) { onOpen(Screen.Support) }
            IconBtn(AppIcons.Tune, tr(R.string.settings)) { settings = true }
        }
        // A hand of cards: each one covers the one before. Scrolls, and still fills tall screens; the last one runs off the bottom edge.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val peek = maxOf((maxHeight - navBottom - 24.dp) / games.size, 122.dp)
            val title = if (maxWidth < 350.dp) 29.sp else 36.sp
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(peek * games.size + navBottom + 24.dp))
                games.forEachIndexed { i, g ->
                    GameCard(g, title, Modifier.offset(y = peek * i).height(peek + 28.dp + if (i == games.lastIndex) navBottom + 24.dp else 0.dp)) { onOpen(g.screen) }
                }
            }
        }
    }
    if (settings) SettingsSheet(tr(R.string.settings), { settings = false }, global = true) {}
}

@Composable
private fun GameCard(g: GameInfo, title: TextUnit, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .bouncy(onClick = onClick)
            .background(MaterialTheme.colorScheme.background, CardShape)
            .padding(top = 5.dp)
            .playCard(g.acc.fill, Ink)
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        Column(Modifier.align(Alignment.TopStart).padding(end = 76.dp)) {
            Text(g.name, color = Ink, fontSize = title, lineHeight = title * 1.06f, fontWeight = FontWeight.Black, maxLines = 1)
            Text(g.tag, color = Ink.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        }
        ArtImage(g.acc.art, Ink, g.acc.fill, 62.dp, Modifier.align(Alignment.TopEnd))
    }
}

/** Locks one fixed landscape direction (no sensor flipping) and hides system bars while composed. */
@Composable
fun LandscapeImmersive() {
    val act = LocalActivity.current ?: return
    DisposableEffect(Unit) {
        act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        val c = WindowCompat.getInsetsController(act.window, act.window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            c.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
fun TiltSensor(onState: (event: Int, neutral: Boolean) -> Unit) {
    val ctx = LocalContext.current
    val cb by rememberUpdatedState(onState)
    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(SensorManager::class.java)
        val sensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val det = TiltDetector()
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val (x, y, z) = e.values
                val magnitude = kotlin.math.sqrt(x * x + y * y + z * z)
                val ev = det.feed(z, magnitude, e.timestamp / 1_000_000L)
                cb(ev, det.neutral)
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null) sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm.unregisterListener(l) }
    }
}
