package com.zenkit.paint

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.paint.domain.ThemeMode
import com.zenkit.paint.ui.PaintApp
import com.zenkit.paint.ui.PaintViewModel
import com.zenkit.paint.ui.theme.PaintTheme

class MainActivity : ComponentActivity() {
    private val viewModel: PaintViewModel by viewModels {
        val container = (application as PaintApplication).container
        PaintViewModel.factory(
            backgroundLoader = container.backgroundLoader,
            exporter = container.exporter,
            settingsStore = container.settingsStore,
            draftStore = container.draftStore,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // 让状态栏 / 导航栏图标明暗与页内主题一致，包括用户强制浅色 / 深色时
            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                )
            }
            PaintTheme(darkTheme = darkTheme) {
                PaintApp(viewModel = viewModel)
            }
        }
    }
}
