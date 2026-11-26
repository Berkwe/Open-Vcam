package io.github.openvcam.ui.screen

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.openvcam.model.FramingState
import io.github.openvcam.overlay.FloatingControlService
import io.github.openvcam.store.FramingRepository
import kotlin.math.abs

private enum class AppTab(val label: String, val icon: ImageVector) {
    STUDIO("Studio", Icons.Rounded.Tune),
    LIBRARY("Library", Icons.Rounded.Collections),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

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
    val overlayRunning by FloatingControlService.isRunning.collectAsState()

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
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

    val requestOverlayPermission = {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        context.startActivity(intent)
    }

    val toggleOverlay: (Boolean) -> Unit = { wantOn ->
        if (!canDrawOverlays) {
            requestOverlayPermission()
        } else if (wantOn) {
            FloatingControlService.start(context)
        } else {
            FloatingControlService.stop(context)
        }
    }

    val currentTab = AppTab.entries[selectedTabIndex]

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Column {
                        Text(
                            text = "OpenVCam",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (xposedConnected && state.enabled) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        }
                                    )
                            )
                            Text(
                                text = when {
                                    !xposedConnected -> "LSPosed inactive"
                                    state.enabled -> "LSPosed ready"
                                    else -> "Paused"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    FilledTonalIconToggleButton(
                        checked = overlayRunning,
                        onCheckedChange = toggleOverlay
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "Floating controller"
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Switch(
                        checked = state.enabled,
                        onCheckedChange = { checked ->
                            FramingRepository.update(clearPresetHighlight = false) {
                                it.copy(enabled = checked)
                            }
                        },
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
            )
        },
        bottomBar = {
            NavigationBar {
                AppTab.entries.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                AppTab.STUDIO -> StudioTab(
                    state = state,
                    activeBitmap = activeBitmap,
                    onPickMedia = launchPicker,
                    onSelectAspect = { preset ->
                        FramingRepository.update { it.copy(aspectRatio = preset) }
                    },
                    onTransform = { dx, dy, zoomFactor, viewSize ->
                        val bmp = activeBitmap ?: return@StudioTab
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
                    onRotate = {
                        FramingRepository.update {
                            it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360)
                        }
                    },
                    onToggleMirror = {
                        FramingRepository.update { it.copy(mirror = !it.mirror) }
                    },
                    onReset = { FramingRepository.resetFraming() },
                    onZoomChange = { z -> FramingRepository.update { it.copy(zoom = z) } },
                    onHorizontalChange = { h -> FramingRepository.update { it.copy(horizontal = h) } },
                    onVerticalChange = { v -> FramingRepository.update { it.copy(vertical = v) } },
                    onTogglePlay = {
                        FramingRepository.update(clearPresetHighlight = false) {
                            it.copy(playing = !it.playing)
                        }
                    },
                    onRestartVideo = {
                        FramingRepository.update(clearPresetHighlight = false) {
                            it.copy(restartToken = it.restartToken + 1L, playing = true)
                        }
                    },
                    onToggleLoop = {
                        FramingRepository.update(clearPresetHighlight = false) {
                            it.copy(loop = !it.loop)
                        }
                    },
                    onCycleSpeed = {
                        val speeds = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)
                        val idx = speeds.indexOfFirst { abs(it - state.playbackSpeed) < 0.05f }
                        val next = speeds[(idx + 1) % speeds.size]
                        FramingRepository.update(clearPresetHighlight = false) {
                            it.copy(playbackSpeed = next)
                        }
                    },
                    onToggleFreeze = {
                        FramingRepository.update(clearPresetHighlight = false) {
                            it.copy(freezeFrame = !it.freezeFrame)
                        }
                    }
                )

                AppTab.LIBRARY -> LibraryTab(
                    library = library,
                    activePath = state.imagePath,
                    presets = presets,
                    activePresetSlot = activePresetSlot,
                    hasActiveMedia = activeBitmap != null,
                    onApplyPreset = { slot -> FramingRepository.applyPreset(context, slot) },
                    onSavePreset = { slot -> FramingRepository.savePreset(slot) },
                    onClearPreset = { slot -> FramingRepository.clearPreset(slot) },
                    onSelectMedia = { id -> FramingRepository.selectMediaItem(context, id) },
                    onDeleteMedia = { id -> FramingRepository.deleteMediaItem(context, id) },
                    onAddMedia = launchPicker
                )

                AppTab.SETTINGS -> SettingsTab(
                    state = state,
                    canDrawOverlays = canDrawOverlays,
                    overlayRunning = overlayRunning,
                    xposedConnected = xposedConnected,
                    scopedPackages = scopedPackages,
                    onToggleOverlay = toggleOverlay,
                    onRequestOverlayPermission = requestOverlayPermission,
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
            }
        }
    }
}
