package com.example.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.View
import com.example.model.CameraFilter
import java.io.ByteArrayOutputStream
import kotlin.math.max

object CameraFilterUtil {

  /**
   * Applies the active [CameraFilter] directly to the live preview view.
   * Uses hardware-accelerated RenderEffect on API 31+ (including Oppo A17 Android 12)
   * and a hardware-layer ColorMatrix paint on API 24-30.
   */
  fun applyPreviewFilter(view: View, filter: CameraFilter) {
    if (filter == CameraFilter.NORMAL) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        view.setRenderEffect(null)
      }
      view.setLayerType(View.LAYER_TYPE_NONE, null)
      return
    }

    val colorFilter = ColorMatrixColorFilter(ColorMatrix(filter.colorMatrix))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      view.setLayerType(View.LAYER_TYPE_NONE, null)
      view.setRenderEffect(
        RenderEffect.createColorFilterEffect(colorFilter, RenderEffect.createOffsetEffect(0f, 0f))
      )
    } else {
      val paint = Paint().apply { this.colorFilter = colorFilter }
      view.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
    }
  }

  /**
   * Decodes JPEG bytes safely within heap budget (critical for 50 MP sensors on 4 GB RAM devices),
   * applies exact rotation, optional selfie mirroring, and the identical ColorMatrix filter
   * used on the live preview.
   */
  fun processJpegWithFilter(
    jpegBytes: ByteArray,
    rotationDegrees: Int,
    mirrorHorizontal: Boolean,
    filter: CameraFilter,
  ): ByteArray {
    // First inspect dimensions without allocating pixels
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, bounds)

    val sampleSize = computeSafeSampleSize(
      width = max(1, bounds.outWidth),
      height = max(1, bounds.outHeight),
    )

    val decodeOptions = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = Bitmap.Config.ARGB_8888
      inMutable = false
    }

    var sourceBitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, decodeOptions)
      ?: return jpegBytes

    var outputBitmap: Bitmap? = null
    return try {
      val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
      val swapDimensions = normalizedRotation == 90 || normalizedRotation == 270
      val outWidth = if (swapDimensions) sourceBitmap.height else sourceBitmap.width
      val outHeight = if (swapDimensions) sourceBitmap.width else sourceBitmap.height

      outputBitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(outputBitmap)

      val matrix = Matrix().apply {
        postTranslate(-sourceBitmap.width / 2f, -sourceBitmap.height / 2f)
        if (mirrorHorizontal) {
          postScale(-1f, 1f)
        }
        if (normalizedRotation != 0) {
          postRotate(normalizedRotation.toFloat())
        }
        postTranslate(outWidth / 2f, outHeight / 2f)
      }

      val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        if (filter != CameraFilter.NORMAL) {
          colorFilter = ColorMatrixColorFilter(ColorMatrix(filter.colorMatrix))
        }
      }

      canvas.drawBitmap(sourceBitmap, matrix, paint)
      sourceBitmap.recycle()
      sourceBitmap = outputBitmap

      val out = ByteArrayOutputStream()
      outputBitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
      out.toByteArray()
    } catch (_: OutOfMemoryError) {
      // Fall back to original untouched JPEG rather than crashing on low-RAM phones
      jpegBytes
    } finally {
      if (outputBitmap != null && !outputBitmap.isRecycled) {
        outputBitmap.recycle()
      }
      if (!sourceBitmap.isRecycled) {
        sourceBitmap.recycle()
      }
    }
  }

  private fun computeSafeSampleSize(width: Int, height: Int): Int {
    val runtime = Runtime.getRuntime()
    val maxHeap = runtime.maxMemory()
    val usedHeap = runtime.totalMemory() - runtime.freeMemory()
    val availableBytes = (maxHeap - usedHeap).coerceAtLeast(32L * 1024L * 1024L)

    // Need roughly 2x ARGB_8888 buffers (source + transformed) comfortably under 55% free heap
    var sample = 1
    while (sample < 8) {
      val sw = width / sample
      val sh = height / sample
      val estimatedBytes = sw.toLong() * sh.toLong() * 4L * 2L
      if (estimatedBytes <= (availableBytes * 0.55).toLong()) {
        break
      }
      sample *= 2
    }
    return sample
  }
}
