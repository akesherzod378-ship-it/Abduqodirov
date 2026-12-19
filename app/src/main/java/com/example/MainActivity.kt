package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.engine.SoundEngine
import com.example.game.GameEngine
import com.example.game.GameRenderer
import com.example.game.GameUiState
import com.example.ui.GameHud
import com.example.ui.theme.ToshkentVTheme

class MainActivity : ComponentActivity() {

    private var glView: GLSurfaceView? = null
    private lateinit var soundEngine: SoundEngine
    private lateinit var gameEngine: GameEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Immersive full-screen landscape game experience (deferred after initial window sync)
        window.decorView.post {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }

        soundEngine = SoundEngine()
        gameEngine = GameEngine(soundEngine)

        setContent {
            ToshkentVTheme {
                var uiState by remember { mutableStateOf(GameUiState()) }
                // 0 = ECO (480p ultra-fast for Samsung J5 & budget phones), 1 = FAST (600p), 2 = HD (960p)
                val defaultTier = remember {
                    try {
                        val am = getSystemService(android.app.ActivityManager::class.java)
                        val mem = android.app.ActivityManager.MemoryInfo()
                        am?.getMemoryInfo(mem)
                        val ramMb = mem.totalMem / (1024L * 1024L)
                        when {
                            ramMb in 1..2600 -> 0 // Samsung J5 / 2GB class -> ECO ultra-smooth!
                            ramMb in 2601..4200 -> 1 // Mid-range -> FAST
                            else -> 2 // Modern phones -> crisp HD
                        }
                    } catch (_: Throwable) {
                        1
                    }
                }
                var qualityTier by remember { mutableStateOf(defaultTier) }

                fun applySurfaceQuality(view: GLSurfaceView?, tier: Int) {
                    val v = view ?: return
                    val dm = v.resources.displayMetrics
                    val maxLong = maxOf(dm.widthPixels, dm.heightPixels)
                    val maxShort = minOf(dm.widthPixels, dm.heightPixels)
                    val targetShort = when (tier) {
                        0 -> 480f
                        1 -> 600f
                        else -> 960f
                    }
                    val scale = if (maxShort > targetShort) targetShort / maxShort else 1f
                    val glW = (maxLong * scale).toInt().coerceAtLeast(640)
                    val glH = (maxShort * scale).toInt().coerceAtLeast(360)
                    v.holder.setFixedSize(glW, glH)
                }

                DisposableEffect(gameEngine) {
                    gameEngine.onUiUpdate = { state ->
                        runOnUiThread { uiState = state }
                    }
                    onDispose {
                        gameEngine.onUiUpdate = null
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                                preserveEGLContextOnPause = true
                                setRenderer(GameRenderer(gameEngine))
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                glView = this
                                applySurfaceQuality(this, qualityTier)
                            }
                        },
                    )

                    GameHud(
                        uiState = uiState,
                        engine = gameEngine,
                        isHdQuality = qualityTier == 2,
                        qualityLabel = when (qualityTier) {
                            0 -> "ECO"
                            1 -> "FAST"
                            else -> "HD"
                        },
                        onToggleQuality = {
                            qualityTier = (qualityTier + 1) % 3
                            applySurfaceQuality(glView, qualityTier)
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
    }

    override fun onPause() {
        glView?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        soundEngine.shutdown()
        super.onDestroy()
    }
}
