package com.example.pz10marenich

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.pz10marenich.ui.GalleryScreen
import com.example.pz10marenich.ui.theme.GalleryTheme

/**
 * Точка входа приложения: тема и экран галереи.
 *
 * Создан: 17-12-2026
 * Автор: Участник №1
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val darkTheme = isSystemInDarkTheme()
            GalleryTheme(darkTheme = darkTheme) {
                val view = LocalView.current
                if (!view.isInEditMode) {
                    SideEffect {
                        val window = (view.context as Activity).window
                        WindowCompat.getInsetsController(window, view)
                            .isAppearanceLightStatusBars = !darkTheme
                        WindowCompat.getInsetsController(window, view)
                            .isAppearanceLightNavigationBars = !darkTheme
                    }
                }
                Surface(modifier = Modifier.fillMaxSize()) {
                    GalleryScreen()
                }
            }
        }
    }
}
