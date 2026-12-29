package com.zenkit.paint.data

import android.content.Context

/** 手动依赖注入容器。 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val settingsStore: PaintSettingsStore by lazy { PaintSettingsStore(appContext) }
    val backgroundLoader: BackgroundLoader by lazy { BackgroundLoader(appContext) }
    val exporter: PaintingExporter by lazy { PaintingExporter(appContext) }
    val draftStore: DraftStore by lazy { DraftStore(appContext) }
}
