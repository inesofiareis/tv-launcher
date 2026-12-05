package pt.ines.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : ComponentActivity() {

    private val resumeTick = mutableIntStateOf(0) // volta ao launcher -> recarrega apps
    private val homeTick = mutableIntStateOf(0)   // botão Home -> volta ao ecrã inicial

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val repo = AppRepo(applicationContext)

        setContent {
            // Tudo é desenhado num "palco" de 1280 x 720 (como no design) e escalado ao ecrã.
            BoxWithConstraints(Modifier.fillMaxSize().background(Night)) {
                val outer = LocalDensity.current
                val wPx = with(outer) { maxWidth.toPx() }
                val hPx = with(outer) { maxHeight.toPx() }
                val stage = Density(density = minOf(wPx / 1280f, hPx / 720f), fontScale = 1f)
                CompositionLocalProvider(LocalDensity provides stage) {
                    Box(Modifier.size(1280.dp, 720.dp).align(Alignment.Center)) {
                        LauncherApp(repo, resumeTick.intValue, homeTick.intValue)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homeTick.intValue++
    }
}
