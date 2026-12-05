package pt.ines.launcher

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Size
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

/*
 * Desempenho: as cores animadas são passadas como State e só são lidas dentro do
 * desenho. Assim, quando o foco muda de app, o fundo apenas é redesenhado,
 * sem recompor o ecrã todo a cada frame.
 */
private class Palette(
    val bg: State<Color>,
    val color: State<Color>,
    val c2: State<Color>,
    val glow: State<Color>,
    val hill: State<Color>,
    val tint: State<Color>,
)

@Composable
fun SceneBackground(theme: AppTheme, fundo: String) {
    val anim = tween<Color>(450)
    val p = Palette(
        bg = animateColorAsState(theme.bg, anim, label = "bg"),
        color = animateColorAsState(theme.color, anim, label = "color"),
        c2 = animateColorAsState(theme.c2, anim, label = "c2"),
        glow = animateColorAsState(theme.glow, anim, label = "glow"),
        hill = animateColorAsState(theme.hill, anim, label = "hill"),
        tint = animateColorAsState(theme.tint, anim, label = "tint"),
    )
    when (fundo) {
        "Anéis" -> Rings(p)
        "Lua" -> Moon(p, theme.scene)
        else -> Aurora(p)
    }
}

/** Escurece à esquerda e em baixo para o texto se ler sempre bem. */
private fun DrawScope.shade() {
    drawRect(
        Brush.horizontalGradient(
            0f to Night.copy(alpha = 0.92f),
            0.45f to Night.copy(alpha = 0.55f),
            0.75f to Color.Transparent,
        )
    )
    val h = 300.dp.toPx()
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Night.copy(alpha = 0.95f)), startY = size.height - h, endY = size.height),
        topLeft = Offset(0f, size.height - h),
        size = Size(size.width, h),
    )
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

/** Vai e volta entre 0 e 1 num período (em segundos), com a mesma suavização de antes. */
private fun pingPong(t: Float, period: Float): Float {
    val x = (t % (2 * period)) / period
    return FastOutSlowInEasing.transform(if (x > 1f) 2f - x else x)
}

@Composable
private fun Aurora(p: Palette) {
    // A aurora mexe-se muito devagar (poucos píxeis por segundo), por isso basta
    // atualizá-la ~15 vezes por segundo em vez de 60. Poupa muito o processador
    // gráfico do projetor, que fica livre para as animações dos cartões.
    val time = produceState(0f) {
        val start = System.nanoTime()
        while (true) {
            value = (System.nanoTime() - start) / 1e9f
            kotlinx.coroutines.delay(66)
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(p.bg.value)
        val p1 = pingPong(time.value, 18f)
        val p2 = pingPong(time.value, 22f)
        scale(size.width / 1280f, size.height / 720f, Offset.Zero) {
            blob(p.color.value, 0.75f, 1020f - 80f * p1, 140f + 40f * p1, 490f, 370f)
            blob(p.c2.value, 0.60f, 720f + 90f * p2, 430f - 50f * p2, 400f, 330f)
            blob(p.color.value, 0.45f, 1130f, 520f, 310f, 260f)
        }
        shade()
    }
}

@Composable
private fun Rings(p: Palette) {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(p.bg.value)
        scale(size.width / 1280f, size.height / 720f, Offset.Zero) {
            blob(p.color.value, 0.55f, 960f, 260f, 270f, 270f)
            val tint = p.tint.value
            for (k in 0 until 11) {
                drawCircle(
                    color = tint.copy(alpha = (0.42f - k * 0.035f).coerceAtLeast(0.02f)),
                    radius = 90f + k * 55f,
                    center = Offset(960f, 260f),
                    style = Stroke(width = 1.2f),
                )
            }
        }
        shade()
    }
}

@Composable
private fun Moon(p: Palette, scene: Scene) {
    val paths = remember(scene) {
        val (far, near) = SceneData.getValue(scene)
        parse(far) to parse(near)
    }
    Canvas(Modifier.fillMaxSize()) {
        val bg = p.bg.value
        drawRect(bg)
        scale(size.width / 1280f, size.height / 720f, Offset.Zero) {
            val center = Offset(940f, 220f)
            val glow = p.glow.value
            drawCircle(
                brush = Brush.radialGradient(
                    0f to glow, 0.52f to glow, 1f to Color.Transparent,
                    center = center, radius = 500f,
                ),
                radius = 500f, center = center,
            )
            drawCircle(p.color.value, radius = 260f, center = center)
            drawPath(paths.first, p.hill.value)
            drawPath(paths.second, bg)
        }
        shade()
    }
}
