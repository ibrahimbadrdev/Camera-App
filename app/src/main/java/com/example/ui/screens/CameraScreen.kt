package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.camera.CameraFilterUtil
import com.example.camera.LuminanceHistogramAnalyzer
import com.example.model.CameraLens
import com.example.model.CameraMode
import com.example.model.CameraUiState
import com.example.model.HistogramData
import com.example.ui.CameraViewModel
import com.example.ui.components.CameraBottomDock
import com.example.ui.components.CameraSettingsSheet
import com.example.ui.components.CameraTopBar
import com.example.ui.components.CountdownOverlay
import com.example.ui.components.FocusReticleOverlay
import com.example.ui.components.GridLinesOverlay
import com.example.ui.components.LuminanceHistogramOverlay
import com.example.ui.components.MicPermissionBanner
import com.example.ui.components.QuickPreviewOverlay
import com.example.ui.components.ScreenFlashOverlay
import com.example.ui.components.ShutterFlashEffect
import com.example.ui.components.StatusToastBanner
import com.example.ui.theme.CameraBlack
import com.example.ui.theme.CameraMuted
import com.example.ui.theme.CameraObsidian
import com.example.ui.theme.CameraWhite
import com.example.ui.theme.ShutterAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@SuppressLint("ClickableViewAccessibility")
@Composable
fun CameraScreen(
  state: CameraUiState,
  viewModel: CameraViewModel,
  onOpenSettingsForMic: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
  var histogramData by remember { mutableStateOf(HistogramData()) }
  val histogramAnalyzer = remember { LuminanceHistogramAnalyzer() }

  DisposableEffect(histogramAnalyzer) {
    onDispose { histogramAnalyzer.release() }
  }

  val latestZoomRatio by rememberUpdatedState(state.zoomRatio)
  val latestLens by rememberUpdatedState(state.lens)
  val latestFilter by rememberUpdatedState(state.selectedFilter)
  val latestMode by rememberUpdatedState(state.mode)
  val latestMirror by rememberUpdatedState(state.mirrorSelfies)

  val shouldSampleHistogram = state.showHistogram &&
    state.cameraReady &&
    !state.showQuickPreview &&
    !state.showSettingsSheet &&
    !state.isScreenFlashing &&
    state.cameraError == null &&
    state.countdownRemaining == 0

  // Lightweight throttled sampling (~6.6 fps on a 64x48 bitmap, zero extra camera streams)
  LaunchedEffect(previewViewRef, shouldSampleHistogram) {
    val preview = previewViewRef ?: return@LaunchedEffect
    if (!shouldSampleHistogram) return@LaunchedEffect
    while (isActive) {
      val textureView = histogramAnalyzer.findTextureView(preview)
      if (textureView != null) {
        histogramAnalyzer.sample(textureView)?.let { sample ->
          histogramData = sample
        }
      }
      delay(150L)
    }
  }

  // Temporarily maximize screen brightness during selfie screen flash
  val activity = context as? Activity
  DisposableEffect(state.isScreenFlashing) {
    val window = activity?.window
    val prevBrightness = window?.attributes?.screenBrightness ?: -1f
    if (state.isScreenFlashing && window != null) {
      val lp = window.attributes
      lp.screenBrightness = 1.0f
      window.attributes = lp
    }
    onDispose {
      if (state.isScreenFlashing && window != null) {
        val lp = window.attributes
        lp.screenBrightness = prevBrightness
        window.attributes = lp
      }
    }
  }

  // Keep live filter effect synced with mode & selected filter
  LaunchedEffect(previewViewRef, state.selectedFilter, state.mode, state.lens, state.mirrorSelfies) {
    val view = previewViewRef ?: return@LaunchedEffect
    val filterToShow = if (state.mode == CameraMode.PHOTO) {
      state.selectedFilter
    } else {
      com.example.model.CameraFilter.NORMAL
    }
    CameraFilterUtil.applyPreviewFilter(view, filterToShow)
    // Match preview mirror state to saved selfie setting
    view.scaleX = if (state.lens == CameraLens.FRONT && !state.mirrorSelfies) -1f else 1f
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(CameraBlack),
  ) {
    // Full-screen live CameraX PreviewView
    AndroidView(
      factory = { ctx ->
        PreviewView(ctx).apply {
          layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
          // COMPATIBLE (TextureView) enables GPU RenderEffect ColorMatrix filters on Android 12+
          // and hardware-layer filters on Android 7-11 cleanly across MediaTek/ColorOS builds.
          implementationMode = PreviewView.ImplementationMode.COMPATIBLE
          scaleType = PreviewView.ScaleType.FILL_CENTER

          val scaleDetector = ScaleGestureDetector(
            ctx,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
              override fun onScale(detector: ScaleGestureDetector): Boolean {
                val target = latestZoomRatio * detector.scaleFactor
                viewModel.setZoomRatio(target)
                return true
              }
            },
          )

          val tapDetector = GestureDetector(
            ctx,
            object : GestureDetector.SimpleOnGestureListener() {
              override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                // Convert tapped X coordinate back if preview is flipped horizontally
                val mappedX = if (latestLens == CameraLens.FRONT && !latestMirror) {
                  width - e.x
                } else {
                  e.x
                }
                viewModel.onTapToFocus(this@apply, mappedX, e.y)
                return true
              }
            },
          )

          setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            if (!scaleDetector.isInProgress) {
              tapDetector.onTouchEvent(event)
            }
            true
          }

          previewViewRef = this
          viewModel.bindCamera(lifecycleOwner, this)
        }
      },
      update = { view ->
        val filterToShow = if (latestMode == CameraMode.PHOTO) {
          latestFilter
        } else {
          com.example.model.CameraFilter.NORMAL
        }
        CameraFilterUtil.applyPreviewFilter(view, filterToShow)
      },
      modifier = Modifier
        .fillMaxSize()
        .testTag("camera_preview_view"),
    )

    // Rule-of-thirds grid overlay
    GridLinesOverlay(visible = state.showGrid)

    // Animated tap-to-focus / exposure reticle
    FocusReticleOverlay(focusPoint = state.focusPoint)

    // Subtle shutter capture blink
    ShutterFlashEffect(pulseId = state.shutterFlashPulseId)

    // Top control bar
    CameraTopBar(
      state = state,
      onFlashClick = viewModel::cycleFlashControl,
      onTimerClick = viewModel::cycleSelfTimer,
      onGridClick = viewModel::toggleGrid,
      onSettingsClick = { viewModel.setShowSettingsSheet(true) },
      modifier = Modifier.align(Alignment.TopCenter),
    )

    // Real-time luminance histogram overlay (top-left below top bar; tap to open exposure slider)
    LuminanceHistogramOverlay(
      visible = state.showHistogram && state.cameraReady && state.cameraError == null && state.countdownRemaining == 0,
      data = histogramData,
      onClick = viewModel::toggleExposureSlider,
      modifier = Modifier
        .align(Alignment.TopStart)
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(top = 68.dp, start = 14.dp),
    )

    // Floating save / status toast & optional mic permission banner below top bar
    Column(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(
          top = if (state.showHistogram) 144.dp else 68.dp,
          start = 20.dp,
          end = 20.dp,
        ),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      StatusToastBanner(message = state.statusMessage)

      if (state.mode == CameraMode.VIDEO && !state.hasMicPermission && !state.micBannerDismissed && !state.isRecording) {
        MicPermissionBanner(
          onClick = { viewModel.setShowMicDialog(true) },
          onDismiss = viewModel::dismissMicBanner,
        )
      }
    }

    // Bottom one-handed camera dock
    CameraBottomDock(
      state = state,
      onModeSelected = viewModel::setMode,
      onShutterClick = viewModel::onShutterPressed,
      onSwitchCameraClick = viewModel::switchCamera,
      onPauseResumeClick = viewModel::togglePauseRecording,
      onThumbnailClick = viewModel::onGalleryThumbnailClicked,
      onZoomSelected = viewModel::setZoomRatio,
      onToggleExposure = viewModel::toggleExposureSlider,
      onExposureChanged = viewModel::setExposureIndex,
      onExposureReset = viewModel::resetExposure,
      onToggleHistogram = viewModel::toggleHistogram,
      onToggleFilters = viewModel::toggleFiltersPanel,
      onFilterSelected = viewModel::selectFilter,
      modifier = Modifier.align(Alignment.BottomCenter),
    )

    // Camera unavailable recovery overlay
    if (state.cameraError != null) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(CameraBlack.copy(alpha = 0.88f))
          .padding(32.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(
            imageVector = Icons.Rounded.VideocamOff,
            contentDescription = null,
            tint = ShutterAmber,
            modifier = Modifier.size(48.dp),
          )
          Spacer(modifier = Modifier.height(14.dp))
          Text(
            text = stringResource(R.string.camera_unavailable),
            style = MaterialTheme.typography.titleMedium,
            color = CameraWhite,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = state.cameraError,
            style = MaterialTheme.typography.bodySmall,
            color = CameraMuted,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(20.dp))
          Button(
            onClick = viewModel::retryCamera,
            colors = ButtonDefaults.buttonColors(
              containerColor = ShutterAmber,
              contentColor = CameraBlack,
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("camera_retry_button"),
          ) {
            Text(text = stringResource(R.string.camera_retry))
          }
        }
      }
    }

    // Big centered countdown overlay
    CountdownOverlay(
      remainingSeconds = state.countdownRemaining,
      onCancel = viewModel::cancelCountdown,
    )

    // Selfie screen flash glow overlay (on top of everything during front-camera capture)
    ScreenFlashOverlay(visible = state.isScreenFlashing)

    // Quick preview overlay triggered by tapping the gallery thumbnail
    QuickPreviewOverlay(
      visible = state.showQuickPreview,
      media = state.latestMedia,
      fallbackThumbnail = state.lastThumbnail,
      onDismiss = viewModel::closeQuickPreview,
      onOpenFullViewer = viewModel::openMediaViewer,
      onDelete = viewModel::deleteMedia,
      onShowMessage = viewModel::showStatus,
    )

    // Settings bottom sheet
    if (state.showSettingsSheet) {
      CameraSettingsSheet(
        state = state,
        onMirrorSelfiesChange = viewModel::toggleMirrorSelfies,
        onGridChange = viewModel::toggleGrid,
        onHistogramChange = viewModel::toggleHistogram,
        onDismiss = { viewModel.setShowSettingsSheet(false) },
      )
    }

    // Optional Microphone permission explanation dialog
    if (state.showMicPermissionDialog) {
      AlertDialog(
        onDismissRequest = { viewModel.setShowMicDialog(false) },
        containerColor = CameraObsidian,
        titleContentColor = CameraWhite,
        textContentColor = CameraMuted,
        title = { Text(stringResource(R.string.mic_denied_dialog_title)) },
        text = { Text(stringResource(R.string.mic_denied_dialog_desc)) },
        confirmButton = {
          Button(
            onClick = {
              viewModel.setShowMicDialog(false)
              onOpenSettingsForMic()
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = ShutterAmber,
              contentColor = CameraBlack,
            ),
            modifier = Modifier.testTag("mic_open_settings_button"),
          ) {
            Text(stringResource(R.string.permission_open_settings))
          }
        },
        dismissButton = {
          TextButton(
            onClick = { viewModel.setShowMicDialog(false) },
            colors = ButtonDefaults.textButtonColors(contentColor = CameraMuted),
          ) {
            Text(stringResource(R.string.dialog_dismiss))
          }
        },
      )
    }
  }
}
