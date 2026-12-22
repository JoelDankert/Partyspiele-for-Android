package de.joeld.partyspiele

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Words.load(this)
        Prefs.init(this)
        Sfx.init(this)
        setContent { AppTheme { App() } }
    }
}

enum class Screen { Home, Imposter, Pantomime, WerWuerde, WerBinIch, Bombe }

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
            }
        }
        SheetOverlay()
      }
    }
}

private class GameInfo(val screen: Screen, val name: String, val tag: String, val emoji: String, val acc: Accent)

@Composable
fun Home(onOpen: (Screen) -> Unit) {
    var settings by remember { mutableStateOf(false) }
    val games = listOf(
        GameInfo(Screen.Imposter, "Imposter", "Einer blufft.", "🕵️", Accents.imposter),
        GameInfo(Screen.Pantomime, "Pantomime", "Ohne ein Wort.", "🎭", Accents.pantomime),
        GameInfo(Screen.WerWuerde, "Wer würde eher", "Alle zeigen.", "👉", Accents.wwe),
        GameInfo(Screen.WerBinIch, "Wer bin ich", "Handy an die Stirn.", "🤔", Accents.wbi),
        GameInfo(Screen.Bombe, "Bombe", "Weitergeben, bis es knallt.", "💣", Accents.bombe),
    )
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Partyspiele",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f),
            )
            IconBtn(AppIcons.Tune, "Einstellungen") { settings = true }
        }
        games.forEachIndexed { i, g ->
            GameTile(g, Modifier.weight(1f).popIn(i * 70)) { onOpen(g.screen) }
            Spacer(Modifier.height(14.dp))
        }
    }
    if (settings) SettingsSheet("Einstellungen", { settings = false }) {}
}

@Composable
private fun GameTile(g: GameInfo, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .bouncy(instant = true, onClick = onClick)
            .clip(RoundedCornerShape(30.dp))
            .background(g.acc.brush),
    ) {
        Box(
            Modifier
                .size(190.dp)
                .align(Alignment.TopEnd)
                .offset(70.dp, (-80).dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.13f)),
        )
        Text(
            g.emoji,
            fontSize = 50.sp,
            modifier = Modifier.align(Alignment.TopEnd).padding(18.dp).graphicsLayer { rotationZ = 10f },
        )
        Column(Modifier.align(Alignment.BottomStart).padding(22.dp)) {
            Text(g.name, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Text(g.tag, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyLarge)
        }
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
                val ev = det.feed(e.values[2])
                cb(ev, det.neutral)
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null) sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm.unregisterListener(l) }
    }
}
