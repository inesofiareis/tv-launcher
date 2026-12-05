package pt.ines.launcher

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/* ---------- Cores de texto ---------- */
val Ink = Color(0xFFF3EDE6)
val InkSoft = Color(0xFFD9CFC6)
val InkMuted = Color(0xFFB9AEA6)
val Night = Color(0xFF0A080A)

/* ---------- Tipografia (fontes variáveis incluídas no APK) ---------- */
@OptIn(ExperimentalTextApi::class)
private fun grotesk(w: Int) = Font(
    R.font.space_grotesk, FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w))
)

@OptIn(ExperimentalTextApi::class)
private fun inter(w: Int) = Font(
    R.font.inter, FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w))
)

val Grotesk = FontFamily(grotesk(300), grotesk(400), grotesk(500), grotesk(600))
val InterFamily = FontFamily(inter(400), inter(500), inter(600), inter(700))

/* ---------- Paleta de cada app (preview) ---------- */
enum class Scene { HILLS, CITY, WAVES, PEAKS }

data class AppTheme(
    val card: Color,   // cor do cartão
    val color: Color,  // cor principal do fundo (lua / aurora)
    val c2: Color,     // segunda cor da aurora
    val glow: Color,   // brilho à volta da lua
    val bg: Color,     // cor de base do ecrã
    val hill: Color,   // montanhas ao longe
    val tint: Color,   // saudação e anéis
    val scene: Scene,
)

val Themes = listOf(
    // YouTube
    AppTheme(Color(0xFFB3302B), Color(0xFFC8342D), Color(0xFF7A1D52), Color(0x66C8342D), Color(0xFF0F0A0B), Color(0xFF1D1113), Color(0xFFF0A49B), Scene.HILLS),
    // Stremio
    AppTheme(Color(0xFF4F3AA8), Color(0xFF6A4BD8), Color(0xFF2B5FD9), Color(0x666A4BD8), Color(0xFF0C0A12), Color(0xFF17132A), Color(0xFFC3B4FF), Scene.CITY),
    // Spotify
    AppTheme(Color(0xFF178A4B), Color(0xFF1FA85C), Color(0xFF0F6E7A), Color(0x611FA85C), Color(0xFF08100C), Color(0xFF10241A), Color(0xFF9BE3BC), Scene.WAVES),
    // Wizards
    AppTheme(Color(0xFF9C6A1E), Color(0xFFD9952A), Color(0xFFB0412A), Color(0x66D9952A), Color(0xFF110C07), Color(0xFF2A1D0E), Color(0xFFF4CD8C), Scene.PEAKS),
    // Google Play
    AppTheme(Color(0xFF2860B5), Color(0xFF2F74D9), Color(0xFF1FA88F), Color(0x662F74D9), Color(0xFF080C13), Color(0xFF111D30), Color(0xFFA9C8F5), Scene.HILLS),
    // Browser
    AppTheme(Color(0xFF1F7F7C), Color(0xFF2AA3A0), Color(0xFF3B4FC4), Color(0x612AA3A0), Color(0xFF071010), Color(0xFF0F2423), Color(0xFF9DDEDB), Scene.CITY),
    // Todas
    AppTheme(Color(0x1AFFFFFF), Color(0xFF8A8F9C), Color(0xFF4A3F6B), Color(0x4D8A8F9C), Color(0xFF0B0C0F), Color(0xFF1A1C22), Color(0xFFC9CDD6), Scene.PEAKS),
)

/* ---------- Ícones de linha (mesmos traços do design) ---------- */
object Ic {
    const val PLAY = "M8 5v14l11-7z"
    const val FILM = "M3 5h18v14H3z M7 5v14 M17 5v14 M3 9h4 M3 15h4 M17 9h4 M17 15h4"
    const val MUSIC = "M9 18V5l12-2v13 M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0z M21 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z"
    const val WAND = "M15 4V2 M15 16v-2 M8 9h2 M20 9h2 M17.8 11.8L19 13 M17.8 6.2L19 5 M3 21l9-9 M12.2 6.2L11 5"
    const val BAG = "M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z M3 6h18 M16 10a4 4 0 0 1-8 0"
    const val GLOBE = "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20z M2 12h20 M12 2a15 15 0 0 1 0 20 M12 2a15 15 0 0 0 0 20"
    const val GRID = "M3 3h7v7H3z M14 3h7v7h-7z M14 14h7v7h-7z M3 14h7v7H3z"
    const val INPUT = "M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4 M10 17l5-5-5-5 M15 12H3"
    const val USB = "M9 2h6v6H9z M7 8h10v9a5 5 0 0 1-10 0z M11 4h.01 M13 4h.01"
    const val WIFI = "M5 12.5a10 10 0 0 1 14 0 M8.5 16a5 5 0 0 1 7 0 M2 8.8a15 15 0 0 1 20 0 M12 20h.01"
    const val BT = "M7 7l10 10-5 5V2l5 5L7 17"
    const val KEYSTONE = "M5 6l14-2v16L5 18z"
    const val SLIDERS = "M4 21v-7 M4 10V3 M12 21v-9 M12 8V3 M20 21v-5 M20 12V3 M1 14h6 M9 8h6 M17 16h6"
    const val IMAGE = "M3 5h18v14H3z M3 15l5-5 4 4 3-3 6 6"
    const val HOME = "M3 11l9-8 9 8 M5 9.5V21h14V9.5 M10 21v-6h4v6"
    const val SUN = "M12 7a5 5 0 1 0 0 10a5 5 0 1 0 0-10z M12 1v2 M12 21v2 M4.2 4.2l1.4 1.4 M18.4 18.4l1.4 1.4 M1 12h2 M21 12h2 M4.2 19.8l1.4-1.4 M18.4 5.6l1.4-1.4"
    const val MOON = "M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"
    const val CLOUD = "M18 10h-1.3A8 8 0 1 0 9 20h9a5 5 0 0 0 0-10z"
    const val RAIN = "M20 16.6A5 5 0 0 0 18 7h-1.3A8 8 0 1 0 4 15.3 M8 19v2 M8 13v2 M16 19v2 M16 13v2 M12 21v2 M12 15v2"
    const val SNOW = "M20 17.6A5 5 0 0 0 18 8h-1.3A8 8 0 1 0 4 16.3 M8 16h.01 M8 20h.01 M12 18h.01 M12 22h.01 M16 16h.01 M16 20h.01"
    const val STORM = "M19 16.9A5 5 0 0 0 18 7h-1.3A8 8 0 1 0 4 15 M13 11l-4 6h6l-4 6"
    const val PAUSE = "M6 4h4v16H6z M14 4h4v16h-4z"
    const val PREV = "M19 20L9 12l10-8v16z M5 19V5"
    const val NEXT = "M5 4l10 8-10 8V4z M19 5v14"
    const val RESET = "M3 12a9 9 0 1 0 3-6.7 M3 4v5h5"
}

@Composable
fun LineIcon(d: String, size: Dp, tint: Color = Ink, modifier: Modifier = Modifier) {
    val vector = remember(d) {
        ImageVector.Builder(
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f
        ).addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
    }
    Image(
        painter = rememberVectorPainter(vector),
        contentDescription = null,
        modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(tint),
    )
}
