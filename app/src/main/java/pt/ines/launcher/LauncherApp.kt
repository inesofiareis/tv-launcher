package pt.ines.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Para que serve o ecrã "Todas as apps" quando é aberto para escolher. */
sealed interface Pick {
    data class Slot(val index: Int) : Pick
    data class Action(val action: QuickAction) : Pick
}

sealed interface Screen {
    data object Home : Screen
    data class AllApps(val pick: Pick?) : Screen
}

private const val TODAS = 6

@Composable
fun LauncherApp(repo: AppRepo, resumeTick: Int, homeTick: Int) {
    var all by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var version by remember { mutableIntStateOf(0) }
    var sel by remember { mutableIntStateOf(0) }
    var fundo by remember { mutableStateOf(repo.fundo) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }

    LaunchedEffect(resumeTick, version) {
        all = withContext(Dispatchers.IO) { repo.loadAll() }
    }
    LaunchedEffect(homeTick) { screen = Screen.Home }

    val slots = remember(all, version) { Slots.indices.map { repo.resolveSlot(it, all) } }
    val theme = Themes[sel]

    Box(Modifier.fillMaxSize()) {
        SceneBackground(theme, fundo)
        when (val s = screen) {
            Screen.Home -> HomeScreen(
                repo = repo,
                all = all,
                slots = slots,
                sel = sel,
                onSel = { sel = it },
                fundo = fundo,
                onFundo = {
                    val next = Fundos[(Fundos.indexOf(fundo) + 1) % Fundos.size]
                    fundo = next
                    repo.fundo = next
                },
                homeTick = homeTick,
                open = { screen = it },
            )
            is Screen.AllApps -> AllAppsScreen(
                all = all,
                pick = s.pick,
                accent = theme.tint,
                onBack = { screen = Screen.Home },
                onChoose = { app ->
                    when (val p = s.pick) {
                        null -> repo.launch(app.pkg)
                        is Pick.Slot -> { repo.setSlot(p.index, app.pkg); version++; screen = Screen.Home }
                        is Pick.Action -> { repo.setAction(p.action, app.pkg); version++; screen = Screen.Home }
                    }
                },
                onReset = {
                    when (val p = s.pick) {
                        is Pick.Slot -> repo.setSlot(p.index, null)
                        is Pick.Action -> repo.setAction(p.action, null)
                        null -> {}
                    }
                    version++
                    screen = Screen.Home
                },
            )
        }
    }
}

/* ======================= Ecrã inicial ======================= */

private data class Status(val now: Calendar, val online: Boolean, val bt: Boolean)

private val dateFmt = SimpleDateFormat("EEE, d MMM", Locale("pt", "PT"))
private val timeFmt = SimpleDateFormat("HH:mm", Locale("pt", "PT"))

private fun greeting(hour: Int) = when (hour) {
    in 6..12 -> "Bom dia"
    in 13..19 -> "Boa tarde"
    else -> "Boa noite"
}

