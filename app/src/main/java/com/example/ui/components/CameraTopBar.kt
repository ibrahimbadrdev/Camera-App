package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Timer10
import androidx.compose.material.icons.rounded.Timer3
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CameraLens
import com.example.model.CameraMode
import com.example.model.CameraUiState
import com.example.model.FlashMode
import com.example.model.SelfTimer
import com.example.ui.theme.CameraBlack
import com.example.ui.theme.CameraHairline
import com.example.ui.theme.CameraSurfaceGlass
import com.example.ui.theme.CameraWhite
import com.example.ui.theme.RecordRed
import com.example.ui.theme.ShutterAmber

@Composable
fun CameraTopBar(
  state: CameraUiState,
  onFlashClick: () -> Unit,
  onTimerClick: () -> Unit,
  onGridClick: () -> Unit,
  onSettingsClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val iconRotation by animateFloatAsState(
    targetValue = -state.deviceRotationDegrees.toFloat(),
    animationSpec = tween(220),
    label = "top_icon_rotation",
  )

  Box(
    modifier = modifier
      .fillMaxWidth()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            CameraBlack.copy(alpha = 0.72f),
            CameraBlack.copy(alpha = 0.30f),
            Color.Transparent,
          )
        )
      )
      .windowInsetsPadding(WindowInsets.statusBars)
      .padding(horizontal = 12.dp, vertical = 10.dp),
  ) {
    AnimatedContent(
      targetState = state.isRecording,
      transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
      label = "top_bar_mode",
    ) { recording ->
      if (recording) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Keep torch toggle accessible during back-camera video recording
          if (state.showFlashControl && state.lens == CameraLens.BACK) {
            TopControlPill(
              icon = if (state.torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
              label = null,
              isActive = state.torchEnabled,
              contentDescription = stringResource(R.string.cd_torch_toggle),
              iconRotation = iconRotation,
              testTag = "torch_button_recording",
              onClick = onFlashClick,
            )
          } else {
            Spacer(modifier = Modifier.width(48.dp))
          }

          RecordingTimerPill(
            seconds = state.recordingDurationSeconds,
            isPaused = state.isRecordingPaused,
          )

          Spacer(modifier = Modifier.width(48.dp))
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Flash / Torch / Screen Flash (hidden cleanly if unsupported)
          if (state.showFlashControl) {
            val (icon, labelRes, active, cdRes) = resolveFlashVisual(state)
            TopControlPill(
              icon = icon,
              label = if (labelRes != null) stringResource(labelRes) else null,
              isActive = active,
              contentDescription = stringResource(cdRes),
              iconRotation = iconRotation,
              testTag = "flash_button",
              onClick = onFlashClick,
            )
          } else {
            Spacer(modifier = Modifier.width(48.dp))
          }

          // Self-timer pill
          val timerIcon = when (state.selfTimer) {
            SelfTimer.OFF -> Icons.Rounded.Timer
            SelfTimer.THREE -> Icons.Rounded.Timer3
            SelfTimer.TEN -> Icons.Rounded.Timer10
          }
          TopControlPill(
            icon = timerIcon,
            label = if (state.selfTimer != SelfTimer.OFF) stringResource(state.selfTimer.labelRes) else null,
            isActive = state.selfTimer != SelfTimer.OFF,
            contentDescription = stringResource(R.string.cd_timer_control),
            iconRotation = iconRotation,
            testTag = "timer_button",
            onClick = onTimerClick,
          )

          // Grid lines toggle
          TopControlPill(
            icon = if (state.showGrid) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
            label = null,
            isActive = state.showGrid,
            contentDescription = stringResource(R.string.cd_grid_toggle),
            iconRotation = iconRotation,
            testTag = "grid_button",
            onClick = onGridClick,
          )

          // Settings sheet
          TopControlPill(
            icon = Icons.Rounded.Settings,
            label = null,
            isActive = state.showSettingsSheet,
            contentDescription = stringResource(R.string.cd_settings),
            iconRotation = iconRotation,
            testTag = "settings_button",
            onClick = onSettingsClick,
          )
        }
      }
    }
  }
}

private data class FlashVisual(
  val icon: ImageVector,
  val labelRes: Int?,
  val isActive: Boolean,
  val cdRes: Int,
)

private fun resolveFlashVisual(state: CameraUiState): FlashVisual {
  return when {
    state.lens == CameraLens.FRONT && state.mode == CameraMode.PHOTO -> FlashVisual(
      icon = if (state.screenFlashEnabled) Icons.Rounded.Highlight else Icons.Rounded.FlashOff,
      labelRes = if (state.screenFlashEnabled) R.string.flash_screen else null,
      isActive = state.screenFlashEnabled,
      cdRes = R.string.cd_screen_flash_toggle,
    )
    state.mode == CameraMode.VIDEO -> FlashVisual(
      icon = if (state.torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
      labelRes = if (state.torchEnabled) R.string.flash_torch else null,
      isActive = state.torchEnabled,
      cdRes = R.string.cd_torch_toggle,
    )
    else -> when (state.flashMode) {
      FlashMode.OFF -> FlashVisual(
        icon = Icons.Rounded.FlashOff,
        labelRes = null,
        isActive = false,
        cdRes = R.string.cd_flash_off,
      )
      FlashMode.AUTO -> FlashVisual(
        icon = Icons.Rounded.FlashAuto,
        labelRes = R.string.flash_auto,
        isActive = true,
        cdRes = R.string.cd_flash_auto,
      )
      FlashMode.ON -> FlashVisual(
        icon = Icons.Rounded.FlashOn,
        labelRes = R.string.flash_on,
        isActive = true,
        cdRes = R.string.cd_flash_on,
      )
    }
  }
}

@Composable
private fun TopControlPill(
  icon: ImageVector,
  label: String?,
  isActive: Boolean,
  contentDescription: String,
  iconRotation: Float,
  testTag: String,
  onClick: () -> Unit,
) {
  val bg = if (isActive) ShutterAmber.copy(alpha = 0.22f) else CameraSurfaceGlass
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
        .height(40.dp)
        .clip(CircleShape)
        .background(bg)
        .border(1.dp, borderColor, CircleShape)
        .padding(horizontal = if (label != null) 14.dp else 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier
          .size(20.dp)
          .rotate(iconRotation),
      )
      if (label != null) {
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          color = tint,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
fun RecordingTimerPill(
  seconds: Long,
  isPaused: Boolean,
  modifier: Modifier = Modifier,
) {
  val infinite = rememberInfiniteTransition(label = "rec_blink")
  val dotAlpha by infinite.animateFloat(
    initialValue = 1f,
    targetValue = if (isPaused) 0.3f else 0.2f,
    animationSpec = infiniteRepeatable(
      animation = tween(650),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "rec_dot_alpha",
  )

  val mins = seconds / 60
  val secs = seconds % 60
  val formatted = "%02d:%02d".format(mins, secs)

  Row(
    modifier = modifier
      .height(40.dp)
      .clip(RoundedCornerShape(20.dp))
      .background(CameraBlack.copy(alpha = 0.72f))
      .border(1.dp, RecordRed.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
      .padding(horizontal = 16.dp)
      .testTag("recording_timer_pill"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier = Modifier
        .size(10.dp)
        .clip(CircleShape)
        .background(if (isPaused) ShutterAmber.copy(alpha = dotAlpha) else RecordRed.copy(alpha = dotAlpha))
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = formatted,
      style = MaterialTheme.typography.titleSmall.copy(
        fontFamily = com.example.ui.theme.JetBrainsMono,
        fontFeatureSettings = "tnum",
      ),
      color = CameraWhite,
    )
  }
}
