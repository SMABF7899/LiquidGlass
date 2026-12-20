package com.liquidglass.app

import android.app.Application
import com.liquidglass.data.AppRepository
import com.liquidglass.data.SettingsRepository
import com.liquidglass.processing.GlassIconProcessor
import com.liquidglass.processing.IconExporter
import com.liquidglass.processing.IconLoader
import com.liquidglass.ui.UiDependencies
import java.io.File

class LiquidGlassApplication : Application() {

    val dependencies: UiDependencies by lazy {
        val processor = GlassIconProcessor(IconLoader(this), File(cacheDir, "glass-icons"))
        UiDependencies(
            apps = AppRepository(this),
            settings = SettingsRepository(this),
            processor = processor,
            exporter = IconExporter(processor),
            contentResolver = contentResolver,
        )
    }
}
