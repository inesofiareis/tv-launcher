package pt.ines.launcher

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp

/**
 * OK do comando = abrir. Manter OK carregado (ou tecla Menu) = ação longa.
 * Também funciona com rato/toque.
 */
fun Modifier.remoteClick(onClick: () -> Unit, onLong: (() -> Unit)? = null): Modifier = composed {
    val click by rememberUpdatedState(onClick)
    val long by rememberUpdatedState(onLong)
    var downSeen by remember { mutableStateOf(false) }
    var longFired by remember { mutableStateOf(false) }
    this
        .onKeyEvent { e ->
            val ok = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
            when {
                ok && e.type == KeyEventType.KeyDown -> {
                    downSeen = true
                    if (e.nativeKeyEvent.repeatCount > 0 && !longFired) {
                        long?.let { longFired = true; it() }
                    }
                    true
                }
                ok && e.type == KeyEventType.KeyUp -> {
                    if (downSeen && !longFired) click()
                    downSeen = false; longFired = false
                    true
                }
                e.key == Key.Menu && e.type == KeyEventType.KeyUp && long != null -> { long?.invoke(); true }
                else -> false
            }
        }
        .pointerInput(Unit) {
            detectTapGestures(onTap = { click() }, onLongPress = { long?.invoke() })
        }
}

/** Com rato (ou air mouse), passar por cima de um elemento dá-lhe o foco, tal como as setas do comando. */
fun Modifier.focusOnHover(): Modifier = composed {
    val fr = remember { FocusRequester() }
    this
        .focusRequester(fr)
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    if (awaitPointerEvent().type == PointerEventType.Enter) runCatching { fr.requestFocus() }
                }
            }
        }
}

fun textStyle(size: Int, weight: Int = 500, color: Color = Ink, grotesk: Boolean = false, spacing: Float = 0f) = TextStyle(
    color = color,
    fontSize = size.sp,
    fontWeight = FontWeight(weight),
    fontFamily = if (grotesk) Grotesk else InterFamily,
    letterSpacing = spacing.sp,
)

/**
 * Cartão de app na fila do ecrã inicial.
 *
 * Desempenho: toda a animação vem de um único valor (0 = normal, 1 = em foco) que só é
 * lido nas fases de layout e de desenho. O cartão cresce sem ser recomposto a cada frame,
 * e a sombra animada (muito pesada no projetor) foi trocada por um contorno.
 */
@Composable
fun AppCard(
    name: String,
    icon: ImageBitmap?,
    fallbackIcon: String,
    color: Color,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLong: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val f = animateFloatAsState(
        if (focused) 1f else 0f,
        tween(220, easing = FastOutSlowInEasing),
        label = "focus",
    )
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .layout { measurable, _ ->
                val p = f.value
                val w = lerp(136.dp, 196.dp, p).roundToPx()
                val h = lerp(92.dp, 122.dp, p).roundToPx()
                val placeable = measurable.measure(Constraints.fixed(w, h))
                layout(w, h) { placeable.place(0, 0) }
            }
            .graphicsLayer {
                alpha = 0.85f + 0.15f * f.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .clip(shape)
            .background(color)
            .drawWithContent {
                drawContent()
                val p = f.value
                val stroke = lerp(1.dp, 3.dp, p).toPx()
                val r = 18.dp.toPx() - stroke / 2
                drawRoundRect(
                    color = lerp(Color.White.copy(alpha = 0.12f), Color.White, p),
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(stroke),
                )
            }
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocused() }
            .focusOnHover()
            .remoteClick(onClick, onLong)
            .focusable()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        val iconMod = Modifier.graphicsLayer {
            val k = 1f + 0.18f * f.value // 34dp -> 40dp
            scaleX = k; scaleY = k
            transformOrigin = TransformOrigin(0f, 0f)
        }
        if (icon != null) {
            Image(icon, null, iconMod.size(34.dp).clip(RoundedCornerShape(9.dp)))
        } else {
            LineIcon(fallbackIcon, 34.dp, Color.White, iconMod)
        }
        BasicText(name, style = textStyle(16, 600, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Botão em forma de pílula (atalhos e separadores). */
@Composable
fun Pill(
    label: String,
    icon: String? = null,
    selected: Boolean = false,
    accent: Color = Ink,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLong: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    val bg by animateColorAsState(
        when {
            selected -> Ink
            focused -> Color.White.copy(alpha = 0.22f)
            else -> Color.White.copy(alpha = 0.06f)
        }, label = "pillbg"
    )
    val fg = if (selected) Night else Ink
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "ps")
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .height(44.dp)
            .clip(shape)
            .background(bg)
            .border(
                if (focused) 2.dp else 1.dp,
                when {
                    focused -> accent
                    selected -> Color.Transparent
                    else -> Color.White.copy(alpha = 0.14f)
                },
                shape
            )
            .onFocusChanged { focused = it.isFocused }
            .focusOnHover()
            .remoteClick(onClick, onLong)
            .focusable()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) LineIcon(icon, 18.dp, fg)
        BasicText(label, style = textStyle(15, 500, fg))
    }
}

/** Mosaico do ecrã "Todas as apps". */
@Composable
fun AppTile(
    label: String,
    icon: ImageBitmap?,
    fallbackIcon: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    val scale by animateFloatAsState(if (focused) 1.07f else 1f, label = "ts")
    Box(
        modifier
            .height(132.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(Color.White.copy(alpha = if (focused) 0.18f else 0.07f))
            .border(if (focused) 3.dp else 1.dp, if (focused) Color.White else Color.White.copy(alpha = 0.10f), shape)
            .onFocusChanged { focused = it.isFocused }
            .focusOnHover()
            .remoteClick(onClick)
            .focusable()
            .padding(16.dp),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            if (icon != null) Image(icon, null, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
            else Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                LineIcon(fallbackIcon, 26.dp)
            }
            BasicText(label, style = textStyle(15, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
