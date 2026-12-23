package de.joeld.partyspiele

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val Paper = Color(0xFFFAF3E6)
val Ink = Color(0xFF2B2622)
val CardShape = RoundedCornerShape(16.dp)
val ButtonShape = RoundedCornerShape(12.dp)

/** Playing card: flat fill with a printed inner frame. */
fun Modifier.playCard(fill: Color, line: Color): Modifier = clip(CardShape).background(fill).drawBehind {
    val i = 8.dp.toPx()
    drawRoundRect(
        line.copy(alpha = 0.45f),
        Offset(i, i),
        Size(size.width - 2 * i, size.height - 2 * i),
        CornerRadius(9.dp.toPx()),
        style = Stroke(1.5.dp.toPx()),
    )
}

/** One hand-drawn set: [d] filled shapes, [cut] shapes in the card colour, [line] strokes in the card colour. */
enum class Art(val d: String, val cut: String = "", val line: String = "", val stroke: String = "") {
    Imposter(
        "M24 44 30 16Q50 7 70 16L76 44ZM13 42H87A5.5 5.5 0 0 1 87 53H13A5.5 5.5 0 0 1 13 42ZM18 60H82V68Q82 84 67 84 54 84 50 71 46 84 33 84 18 84 18 68Z",
        "M29 70A5 5 0 1 0 39 70A5 5 0 1 0 29 70ZM61 70A5 5 0 1 0 71 70A5 5 0 1 0 61 70Z",
    ),
    Pantomime(
        "M14 14Q50 26 86 14V48Q86 78 50 90 14 78 14 48Z",
        "M25 42Q34 31 43 42ZM57 42Q66 31 75 42ZM30 57Q50 66 70 57 67 77 50 77T30 57Z",
    ),
    WerWuerde("M7 40H21A3 3 0 0 1 24 43V79A3 3 0 0 1 21 82H7A3 3 0 0 1 4 79V43A3 3 0 0 1 7 40ZM29 44 44 32H89A8 8 0 0 1 89 48H66A7 7 0 0 1 66 62 7 7 0 0 1 63 75 6 6 0 0 1 58 85H40L29 79Z"),
    WerBinIch(
        "M25 6H75A5 5 0 0 1 80 11V43A5 5 0 0 1 75 48H25A5 5 0 0 1 20 43V11A5 5 0 0 1 25 6ZM22 53H78V65Q78 93 50 93T22 65Z",
        "M47.6 39A3.4 3.4 0 1 0 54.4 39A3.4 3.4 0 1 0 47.6 39ZM35 66A4 4 0 1 0 43 66A4 4 0 1 0 35 66ZM57 66A4 4 0 1 0 65 66A4 4 0 1 0 57 66Z",
        "M42 21Q43 13 51 13 59 13 59 20 59 25 54 27 51 29 51 32M40 78Q50 84 60 78",
    ),
    Bombe(
        "M10 60A34 34 0 1 0 78 60A34 34 0 1 0 10 60ZM66.6 15 55.2 27.6 70 41 81.4 28.4Z",
        line = "M24 58Q26 42 42 39",
        stroke = "M73 23Q79 9 91 14",
    ),
    Wolf("M7 39 15 9 35 25 64 25 84 9 93 39 90 61 74 75 61 70 50 91 39 70 26 75 10 61Z", "M22 44 41 52 33 58 23 54ZM78 44 59 52 67 58 77 54ZM42 65 58 65 50 73Z"),
    Tabu(
        "M16 10H84A10 10 0 0 1 94 20V62A10 10 0 0 1 84 72H52L31 92V72H16A10 10 0 0 1 6 62V20A10 10 0 0 1 16 10Z",
        "M36 22 50 36 64 22 69 27 55 41 69 55 64 60 50 46 36 60 31 55 45 41 31 27Z",
    ),
    Wave(
        "M4 78A46 46 0 0 1 96 78H80A30 30 0 0 0 20 78ZM39 78A11 11 0 0 1 61 78ZM47 72 62 54 57 77Z",
        line = "M27 61.5 11 49.8M73 61.5 89 49.8M41.3 51.4 35.2 32.3M58.7 51.4 64.8 32.3",
    ),
    Heart("M50 90C22 68 6 52 6 33 6 19 17 9 30 9 38 9 46 13 50 20 54 13 62 9 70 9 83 9 94 19 94 33 94 52 78 68 50 90Z"),
    Boom("M50 2 58 24 76 9 73 32 97 30 80 47 98 62 75 65 81 88 61 75 50 98 40 75 19 88 25 65 2 62 20 47 3 30 27 32 24 9 42 24Z"),
}

@Composable
fun ArtImage(art: Art, color: Color, cut: Color, size: Dp, modifier: Modifier = Modifier) {
    val v = remember(art, color, cut) {
        ImageVector.Builder(art.name, 100.dp, 100.dp, 100f, 100f).apply {
            addPath(addPathNodes(art.d), fill = SolidColor(color))
            if (art.cut.isNotEmpty()) addPath(addPathNodes(art.cut), fill = SolidColor(cut))
            if (art.line.isNotEmpty()) {
                addPath(addPathNodes(art.line), stroke = SolidColor(cut), strokeLineWidth = 5f, strokeLineCap = StrokeCap.Round)
            }
            if (art.stroke.isNotEmpty()) {
                addPath(addPathNodes(art.stroke), stroke = SolidColor(color), strokeLineWidth = 5f, strokeLineCap = StrokeCap.Round)
            }
        }.build()
    }
    Image(v, null, modifier.size(size))
}
