package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.OrientationEventListener
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppScreen
import com.example.ui.CameraViewModel
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.MediaViewerScreen
import com.example.ui.screens.PermissionScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

  private val viewModel: CameraViewModel by viewModels()
  private var hasCameraPermission by mutableStateOf(false)
  private var permissionDeniedOnce by mutableStateOf(false)
  private var orientationListener: OrientationEventListener? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

    refreshPermissionFlags()

    orientationListener = object : OrientationEventListener(this) {
      override fun onOrientationChanged(orientation: Int) {
        if (orientation == ORIENTATION_UNKNOWN) return
        viewModel.onDeviceOrientationChanged(orientation)
      }
    }

    setContent {
      MyApplicationTheme {
        val state by viewModel.uiState.collectAsStateWithLifecycle()

        val permissionLauncher = rememberLauncherForActivityResult(
          contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->
          val camGranted = results[Manifest.permission.CAMERA]
            ?: isGranted(Manifest.permission.CAMERA)
          val micGranted = results[Manifest.permission.RECORD_AUDIO]
            ?: isGranted(Manifest.permission.RECORD_AUDIO)

          hasCameraPermission = camGranted
          viewModel.setMicPermission(micGranted)

          if (!camGranted) {
            permissionDeniedOnce = true
          } else {
            viewModel.refreshRecentMedia()
          }
        }

        val requestAllPermissions = {
          val perms = buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
              add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
          }.toTypedArray()
          permissionLauncher.launch(perms)
        }

        // Automatically ask once on fresh launch for quick camera access
        LaunchedEffect(Unit) {
          if (!hasCameraPermission && !permissionDeniedOnce) {
            requestAllPermissions()
          }
        }

        when {
          !hasCameraPermission -> PermissionScreen(
            permanentlyDenied = permissionDeniedOnce,
            onRequestPermissions = requestAllPermissions,
            onOpenSettings = { openAppSettings() },
          )

          state.activeScreen == AppScreen.MEDIA_VIEWER -> MediaViewerScreen(
            mediaList = state.recentMedia,
            selectedIndex = state.selectedMediaIndex,
            onSelectIndex = viewModel::selectMediaAt,
            onDelete = viewModel::deleteMedia,
            onBack = viewModel::closeMediaViewer,
            onShowMessage = viewModel::showStatus,
          )

          else -> CameraScreen(
            state = state,
            viewModel = viewModel,
            onOpenSettingsForMic = { openAppSettings() },
          )
        }
      }
    }
  }

  override fun onResume() {
    super.onResume()
    val wasGranted = hasCameraPermission
    refreshPermissionFlags()
    if (!wasGranted && hasCameraPermission) {
      viewModel.refreshRecentMedia()
    }
    if (orientationListener?.canDetectOrientation() == true) {
      orientationListener?.enable()
    }
  }

  override fun onPause() {
    super.onPause()
    orientationListener?.disable()
  }

  override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
    if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
      if (event?.repeatCount == 0 && hasCameraPermission && viewModel.onVolumeShutterPressed()) {
        return true
      }
      if (hasCameraPermission && viewModel.uiState.value.activeScreen == AppScreen.CAMERA) {
        return true
      }
    }
    return super.onKeyDown(keyCode, event)
  }

  private fun refreshPermissionFlags() {
    hasCameraPermission = isGranted(Manifest.permission.CAMERA)
    viewModel.setMicPermission(isGranted(Manifest.permission.RECORD_AUDIO))
  }

  private fun isGranted(permission: String): Boolean {
    return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
  }

  private fun openAppSettings() {
    val intent = Intent(
      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.fromParts("package", packageName, null),
    ).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { startActivity(intent) }
  }
}
