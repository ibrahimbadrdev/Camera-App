package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Exposure
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CameraFilter
import com.example.model.CameraMode
import com.example.model.CameraUiState
import com.example.ui.theme.CameraBlack
import com.example.ui.theme.CameraHairline
import com.example.ui.theme.CameraMuted
import com.example.ui.theme.CameraSurface
import com.example.ui.theme.CameraSurfaceGlass
import com.example.ui.theme.CameraWhite
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RecordRed
import com.example.ui.theme.ShutterAmber
import kotlin.math.abs

@Composable
fun CameraBottomDock(
  state: CameraUiState,
  onModeSelected: (CameraMode) -> Unit,
  onShutterClick: () -> Unit,
  onSwitchCameraClick: () -> Unit,
  onPauseResumeClick: () -> Unit,
  onThumbnailClick: () -> Unit,
  onZoomSelected: (Float) -> Unit,
  onToggleExposure: () -> Unit,
  onExposureChanged: (Int) -> Unit,
  onExposureReset: () -> Unit,
  onToggleHistogram: () -> Unit,
  onToggleFilters: () -> Unit,
  onFilterSelected: (CameraFilter) -> Unit,
  modifier: Modifier = Modifier,
) {
  val iconRotation by animateFloatAsState(
    targetValue = -state.deviceRotationDegrees.toFloat(),
    animationSpec = tween(220),
    label = "bottom_icon_rotation",
  )

  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            Color.Transparent,
            CameraBlack.copy(alpha = 0.62f),
            CameraBlack.copy(alpha = 0.90f),
            CameraBlack,
          )
        )
      )
      .windowInsetsPadding(WindowInsets.navigationBars)
      .padding(top = 8.dp, bottom = 14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Expandable Exposure Slider
    AnimatedVisibility(
      visible = state.showExposureSlider && state.capabilities.supportsExposureCompensation && !state.isRecording,
      enter = fadeIn(tween(150)) + expandVertically(),
      exit = fadeOut(tween(120)) + shrinkVertically(),
    ) {
      ExposureSliderPanel(
        state = state,
        onExposureChanged = onExposureChanged,
        onReset = onExposureReset,
        onToggleHistogram = onToggleHistogram,
      )
    }

    // Expandable Filter Chip Strip (Photo mode only)
    AnimatedVisibility(
      visible = state.showFiltersPanel && state.showFilterButton && !state.isRecording,
      enter = fadeIn(tween(150)) + expandVertically(),
      exit = fadeOut(tween(120)) + shrinkVertically(),
    ) {
      FilterStripPanel(
        selectedFilter = state.selectedFilter,
        onFilterSelected = onFilterSelected,
      )
    }

    // Quick tools & Zoom row (EV | 1x 2x | Filter)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Exposure toggle (hidden if camera doesn't support exposure compensation)
      if (state.capabilities.supportsExposureCompensation && !state.isRecording) {
        val active = state.showExposureSlider || state.exposureIndex != 0
        DockPillIcon(
          icon = Icons.Rounded.Exposure,
          label = if (state.exposureIndex != 0) state.evFormatted else null,
          isActive = active,
          contentDescription = stringResource(R.string.cd_exposure),
          iconRotation = iconRotation,
          testTag = "exposure_button",
          onClick = onToggleExposure,
        )
      } else {
        Spacer(modifier = Modifier.width(48.dp))
      }

      // Zoom 1x / 2x buttons (shows live ratio while pinching; hides 2x if unsupported)
      ZoomControlBar(
        zoomRatio = state.zoomRatio,
        supports2x = state.capabilities.supports2xZoom,
        onZoomSelected = onZoomSelected,
      )

      // Filter strip toggle (Photo mode only)
      if (state.showFilterButton && !state.isRecording) {
        val filterActive = state.showFiltersPanel || state.selectedFilter != CameraFilter.NORMAL
        DockPillIcon(
          icon = Icons.Rounded.AutoAwesome,
          label = null,
          isActive = filterActive,
          contentDescription = stringResource(R.string.cd_filters),
          iconRotation = iconRotation,
          testTag = "filter_button",
          onClick = onToggleFilters,
        )
      } else {
        Spacer(modifier = Modifier.width(48.dp))
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Mode switcher pill (Photo / Video)
    AnimatedVisibility(
      visible = !state.isRecording && state.countdownRemaining == 0,
      enter = fadeIn(tween(180)),
      exit = fadeOut(tween(120)),
    ) {
      ModeSwitcherRow(
        currentMode = state.mode,
        onModeSelected = onModeSelected,
      )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Primary one-handed thumb action row: Thumbnail | Shutter | Flip/Pause
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 28.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Left: Last media thumbnail
      MediaThumbnailButton(
        state = state,
        enabled = !state.isRecording,
        iconRotation = iconRotation,
        onClick = onThumbnailClick,
      )

      // Center: Large Shutter button
      ShutterButton(
        mode = state.mode,
        isRecording = state.isRecording,
        enabled = state.cameraReady,
        onClick = onShutterClick,
      )

      // Right: Pause/Resume during video, otherwise Switch Camera (hidden if only 1 camera)
      AnimatedContent(
        targetState = state.isRecording,
        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
        label = "right_action_button",
      ) { recording ->
        if (recording) {
          PauseResumeButton(
            isPaused = state.isRecordingPaused,
            iconRotation = iconRotation,
            onClick = onPauseResumeClick,
          )
        } else if (state.canSwitchCamera) {
          SwitchCameraButton(
            iconRotation = iconRotation,
            onClick = onSwitchCameraClick,
          )
        } else {
          Spacer(modifier = Modifier.size(56.dp))
        }
      }
    }
  }
}

