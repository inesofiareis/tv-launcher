package pt.ines.launcher

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.ImageBitmap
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
                resumeTick = resumeTick,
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

private data class Status(val now: Calendar, val online: Boolean, val bt: Boolean, val ip: String?)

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
    resumeTick: Int,
    open: (Screen) -> Unit,
) {
    BackHandler { /* o launcher não fecha */ }

    fun readStatus() = Status(Calendar.getInstance(), repo.isOnline(), repo.isBluetoothOn(), repo.ipAddress())
    val status by produceState(readStatus()) {
        while (true) {
            delay(15_000)
            value = readStatus()
        }
    }

    /* ---- ser a app inicial: o botão só existe enquanto não o formos ---- */
    var isDefault by remember { mutableStateOf(repo.isDefaultHome()) }
    LaunchedEffect(resumeTick) { isDefault = repo.isDefaultHome() }
    var askedAt by remember { mutableLongStateOf(0L) }
    var fallbackOnFail by remember { mutableStateOf(false) }
    val roleRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isDefault = repo.isDefaultHome()
        // Se a janela do sistema fechou logo (o fabricante bloqueia-a), abre as definições.
        val blocked = SystemClock.elapsedRealtime() - askedAt < 500
        if (!isDefault && blocked && fallbackOnFail) repo.openHomeSettings()
    }
    fun askToBeDefault(fallback: Boolean) {
        val intent = repo.homeRoleIntent()
        fallbackOnFail = fallback
        askedAt = SystemClock.elapsedRealtime()
        val launched = intent != null && runCatching { roleRequest.launch(intent) }.isSuccess
        if (!launched && fallback) repo.openHomeSettings()
    }
    // Na primeira vez que o launcher abre, pede logo (só uma vez; depois fica o botão).
    LaunchedEffect(Unit) {
        if (!isDefault && !repo.askedHome) {
            repo.askedHome = true
            delay(800)
            askToBeDefault(fallback = false)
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

    // Ícones grandes, carregados fora do ecrã principal para não o travar
    val bigIcons by produceState(emptyMap<String, ImageBitmap?>(), slots) {
        value = withContext(Dispatchers.IO) { slots.filterNotNull().associate { it.pkg to repo.bigIcon(it.pkg) } }
    }

    Box(Modifier.fillMaxSize()) {
    /* ---- ícone da app em foco, no ponto central do fundo ---- */
    val c = HeroCenter[fundo] ?: HeroCenter.getValue("Aurora")
    AnimatedContent(
        targetState = sel,
        transitionSpec = {
            (fadeIn(tween(280)) + scaleIn(tween(280), initialScale = 0.88f)) togetherWith fadeOut(tween(160))
        },
        contentAlignment = Alignment.Center,
        label = "hero",
        modifier = Modifier.offset((c.x - HeroBox / 2).dp, (c.y - HeroBox / 2).dp).size(HeroBox.dp),
    ) { i ->
        val app = if (i < TODAS) slots[i] else null
        HeroIcon(
            theme = Themes[i],
            icon = app?.let { bigIcons[it.pkg] ?: it.icon },
            fallback = if (i < TODAS) Slots[i].icon else Ic.GRID,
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
                if (!isDefault) {
                    Pill("Tornar app inicial", Ic.HOME, accent = tint, onClick = { askToBeDefault(fallback = true) })
                }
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
                BasicText("v${BuildConfig.VERSION_NAME}" + (status.ip?.let { "  ·  IP $it" } ?: ""), style = textStyle(13, 500, InkMuted.copy(alpha = 0.75f)))
                Spacer(Modifier.size(6.dp))
                Box(Modifier.size(32.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) {
                    BasicText("OK", style = textStyle(12, 700, Night))
                }
                BasicText(if (canOpen) "Abrir ${nameOf(sel)}" else "Escolher app", style = textStyle(15, 500, InkMuted))
            }
        }
    }
    }
}

/* ======================= Ícone em destaque ======================= */

private const val HeroBox = 300f

/** Onde fica o "centro" de cada fundo (lua, anéis, aurora), no palco de 1280 x 720. */
private val HeroCenter = mapOf(
    "Aurora" to Offset(980f, 250f),
    "Anéis" to Offset(960f, 260f),
    "Lua" to Offset(940f, 220f),
)

/**
 * O ícone da app em grande, sem moldura, com um brilho da cor dela por trás
 * e uma sombra suave por baixo, para parecer parte da cena.
 */
@Composable
private fun HeroIcon(theme: AppTheme, icon: ImageBitmap?, fallback: String) {
    Box(
        Modifier.size(HeroBox.dp).drawBehind {
            val mid = Offset(size.width / 2, size.height / 2)
            drawCircle(
                Brush.radialGradient(
                    0f to theme.tint.copy(alpha = 0.35f),
                    0.5f to theme.color.copy(alpha = 0.22f),
                    1f to Color.Transparent,
                    center = mid, radius = size.minDimension / 2,
                ),
                radius = size.minDimension / 2, center = mid,
            )
            val shadow = mid + Offset(0f, 18.dp.toPx())
            drawCircle(
                Brush.radialGradient(
                    0f to Color.Black.copy(alpha = 0.45f), 1f to Color.Transparent,
                    center = shadow, radius = 90.dp.toPx(),
                ),
                radius = 90.dp.toPx(), center = shadow,
            )
        },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Image(icon, null, Modifier.size(132.dp))
        else LineIcon(fallback, 104.dp, Color.White.copy(alpha = 0.9f))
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
