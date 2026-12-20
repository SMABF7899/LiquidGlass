package com.liquidglass.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import com.liquidglass.core.AppEntry
import com.liquidglass.engine.GlassParams
import com.liquidglass.processing.GlassIconProcessor
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun IconImage(
    app: AppEntry,
    glass: Boolean,
    params: GlassParams,
    processor: GlassIconProcessor,
    sizeDp: Dp,
    sizePx: Int,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(app.packageName) { mutableStateOf<ImageBitmap?>(null) }
    val effectKey = if (glass) params.fingerprint() else "original"

    LaunchedEffect(app.packageName, glass, effectKey, sizePx) {
        if (bitmap != null) delay(24)
        val loaded = if (glass) {
            processor.glass(app, params, sizePx, persist = false)
        } else {
            processor.original(app, sizePx)
        }
        if (loaded != null) bitmap = loaded.asImageBitmap()
    }

    val clip = if (glass) {
        Modifier
    } else {
        Modifier.clip(RoundedCornerShape((params.cornerRadius * 100f).roundToInt()))
    }

    Box(modifier.size(sizeDp)) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = app.label,
                modifier = Modifier.fillMaxSize().then(clip),
            )
        }
    }
}
