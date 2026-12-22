package de.joeld.partyspiele

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val SUPPORT_URL = "https://ko-fi.com/joeldankert"

@Composable
fun SupportScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val acc = Accents.imposter
    var noBrowser by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TopBar("Unterstützen", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(12.dp))
            AceOfHearts(acc)
            Spacer(Modifier.height(28.dp))
            Text(
                "Ein Kaffee würde mir echt guttun ;)",
                fontSize = 32.sp,
                lineHeight = 35.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "Die App ist kostenlos, Open Source und läuft komplett offline. Keine Werbung, kein Tracking, keine In-App-Käufe. " +
                    "Wenn sie euch einen guten Abend gebracht hat, freue ich mich über einen Kaffee.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
        }
        Column(Modifier.padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (noBrowser) {
                Text("Kein Browser gefunden. Adresse: ko-fi.com/joeldankert", textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 12.dp))
            }
            BigButton("Spendier mir einen Kaffee", acc) {
                noBrowser = runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_URL))) }.isFailure
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AceOfHearts(acc: Accent) {
    Box(Modifier.width(210.dp).aspectRatio(0.7f).playCard(acc.fill, Ink).padding(20.dp)) {
        Corner(acc, Modifier.align(Alignment.TopStart))
        ArtImage(Art.Heart, Ink, acc.fill, 96.dp, Modifier.align(Alignment.Center))
        Corner(acc, Modifier.align(Alignment.BottomEnd).graphicsLayer { rotationZ = 180f })
    }
}

@Composable
private fun Corner(acc: Accent, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("A", color = Ink, fontSize = 34.sp, lineHeight = 34.sp, fontWeight = FontWeight.Black)
        ArtImage(Art.Heart, Ink, acc.fill, 22.dp)
    }
}
