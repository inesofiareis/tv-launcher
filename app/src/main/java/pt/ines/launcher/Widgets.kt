package pt.ines.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/* ======================= Meteorologia ======================= */

// Vila Nova de Gaia
private const val LAT = 41.1239
private const val LON = -8.6118

data class Weather(val temp: Int, val code: Int, val day: Boolean)

/** Tempo atual pelo Open-Meteo (gratuito, sem conta nem chave). */
private fun fetchWeather(): Weather? = runCatching {
    val url = URL(
        "https://api.open-meteo.com/v1/forecast?latitude=$LAT&longitude=$LON" +
            "&current=temperature_2m,weather_code,is_day&timezone=auto"
    )
    val conn = (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = 8000
        readTimeout = 8000
    }
    try {
        val cur = JSONObject(conn.inputStream.bufferedReader().readText()).getJSONObject("current")
        Weather(
            temp = cur.getDouble("temperature_2m").roundToInt(),
            code = cur.getInt("weather_code"),
            day = cur.optInt("is_day", 1) == 1,
        )
    } finally {
        conn.disconnect()
    }
}.getOrNull()

/** Códigos do tempo (WMO) para os ícones de linha. */
private fun weatherIcon(w: Weather): String = when (w.code) {
    0, 1 -> if (w.day) Ic.SUN else Ic.MOON
    in 51..67, in 80..82 -> Ic.RAIN
    in 71..77, 85, 86 -> Ic.SNOW
    in 95..99 -> Ic.STORM
    else -> Ic.CLOUD // nublado, nevoeiro
}

/** Ícone + temperatura, na barra de cima. Atualiza a cada 30 min (5 min se falhar). */
@Composable
fun WeatherChip() {
    val weather by produceState<Weather?>(null) {
        while (true) {
            val w = withContext(Dispatchers.IO) { fetchWeather() }
            if (w != null) value = w
            delay(if (w != null) 30 * 60_000L else 5 * 60_000L)
        }
    }
    weather?.let { WeatherView(it) }
}

@Composable
fun WeatherView(w: Weather) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LineIcon(weatherIcon(w), 22.dp, Ink)
        BasicText("${w.temp}°", style = textStyle(18, 500, grotesk = true))
    }
}

/* ======================= A tocar agora ======================= */

/**
 * O Android só deixa ler o que está a tocar a apps com "acesso às notificações".
 * Este serviço vazio existe só para o launcher poder receber esse acesso.
 */
class MediaListener : NotificationListenerService()

data class NowState(
    val pkg: String,
    val title: String,
    val artist: String,
    val playing: Boolean,
    val art: ImageBitmap?,
)

class MediaRepo(private val ctx: Context) {
    private val component = ComponentName(ctx, MediaListener::class.java)
    private val prefs = ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    fun hasAccess(): Boolean = runCatching {
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
    }.getOrDefault(false)

    /** Escondido com OK longo no botão "Ativar", para quem não quiser o widget. */
    var hintHidden: Boolean
        get() = prefs.getBoolean("np_hidden", false)
        set(v) = prefs.edit().putBoolean("np_hidden", v).apply()

    private fun controller(): MediaController? = runCatching {
        val sessions = ctx.getSystemService(MediaSessionManager::class.java).getActiveSessions(component)
        sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: sessions.firstOrNull { it.metadata != null && it.playbackState?.state == PlaybackState.STATE_PAUSED }
    }.getOrNull()

    // A capa só é convertida quando muda (as apps costumam reutilizar o mesmo Bitmap).
    private var artSrc: Bitmap? = null
    private var art: ImageBitmap? = null

    fun read(): NowState? {
        val c = controller() ?: return null
        val md = c.metadata ?: return null
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: return null
        val artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        val bmp = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (bmp !== artSrc) {
            artSrc = bmp
            art = bmp?.let { runCatching { Bitmap.createScaledBitmap(it, 160, 160, true).asImageBitmap() }.getOrNull() }
        }
        return NowState(c.packageName, title, artist, c.playbackState?.state == PlaybackState.STATE_PLAYING, art)
    }

    fun playPause() {
        val c = controller() ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() = controller()?.transportControls?.skipToNext()
    fun previous() = controller()?.transportControls?.skipToPrevious()

    /** Abre o ecrã onde se dá o acesso: primeiro o do launcher, depois a lista geral. */
    fun openAccessSettings(): Boolean {
        val detail = if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
        } else null
        return listOfNotNull(detail, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)).any { start(it) }
    }

    private fun start(intent: Intent): Boolean = try {
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) {
        false
    }
}

/**
 * Sem acesso: botão "Ativar" (OK longo esconde-o para sempre).
 * Com acesso: cartão com o que está a tocar, só quando há alguma coisa.
 */
@Composable
fun NowPlayingWidget(media: MediaRepo, resumeTick: Int, accent: Color, openApp: (String) -> Unit) {
    var access by remember { mutableStateOf(media.hasAccess()) }
    var hidden by remember { mutableStateOf(media.hintHidden) }
    var now by remember { mutableStateOf<NowState?>(null) }
    LaunchedEffect(resumeTick) { access = media.hasAccess() }
    LaunchedEffect(access) {
        if (!access) {
            now = null
            return@LaunchedEffect
        }
        while (true) {
            now = withContext(Dispatchers.IO) { media.read() }
            delay(1500)
        }
    }
    val n = now
    when {
        !access && !hidden -> Pill(
            "Ativar \"A tocar agora\"", Ic.MUSIC, accent = accent,
            onClick = { media.openAccessSettings() },
            onLong = { media.hintHidden = true; hidden = true },
        )
        n != null -> NowCard(
            n,
            onOpen = { openApp(n.pkg) },
            onPrev = { media.previous() },
            onPlayPause = { media.playPause(); now = n.copy(playing = !n.playing) },
            onNext = { media.next() },
        )
    }
}

@Composable
fun NowCard(n: NowState, onOpen: () -> Unit, onPrev: () -> Unit, onPlayPause: () -> Unit, onNext: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .clip(shape)
            .background(Night.copy(alpha = 0.45f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Capa + títulos: OK abre a app que está a tocar
        var focused by remember { mutableStateOf(false) }
        Row(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = if (focused) 0.14f else 0f))
                .onFocusChanged { focused = it.isFocused }
                .focusOnHover()
                .remoteClick(onOpen)
                .focusable()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val artMod = Modifier.size(60.dp).clip(RoundedCornerShape(12.dp))
            if (n.art != null) Image(n.art, null, artMod)
            else Box(artMod.background(Color.White.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
                LineIcon(Ic.MUSIC, 26.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.widthIn(max = 300.dp)) {
                BasicText("A TOCAR AGORA", style = textStyle(11, 600, InkMuted, spacing = 1.5f))
                Spacer(Modifier.height(3.dp))
                BasicText(n.title, style = textStyle(17, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (n.artist.isNotBlank()) {
                    BasicText(n.artist, style = textStyle(14, 400, InkSoft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.width(10.dp))
        }
        Spacer(Modifier.width(6.dp))
        RoundButton(Ic.PREV, onPrev)
        Spacer(Modifier.width(6.dp))
        RoundButton(if (n.playing) Ic.PAUSE else Ic.PLAY, onPlayPause)
        Spacer(Modifier.width(6.dp))
        RoundButton(Ic.NEXT, onNext)
    }
}

@Composable
private fun RoundButton(icon: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.1f else 1f, label = "rb")
    Box(
        Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (focused) 0.28f else 0.08f))
            .onFocusChanged { focused = it.isFocused }
            .focusOnHover()
            .remoteClick(onClick)
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(icon, 20.dp)
    }
}
