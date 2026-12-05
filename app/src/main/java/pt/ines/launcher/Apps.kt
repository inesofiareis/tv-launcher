package pt.ines.launcher

import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class AppInfo(val pkg: String, val label: String, val icon: ImageBitmap)

/** Imagens maiores para a pré-visualização: o banner de TV da app (se tiver) e o ícone em alta. */
data class Preview(val banner: ImageBitmap?, val icon: ImageBitmap?)

/** Um lugar na fila de apps do ecrã inicial. */
data class SlotDef(val name: String, val icon: String, val candidates: List<String>, val labels: List<String>)

private const val DEFAULT_BROWSER = "#browser"

val Slots = listOf(
    SlotDef("YouTube", Ic.PLAY, listOf("com.google.android.youtube.tv", "com.google.android.youtube.googletv", "com.google.android.youtube"), listOf("youtube")),
    SlotDef("Stremio", Ic.FILM, listOf("com.stremio.one"), listOf("stremio")),
    SlotDef("Spotify", Ic.MUSIC, listOf("com.spotify.tv.android", "com.spotify.music"), listOf("spotify")),
    SlotDef("Wizards", Ic.WAND, emptyList(), listOf("wizards")),
    SlotDef("Google Play", Ic.BAG, listOf("com.android.vending"), listOf("play store", "google play")),
    SlotDef("Browser", Ic.GLOBE, listOf(DEFAULT_BROWSER, "com.android.chrome", "org.mozilla.firefox", "com.brave.browser", "com.opera.browser", "com.android.browser"), listOf("browser", "navegador", "chrome", "firefox")),
)

/** Atalhos da fila de baixo. As chaves servem para guardar a app escolhida (pressão longa). */
enum class QuickAction(val label: String, val icon: String) {
    HDMI("HDMI", Ic.INPUT),
    USB("USB", Ic.USB),
    BLUETOOTH("Bluetooth", Ic.BT),
    IMAGEM("Imagem", Ic.KEYSTONE),
    DEFINICOES("Definições", Ic.SLIDERS),
}

val Fundos = listOf("Aurora", "Anéis", "Lua")

class AppRepo(private val ctx: Context) {
    private val pm: PackageManager = ctx.packageManager
    private val prefs = ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    /* ---------- Preferências ---------- */
    var fundo: String
        get() = prefs.getString("fundo", "Aurora") ?: "Aurora"
        set(v) = prefs.edit().putString("fundo", v).apply()

    fun slotOverride(i: Int): String? = prefs.getString("slot_$i", null)
    fun setSlot(i: Int, pkg: String?) = prefs.edit().apply { if (pkg == null) remove("slot_$i") else putString("slot_$i", pkg) }.apply()

    fun actionOverride(a: QuickAction): String? = prefs.getString("qa_${a.name}", null)
    fun setAction(a: QuickAction, pkg: String?) = prefs.edit().apply { if (pkg == null) remove("qa_${a.name}") else putString("qa_${a.name}", pkg) }.apply()

    /* ---------- Apps instaladas ---------- */
    fun loadAll(): List<AppInfo> {
        val found = LinkedHashMap<String, ResolveInfo>()
        for (cat in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(cat)
            for (ri in pm.queryIntentActivities(intent, 0)) {
                val pkg = ri.activityInfo.packageName
                if (pkg != ctx.packageName && pkg !in found) found[pkg] = ri
            }
        }
        return found.map { (pkg, ri) ->
            val drawable = try { pm.getApplicationIcon(pkg) } catch (e: Exception) { ri.loadIcon(pm) }
            AppInfo(pkg, ri.loadLabel(pm).toString(), drawable.toBitmap(96, 96).asImageBitmap())
        }.sortedBy { it.label.lowercase() }
    }

    private fun defaultBrowser(): String? {
        val ri = pm.resolveActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com")), PackageManager.MATCH_DEFAULT_ONLY)
        val pkg = ri?.activityInfo?.packageName
        return if (pkg == null || pkg == "android") null else pkg
    }