@Composable
private fun DockPillIcon(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String?,
  isActive: Boolean,
  contentDescription: String,
  iconRotation: Float,
  testTag: String,
  onClick: () -> Unit,
) {
  val bg = if (isActive) ShutterAmber.copy(alpha = 0.20f) else CameraSurfaceGlass
  val tint = if (isActive) ShutterAmber else CameraWhite
  val borderColor = if (isActive) ShutterAmber.copy(alpha = 0.65f) else CameraHairline

  Box(
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .height(48.dp)
      .clip(CircleShape)
      .clickable(onClick = onClick)
      .semantics(mergeDescendants = true) { this.contentDescription = contentDescription }
      .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier
        .height(38.dp)
        .clip(CircleShape)
        .background(bg)
        .border(1.dp, borderColor, CircleShape)
        .padding(horizontal = if (label != null) 12.dp else 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier
          .size(19.dp)
          .rotate(iconRotation),
      )
      if (label != null) {
        Spacer(modifier = Modifier.width(5.dp))
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = tint,
        )
      }
    }
  }
}

@Composable
private fun ZoomControlBar(
  zoomRatio: Float,
  supports2x: Boolean,
  onZoomSelected: (Float) -> Unit,
) {
  val isNear1x = abs(zoomRatio - 1.0f) < 0.15f
  val isNear2x = abs(zoomRatio - 2.0f) < 0.15f

  Row(
    modifier = Modifier
      .height(40.dp)
      .clip(CircleShape)
      .background(CameraSurfaceGlass)
      .border(1.dp, CameraHairline, CircleShape)
      .padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    ZoomChip(
      label = if (!isNear1x && (!supports2x || !isNear2x) && zoomRatio < 1.85f) {
        "%.1fx".format(zoomRatio)
      } else {
        stringResource(R.string.zoom_1x)
      },
      selected = isNear1x || (!supports2x && zoomRatio >= 1f),
      testTag = "zoom_1x_button",
      onClick = { onZoomSelected(1.0f) },
    )
    if (supports2x) {
      ZoomChip(
        label = if (!isNear1x && !isNear2x && zoomRatio >= 1.85f) {
          "%.1fx".format(zoomRatio)
        } else {
          stringResource(R.string.zoom_2x)
        },
        selected = isNear2x || zoomRatio >= 1.85f,
        testTag = "zoom_2x_button",
        onClick = { onZoomSelected(2.0f) },
      )
    }
  }
}

@Composable
private fun ZoomChip(
  label: String,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  val bgColor by animateColorAsState(
    targetValue = if (selected) ShutterAmber else Color.Transparent,
    animationSpec = tween(160),
    label = "zoom_chip_bg",
  )
  val textColor = if (selected) CameraBlack else CameraWhite

  Box(
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .height(34.dp)
      .clip(CircleShape)
      .background(bgColor)
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = textColor,
    )
  }
}

