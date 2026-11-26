package io.github.openvcam.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.openvcam.model.FramingState
import kotlin.math.roundToInt

@Composable
fun FramingSliders(
    state: FramingState,
    enabled: Boolean,
    onZoomChange: (Float) -> Unit,
    onHorizontalChange: (Float) -> Unit,
    onVerticalChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        CompactLabeledSlider(
            label = "Zoom",
            valueText = "${(state.zoom * 100f).roundToInt()}%",
            value = state.zoom,
            valueRange = FramingState.MIN_ZOOM..FramingState.MAX_ZOOM,
            enabled = enabled,
            onValueChange = onZoomChange
        )
        CompactLabeledSlider(
            label = "Horizontal",
            valueText = "${(state.horizontal * 100f).roundToInt()}%",
            value = state.horizontal,
            valueRange = -1f..1f,
            enabled = enabled,
            onValueChange = onHorizontalChange
        )
        CompactLabeledSlider(
            label = "Vertical",
            valueText = "${(state.vertical * 100f).roundToInt()}%",
            value = state.vertical,
            valueRange = -1f..1f,
            enabled = enabled,
            onValueChange = onVerticalChange
        )
    }
}

@Composable
private fun CompactLabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            modifier = Modifier.height(34.dp)
        )
    }
}
