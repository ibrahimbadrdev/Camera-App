package com.example.camera

import android.content.Context
import com.example.model.CameraFilter
import com.example.model.CameraLens
import com.example.model.FlashMode
import com.example.model.SelfTimer

class CameraPreferences(context: Context) {

  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  var mirrorSelfies: Boolean
    get() = prefs.getBoolean(KEY_MIRROR_SELFIES, true)
    set(value) = prefs.edit().putBoolean(KEY_MIRROR_SELFIES, value).apply()

  var showGrid: Boolean
    get() = prefs.getBoolean(KEY_SHOW_GRID, false)
    set(value) = prefs.edit().putBoolean(KEY_SHOW_GRID, value).apply()

  var showHistogram: Boolean
    get() = prefs.getBoolean(KEY_SHOW_HISTOGRAM, true)
    set(value) = prefs.edit().putBoolean(KEY_SHOW_HISTOGRAM, value).apply()

  var selfTimer: SelfTimer
    get() {
      val name = prefs.getString(KEY_SELF_TIMER, SelfTimer.OFF.name)
      return SelfTimer.entries.firstOrNull { it.name == name } ?: SelfTimer.OFF
    }
    set(value) = prefs.edit().putString(KEY_SELF_TIMER, value.name).apply()

  var flashMode: FlashMode
    get() {
      val name = prefs.getString(KEY_FLASH_MODE, FlashMode.OFF.name)
      return FlashMode.entries.firstOrNull { it.name == name } ?: FlashMode.OFF
    }
    set(value) = prefs.edit().putString(KEY_FLASH_MODE, value.name).apply()

  var screenFlashEnabled: Boolean
    get() = prefs.getBoolean(KEY_SCREEN_FLASH, false)
    set(value) = prefs.edit().putBoolean(KEY_SCREEN_FLASH, value).apply()

  var lastLens: CameraLens
    get() {
      val name = prefs.getString(KEY_LAST_LENS, CameraLens.BACK.name)
      return CameraLens.entries.firstOrNull { it.name == name } ?: CameraLens.BACK
    }
    set(value) = prefs.edit().putString(KEY_LAST_LENS, value.name).apply()

  var selectedFilter: CameraFilter
    get() {
      val name = prefs.getString(KEY_FILTER, CameraFilter.NORMAL.name)
      return CameraFilter.entries.firstOrNull { it.name == name } ?: CameraFilter.NORMAL
    }
    set(value) = prefs.edit().putString(KEY_FILTER, value.name).apply()

  companion object {
    private const val PREFS_NAME = "mycamera_prefs"
    private const val KEY_MIRROR_SELFIES = "mirror_selfies"
    private const val KEY_SHOW_GRID = "show_grid"
    private const val KEY_SHOW_HISTOGRAM = "show_histogram"
    private const val KEY_SELF_TIMER = "self_timer"
    private const val KEY_FLASH_MODE = "flash_mode"
    private const val KEY_SCREEN_FLASH = "screen_flash"
    private const val KEY_LAST_LENS = "last_lens"
    private const val KEY_FILTER = "selected_filter"
  }
}