@Composable
private fun ExposureSliderPanel(
  state: CameraUiState,
  onExposureChanged: (Int) -> Unit,
  onReset: () -> Unit,
  onToggleHistogram: () -> Unit,
) {
  val range = state.capabilities.exposureRange
  val steps = (range.upper - range.lower - 1).coerceAtLeast(0)

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 24.dp, vertical = 4.dp)
      .clip(RoundedCornerShape(20.dp))
      .background(CameraSurfaceGlass)
      .border(1.dp, CameraHairline, RoundedCornerShape(20.dp))
      .padding(horizontal = 16.dp, vertical = 10.dp)
      .testTag("exposure_slider_panel"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Rounded.Exposure,
          contentDescription = null,
          tint = ShutterAmber,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "${stringResource(R.string.exposure_label)} ${state.evFormatted}",
          style = MaterialTheme.typography.labelSmall,
          color = CameraWhite,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(
              if (state.showHistogram) ShutterAmber.copy(alpha = 0.22f) else CameraSurface
            )
            .border(
              1.dp,
              if (state.showHistogram) ShutterAmber.copy(alpha = 0.65f) else CameraHairline,
              RoundedCornerShape(15.dp),
            )
            .clickable(onClick = onToggleHistogram)
            .padding(horizontal = 10.dp)
            .testTag("exposure_histogram_toggle"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.ShowChart,
            contentDescription = null,
            tint = if (state.showHistogram) ShutterAmber else CameraMuted,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = stringResource(R.string.histogram_toggle_chip),
            style = MaterialTheme.typography.labelSmall,
            color = if (state.showHistogram) ShutterAmber else CameraMuted,
          )
        }

        if (state.exposureIndex != 0) {
          Text(
            text = stringResource(R.string.exposure_reset),
            style = MaterialTheme.typography.labelMedium,
            color = ShutterAmber,
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onReset)
              .padding(horizontal = 8.dp, vertical = 4.dp)
              .testTag("exposure_reset_button"),
          )
        }
      }
    }

    Slider(
      value = state.exposureIndex.toFloat(),
      onValueChange = { onExposureChanged(it.toInt()) },
      valueRange = range.lower.toFloat()..range.upper.toFloat(),
      steps = steps,
      colors = SliderDefaults.colors(
        thumbColor = ShutterAmber,
        activeTrackColor = ShutterAmber,
        inactiveTrackColor = CameraWhite.copy(alpha = 0.24f),
        activeTickColor = Color.Transparent,
        inactiveTickColor = Color.Transparent,
      ),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("exposure_slider"),
    )
  }
}

@Composable
private fun FilterStripPanel(
  selectedFilter: CameraFilter,
  onFilterSelected: (CameraFilter) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 6.dp)
      .testTag("filter_strip"),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    CameraFilter.entries.forEach { filter ->
      val selected = filter == selectedFilter
      val borderColor = if (selected) ShutterAmber else CameraHairline
      val bgColor = if (selected) ShutterAmber.copy(alpha = 0.18f) else CameraSurfaceGlass

      Row(
        modifier = Modifier
          .height(48.dp)
          .clip(RoundedCornerShape(24.dp))
          .background(bgColor)
          .border(1.5.dp, borderColor, RoundedCornerShape(24.dp))
          .clickable { onFilterSelected(filter) }
          .padding(horizontal = 14.dp)
          .testTag("filter_chip_${filter.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(filter.swatchColor)
            .border(1.dp, CameraWhite.copy(alpha = 0.45f), CircleShape)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(filter.labelRes),
          style = MaterialTheme.typography.labelLarge,
          color = if (selected) ShutterAmber else CameraWhite,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun ModeSwitcherRow(
  currentMode: CameraMode,
  onModeSelected: (CameraMode) -> Unit,
) {
  Row(
    modifier = Modifier
      .clip(CircleShape)
      .background(CameraSurfaceGlass)
      .border(1.dp, CameraHairline, CircleShape)
      .padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    CameraMode.entries.forEach { mode ->
      val selected = mode == currentMode
      val bg by animateColorAsState(
        targetValue = if (selected) CameraWhite.copy(alpha = 0.18f) else Color.Transparent,
        animationSpec = tween(160),
        label = "mode_pill_bg",
      )
      val textColor = when {
        selected && mode == CameraMode.VIDEO -> RecordRed
        selected -> ShutterAmber
        else -> CameraMuted
      }
      Box(
        modifier = Modifier
          .height(40.dp)
          .clip(CircleShape)
          .background(bg)
          .clickable { onModeSelected(mode) }
          .padding(horizontal = 22.dp)
          .testTag("mode_${mode.name.lowercase()}_button"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = stringResource(mode.labelRes).uppercase(),
          style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = JetBrainsMono,
          ),
          color = textColor,
        )
      }
    }
  }
}

@Composable
private fun ShutterButton(
  mode: CameraMode,
  isRecording: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.90f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "shutter_scale",
  )

  val innerSize by animateDpAsState(
    targetValue = if (isRecording) 30.dp else 62.dp,
    animationSpec = spring(stiffness = Spring.StiffnessMedium),
    label = "shutter_inner_size",
  )
  val innerCorner by animateDpAsState(
    targetValue = if (isRecording) 8.dp else 31.dp,
    animationSpec = spring(stiffness = Spring.StiffnessMedium),
    label = "shutter_inner_corner",
  )
  val innerColor by animateColorAsState(
    targetValue = if (mode == CameraMode.VIDEO) RecordRed else CameraWhite,
    animationSpec = tween(160),
    label = "shutter_inner_color",
  )

  val cd = when {
    isRecording -> stringResource(R.string.cd_shutter_video_stop)
    mode == CameraMode.VIDEO -> stringResource(R.string.cd_shutter_video_start)
    else -> stringResource(R.string.cd_shutter_photo)
  }

  Box(
    modifier = Modifier
      .size(82.dp)
      .scale(scale)
      .clip(CircleShape)
      .border(4.dp, if (isRecording) RecordRed.copy(alpha = 0.7f) else CameraWhite, CircleShape)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        onClick = onClick,
      )
      .semantics { contentDescription = cd }
      .testTag("shutter_button"),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .size(innerSize)
        .clip(RoundedCornerShape(innerCorner))
        .background(if (enabled) innerColor else CameraMuted.copy(alpha = 0.5f))
    )
  }
}

