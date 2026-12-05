package pt.ines.launcher

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/*
 * Os fundos são desenhados num espaço de 1280 x 720 (as medidas do design)
 * e escalados para o tamanho real do ecrã.
 */

private val SceneData = mapOf(
    Scene.HILLS to ("M0 520 L180 430 L300 480 L470 360 L640 470 L820 390 L980 470 L1120 400 L1280 450 L1280 720 L0 720 Z" to
        "M0 600 L220 520 L420 580 L600 500 L800 590 L1000 520 L1280 590 L1280 720 L0 720 Z"),
    Scene.CITY to ("M0 470 H90 V400 H160 V450 H240 V360 H300 V430 H380 V390 H460 V340 H520 V420 H620 V380 H700 V450 H780 V330 H860 V410 H950 V370 H1040 V440 H1120 V390 H1200 V430 H1280 V720 H0 Z" to
        "M0 600 H140 V560 H260 V590 H400 V545 H560 V600 H700 V565 H860 V595 H1000 V555 H1140 V590 H1280 V720 H0 Z"),
    Scene.WAVES to ("M0 480 Q160 420 320 480 T640 480 T960 480 T1280 480 V720 H0 Z" to
        "M0 580 Q160 530 320 580 T640 580 T960 580 T1280 580 V720 H0 Z"),
    Scene.PEAKS to ("M0 520 L140 380 L260 470 L400 300 L560 460 L700 340 L860 470 L1000 320 L1140 450 L1280 380 L1280 720 L0 720 Z" to
        "M0 600 L200 500 L380 580 L560 480 L760 590 L960 500 L1280 590 L1280 720 L0 720 Z"),
)

private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

@Composable
fun SceneBackground(theme: AppTheme, fundo: String) {
    val anim = tween<Color>(600)
    val bg by animateColorAsState(theme.bg, anim, label = "bg")
    val color by animateColorAsState(theme.color, anim, label = "color")
    val c2 by animateColorAsState(theme.c2, anim, label = "c2")
    val glow by animateColorAsState(theme.glow, anim, label = "glow")
    val hill by animateColorAsState(theme.hill, anim, label = "hill")
    val tint by animateColorAsState(theme.tint, anim, label = "tint")

    Box(Modifier.fillMaxSize().background(bg)) {
        when (fundo) {
            "Anéis" -> Rings(color, tint)
            "Lua" -> Moon(color, glow, hill, bg, theme.scene)
            else -> Aurora(color, c2)
        }
        // Escurecer à esquerda e em baixo para o texto se ler sempre bem
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to Night.copy(alpha = 0.92f),
                    0.45f to Night.copy(alpha = 0.55f),
                    0.75f to Color.Transparent,
                )
            )
        )
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(300.dp).background(
                Brush.verticalGradient(listOf(Color.Transparent, Night.copy(alpha = 0.95f)))
            )
        )
    }
}

/** Mancha de luz suave (gradiente radial em vez de blur: muito mais leve para o projetor). */
private fun DrawScope.blob(c: Color, alpha: Float, cx: Float, cy: Float, rx: Float, ry: Float) {
    val center = Offset(cx, cy)
    withTransform({ scale(rx / ry, 1f, center) }) {
        drawCircle(
            brush = Brush.radialGradient(
                0f to c.copy(alpha = alpha),
                0.45f to c.copy(alpha = alpha * 0.55f),
                1f to Color.Transparent,
                center = center,
                radius = ry,
            ),
            radius = ry,
            center = center,
        )
    }
}

@Composable
private fun Aurora(color: Color, c2: Color) {
    val t = rememberInfiniteTransition(label = "aurora")
    val p1 by t.animateFloat(0f, 1f, infiniteRepeatable(tween(18000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p1")
    val p2 by t.animateFloat(0f, 1f, infiniteRepeatable(tween(22000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p2")
    Canvas(Modifier.fillMaxSize()) {
        scale(size.width / 1280f, size.height / 720f, Offset.Zero) {
            blob(color, 0.75f, 1020f - 80f * p1, 140f + 40f * p1, 490f, 370f)
            blob(c2, 0.60f, 720f + 90f * p2, 430f - 50f * p2, 400f, 330f)
            blob(color, 0.45f, 1130f, 520f, 310f, 260f)
        }
    }
}

@Composable
private fun Rings(color: Color, tint: Color) {
    Canvas(Modifier.fillMaxSize()) {
        scale(size.width / 1280f, size.height / 720f, Offset.Zero) {
            blob(color, 0.55f, 960f, 260f, 270f, 270f)
            for (k in 0 until 11) {
                drawCircle(
                    color = tint.copy(alpha = (0.42f - k * 0.035f).coerceAtLeast(0.02f)),
                    radius = 90f + k * 55f,
                    center = Offset(960f, 260f),
                    style = Stroke(width = 1.2f),
                )
            }
        }
    }
}

@Composable
private fun Moon(color: Color, glow: Color, hill: Color, bg: Color, scene: Scene) {
    val paths = remember(scene) {
        val (far, near) = SceneData.getValue(scene)
        parse(far) to parse(near)
    }
    Canvas(Modifier.fillMaxSize()) {
        scale(size.width / 1280f, size.height / 720f, Offset.Zero) {
            val center = Offset(940f, 220f)
            drawCircle(
                brush = Brush.radialGradient(
                    0f to glow, 0.52f to glow, 1f to Color.Transparent,
                    center = center, radius = 500f,
                ),
                radius = 500f, center = center,
            )
            drawCircle(color, radius = 260f, center = center)
            drawPath(paths.first, hill)
            drawPath(paths.second, bg)
        }
    }
}
