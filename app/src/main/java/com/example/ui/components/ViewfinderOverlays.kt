package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CameraLens
import com.example.model.CameraUiState
import com.example.model.FocusPointUi
import com.example.ui.theme.CameraBlack
import com.example.ui.theme.CameraDim
import com.example.ui.theme.CameraHairline
import com.example.ui.theme.CameraMuted
import com.example.ui.theme.CameraObsidian
import com.example.ui.theme.CameraSurface
import com.example.ui.theme.CameraSurfaceGlass
import com.example.ui.theme.CameraWhite
import com.example.ui.theme.ScreenFlashWarm
import com.example.ui.theme.ShutterAmber
import kotlin.math.roundToInt

@Composable
fun GridLinesOverlay(
  visible: Boolean,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(tween(180)),
    exit = fadeOut(tween(180)),
    modifier = modifier.fillMaxSize(),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val shadowColor = Color.Black.copy(alpha = 0.28f)
      val lineColor = Color.White.copy(alpha = 0.52f)

      val xs = listOf(w / 3f, 2f * w / 3f)
      val ys = listOf(h / 3f, 2f * h / 3f)

      for (x in xs) {
        drawLine(shadowColor, Offset(x, 0f), Offset(x, h), strokeWidth = 2.6f)
        drawLine(lineColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1.2f)
      }
      for (y in ys) {
        drawLine(shadowColor, Offset(0f, y), Offset(w, y), strokeWidth = 2.6f)
        drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.2f)
      }
    }
  }
}

@Composable
fun FocusReticleOverlay(
  focusPoint: FocusPointUi?,
  modifier: Modifier = Modifier,
) {
  if (focusPoint == null) return
  val scale = remember(focusPoint.id) { Animatable(1.38f) }
  val alpha = remember(focusPoint.id) { Animatable(1f) }

  LaunchedEffect(focusPoint.id) {
    scale.animateTo(
      targetValue = 1f,
      animationSpec = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium,
      ),
    )
    alpha.animateTo(0.25f, animationSpec = tween(durationMillis = 900, delayMillis = 400))
  }

  val sizeDp = 76.dp
  val halfPx = with(LocalDensity.current) { (sizeDp / 2).toPx() }
  val ringColor = if (focusPoint.isAutoFocus) ShutterAmber else CameraWhite

  Box(modifier = modifier.fillMaxSize()) {
    Box(
      modifier = Modifier
        .offset {
          IntOffset(
            x = (focusPoint.x - halfPx).roundToInt(),
            y = (focusPoint.y - halfPx).roundToInt(),
          )
        }
        .size(sizeDp)
        .scale(scale.value)
        .alpha(alpha.value)
        .border(2.dp, ringColor, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(ringColor)
      )
    }
  }
}

@Composable
fun ShutterFlashEffect(
  pulseId: Long,
  modifier: Modifier = Modifier,
) {
  val alpha = remember { Animatable(0f) }
  LaunchedEffect(pulseId) {
    if (pulseId == 0L) return@LaunchedEffect
    alpha.snapTo(0.75f)
    alpha.animateTo(0f, tween(160))
  }
  if (alpha.value > 0.01f) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .background(CameraBlack.copy(alpha = alpha.value))
    )
  }
}

@Composable
fun ScreenFlashOverlay(
  visible: Boolean,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(tween(80)),
    exit = fadeOut(tween(180)),
    modifier = modifier.fillMaxSize(),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(ScreenFlashWarm)
        .testTag("screen_flash_overlay")
    )
  }
}

@Composable
fun CountdownOverlay(
  remainingSeconds: Int,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = remainingSeconds > 0,
    enter = fadeIn(tween(150)) + scaleIn(tween(180), initialScale = 0.8f),
    exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 1.15f),
    modifier = modifier.fillMaxSize(),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(CameraBlack.copy(alpha = 0.30f))
        .testTag("countdown_overlay"),
      contentAlignment = Alignment.Center,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = remainingSeconds.toString(),
          style = MaterialTheme.typography.displayLarge,
          color = ShutterAmber,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
          modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(CameraSurfaceGlass)
            .border(1.dp, CameraHairline, CircleShape)
            .clickable(onClick = onCancel)
            .padding(horizontal = 20.dp)
            .testTag("cancel_countdown_button"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.cd_cancel_timer),
            tint = CameraWhite,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.cancel_timer),
            style = MaterialTheme.typography.labelLarge,
            color = CameraWhite,
          )
        }
      }
    }
  }
}

@Composable
fun StatusToastBanner(
  message: String?,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = message != null,
    enter = fadeIn(tween(180)) + slideInVertically { -it / 2 },
    exit = fadeOut(tween(180)) + slideOutVertically { -it / 2 },
    modifier = modifier,
  ) {
    if (message != null) {
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(20.dp))
          .background(CameraBlack.copy(alpha = 0.80f))
          .border(1.dp, CameraHairline, RoundedCornerShape(20.dp))
          .padding(horizontal = 16.dp, vertical = 9.dp)
          .testTag("status_banner"),
      ) {
        Text(
          text = message,
          style = MaterialTheme.typography.labelMedium,
          color = CameraWhite,
        )
      }
    }
  }
}

