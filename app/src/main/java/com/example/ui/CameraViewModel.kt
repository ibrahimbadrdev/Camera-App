package com.example.ui

import android.app.Application
import android.view.Surface
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.camera.CameraController
import com.example.camera.CameraPreferences
import com.example.camera.MediaStorageHelper
import com.example.model.AppScreen
import com.example.model.CameraCapabilities
import com.example.model.CameraFilter
import com.example.model.CameraLens
import com.example.model.CameraMode
import com.example.model.CameraUiState
import com.example.model.CapturedMedia
import com.example.model.FocusPointUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CameraViewModel(application: Application) : AndroidViewModel(application) {

  private val prefs = CameraPreferences(application)
  val controller = CameraController(application)

  private val _uiState = MutableStateFlow(
    CameraUiState(
      lens = prefs.lastLens,
      flashMode = prefs.flashMode,
      screenFlashEnabled = prefs.screenFlashEnabled,
      selfTimer = prefs.selfTimer,
      showGrid = prefs.showGrid,
      showHistogram = prefs.showHistogram,
      mirrorSelfies = prefs.mirrorSelfies,
      selectedFilter = prefs.selectedFilter,
    )
  )
  val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

  private var countdownJob: Job? = null
  private var statusMessageJob: Job? = null
  private var focusClearJob: Job? = null
  private var currentSurfaceRotation: Int = Surface.ROTATION_0
  private var lastBoundLifecycleOwner: LifecycleOwner? = null
  private var lastBoundPreviewView: PreviewView? = null

  init {
    refreshRecentMedia()
  }

  fun setMicPermission(granted: Boolean) {
    _uiState.update { it.copy(hasMicPermission = granted) }
  }

  fun dismissMicBanner() {
    _uiState.update { it.copy(micBannerDismissed = true) }
  }

  fun setShowMicDialog(show: Boolean) {
    _uiState.update { it.copy(showMicPermissionDialog = show) }
  }

  fun bindCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
    lastBoundLifecycleOwner = lifecycleOwner
    lastBoundPreviewView = previewView
    val state = _uiState.value
    controller.bindCamera(
      lifecycleOwner = lifecycleOwner,
      previewView = previewView,
      mode = state.mode,
      lens = state.lens,
      flashMode = state.flashMode,
      mirrorSelfies = state.mirrorSelfies,
      initialRotation = currentSurfaceRotation,
      onBound = { caps -> onCameraBound(caps) },
      onZoomChanged = { zoom -> _uiState.update { it.copy(zoomRatio = zoom) } },
      onError = { msg -> _uiState.update { it.copy(cameraError = msg, cameraReady = false) } },
    )
  }

  private fun rebindCurrentCamera() {
    val owner = lastBoundLifecycleOwner ?: return
    val view = lastBoundPreviewView ?: return
    bindCamera(owner, view)
  }

  fun retryCamera() {
    _uiState.update { it.copy(cameraError = null) }
    rebindCurrentCamera()
  }

  private fun onCameraBound(caps: CameraCapabilities) {
    _uiState.update { current ->
      val safeExposure = current.exposureIndex.coerceIn(
        caps.exposureRange.lower,
        caps.exposureRange.upper,
      )
      current.copy(
        capabilities = caps,
        cameraReady = true,
        cameraError = null,
        exposureIndex = if (caps.supportsExposureCompensation) safeExposure else 0,
        torchEnabled = if (caps.hasFlashUnit && current.mode == CameraMode.VIDEO) {
          current.torchEnabled
        } else {
          false
        },
        showExposureSlider = if (caps.supportsExposureCompensation) {
          current.showExposureSlider
        } else {
          false
        },
      )
    }
    if (caps.supportsExposureCompensation) {
      controller.setExposureIndex(_uiState.value.exposureIndex)
    }
    if (_uiState.value.mode == CameraMode.VIDEO && _uiState.value.torchEnabled && caps.hasFlashUnit) {
      controller.setTorchEnabled(true)
    }
  }

  fun onDeviceOrientationChanged(degrees: Int) {
    val snapped = when (degrees) {
      in 45..134 -> 270
      in 135..224 -> 180
      in 225..314 -> 90
      else -> 0
    }
    currentSurfaceRotation = CameraController.degreesToSurfaceRotation(degrees)
    controller.updateTargetRotation(currentSurfaceRotation)
    if (snapped != _uiState.value.deviceRotationDegrees) {
      _uiState.update { it.copy(deviceRotationDegrees = snapped) }
    }
  }

  fun setMode(mode: CameraMode) {
    val current = _uiState.value
    if (current.mode == mode || current.isRecording || current.countdownRemaining > 0) return
    controller.setTorchEnabled(false)
    _uiState.update {
      it.copy(
        mode = mode,
        torchEnabled = false,
        showFiltersPanel = if (mode == CameraMode.VIDEO) false else it.showFiltersPanel,
        exposureIndex = 0,
        zoomRatio = 1f,
      )
    }
    rebindCurrentCamera()
  }

  fun switchCamera() {
    val current = _uiState.value
    if (!current.canSwitchCamera || current.isRecording || current.countdownRemaining > 0) return
    controller.setTorchEnabled(false)
    val nextLens = current.lens.toggled()
    prefs.lastLens = nextLens
    _uiState.update {
      it.copy(
        lens = nextLens,
        torchEnabled = false,
        exposureIndex = 0,
        zoomRatio = 1f,
        focusPoint = null,
      )
    }
    rebindCurrentCamera()
  }

  fun cycleFlashControl() {
    val current = _uiState.value
    when {
      current.lens == CameraLens.BACK && current.capabilities.hasFlashUnit -> {
        if (current.mode == CameraMode.PHOTO) {
          val nextFlash = current.flashMode.next()
          prefs.flashMode = nextFlash
          controller.setFlashMode(nextFlash)
          _uiState.update { it.copy(flashMode = nextFlash) }
        } else {
          val nextTorch = !current.torchEnabled
          controller.setTorchEnabled(nextTorch)
          _uiState.update { it.copy(torchEnabled = nextTorch) }
        }
      }
      current.lens == CameraLens.FRONT && current.mode == CameraMode.PHOTO -> {
        val nextScreenFlash = !current.screenFlashEnabled
        prefs.screenFlashEnabled = nextScreenFlash
        _uiState.update { it.copy(screenFlashEnabled = nextScreenFlash) }
      }
    }
  }

  fun cycleSelfTimer() {
    val next = _uiState.value.selfTimer.next()
    prefs.selfTimer = next
    _uiState.update { it.copy(selfTimer = next) }
  }

  fun toggleGrid() {
    val next = !_uiState.value.showGrid
    prefs.showGrid = next
    _uiState.update { it.copy(showGrid = next) }
  }

  fun toggleMirrorSelfies() {
    val next = !_uiState.value.mirrorSelfies
    prefs.mirrorSelfies = next
    _uiState.update { it.copy(mirrorSelfies = next) }
    if (_uiState.value.mode == CameraMode.VIDEO && _uiState.value.lens == CameraLens.FRONT) {
      rebindCurrentCamera()
    }
  }

  fun selectFilter(filter: CameraFilter) {
    prefs.selectedFilter = filter
    _uiState.update { it.copy(selectedFilter = filter) }
  }

  fun toggleFiltersPanel() {
    _uiState.update {
      it.copy(
        showFiltersPanel = !it.showFiltersPanel,
        showExposureSlider = false,
      )
    }
  }

  fun toggleExposureSlider() {
    if (!_uiState.value.capabilities.supportsExposureCompensation) return
    _uiState.update {
      it.copy(
        showExposureSlider = !it.showExposureSlider,
        showFiltersPanel = false,
      )
    }
  }

  fun setExposureIndex(index: Int) {
    val range = _uiState.value.capabilities.exposureRange
    val clamped = index.coerceIn(range.lower, range.upper)
    controller.setExposureIndex(clamped)
    _uiState.update { it.copy(exposureIndex = clamped) }
  }

  fun resetExposure() {
    setExposureIndex(0)
  }

  fun setZoomRatio(ratio: Float) {
    controller.setZoomRatio(ratio)
  }

  fun setShowSettingsSheet(show: Boolean) {
    _uiState.update { it.copy(showSettingsSheet = show) }
  }

  fun onTapToFocus(previewView: PreviewView, x: Float, y: Float) {
    val supportsAf = _uiState.value.capabilities.supportsAutoFocus
    controller.focusAt(previewView, x, y, supportsAf)
    val id = System.nanoTime()
    _uiState.update {
      it.copy(
        focusPoint = FocusPointUi(x = x, y = y, isAutoFocus = supportsAf, id = id),
        showFiltersPanel = false,
      )
    }
    focusClearJob?.cancel()
    focusClearJob = viewModelScope.launch {
      delay(1500)
      _uiState.update { state ->
        if (state.focusPoint?.id == id) state.copy(focusPoint = null) else state
      }
    }
  }

  fun onShutterPressed() {
    val state = _uiState.value
    if (state.activeScreen != AppScreen.CAMERA || !state.cameraReady) return

    if (state.countdownRemaining > 0) {
      cancelCountdown()
      return
    }

    if (state.mode == CameraMode.VIDEO && state.isRecording) {
      stopVideoRecording()
      return
    }

    if (state.isCapturing) return

    val timerSec = state.selfTimer.seconds
    if (timerSec > 0) {
      startCountdown(timerSec) {
        if (_uiState.value.mode == CameraMode.PHOTO) {
          capturePhotoInternal()
        } else {
          startVideoRecording()
        }
      }
    } else {
      if (state.mode == CameraMode.PHOTO) {
        capturePhotoInternal()
      } else {
        startVideoRecording()
      }
    }
  }

  fun onVolumeShutterPressed(): Boolean {
    val state = _uiState.value
    if (state.activeScreen != AppScreen.CAMERA || !state.cameraReady) return false
    if (state.showSettingsSheet || state.showQuickPreview) return false
    onShutterPressed()
    return true
  }

  private fun startCountdown(seconds: Int, onFinished: () -> Unit) {
    countdownJob?.cancel()
    countdownJob = viewModelScope.launch {
      for (sec in seconds downTo 1) {
        _uiState.update { it.copy(countdownRemaining = sec) }
        delay(1000)
      }
      _uiState.update { it.copy(countdownRemaining = 0) }
      onFinished()
    }
  }

  fun cancelCountdown() {
    countdownJob?.cancel()
    countdownJob = null
    _uiState.update { it.copy(countdownRemaining = 0) }
  }

  private fun capturePhotoInternal() {
    val state = _uiState.value
    val useScreenFlash = state.lens == CameraLens.FRONT && state.screenFlashEnabled

    viewModelScope.launch {
      _uiState.update { it.copy(isCapturing = true) }

      if (useScreenFlash) {
        _uiState.update { it.copy(isScreenFlashing = true) }
        // Brief settle time so the screen illuminates the face before exposure
        delay(260)
      }

      controller.takePhoto(
        lens = state.lens,
        flashMode = state.flashMode,
        mirrorSelfies = state.mirrorSelfies,
        filter = state.selectedFilter,
        onCaptureStarted = {
          _uiState.update {
            it.copy(
              isSaving = true,
              shutterFlashPulseId = System.nanoTime(),
            )
          }
        },
        onSaved = { uri ->
          viewModelScope.launch {
            _uiState.update {
              it.copy(
                isCapturing = false,
                isSaving = false,
                isScreenFlashing = false,
              )
            }
            if (uri != null) {
              showStatus(getApplication<Application>().getString(R.string.saved_to_folder))
              refreshRecentMedia()
            } else {
              showStatus(getApplication<Application>().getString(R.string.photo_capture_error))
            }
          }
        },
        onError = {
          viewModelScope.launch {
            _uiState.update {
              it.copy(
                isCapturing = false,
                isSaving = false,
                isScreenFlashing = false,
              )
            }
            showStatus(getApplication<Application>().getString(R.string.photo_capture_error))
          }
        },
      )
    }
  }

  private fun startVideoRecording() {
    val state = _uiState.value
    if (state.isRecording) return

    controller.startRecording(withAudio = state.hasMicPermission) { event ->
      when (event) {
        is VideoRecordEvent.Start -> {
          _uiState.update {
            it.copy(
              isRecording = true,
              isRecordingPaused = false,
              recordingDurationSeconds = 0L,
            )
          }
        }
        is VideoRecordEvent.Pause -> {
          _uiState.update { it.copy(isRecordingPaused = true) }
        }
        is VideoRecordEvent.Resume -> {
          _uiState.update { it.copy(isRecordingPaused = false) }
        }
        is VideoRecordEvent.Status -> {
          val seconds = event.recordingStats.recordedDurationNanos / 1_000_000_000L
          _uiState.update { it.copy(recordingDurationSeconds = seconds) }
        }
        is VideoRecordEvent.Finalize -> {
          _uiState.update {
            it.copy(
              isRecording = false,
              isRecordingPaused = false,
              recordingDurationSeconds = 0L,
            )
          }
          if (!event.hasError()) {
            showStatus(getApplication<Application>().getString(R.string.video_saved))
            refreshRecentMedia()
          } else {
            showStatus(getApplication<Application>().getString(R.string.video_recording_error))
          }
        }
      }
    }
  }

  fun togglePauseRecording() {
    val state = _uiState.value
    if (!state.isRecording) return
    if (state.isRecordingPaused) {
      controller.resumeRecording()
    } else {
      controller.togglePauseRecording()
    }
  }

  private fun stopVideoRecording() {
    controller.stopRecording()
  }

  fun refreshRecentMedia() {
    viewModelScope.launch {
      val (items, thumb) = withContext(Dispatchers.IO) {
        val list = MediaStorageHelper.queryRecentMedia(getApplication())
        val firstThumb = list.firstOrNull()?.let {
          MediaStorageHelper.loadThumbnail(getApplication(), it, sizePx = 200)
        }
        list to firstThumb
      }
      _uiState.update { state ->
        val safeIdx = if (items.isEmpty()) 0 else state.selectedMediaIndex.coerceIn(0, items.lastIndex)
        state.copy(
          recentMedia = items,
          lastThumbnail = thumb,
          selectedMediaIndex = safeIdx,
          showQuickPreview = if (items.isEmpty()) false else state.showQuickPreview,
        )
      }
    }
  }

  fun toggleHistogram() {
    val next = !_uiState.value.showHistogram
    prefs.showHistogram = next
    _uiState.update { it.copy(showHistogram = next) }
  }

  fun onGalleryThumbnailClicked() {
    val state = _uiState.value
    if (state.isRecording) return
    if (state.recentMedia.isEmpty()) {
      openMediaViewer()
    } else {
      refreshRecentMedia()
      _uiState.update {
        it.copy(
          showQuickPreview = true,
          showFiltersPanel = false,
          showExposureSlider = false,
        )
      }
    }
  }

  fun closeQuickPreview() {
    _uiState.update { it.copy(showQuickPreview = false) }
  }

  fun openMediaViewer() {
    if (_uiState.value.isRecording) return
    refreshRecentMedia()
    _uiState.update {
      it.copy(
        activeScreen = AppScreen.MEDIA_VIEWER,
        selectedMediaIndex = 0,
        showQuickPreview = false,
        showFiltersPanel = false,
        showExposureSlider = false,
      )
    }
  }

  fun closeMediaViewer() {
    _uiState.update { it.copy(activeScreen = AppScreen.CAMERA) }
    refreshRecentMedia()
  }

  fun selectMediaAt(index: Int) {
    val list = _uiState.value.recentMedia
    if (list.isEmpty()) return
    _uiState.update { it.copy(selectedMediaIndex = index.coerceIn(0, list.lastIndex)) }
  }

  fun deleteMedia(media: CapturedMedia) {
    viewModelScope.launch {
      val deleted = withContext(Dispatchers.IO) {
        MediaStorageHelper.deleteMedia(getApplication(), media)
      }
      if (deleted) {
        showStatus(getApplication<Application>().getString(R.string.item_deleted))
        refreshRecentMedia()
      } else {
        showStatus(getApplication<Application>().getString(R.string.delete_failed))
      }
    }
  }

  fun showStatus(message: String) {
    statusMessageJob?.cancel()
    _uiState.update { it.copy(statusMessage = message) }
    statusMessageJob = viewModelScope.launch {
      delay(2000)
      _uiState.update { it.copy(statusMessage = null) }
    }
  }

  override fun onCleared() {
    super.onCleared()
    controller.shutdown()
  }
}