    /** Descobre que app ocupa o lugar i: escolha tua > pacotes conhecidos > nome parecido. */
    fun resolveSlot(i: Int, all: List<AppInfo>): AppInfo? {
        val byPkg = all.associateBy { it.pkg }
        slotOverride(i)?.let { byPkg[it]?.let { app -> return app } }
        val def = Slots[i]
        for (c in def.candidates) {
            val pkg = if (c == DEFAULT_BROWSER) defaultBrowser() else c
            if (pkg != null) byPkg[pkg]?.let { return it }
        }
        return all.firstOrNull { app -> def.labels.any { app.label.lowercase().contains(it) } }
    }

    /* ---------- Abrir coisas ---------- */
    fun launch(pkg: String): Boolean {
        val intent = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg) ?: return false
        return start(intent)
    }

    private fun start(intent: Intent): Boolean = try {
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }

    /** Devolve false quando não sabe o que abrir: aí o ecrã pede-te para escolheres a app. */
    fun runAction(a: QuickAction): Boolean {
        actionOverride(a)?.let { if (launch(it)) return true }
        return when (a) {
            QuickAction.HDMI -> openHdmi()
            QuickAction.USB -> USB_APPS.any { launch(it) }
            QuickAction.BLUETOOTH -> start(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            QuickAction.IMAGEM -> start(Intent(Settings.ACTION_DISPLAY_SETTINGS)) || start(Intent(Settings.ACTION_SETTINGS))
            QuickAction.DEFINICOES -> start(Intent(Settings.ACTION_SETTINGS)) || SETTINGS_APPS.any { launch(it) }
        }
    }

    /* ---------- Pré-visualizações (carregadas só para as apps da fila) ---------- */
    private val previews = HashMap<String, Preview>()

    fun preview(pkg: String): Preview = synchronized(previews) {
        previews[pkg] ?: loadPreview(pkg).also { previews[pkg] = it }
    }

    private fun loadPreview(pkg: String): Preview {
        val tv = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(pkg)
        val banner = runCatching {
            pm.queryIntentActivities(tv, 0).firstOrNull()?.activityInfo?.loadBanner(pm)
                ?: pm.getApplicationBanner(pkg)
        }.getOrNull()
        val icon = runCatching { pm.getApplicationIcon(pkg) }.getOrNull()
        return Preview(
            banner = runCatching { banner?.toBitmap(640, 360)?.asImageBitmap() }.getOrNull(),
            icon = runCatching { icon?.toBitmap(256, 256)?.asImageBitmap() }.getOrNull(),
        )
    }

    private fun openHdmi(): Boolean {
        val tim = ctx.getSystemService(TvInputManager::class.java) ?: return false
        val inputs = try { tim.tvInputList } catch (e: Exception) { emptyList<TvInputInfo>() }
        val hdmi = inputs.filter { it.type == TvInputInfo.TYPE_HDMI }
            .sortedBy { if (it.parentId == null) 0 else 1 }
            .firstOrNull() ?: return false
        return start(Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(hdmi.id)))
    }

    /* ---------- Estado da ligação ---------- */
    fun isOnline(): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun isBluetoothOn(): Boolean = try {
        ctx.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true
    } catch (e: SecurityException) {
        false
    }

    companion object {
        // Gestores de ficheiros comuns em projetores Android
        private val USB_APPS = listOf(
            "com.softwinner.TvdFileManager",
            "com.android.documentsui",
            "com.google.android.documentsui",
            "com.estrongs.android.pop",
            "com.alphainventor.filemanager",
            "com.lonelycatgames.Xplore",
        )

        // Apps de definições, caso o pedido normal do Android não abra nada
        private val SETTINGS_APPS = listOf(
            "com.android.tv.settings",
            "com.android.settings",
            "com.google.android.tv.settings",
        )
    }
}