@Composable
fun MicPermissionBanner(
  onClick: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(24.dp))
      .background(CameraBlack.copy(alpha = 0.80f))
      .border(1.dp, ShutterAmber.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
      .clickable(onClick = onClick)
      .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
      .testTag("mic_permission_banner"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = Icons.Rounded.MicOff,
      contentDescription = null,
      tint = ShutterAmber,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = stringResource(R.string.mic_denied_banner),
      style = MaterialTheme.typography.labelMedium,
      color = CameraWhite,
      modifier = Modifier.weight(1f, fill = false),
    )
    Spacer(modifier = Modifier.width(4.dp))
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(CircleShape)
        .clickable(onClick = onDismiss),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.Close,
        contentDescription = stringResource(R.string.dialog_dismiss),
        tint = CameraMuted,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraSettingsSheet(
  state: CameraUiState,
  onMirrorSelfiesChange: () -> Unit,
  onGridChange: () -> Unit,
  onHistogramChange: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = CameraObsidian,
    contentColor = CameraWhite,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.settings_title),
          style = MaterialTheme.typography.headlineMedium,
          color = CameraWhite,
        )
        TextButton(
          onClick = onDismiss,
          colors = ButtonDefaults.textButtonColors(contentColor = ShutterAmber),
          modifier = Modifier.testTag("settings_done_button"),
        ) {
          Text(text = stringResource(R.string.dialog_dismiss))
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Toggle rows
      SettingsToggleRow(
        icon = Icons.Rounded.Flip,
        title = stringResource(R.string.setting_mirror_selfie),
        subtitle = stringResource(R.string.setting_mirror_selfie_desc),
        checked = state.mirrorSelfies,
        testTag = "setting_mirror_selfies_switch",
        onToggle = onMirrorSelfiesChange,
      )

      HorizontalDivider(color = CameraHairline, modifier = Modifier.padding(vertical = 4.dp))

      SettingsToggleRow(
        icon = Icons.Rounded.GridOn,
        title = stringResource(R.string.setting_grid),
        subtitle = stringResource(R.string.setting_grid_desc),
        checked = state.showGrid,
        testTag = "setting_grid_switch",
        onToggle = onGridChange,
      )

      HorizontalDivider(color = CameraHairline, modifier = Modifier.padding(vertical = 4.dp))

      SettingsToggleRow(
        icon = Icons.Rounded.ShowChart,
        title = stringResource(R.string.setting_histogram),
        subtitle = stringResource(R.string.setting_histogram_desc),
        checked = state.showHistogram,
        testTag = "setting_histogram_switch",
        onToggle = onHistogramChange,
      )

      Spacer(modifier = Modifier.height(16.dp))

      // Info card
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(18.dp))
          .background(CameraSurface)
          .border(1.dp, CameraHairline, RoundedCornerShape(18.dp))
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        val photoResLabel = if (state.capabilities.maxPhotoResolutionLabel.isNotEmpty()) {
          stringResource(R.string.resolution_highest, state.capabilities.maxPhotoResolutionLabel)
        } else {
          stringResource(R.string.resolution_auto)
        }
        val lensName = if (state.lens == CameraLens.BACK) {
          stringResource(R.string.setting_camera_info_back)
        } else {
          stringResource(R.string.setting_camera_info_front)
        }

        SettingsInfoRow(
          icon = Icons.Rounded.PhotoCamera,
          title = "${stringResource(R.string.setting_photo_resolution)} ($lensName)",
          value = photoResLabel,
        )
        SettingsInfoRow(
          icon = Icons.Rounded.HighQuality,
          title = stringResource(R.string.setting_video_quality),
          value = "${state.capabilities.supportedVideoQualityLabel} (SDR)",
        )
        SettingsInfoRow(
          icon = Icons.Rounded.VolumeUp,
          title = stringResource(R.string.setting_volume_shutter),
          value = stringResource(R.string.setting_volume_shutter_value),
        )
        SettingsInfoRow(
          icon = Icons.Rounded.FolderOpen,
          title = stringResource(R.string.setting_save_location),
          value = stringResource(R.string.setting_save_location_value),
        )
      }
    }
  }
}

@Composable
private fun SettingsToggleRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String,
  onToggle: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onToggle)
      .padding(vertical = 12.dp, horizontal = 4.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(CircleShape)
        .background(CameraSurface),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (checked) ShutterAmber else CameraMuted,
        modifier = Modifier.size(20.dp),
      )
    }
    Spacer(modifier = Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(text = title, style = MaterialTheme.typography.titleSmall, color = CameraWhite)
      Spacer(modifier = Modifier.height(2.dp))
      Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = CameraDim)
    }
    Spacer(modifier = Modifier.width(12.dp))
    Switch(
      checked = checked,
      onCheckedChange = { onToggle() },
      colors = SwitchDefaults.colors(
        checkedThumbColor = CameraBlack,
        checkedTrackColor = ShutterAmber,
        uncheckedThumbColor = CameraMuted,
        uncheckedTrackColor = CameraSurface,
        uncheckedBorderColor = CameraHairline,
      ),
    )
  }
}

@Composable
private fun SettingsInfoRow(
  icon: ImageVector,
  title: String,
  value: String,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = ShutterAmber,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(text = title, style = MaterialTheme.typography.labelMedium, color = CameraMuted)
      Text(text = value, style = MaterialTheme.typography.bodySmall, color = CameraWhite)
    }
  }
}
