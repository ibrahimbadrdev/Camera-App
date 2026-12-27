package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CameraDarkColorScheme = darkColorScheme(
  primary = ShutterAmber,
  onPrimary = CameraBlack,
  primaryContainer = ShutterAmberDim,
  onPrimaryContainer = ShutterAmber,
  secondary = CameraWhite,
  onSecondary = CameraBlack,
  secondaryContainer = CameraSurfaceVariant,
  onSecondaryContainer = CameraWhite,
  tertiary = RecordRed,
  onTertiary = CameraWhite,
  tertiaryContainer = RecordRedDim,
  onTertiaryContainer = RecordRed,
  background = CameraBlack,
  onBackground = CameraWhite,
  surface = CameraObsidian,
  onSurface = CameraWhite,
  surfaceVariant = CameraSurfaceVariant,
  onSurfaceVariant = CameraMuted,
  outline = CameraHairline,
  outlineVariant = CameraHairline,
  error = RecordRed,
  onError = CameraWhite,
)

@Composable
fun MyApplicationTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = CameraDarkColorScheme,
    typography = CameraTypography,
    content = content,
  )
}
