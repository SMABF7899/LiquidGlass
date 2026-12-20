package com.liquidglass.ui

import android.content.ContentResolver
import com.liquidglass.data.AppRepository
import com.liquidglass.data.SettingsRepository
import com.liquidglass.processing.GlassIconProcessor
import com.liquidglass.processing.IconExporter

class UiDependencies(
    val apps: AppRepository,
    val settings: SettingsRepository,
    val processor: GlassIconProcessor,
    val exporter: IconExporter,
    val contentResolver: ContentResolver,
)
