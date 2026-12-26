package com.francisco.dawn

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.francisco.dawn.game.GameState
import com.francisco.dawn.ui.App
import com.francisco.dawn.ui.Sfx
import com.francisco.dawn.ui.SpriteBank

class MainActivity : ComponentActivity() {
    private var sfx: Sfx? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        SpriteBank.init(this)
        val sound = Sfx(this).also { sfx = it }
        val state = GameState(applicationContext)
        state.sfx = { sound.play(it) }
        setContent {
            val s = remember { state }
            LaunchedEffect(s.save.sound) { sound.enabled = s.save.sound }
            App(s)
        }
    }

    override fun onDestroy() {
        sfx?.release()
        super.onDestroy()
    }
}
