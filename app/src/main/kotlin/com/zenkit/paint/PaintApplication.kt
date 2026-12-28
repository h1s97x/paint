package com.zenkit.paint

import android.app.Application
import com.zenkit.paint.data.AppContainer

class PaintApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