@Composable
private fun HomeScreen(
    repo: AppRepo,
    all: List<AppInfo>,
    slots: List<AppInfo?>,
    sel: Int,
    onSel: (Int) -> Unit,
    fundo: String,
    onFundo: () -> Unit,
    homeTick: Int,
    open: (Screen) -> Unit,
) {
    BackHandler { /* o launcher não fecha */ }

    val status by produceState(Status(Calendar.getInstance(), repo.isOnline(), repo.isBluetoothOn())) {
        while (true) {
            delay(15_000)
            value = Status(Calendar.getInstance(), repo.isOnline(), repo.isBluetoothOn())
        }
    }
    val tint by animateColorAsState(Themes[sel].tint, label = "tint")
    val cardFocus = remember { List(TODAS + 1) { FocusRequester() } }

    // Ao voltar ao ecrã inicial, o foco regressa à app selecionada.
    LaunchedEffect(homeTick) {
        delay(60)
        runCatching { cardFocus[sel].requestFocus() }
    }

    fun nameOf(i: Int): String = when {
        i == TODAS -> "Todas"
        repo.slotOverride(i) != null && slots[i] != null -> slots[i]!!.label
        else -> Slots[i].name
    }

    // Imagens das pré-visualizações, carregadas fora do ecrã principal para não o travar
    val previews by produceState(emptyMap<String, Preview>(), slots) {
        value = withContext(Dispatchers.IO) { slots.filterNotNull().associate { it.pkg to repo.preview(it.pkg) } }
    }

    fun runSettings() {
        if (!repo.runAction(QuickAction.DEFINICOES)) open(Screen.AllApps(Pick.Action(QuickAction.DEFINICOES)))
    }

    Box(Modifier.fillMaxSize()) {
    /* ---- pré-visualização da app em foco ---- */
    Crossfade(
        targetState = sel,
        animationSpec = tween(260),
        label = "preview",
        modifier = Modifier.align(Alignment.TopEnd).padding(top = 116.dp, end = 64.dp),
    ) { i ->
        AppPreview(
            index = i,
            app = if (i < TODAS) slots[i] else null,
            preview = if (i < TODAS) slots[i]?.let { previews[it.pkg] } else null,
            all = all,
        )
    }

    Column(Modifier.fillMaxSize().padding(start = 64.dp, end = 64.dp, top = 40.dp, bottom = 44.dp)) {

        /* ---- barra de cima ---- */
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Início", selected = true, accent = tint, onClick = { runCatching { cardFocus[sel].requestFocus() } })
                Pill("Apps", accent = tint, onClick = { open(Screen.AllApps(null)) })
                Pill("Entradas", accent = tint, onClick = {
                    if (!repo.runAction(QuickAction.HDMI)) open(Screen.AllApps(Pick.Action(QuickAction.HDMI)))
                })
                Pill(
                    "Definições", accent = tint,
                    onClick = { runSettings() },
                    onLong = { open(Screen.AllApps(Pick.Action(QuickAction.DEFINICOES))) },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                LineIcon(Ic.BT, 20.dp, Ink, Modifier.alpha(if (status.bt) 1f else 0.3f))
                LineIcon(Ic.WIFI, 22.dp, Ink, Modifier.alpha(if (status.online) 1f else 0.3f))
                BasicText(dateFmt.format(status.now.time).replace(".", ""), style = textStyle(16, 400, InkSoft))
                BasicText(timeFmt.format(status.now.time), style = textStyle(28, 500, grotesk = true))
            }
        }

        Spacer(Modifier.height(96.dp))

        /* ---- saudação + nome da app ---- */
        BasicText(
            "${greeting(status.now.get(Calendar.HOUR_OF_DAY))}, Inês".uppercase(),
            style = textStyle(14, 600, tint, spacing = 2f),
        )
        Spacer(Modifier.height(14.dp))
        BasicText(
            nameOf(sel),
            style = TextStyle(
                color = Ink, fontSize = 72.sp, lineHeight = 72.sp, fontFamily = Grotesk,
                fontWeight = FontWeight(500), letterSpacing = (-1.5).sp,
            ),
            maxLines = 1,
        )

        Spacer(Modifier.weight(1f))

        /* ---- fila de apps ---- */
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Bottom) {
            for (i in 0..TODAS) {
                val app = if (i < TODAS) slots[i] else null
                AppCard(
                    name = nameOf(i),
                    icon = app?.icon,
                    fallbackIcon = if (i < TODAS) Slots[i].icon else Ic.GRID,
                    color = Themes[i].card,
                    modifier = Modifier.focusRequester(cardFocus[i]),
                    onFocused = { onSel(i) },
                    onClick = {
                        when {
                            i == TODAS -> open(Screen.AllApps(null))
                            app != null -> repo.launch(app.pkg)
                            else -> open(Screen.AllApps(Pick.Slot(i)))
                        }
                    },
                    onLong = { if (i < TODAS) open(Screen.AllApps(Pick.Slot(i))) },
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        /* ---- atalhos + dica ---- */
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (a in QuickAction.entries) {
                    Pill(
                        a.label, a.icon, accent = tint,
                        onClick = { if (!repo.runAction(a)) open(Screen.AllApps(Pick.Action(a))) },
                        onLong = { open(Screen.AllApps(Pick.Action(a))) },
                    )
                }
                Pill("Fundo: $fundo", Ic.IMAGE, accent = tint, onClick = onFundo)
            }
            val canOpen = sel == TODAS || slots.getOrNull(sel) != null
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) {
                    BasicText("OK", style = textStyle(12, 700, Night))
                }
                BasicText(if (canOpen) "Abrir ${nameOf(sel)}" else "Escolher app", style = textStyle(15, 500, InkMuted))
            }
        }
    }
    }
}

