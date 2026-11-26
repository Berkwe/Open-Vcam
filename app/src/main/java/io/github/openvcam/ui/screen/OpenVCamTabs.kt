package io.github.openvcam.ui.screen

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.openvcam.R
import io.github.openvcam.model.AspectRatioPreset
import io.github.openvcam.model.CameraLensFilter
import io.github.openvcam.model.FramingPreset
import io.github.openvcam.model.FramingState
import io.github.openvcam.model.MediaItem
import io.github.openvcam.model.MediaType
import io.github.openvcam.ui.AppLanguage
import io.github.openvcam.ui.components.FramingPreviewCanvas
import io.github.openvcam.ui.components.FramingSliders
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
private fun aspectPresetLabel(preset: AspectRatioPreset): String = when (preset) {
    AspectRatioPreset.ORIGINAL -> stringResource(R.string.aspect_original)
    AspectRatioPreset.CAMERA_FRAME -> stringResource(R.string.aspect_camera_frame)
    else -> preset.label
}

@Composable
fun StudioTab(
    state: FramingState,
    activeBitmap: Bitmap?,
    onPickMedia: () -> Unit,
    onSelectAspect: (AspectRatioPreset) -> Unit,
    onTransform: (Float, Float, Float, Float?, IntSize) -> Unit,
    onRotate: () -> Unit,
    onToggleMirror: () -> Unit,
    onReset: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onRotationChange: (Float) -> Unit,
    onHorizontalChange: (Float) -> Unit,
    onVerticalChange: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onRestartVideo: () -> Unit,
    onToggleLoop: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleFreeze: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Aspect ratio selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AspectRatioPreset.entries.forEach { preset ->
                FilterChip(
                    selected = preset == state.aspectRatio,
                    onClick = { onSelectAspect(preset) },
                    label = { Text(aspectPresetLabel(preset)) }
                )
            }
        }

        // Main interactive preview canvas
        FramingPreviewCanvas(
            bitmap = activeBitmap,
            state = state,
            onTransform = onTransform,
            onPickImage = onPickMedia
        )

        // Primary quick actions row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = onPickMedia,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (activeBitmap == null) R.string.action_select_media else R.string.action_change_media
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledTonalIconButton(
                onClick = onRotate,
                enabled = activeBitmap != null,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                    contentDescription = stringResource(R.string.cd_rotate_90)
                )
            }

            FilledTonalIconToggleButton(
                checked = state.mirror,
                onCheckedChange = { onToggleMirror() },
                enabled = activeBitmap != null,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Flip,
                    contentDescription = stringResource(R.string.cd_mirror)
                )
            }

            FilledTonalIconButton(
                onClick = onReset,
                enabled = activeBitmap != null,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = stringResource(R.string.cd_reset_framing)
                )
            }
        }

        // Video playback controls (only when active media is MP4)
        if (state.mediaType == MediaType.VIDEO) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = state.playing,
                        onClick = onTogglePlay,
                        label = {
                            Text(
                                stringResource(
                                    if (state.playing) R.string.video_pause else R.string.video_play
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    FilterChip(
                        selected = false,
                        onClick = onRestartVideo,
                        label = { Text(stringResource(R.string.video_restart)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    FilterChip(
                        selected = state.loop,
                        onClick = onToggleLoop,
                        label = { Text(stringResource(R.string.video_loop)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    FilterChip(
                        selected = abs(state.playbackSpeed - 1.0f) > 0.05f,
                        onClick = onCycleSpeed,
                        label = { Text("${state.playbackSpeed}×") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                    FilterChip(
                        selected = state.freezeFrame,
                        onClick = onToggleFreeze,
                        label = { Text(stringResource(R.string.video_freeze)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AcUnit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }
        }

        // Precision framing sliders surface
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            FramingSliders(
                state = state,
                enabled = activeBitmap != null,
                onZoomChange = onZoomChange,
                onRotationChange = onRotationChange,
                onHorizontalChange = onHorizontalChange,
                onVerticalChange = onVerticalChange,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun LibraryTab(
    library: List<MediaItem>,
    activePath: String?,
    presets: Map<Int, FramingPreset>,
    activePresetSlot: Int?,
    hasActiveMedia: Boolean,
    onApplyPreset: (Int) -> Unit,
    onSavePreset: (Int) -> Unit,
    onClearPreset: (Int) -> Unit,
    onSelectMedia: (String) -> Unit,
    onDeleteMedia: (String) -> Unit,
    onAddMedia: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Quick Presets 2x2 Grid
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_quick_presets),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.subtitle_synced_floating),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(listOf(1, 2), listOf(3, 4)).forEach { rowSlots ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowSlots.forEach { slot ->
                            val preset = presets[slot]
                            val isActive = activePresetSlot == slot
                            PresetTile(
                                slot = slot,
                                preset = preset,
                                isActive = isActive,
                                canSave = hasActiveMedia,
                                onApply = { onApplyPreset(slot) },
                                onSave = { onSavePreset(slot) },
                                onClear = { onClearPreset(slot) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Media Library 3-column Grid
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_media_library, library.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.subtitle_tap_switch_live),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Build rows of 3 tiles: first tile is "Add media"
            val totalCells = library.size + 1
            val rows = (totalCells + 2) / 3
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (r in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (c in 0 until 3) {
                            val cellIdx = r * 3 + c
                            when {
                                cellIdx == 0 -> {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onAddMedia() }
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                                contentDescription = stringResource(R.string.cd_add_media),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(28.dp)
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = stringResource(R.string.action_add_media),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                cellIdx - 1 < library.size -> {
                                    val item = library[cellIdx - 1]
                                    MediaGridTile(
                                        item = item,
                                        isSelected = item.filePath == activePath || item.thumbnailPath == activePath,
                                        onSelect = { onSelectMedia(item.id) },
                                        onDelete = { onDeleteMedia(item.id) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                else -> {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PresetTile(
    slot: Int,
    preset: FramingPreset?,
    isActive: Boolean,
    canSave: Boolean,
    onApply: () -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        isActive -> MaterialTheme.colorScheme.primaryContainer
        preset != null -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val titleColor = if (isActive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subColor = if (isActive) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val mirrorBadge = stringResource(R.string.badge_mirror_short)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = preset != null || canSave) {
                if (preset != null) onApply() else onSave()
            }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.preset_title, slot),
                    style = MaterialTheme.typography.titleSmall,
                    color = titleColor
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onSave,
                        enabled = canSave,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = stringResource(R.string.cd_save_preset, slot),
                            tint = titleColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (preset != null) {
                        IconButton(
                            onClick = onClear,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_preset, slot),
                                tint = subColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (preset != null) {
                    val rot = preset.rotationDegrees.roundToInt() % 360
                    "${(preset.zoom * 100f).roundToInt()}% · $rot°" +
                        if (preset.mirror) " · $mirrorBadge" else ""
                } else {
                    stringResource(R.string.preset_empty)
                },
                style = MaterialTheme.typography.bodySmall,
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MediaGridTile(
    item: MediaItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thumbPath = item.thumbnailPath ?: item.filePath
    val thumb = remember(thumbPath) {
        runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            BitmapFactory.decodeFile(thumbPath, opts)?.asImageBitmap()
        }.getOrNull()
    }
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = shape
            )
            .clickable { onSelect() }
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (item.type == MediaType.VIDEO) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = stringResource(R.string.badge_mp4),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.58f))
                .clickable { onDelete() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_delete_media),
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTab(
    state: FramingState,
    canDrawOverlays: Boolean,
    overlayRunning: Boolean,
    xposedConnected: Boolean,
    scopedPackages: List<String>,
    currentLanguage: AppLanguage,
    onToggleOverlay: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onSelectLens: (CameraLensFilter) -> Unit,
    onSelectFps: (Int) -> Unit,
    onLaunchPackage: (String) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onReplayOnboarding: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Floating Overlay Section
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.section_floating_overlay),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    headlineContent = { Text(stringResource(R.string.setting_floating_controller)) },
                    supportingContent = {
                        Text(
                            stringResource(
                                if (canDrawOverlays) {
                                    R.string.setting_floating_desc_ready
                                } else {
                                    R.string.setting_floating_desc_perm
                                }
                            )
                        )
                    },
                    trailingContent = {
                        if (canDrawOverlays) {
                            Switch(
                                checked = overlayRunning,
                                onCheckedChange = onToggleOverlay
                            )
                        } else {
                            OutlinedButton(onClick = onRequestOverlayPermission) {
                                Text(stringResource(R.string.action_grant))
                            }
                        }
                    }
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Camera Output Section
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.section_camera_output),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.label_target_lens),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val lenses = CameraLensFilter.entries
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    lenses.forEachIndexed { index, lens ->
                        SegmentedButton(
                            selected = lens == state.lensFilter,
                            onClick = { onSelectLens(lens) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = lenses.size),
                            label = {
                                Text(
                                    text = stringResource(
                                        when (lens) {
                                            CameraLensFilter.ALL -> R.string.lens_all
                                            CameraLensFilter.BACK -> R.string.lens_back
                                            CameraLensFilter.FRONT -> R.string.lens_front
                                        }
                                    )
                                )
                            }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.label_frame_rate),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val fpsList = listOf(15, 24, 30, 60)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    fpsList.forEachIndexed { index, fps ->
                        SegmentedButton(
                            selected = fps == state.targetFps,
                            onClick = { onSelectFps(fps) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = fpsList.size),
                            label = { Text(stringResource(R.string.fps_option, fps)) }
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // LSPosed Scope Section
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_lsposed_scope),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(
                        if (xposedConnected) R.string.lsposed_active else R.string.lsposed_not_active
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (xposedConnected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (scopedPackages.isEmpty()) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(stringResource(R.string.lsposed_no_apps_title)) },
                        supportingContent = {
                            Text(stringResource(R.string.lsposed_no_apps_desc))
                        }
                    )
                } else {
                    Column {
                        scopedPackages.forEachIndexed { idx, pkg ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                            val label = pkg.substringAfterLast('.')
                                .replaceFirstChar { it.uppercase() }
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                headlineContent = { Text(label) },
                                supportingContent = {
                                    Text(
                                        text = pkg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                trailingContent = {
                                    FilledTonalIconButton(onClick = { onLaunchPackage(pkg) }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Launch,
                                            contentDescription = stringResource(R.string.cd_launch_app, label)
                                        )
                                    }
                                },
                                modifier = Modifier.clickable { onLaunchPackage(pkg) }
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // App Preferences (Language + Replay Onboarding)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.section_app),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.label_language),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val langs = AppLanguage.entries
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    langs.forEachIndexed { index, lang ->
                        SegmentedButton(
                            selected = lang == currentLanguage,
                            onClick = { onSelectLanguage(lang) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = langs.size),
                            label = {
                                Text(
                                    text = stringResource(
                                        when (lang) {
                                            AppLanguage.SYSTEM -> R.string.lang_system
                                            AppLanguage.ENGLISH -> R.string.lang_english
                                            AppLanguage.TURKISH -> R.string.lang_turkish
                                        }
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    leadingContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    headlineContent = { Text(stringResource(R.string.setting_replay_tour_title)) },
                    supportingContent = { Text(stringResource(R.string.setting_replay_tour_desc)) },
                    trailingContent = {
                        OutlinedButton(onClick = onReplayOnboarding) {
                            Text(stringResource(R.string.action_show))
                        }
                    },
                    modifier = Modifier.clickable { onReplayOnboarding() }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}
