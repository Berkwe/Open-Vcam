package io.github.openvcam.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Launch
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.openvcam.model.CameraLensFilter

@Composable
fun CameraSettingsCard(
    lensFilter: CameraLensFilter,
    targetFps: Int,
    scopedPackages: List<String>,
    onSelectLens: (CameraLensFilter) -> Unit,
    onSelectFps: (Int) -> Unit,
    onLaunchPackage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("Camera & output", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))

            Text(
                text = "Target lens",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CameraLensFilter.entries.forEach { lens ->
                    FilterChip(
                        selected = lens == lensFilter,
                        onClick = { onSelectLens(lens) },
                        label = { Text(lens.label) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Output frame rate",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(15, 24, 30, 60).forEach { fps ->
                    FilterChip(
                        selected = fps == targetFps,
                        onClick = { onSelectFps(fps) },
                        label = { Text("$fps FPS") }
                    )
                }
            }

            if (scopedPackages.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "LSPosed scope (${scopedPackages.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    scopedPackages.forEach { pkg ->
                        val shortName = pkg.substringAfterLast('.')
                        AssistChip(
                            onClick = { onLaunchPackage(pkg) },
                            label = { Text(shortName) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Launch,
                                    contentDescription = "Launch $pkg",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
