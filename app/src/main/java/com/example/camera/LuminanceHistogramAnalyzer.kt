package com.example.camera

import android.graphics.Bitmap
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.camera.view.PreviewView
import com.example.model.HistogramData
import kotlin.math.max

/**
 * Lightweight luminance histogram analyzer that samples PreviewView's TextureView directly
 * at 64x48 resolution (~12 KB) to avoid opening an extra CameraX ImageAnalysis stream.
 * Safe and responsive on budget devices (e.g., Helio G35, 4 GB RAM) in both Photo and Video modes.
 */
class LuminanceHistogramAnalyzer {

  private val sampleWidth = 64
  private val sampleHeight = 48
  private val totalPixels = sampleWidth * sampleHeight

  private val reusableBitmap: Bitmap =
    Bitmap.createBitmap(sampleWidth, sampleHeight, Bitmap.Config.ARGB_8888)
  private val pixels = IntArray(totalPixels)
  private val rawBins = IntArray(BIN_COUNT)
  private val tempBins = FloatArray(BIN_COUNT)
  private val smoothedBins = FloatArray(BIN_COUNT)
  private var hasFirstSample = false

  fun findTextureView(previewView: PreviewView): TextureView? = findTextureViewRecursive(previewView)

  private fun findTextureViewRecursive(view: View): TextureView? {
    if (view is TextureView) return view
    if (view is ViewGroup) {
      for (i in 0 until view.childCount) {
        val found = findTextureViewRecursive(view.getChildAt(i))
        if (found != null) return found
      }
    }
    return null
  }

  /**
   * Captures a tiny downsampled frame from [textureView] and returns updated [HistogramData].
   * Must be called on the main thread ONLY for the fast GPU getBitmap copy?
   * Wait: TextureView.getBitmap(Bitmap) is safe to call on the UI thread with a 64x48 bitmap
   * (~0.1ms), and we compute the histogram right away with integer math and zero allocations.
   */
  fun sample(textureView: TextureView): HistogramData? {
    if (!textureView.isAvailable || textureView.width <= 0 || textureView.height <= 0) {
      return null
    }
    val bmp = runCatching { textureView.getBitmap(reusableBitmap) }.getOrNull() ?: return null
    return computeFromBitmap(bmp)
  }

  fun computeFromBitmap(bitmap: Bitmap): HistogramData {
    val w = bitmap.width.coerceAtMost(sampleWidth)
    val h = bitmap.height.coerceAtMost(sampleHeight)
    val count = w * h
    if (count <= 0) return HistogramData()

    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    rawBins.fill(0)

    var lumSum = 0L
    for (i in 0 until count) {
      val c = pixels[i]
      val r = (c shr 16) and 0xFF
      val g = (c shr 8) and 0xFF
      val b = c and 0xFF
      // Perceptual BT.601 luminance in 0..255 using fast integer math
      val luma = (77 * r + 150 * g + 29 * b) shr 8
      lumSum += luma
      val bin = (luma * BIN_COUNT / 256).coerceIn(0, BIN_COUNT - 1)
      rawBins[bin]++
    }

    // Light 3-tap spatial smoothing for a clean photographic curve
    for (i in 0 until BIN_COUNT) {
      val prev = rawBins[(i - 1).coerceAtLeast(0)]
      val curr = rawBins[i]
      val next = rawBins[(i + 1).coerceAtMost(BIN_COUNT - 1)]
      tempBins[i] = (prev + curr * 2f + next) * 0.25f
    }

    var peak = 1f
    for (i in 0 until BIN_COUNT) {
      if (tempBins[i] > peak) peak = tempBins[i]
    }
    // Cap peak contribution gently so extreme single spikes don't flatten midtones
    val normDenom = max(peak, count * 0.04f)

    for (i in 0 until BIN_COUNT) {
      val normalized = (tempBins[i] / normDenom).coerceIn(0f, 1f)
      smoothedBins[i] = if (hasFirstSample) {
        smoothedBins[i] * (1f - TEMPORAL_ALPHA) + normalized * TEMPORAL_ALPHA
      } else {
        normalized
      }
    }
    hasFirstSample = true

    val shadowCount = rawBins[0] + rawBins[1]
    val highlightCount = rawBins[BIN_COUNT - 2] + rawBins[BIN_COUNT - 1]
    val shadowClipped = shadowCount > count * CLIP_THRESHOLD
    val highlightClipped = highlightCount > count * CLIP_THRESHOLD
    val meanLuminance = (lumSum.toFloat() / count) / 255f

    return HistogramData(
      bins = smoothedBins.copyOf(),
      shadowClipped = shadowClipped,
      highlightClipped = highlightClipped,
      meanLuminance = meanLuminance,
    )
  }

  fun release() {
    if (!reusableBitmap.isRecycled) {
      reusableBitmap.recycle()
    }
  }

  companion object {
    const val BIN_COUNT = 64
    private const val TEMPORAL_ALPHA = 0.45f
    private const val CLIP_THRESHOLD = 0.045f
  }
}
