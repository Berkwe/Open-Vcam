package io.github.openvcam.ui.screen

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.openvcam.engine.FrameStreamHost
import io.github.openvcam.model.FramingState
import io.github.openvcam.model.MediaType
import io.github.openvcam.overlay.FloatingControlService
import io.github.openvcam.store.FramingRepository
import io.github.openvcam.ui.components.AspectRatioBar
import io.github.openvcam.ui.components.CameraSettingsCard
import io.github.openvcam.ui.components.FramingPreviewCanvas
import io.github.openvcam.ui.components.FramingSliders
import io.github.openvcam.ui.components.MediaLibraryStrip
import io.github.openvcam.ui.components.QuickPresetsCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FramingScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by FramingRepository.state.collectAsState()
    val library by FramingRepository.library.collectAsState()
    val presets by FramingRepository.presets.collectAsState()
    val activePresetSlot by FramingRepository.activePresetSlot.collectAsState()
    val xposedConnected by FramingRepository.xposedServiceConnected.collectAsState()
    val scopedPackages by FramingRepository.scopedPackages.collectAsState()
    val activeStreams by FrameStreamHost.activeStreamCount.collectAsState()
    val overlayRunning by FloatingControlService.isRunning.collectAsState()

    var canDrawOverlays by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canDrawOverlays = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activeBitmap = remember(state.imagePath, state.imageVersion) {
        FramingRepository.getActiveBitmap(context)
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            FramingRepository.importMedia(context, uri)
        }
    }

    val launchPicker = {
        mediaPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Frame image", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = when {
                                activeStreams > 0 -> "Output framing • Live ($activeStreams)"
                                xposedConnected -> "Output framing • LSPosed ready"
                                else -> "Output framing"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (activeStreams > 0 || xposedConnected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                },
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(
                            text = if (state.enabled) "ON" else "OFF",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = state.enabled,
                            onCheckedChange = { checked ->
                                FramingRepository.update { it.copy(enabled = checked) }
                            }
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Aspect ratio selector bar
            AspectRatioBar(
                selected = state.aspectRatio,
                onSelect = { preset ->
                    FramingRepository.update { it.copy(aspectRatio = preset) }
                }
            )

            // Interactive preview (drag to pan, pinch to zoom)
            FramingPreviewCanvas(
                bitmap = activeBitmap,
                state = state,
                onTransform = { dx, dy, zoomFactor, viewSize ->
                    val bmp = activeBitmap ?: return@FramingPreviewCanvas
                    FramingRepository.update { current ->
                        val nextZoom = FramingState.normalizeScale(current.zoom * zoomFactor)
                        current.copy(zoom = nextZoom).applyDragPixels(
                            dxPx = dx,
                            dyPx = dy,
                            viewW = viewSize.width.toFloat(),
                            viewH = viewSize.height.toFloat(),
                            srcW = bmp.width,
                            srcH = bmp.height
                        )
                    }
                },
                onPickImage = launchPicker
            )

            // Rotation, mirror, reset and image picker controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = launchPicker,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (activeBitmap == null) "Select media" else "Change media")
                }

                AssistChip(
                    onClick = {
                        FramingRepository.update {
                            it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360)
                        }
                    },
                    label = { Text("${state.rotationDegrees}°") },
                    leadingIcon = {
                        Icon(
                            Icons.AutoMirrored.Outlined.RotateRight,
                            contentDescription = "Rotate"
                        )
                    }
                )

                FilterChip(
                    selected = state.mirror,
                    onClick = {
                        FramingRepository.update { it.copy(mirror = !it.mirror) }
                    },
                    label = { Text("Mirror") },
                    leadingIcon = { Icon(Icons.Outlined.Flip, contentDescription = "Mirror") }
                )
            }

            // Video playback controls (shown when active source is a video)
            if (state.mediaType == MediaType.VIDEO) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = state.playing,
                            onClick = {
                                FramingRepository.update(clearPresetHighlight = false) {
                                    it.copy(playing = !it.playing)
                                }
                            },
                            label = { Text(if (state.playing) "Pause" else "Play") }
                        )
                        AssistChip(
                            onClick = {
                                FramingRepository.update(clearPresetHighlight = false) {
                                    it.copy(restartToken = it.restartToken + 1L, playing = true)
                                }
                            },
                            label = { Text("Restart") }
                        )
                        FilterChip(
                            selected = state.loop,
                            onClick = {
                                FramingRepository.update(clearPresetHighlight = false) {
                                    it.copy(loop = !it.loop)
                                }
                            },
                            label = { Text("Loop") }
                        )
                        AssistChip(
                            onClick = {
                                val speeds = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)
                                val idx = speeds.indexOfFirst { kotlin.math.abs(it - state.playbackSpeed) < 0.05f }
                                val next = speeds[(idx + 1) % speeds.size]
                                FramingRepository.update(clearPresetHighlight = false) {
                                    it.copy(playbackSpeed = next)
                                }
                            },
                            label = { Text("${state.playbackSpeed}×") }
                        )
                        FilterChip(
                            selected = state.freezeFrame,
                            onClick = {
                                FramingRepository.update(clearPresetHighlight = false) {
                                    it.copy(freezeFrame = !it.freezeFrame)
                                }
                            },
                            label = { Text("Freeze") }
                        )
                    }
                }
            }

            // Floating Controller card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureInPictureAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Floating controller",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (canDrawOverlays) {
                                    "Control pan, zoom & ON/OFF over camera apps"
                                } else {
                                    "Overlay permission required"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    if (canDrawOverlays) {
                        Switch(
                            checked = overlayRunning,
                            onCheckedChange = { wantOn ->
                                if (wantOn) {
                                    FloatingControlService.start(context)
                                } else {
                                    FloatingControlService.stop(context)
                                }
                            }
                        )
                    } else {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            }
                        ) {
                            Text("Grant")
                        }
                    }
                }
            }

            // Zoom, Horizontal, Vertical sliders
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    FramingSliders(
                        state = state,
                        enabled = activeBitmap != null,
                        onZoomChange = { z ->
                            FramingRepository.update { it.copy(zoom = z) }
                        },
                        onHorizontalChange = { h ->
                            FramingRepository.update { it.copy(horizontal = h) }
                        },
                        onVerticalChange = { v ->
                            FramingRepository.update { it.copy(vertical = v) }
                        }
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { FramingRepository.resetFraming() },
                        enabled = activeBitmap != null,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Reset framing")
                    }
                }
            }

            // Quick Presets (P1-P4)
            QuickPresetsCard(
                presets = presets,
                activeSlot = activePresetSlot,
                hasImage = activeBitmap != null,
                onApply = { slot -> FramingRepository.applyPreset(context, slot) },
                onSave = { slot -> FramingRepository.savePreset(slot) },
                onClear = { slot -> FramingRepository.clearPreset(slot) }
            )

            // Media Library
            MediaLibraryStrip(
                items = library,
                activePath = state.imagePath,
                onSelect = { id -> FramingRepository.selectMediaItem(context, id) },
                onDelete = { id -> FramingRepository.deleteMediaItem(context, id) },
                onAddNew = launchPicker
            )

            // Camera & Output Settings + LSPosed Scope Launcher
            CameraSettingsCard(
                lensFilter = state.lensFilter,
                targetFps = state.targetFps,
                scopedPackages = scopedPackages,
                onSelectLens = { lens ->
                    FramingRepository.update(clearPresetHighlight = false) { it.copy(lensFilter = lens) }
                },
                onSelectFps = { fps ->
                    FramingRepository.update(clearPresetHighlight = false) { it.copy(targetFps = fps) }
                },
                onLaunchPackage = { pkg ->
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                    if (launchIntent != null) {
                        context.startActivity(launchIntent)
                    }
                }
            )

            Spacer(Modifier.height(16.dp))
        }
    }
}
