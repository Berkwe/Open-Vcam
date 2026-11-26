package io.github.openvcam.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.openvcam.R
import io.github.openvcam.model.FramingState
import kotlin.math.roundToInt

@Composable
fun FramingSliders(
    state: FramingState,
    enabled: Boolean,
    onZoomChange: (Float) -> Unit,
    onRotationChange: (Float) -> Unit,
    onHorizontalChange: (Float) -> Unit,
    onVerticalChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    var wasSnapped by remember { mutableStateOf(FramingState.snapAngle(state.rotationDegrees).second) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        CompactLabeledSlider(
            label = stringResource(R.string.slider_zoom),
            valueText = "${(state.zoom * 100f).roundToInt()}%",
            value = state.zoom,
            valueRange = FramingState.MIN_ZOOM..FramingState.MAX_ZOOM,
            enabled = enabled,
            onValueChange = onZoomChange
        )
        CompactLabeledSlider(
            label = stringResource(R.string.slider_rotation),
            valueText = "${state.rotationDegrees.roundToInt() % 360}°",
            value = state.rotationDegrees,
            valueRange = 0f..360f,
            enabled = enabled,
            onValueChange = { raw ->
                val (snapped, isSnapped) = FramingState.snapAngle(raw, threshold = 3.5f)
                if (isSnapped && !wasSnapped) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                wasSnapped = isSnapped
                onRotationChange(snapped)
            }
        )
        CompactLabeledSlider(
            label = stringResource(R.string.slider_horizontal),
            valueText = "${(state.horizontal * 100f).roundToInt()}%",
            value = state.horizontal,
            valueRange = -1f..1f,
            enabled = enabled,
            onValueChange = onHorizontalChange
        )
        CompactLabeledSlider(
            label = stringResource(R.string.slider_vertical),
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
