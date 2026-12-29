package com.zenkit.paint.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.paint.domain.LayoutPolicy
import com.zenkit.paint.ui.components.PaintSnackbarHost
import com.zenkit.paint.ui.theme.LocalPaintPalette

/** 画图根组件：收集状态、展示提示条，并处理一次性分享事件（系统分享面板）。 */
@Composable
fun PaintApp(viewModel: PaintViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val palette = LocalPaintPalette.current
    val context = LocalContext.current
    val wideLayout = LayoutPolicy.isWide(LocalConfiguration.current.screenWidthDp.toFloat())
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        viewModel.consumeMessage()
        snackbarHostState.showSnackbar(message)
    }

    LaunchedEffect(state.shareRequest) {
        val request = state.shareRequest ?: return@LaunchedEffect
        viewModel.consumeShareRequest()
        val send = Intent(Intent.ACTION_SEND).apply {
            type = request.mimeType
            putExtra(Intent.EXTRA_STREAM, Uri.parse(request.uri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            val chooser = Intent.createChooser(send, "分享画作").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundTop),
    ) {
        PaintScreen(
            viewModel = viewModel,
            state = state,
            themeMode = settings.themeMode,
            paperStyle = settings.paperStyle,
            helpSeen = settings.helpSeen,
        )
        PaintSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = if (wideLayout) 24.dp else 204.dp),
        )
    }
}
