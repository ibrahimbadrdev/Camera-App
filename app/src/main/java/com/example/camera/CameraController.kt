package com.example.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.net.Uri
import android.provider.MediaStore
import android.view.Surface
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.MirrorMode
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.model.CameraCapabilities
import com.example.model.CameraFilter
import com.example.model.CameraLens
import com.example.model.CameraMode
import com.example.model.FlashMode
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class CameraController(private val context: Context) {

  private var cameraProvider: ProcessCameraProvider? = null
  private var camera: Camera? = null
  private var preview: Preview? = null
  private var imageCapture: ImageCapture? = null
  private var videoCapture: VideoCapture<Recorder>? = null
  private var activeRecording: Recording? = null
  private var currentZoomObserver: androidx.lifecycle.Observer<androidx.camera.core.ZoomState>? = null
  private var currentZoomLiveData: androidx.lifecycle.LiveData<androidx.camera.core.ZoomState>? = null

  private val ioExecutor: ExecutorService = Executors.newSingleThreadExecutor()

  val isRecording: Boolean get() = activeRecording != null

  fun bindCamera(
    lifecycleOwner: LifecycleOwner,
    previewView: PreviewView,
    mode: CameraMode,
    lens: CameraLens,
    flashMode: FlashMode,
    mirrorSelfies: Boolean,
    initialRotation: Int,
    onBound: (CameraCapabilities) -> Unit,
    onZoomChanged: (Float) -> Unit,
    onError: (String) -> Unit,
  ) {
    val providerFuture = ProcessCameraProvider.getInstance(context)
    providerFuture.addListener({
      try {
        val provider = providerFuture.get()
        cameraProvider = provider

        val hasBack = runCatching { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }
          .getOrDefault(false)
        val hasFront = runCatching { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }
          .getOrDefault(false)

        if (!hasBack && !hasFront) {
          onError("No camera found on this device")
          return@addListener
        }

        val effectiveLens = when {
          lens == CameraLens.BACK && hasBack -> CameraLens.BACK
          lens == CameraLens.FRONT && hasFront -> CameraLens.FRONT
          hasBack -> CameraLens.BACK
          else -> CameraLens.FRONT
        }

        val selector = if (effectiveLens == CameraLens.BACK) {
          CameraSelector.DEFAULT_BACK_CAMERA
        } else {
          CameraSelector.DEFAULT_FRONT_CAMERA
        }

        val previewUseCase = Preview.Builder()
          .setTargetRotation(initialRotation)
          .build()
          .also { it.surfaceProvider = previewView.surfaceProvider }

        preview = previewUseCase

        detachZoomObserver()
        provider.unbindAll()

        val boundCamera: Camera
        var resolvedVideoLabel = "1080p"

        if (mode == CameraMode.PHOTO) {
          val resolutionSelector = ResolutionSelector.Builder()
            .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
            .build()

          val capture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setResolutionSelector(resolutionSelector)
            .setTargetRotation(initialRotation)
            .setFlashMode(mapFlashMode(flashMode))
            .build()

          imageCapture = capture
          videoCapture = null
          boundCamera = provider.bindToLifecycle(lifecycleOwner, selector, previewUseCase, capture)
        } else {
          val cameraInfoForVideo = runCatching { provider.getCameraInfo(selector) }.getOrNull()
          val supportedQualities = cameraInfoForVideo?.let {
            runCatching {
              Recorder.getVideoCapabilities(it).getSupportedQualities(DynamicRange.SDR)
            }.getOrNull()
          }.orEmpty()

          val preferredOrder = listOf(Quality.FHD, Quality.HD, Quality.SD)
          val qualitySelector = if (supportedQualities.isNotEmpty()) {
            val chosen = preferredOrder.filter { it in supportedQualities }
            val fallbackList = if (chosen.isNotEmpty()) chosen else supportedQualities
            resolvedVideoLabel = qualityToLabel(fallbackList.first())
            QualitySelector.fromOrderedList(
              fallbackList,
              FallbackStrategy.lowerQualityOrHigherThan(fallbackList.last()),
            )
          } else {
            QualitySelector.from(Quality.HD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD))
          }

          val recorder = Recorder.Builder()
            .setQualitySelector(qualitySelector)
            .build()

          val mirrorMode = if (mirrorSelfies) {
            MirrorMode.MIRROR_MODE_ON_FRONT_ONLY
          } else {
            MirrorMode.MIRROR_MODE_OFF
          }

          val vCapture = VideoCapture.Builder(recorder)
            .setMirrorMode(mirrorMode)
            .setTargetRotation(initialRotation)
            .build()

          videoCapture = vCapture
          imageCapture = null
          boundCamera = provider.bindToLifecycle(lifecycleOwner, selector, previewUseCase, vCapture)
        }

        camera = boundCamera

        val caps = inspectCapabilities(
          cameraInfo = boundCamera.cameraInfo,
          hasBack = hasBack,
          hasFront = hasFront,
          videoLabel = resolvedVideoLabel,
        )

        // Observe zoom changes smoothly
        val zoomLiveData = boundCamera.cameraInfo.zoomState
        val observer = androidx.lifecycle.Observer<androidx.camera.core.ZoomState> { state ->
          if (state != null) {
            onZoomChanged(state.zoomRatio)
          }
        }
        currentZoomLiveData = zoomLiveData
        currentZoomObserver = observer
        zoomLiveData.observe(lifecycleOwner, observer)

        onBound(caps)
      } catch (t: Throwable) {
        onError(t.localizedMessage ?: "Failed to start camera")
      }
    }, ContextCompat.getMainExecutor(context))
  }

  @SuppressLint("RestrictedApi")
  @androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
  private fun inspectCapabilities(
    cameraInfo: CameraInfo,
    hasBack: Boolean,
    hasFront: Boolean,
    videoLabel: String,
  ): CameraCapabilities {
    val hasFlash = runCatching { cameraInfo.hasFlashUnit() }.getOrDefault(false)
    val exposureState = cameraInfo.exposureState
    val zoomState = cameraInfo.zoomState.value
    val minZoom = zoomState?.minZoomRatio ?: 1f
    val maxZoom = zoomState?.maxZoomRatio ?: 1f

    var supportsAf = false
    var maxPhotoLabel = ""

    runCatching {
      val c2Info = Camera2CameraInfo.from(cameraInfo)
      val afModes = c2Info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
      supportsAf = afModes?.any {
        it == CameraCharacteristics.CONTROL_AF_MODE_AUTO ||
          it == CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_PICTURE ||
          it == CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_VIDEO
      } ?: false

      val streamMap = c2Info.getCameraCharacteristic(
        CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP
      )
      val jpegSizes = streamMap?.getOutputSizes(ImageFormat.JPEG)
      val biggest = jpegSizes?.maxByOrNull { it.width.toLong() * it.height.toLong() }
      if (biggest != null) {
        val mp = (biggest.width.toLong() * biggest.height.toLong()) / 1_000_000.0
        val mpText = if (mp >= 10.0) {
          "${mp.roundToInt()} MP"
        } else {
          "%.1f MP".format(mp)
        }
        maxPhotoLabel = "${biggest.width}×${biggest.height} ($mpText)"
      }
    }

    return CameraCapabilities(
      hasBackCamera = hasBack,
      hasFrontCamera = hasFront,
      hasFlashUnit = hasFlash,
      supportsAutoFocus = supportsAf,
      supportsExposureCompensation = exposureState.isExposureCompensationSupported,
      exposureRange = exposureState.exposureCompensationRange,
      exposureStep = exposureState.exposureCompensationStep.toFloat(),
      minZoomRatio = minZoom,
      maxZoomRatio = maxZoom,
      supports2xZoom = maxZoom >= 2.0f,
      supportedVideoQualityLabel = videoLabel,
      maxPhotoResolutionLabel = maxPhotoLabel,
    )
  }

  fun updateTargetRotation(surfaceRotation: Int) {
    preview?.targetRotation = surfaceRotation
    imageCapture?.targetRotation = surfaceRotation
    videoCapture?.targetRotation = surfaceRotation
  }

  fun setFlashMode(flashMode: FlashMode) {
    imageCapture?.flashMode = mapFlashMode(flashMode)
  }

  fun setTorchEnabled(enabled: Boolean) {
    val cam = camera ?: return
    if (cam.cameraInfo.hasFlashUnit()) {
      runCatching { cam.cameraControl.enableTorch(enabled) }
    }
  }

  fun setExposureIndex(index: Int) {
    val cam = camera ?: return
    val state = cam.cameraInfo.exposureState
    if (!state.isExposureCompensationSupported) return
    val clamped = index.coerceIn(state.exposureCompensationRange.lower, state.exposureCompensationRange.upper)
    runCatching { cam.cameraControl.setExposureCompensationIndex(clamped) }
  }

  fun setZoomRatio(ratio: Float) {
    val cam = camera ?: return
    val state = cam.cameraInfo.zoomState.value ?: return
    val clamped = ratio.coerceIn(state.minZoomRatio, state.maxZoomRatio)
    runCatching { cam.cameraControl.setZoomRatio(clamped) }
  }

  fun focusAt(previewView: PreviewView, x: Float, y: Float, supportsAf: Boolean) {
    val cam = camera ?: return
    val point = previewView.meteringPointFactory.createPoint(x, y)
    val flags = if (supportsAf) {
      FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
    } else {
      FocusMeteringAction.FLAG_AE
    }
    val action = FocusMeteringAction.Builder(point, flags)
      .setAutoCancelDuration(3, TimeUnit.SECONDS)
      .build()
    runCatching { cam.cameraControl.startFocusAndMetering(action) }
  }

  fun takePhoto(
    lens: CameraLens,
    flashMode: FlashMode,
    mirrorSelfies: Boolean,
    filter: CameraFilter,
    onCaptureStarted: () -> Unit,
    onSaved: (Uri?) -> Unit,
    onError: (String) -> Unit,
  ) {
    val capture = imageCapture ?: run {
      onError("Camera not ready")
      return
    }

    val effectiveFlash = if (lens == CameraLens.BACK) flashMode else FlashMode.OFF
    capture.flashMode = mapFlashMode(effectiveFlash)
    onCaptureStarted()

    val shouldMirror = lens == CameraLens.FRONT && mirrorSelfies

    if (filter == CameraFilter.NORMAL) {
      // Fast zero-decode path straight into DCIM/MyCamera
      val metadata = ImageCapture.Metadata().apply {
        isReversedHorizontal = shouldMirror
      }
      val outputOptions = ImageCapture.OutputFileOptions.Builder(
        context.contentResolver,
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        MediaStorageHelper.createPhotoContentValues(),
      )
        .setMetadata(metadata)
        .build()

      capture.takePicture(
        outputOptions,
        ioExecutor,
        object : ImageCapture.OnImageSavedCallback {
          override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
            onSaved(outputFileResults.savedUri)
          }

          override fun onError(exception: ImageCaptureException) {
            onError(exception.localizedMessage ?: "Failed to save photo")
          }
        },
      )
    } else {
      // Filtered path: write temp JPEG to cacheDir, apply exact ColorMatrix off the UI thread,
      // save upright to DCIM/MyCamera, and delete the temp file immediately.
      val tempFile = File(context.cacheDir, "tmp_capture_${System.currentTimeMillis()}.jpg")
      val metadata = ImageCapture.Metadata().apply {
        isReversedHorizontal = false
      }
      val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile)
        .setMetadata(metadata)
        .build()

      capture.takePicture(
        outputOptions,
        ioExecutor,
        object : ImageCapture.OnImageSavedCallback {
          override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
            try {
              val (exifRotation, exifMirror) = MediaStorageHelper.readExifTransform(tempFile)
              val rawBytes = tempFile.readBytes()
              val processed = CameraFilterUtil.processJpegWithFilter(
                jpegBytes = rawBytes,
                rotationDegrees = exifRotation,
                mirrorHorizontal = shouldMirror xor exifMirror,
                filter = filter,
              )
              val savedUri = MediaStorageHelper.saveJpegBytes(context, processed)
              onSaved(savedUri)
            } catch (t: Throwable) {
              onError(t.localizedMessage ?: "Failed to apply filter")
            } finally {
              runCatching { tempFile.delete() }
            }
          }

          override fun onError(exception: ImageCaptureException) {
            runCatching { tempFile.delete() }
            onError(exception.localizedMessage ?: "Failed to capture photo")
          }
        },
      )
    }
  }

  @SuppressLint("MissingPermission")
  fun startRecording(
    withAudio: Boolean,
    onEvent: (VideoRecordEvent) -> Unit,
  ) {
    val vCapture = videoCapture ?: return
    if (activeRecording != null) return

    val outputOptions = MediaStoreOutputOptions.Builder(
      context.contentResolver,
      MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
    )
      .setContentValues(MediaStorageHelper.createVideoContentValues())
      .build()

    var pending = vCapture.output.prepareRecording(context, outputOptions)
    if (withAudio) {
      pending = pending.withAudioEnabled()
    }

    activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
      if (event is VideoRecordEvent.Finalize) {
        activeRecording = null
      }
      onEvent(event)
    }
  }

  fun togglePauseRecording() {
    val rec = activeRecording ?: return
    // Caller tracks paused state via VideoRecordEvent.Pause / Resume
    rec.pause()
  }

  fun resumeRecording() {
    activeRecording?.resume()
  }

  fun stopRecording() {
    val rec = activeRecording ?: return
    runCatching { rec.stop() }
  }

  private fun detachZoomObserver() {
    val obs = currentZoomObserver
    val live = currentZoomLiveData
    if (obs != null && live != null) {
      live.removeObserver(obs)
    }
    currentZoomObserver = null
    currentZoomLiveData = null
  }

  fun unbind() {
    stopRecording()
    detachZoomObserver()
    runCatching { cameraProvider?.unbindAll() }
    camera = null
  }

  fun shutdown() {
    unbind()
    ioExecutor.shutdown()
  }

  private fun mapFlashMode(mode: FlashMode): Int = when (mode) {
    FlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
    FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
    FlashMode.ON -> ImageCapture.FLASH_MODE_ON
  }

  private fun qualityToLabel(quality: Quality): String = when (quality) {
    Quality.UHD -> "4K"
    Quality.FHD -> "1080p"
    Quality.HD -> "720p"
    Quality.SD -> "480p"
    else -> "Auto"
  }

  companion object {
    fun degreesToSurfaceRotation(degrees: Int): Int = when (degrees) {
      in 45..134 -> Surface.ROTATION_270
      in 135..224 -> Surface.ROTATION_180
      in 225..314 -> Surface.ROTATION_90
      else -> Surface.ROTATION_0
    }
  }
}
