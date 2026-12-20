package com.liquidglass.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.liquidglass.core.AppEntry
import com.liquidglass.engine.GlassParams
import com.liquidglass.processing.GlassIconProcessor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSheet(
    params: GlassParams,
    focusApp: AppEntry?,
    processor: GlassIconProcessor,
    onParams: (GlassParams) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Glass settings", style = MaterialTheme.typography.titleLarge)
            if (focusApp != null) {
                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    IconImage(focusApp, true, params, processor, 112.dp, 336)
                }
            }
            ParamSlider("Glass intensity", params.intensity, 0f..1f, percent(params.intensity)) {
                onParams(params.copy(intensity = it))
            }
            ParamSlider("Transparency", params.transparency, 0f..1f, percent(params.transparency)) {
                onParams(params.copy(transparency = it))
            }
            ParamSlider("Refraction intensity", params.refraction, 0f..1f, percent(params.refraction)) {
                onParams(params.copy(refraction = it))
            }
            ParamSlider("Highlight intensity", params.highlight, 0f..1f, percent(params.highlight)) {
                onParams(params.copy(highlight = it))
            }
            ParamSlider("Blur intensity", params.blur, 0f..1f, percent(params.blur)) {
                onParams(params.copy(blur = it))
            }
            ParamSlider("Light direction", params.lightAngleDegrees, 0f..360f, "${params.lightAngleDegrees.roundToInt()} deg") {
                onParams(params.copy(lightAngleDegrees = it))
            }
            ParamSlider("Corner radius", params.cornerRadius, 0f..0.5f, percent(params.cornerRadius * 2f)) {
                onParams(params.copy(cornerRadius = it))
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                OutlinedButton(onClick = onReset) {
                    Text("Reset to original appearance")
                }
            }
        }
    }
}

private fun percent(value: Float): String = "${(value * 100f).roundToInt()}%"

@Composable
private fun ParamSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(display, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}
