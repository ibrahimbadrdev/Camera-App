package com.example.model

import android.net.Uri
import android.util.Range
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.FilterBwSwatch
import com.example.ui.theme.FilterCoolSwatch
import com.example.ui.theme.FilterNormalSwatch
import com.example.ui.theme.FilterVintageSwatch
import com.example.ui.theme.FilterWarmSwatch

enum class CameraMode(@StringRes val labelRes: Int) {
  PHOTO(R.string.mode_photo),
  VIDEO(R.string.mode_video),
}

enum class CameraLens {
  BACK,
  FRONT;

  fun toggled(): CameraLens = if (this == BACK) FRONT else BACK
}

enum class FlashMode(@StringRes val labelRes: Int) {
  OFF(R.string.flash_off),
  AUTO(R.string.flash_auto),
  ON(R.string.flash_on);

  fun next(): FlashMode = when (this) {
    OFF -> AUTO
    AUTO -> ON
    ON -> OFF
  }
}

enum class SelfTimer(val seconds: Int, @StringRes val labelRes: Int) {
  OFF(0, R.string.timer_off),
  THREE(3, R.string.timer_3s),
  TEN(10, R.string.timer_10s);

  fun next(): SelfTimer = when (this) {
    OFF -> THREE
    THREE -> TEN
    TEN -> OFF
  }
}

enum class CameraFilter(
  @StringRes val labelRes: Int,
  val swatchColor: Color,
  val colorMatrix: FloatArray,
) {
  NORMAL(
    labelRes = R.string.filter_normal,
    swatchColor = FilterNormalSwatch,
    colorMatrix = floatArrayOf(
      1f, 0f, 0f, 0f, 0f,
      0f, 1f, 0f, 0f, 0f,
      0f, 0f, 1f, 0f, 0f,
      0f, 0f, 0f, 1f, 0f,
    ),
  ),
  WARM(
    labelRes = R.string.filter_warm,
    swatchColor = FilterWarmSwatch,
    colorMatrix = floatArrayOf(
      1.12f, 0.04f, 0.0f, 0f, 10f,
      0.02f, 1.04f, 0.0f, 0f, 4f,
      0.0f, 0.0f, 0.84f, 0f, -6f,
      0f, 0f, 0f, 1f, 0f,
    ),
  ),
  COOL(
    labelRes = R.string.filter_cool,
    swatchColor = FilterCoolSwatch,
    colorMatrix = floatArrayOf(
      0.90f, 0.0f, 0.02f, 0f, -6f,
      0.0f, 1.02f, 0.04f, 0f, 2f,
      0.04f, 0.04f, 1.15f, 0f, 12f,
      0f, 0f, 0f, 1f, 0f,
    ),
  ),
  BW(
    labelRes = R.string.filter_bw,
    swatchColor = FilterBwSwatch,
    colorMatrix = floatArrayOf(
      0.344f, 0.675f, 0.131f, 0f, -14f,
      0.344f, 0.675f, 0.131f, 0f, -14f,
      0.344f, 0.675f, 0.131f, 0f, -14f,
      0f, 0f, 0f, 1f, 0f,
    ),
  ),
  VINTAGE(
    labelRes = R.string.filter_vintage,
    swatchColor = FilterVintageSwatch,
    colorMatrix = floatArrayOf(
      0.90f, 0.32f, 0.12f, 0f, 16f,
      0.22f, 0.84f, 0.10f, 0f, 10f,
      0.16f, 0.24f, 0.62f, 0f, 6f,
      0f, 0f, 0f, 1f, 0f,
    ),
  ),
}

data class CameraCapabilities(
  val hasBackCamera: Boolean = true,
  val hasFrontCamera: Boolean = true,
  val hasFlashUnit: Boolean = false,
  val supportsAutoFocus: Boolean = false,
  val supportsExposureCompensation: Boolean = false,
  val exposureRange: Range<Int> = Range(0, 0),
  val exposureStep: Float = 0.33f,
  val minZoomRatio: Float = 1f,
  val maxZoomRatio: Float = 1f,
  val supports2xZoom: Boolean = false,
  val supportedVideoQualityLabel: String = "1080p",
  val maxPhotoResolutionLabel: String = "",
)

data class CapturedMedia(
  val uri: Uri,
  val displayName: String,
  val mimeType: String,
  val isVideo: Boolean,
  val dateAddedMillis: Long,
  val durationMillis: Long = 0L,
)

data class FocusPointUi(
  val x: Float,
  val y: Float,
  val isAutoFocus: Boolean,
  val id: Long,
)

class HistogramData(
  val bins: FloatArray = FloatArray(64),
  val shadowClipped: Boolean = false,
  val highlightClipped: Boolean = false,
  val meanLuminance: Float = 0.5f,
)

enum class AppScreen {
  CAMERA,
  MEDIA_VIEWER,
}

data class CameraUiState(
  val mode: CameraMode = CameraMode.PHOTO,
  val lens: CameraLens = CameraLens.BACK,
  val flashMode: FlashMode = FlashMode.OFF,
  val torchEnabled: Boolean = false,
  val screenFlashEnabled: Boolean = false,
  val isScreenFlashing: Boolean = false,
  val selfTimer: SelfTimer = SelfTimer.OFF,
  val countdownRemaining: Int = 0,
  val showGrid: Boolean = false,
  val showHistogram: Boolean = true,
  val showQuickPreview: Boolean = false,
  val mirrorSelfies: Boolean = true,
  val selectedFilter: CameraFilter = CameraFilter.NORMAL,
  val showFiltersPanel: Boolean = false,
  val showExposureSlider: Boolean = false,
  val showSettingsSheet: Boolean = false,
  val exposureIndex: Int = 0,
  val zoomRatio: Float = 1f,
  val isRecording: Boolean = false,
  val isRecordingPaused: Boolean = false,
  val recordingDurationSeconds: Long = 0L,
  val isCapturing: Boolean = false,
  val isSaving: Boolean = false,
  val deviceRotationDegrees: Int = 0,
  val capabilities: CameraCapabilities = CameraCapabilities(),
  val recentMedia: List<CapturedMedia> = emptyList(),
  val lastThumbnail: android.graphics.Bitmap? = null,
  val activeScreen: AppScreen = AppScreen.CAMERA,
  val selectedMediaIndex: Int = 0,
  val cameraError: String? = null,
  val statusMessage: String? = null,
  val shutterFlashPulseId: Long = 0L,
  val focusPoint: FocusPointUi? = null,
  val cameraReady: Boolean = false,
  val hasMicPermission: Boolean = false,
  val micBannerDismissed: Boolean = false,
  val showMicPermissionDialog: Boolean = false,
) {
  val latestMedia: CapturedMedia? get() = recentMedia.firstOrNull()
  val canSwitchCamera: Boolean get() = capabilities.hasBackCamera && capabilities.hasFrontCamera
  val showFlashControl: Boolean
    get() = when {
      lens == CameraLens.BACK -> capabilities.hasFlashUnit
      lens == CameraLens.FRONT && mode == CameraMode.PHOTO -> true
      else -> false
    }
  val showFilterButton: Boolean get() = mode == CameraMode.PHOTO
  val evFormatted: String
    get() {
      val ev = exposureIndex * capabilities.exposureStep
      val rounded = kotlin.math.round(ev * 10f) / 10f
      return if (rounded > 0f) "+%.1f".format(rounded) else "%.1f".format(rounded)
    }
}