@Composable
private fun MediaThumbnailButton(
  state: CameraUiState,
  enabled: Boolean,
  iconRotation: Float,
  onClick: () -> Unit,
) {
  val thumb = state.lastThumbnail
  val latest = state.latestMedia

  Box(
    modifier = Modifier
      .size(56.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(CameraSurface)
      .border(
        width = 1.5.dp,
        color = if (thumb != null) CameraWhite.copy(alpha = 0.55f) else CameraHairline,
        shape = RoundedCornerShape(16.dp),
      )
      .clickable(enabled = enabled, onClick = onClick)
      .semantics { contentDescription = "Open latest photo or video" }
      .testTag("gallery_thumbnail_button"),
    contentAlignment = Alignment.Center,
  ) {
    if (thumb != null) {
      Image(
        bitmap = thumb.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      if (latest?.isVideo == true) {
        Box(
          modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(CameraBlack.copy(alpha = 0.65f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = CameraWhite,
            modifier = Modifier
              .size(16.dp)
              .rotate(iconRotation),
          )
        }
      }
    } else {
      Icon(
        imageVector = Icons.Rounded.PhotoLibrary,
        contentDescription = null,
        tint = CameraMuted,
        modifier = Modifier
          .size(24.dp)
          .rotate(iconRotation),
      )
    }

    if (state.isSaving) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(CameraBlack.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator(
          color = ShutterAmber,
          strokeWidth = 2.5.dp,
          modifier = Modifier.size(24.dp),
        )
      }
    }
  }
}

@Composable
private fun SwitchCameraButton(
  iconRotation: Float,
  onClick: () -> Unit,
) {
  var spinCount = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
  val spinAngle by animateFloatAsState(
    targetValue = spinCount.floatValue + iconRotation,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "switch_camera_spin",
  )

  Box(
    modifier = Modifier
      .size(56.dp)
      .clip(CircleShape)
      .background(CameraSurfaceGlass)
      .border(1.5.dp, CameraHairline, CircleShape)
      .clickable {
        spinCount.floatValue += 180f
        onClick()
      }
      .semantics { contentDescription = "Switch camera" }
      .testTag("switch_camera_button"),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = Icons.Rounded.Cameraswitch,
      contentDescription = null,
      tint = CameraWhite,
      modifier = Modifier
        .size(26.dp)
        .rotate(spinAngle),
    )
  }
}

@Composable
private fun PauseResumeButton(
  isPaused: Boolean,
  iconRotation: Float,
  onClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .size(56.dp)
      .clip(CircleShape)
      .background(if (isPaused) ShutterAmber.copy(alpha = 0.25f) else CameraSurfaceGlass)
      .border(1.5.dp, if (isPaused) ShutterAmber else CameraHairline, CircleShape)
      .clickable(onClick = onClick)
      .semantics { contentDescription = if (isPaused) "Resume recording" else "Pause recording" }
      .testTag("pause_resume_button"),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
      contentDescription = null,
      tint = if (isPaused) ShutterAmber else CameraWhite,
      modifier = Modifier
        .size(28.dp)
        .rotate(iconRotation),
    )
  }
}