/* ======================= Pré-visualização ======================= */

private val PreviewW = 448.dp
private val PreviewH = 252.dp

/**
 * Cartão grande, no canto direito, com o aspeto da app em foco:
 * o banner de TV da app (a imagem que o Android TV usa para a apresentar) ou,
 * se ela não tiver, o ícone em grande sobre as cores dela.
 */
@Composable
private fun AppPreview(index: Int, app: AppInfo?, preview: Preview?, all: List<AppInfo>) {
    val theme = Themes[index]
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier
            .size(PreviewW, PreviewH)
            .clip(shape)
            .background(Brush.linearGradient(listOf(theme.card, theme.bg)))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            index == TODAS -> Mosaic(all)
            preview?.banner != null -> Image(preview.banner, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            app != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val icon = preview?.icon ?: app.icon
                Image(icon, null, Modifier.size(112.dp).clip(RoundedCornerShape(26.dp)))
                Spacer(Modifier.height(16.dp))
                BasicText(app.label, style = textStyle(22, 600, Color.White), maxLines = 1)
            }
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LineIcon(Slots[index].icon, 64.dp, Color.White.copy(alpha = 0.8f))
                Spacer(Modifier.height(16.dp))
                BasicText("${Slots[index].name} não está instalado", style = textStyle(18, 600, Color.White))
                Spacer(Modifier.height(6.dp))
                BasicText("Carrega OK para escolher outra app", style = textStyle(15, 400, InkSoft))
            }
        }
    }
}

/** Para "Todas": uma grelha com os ícones das primeiras apps instaladas. */
@Composable
private fun Mosaic(all: List<AppInfo>) {
    val icons = all.take(10)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        for (row in icons.chunked(5)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                for (a in row) Image(a.icon, null, Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
            }
        }
        BasicText("${all.size} apps instaladas", style = textStyle(15, 500, InkSoft))
    }
}

/* ======================= Todas as apps / escolher ======================= */

@Composable
private fun AllAppsScreen(
    all: List<AppInfo>,
    pick: Pick?,
    accent: androidx.compose.ui.graphics.Color,
    onBack: () -> Unit,
    onChoose: (AppInfo) -> Unit,
    onReset: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val first = remember { FocusRequester() }
    LaunchedEffect(all.isNotEmpty()) {
        delay(60)
        runCatching { first.requestFocus() }
    }

    val title = when (pick) {
        null -> "Todas as apps"
        is Pick.Slot -> "Escolhe a app para o lugar de ${Slots[pick.index].name}"
        is Pick.Action -> "Escolhe a app para ${pick.action.label}"
    }
    val hint = if (pick == null)
        "Dica: no ecrã inicial, mantém OK carregado numa app ou atalho para o trocar."
    else "Voltar para cancelar"

    Column(Modifier.fillMaxSize().padding(start = 64.dp, end = 64.dp, top = 44.dp, bottom = 24.dp)) {
        BasicText(title, style = textStyle(40, 500, grotesk = true), maxLines = 1)
        Spacer(Modifier.height(8.dp))
        BasicText(hint, style = textStyle(16, 400, InkSoft))
        Spacer(Modifier.height(24.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(12.dp),
        ) {
            if (pick != null) {
                item {
                    AppTile("Repor predefinição", null, Ic.RESET, accent, Modifier.focusRequester(first), onClick = onReset)
                }
            }
            itemsIndexed(all, key = { _, a -> a.pkg }) { index, app ->
                val mod = if (pick == null && index == 0) Modifier.focusRequester(first) else Modifier
                AppTile(app.label, app.icon, Ic.GRID, accent, mod, onClick = { onChoose(app) })
            }
        }
    }
}
