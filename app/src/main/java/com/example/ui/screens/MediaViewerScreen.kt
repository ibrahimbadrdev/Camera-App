package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.camera.MediaStorageHelper
import com.example.model.CapturedMedia
import com.example.ui.theme.CameraBlack
import com.example.ui.theme.CameraDim
import com.example.ui.theme.CameraHairline
import com.example.ui.theme.CameraMuted
import com.example.ui.theme.CameraObsidian
import com.example.ui.theme.CameraSurfaceGlass
import com.example.ui.theme.CameraWhite
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RecordRed
import com.example.ui.theme.ShutterAmber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MediaViewerScreen(
  mediaList: List<CapturedMedia>,
  selectedIndex: Int,
  onSelectIndex: (Int) -> Unit,
  onDelete: (CapturedMedia) -> Unit,
  onBack: () -> Unit,
  onShowMessage: (String) -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val current = mediaList.getOrNull(selectedIndex)
  var showDeleteConfirm by remember { mutableStateOf(false) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(CameraBlack),
  ) {
    if (current == null) {
      Column(
        modifier = Modifier
          .align(Alignment.Center)
          .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(
          imageVector = Icons.Rounded.PhotoLibrary,
          contentDescription = null,
          tint = CameraDim,
          modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
          text = stringResource(R.string.no_media_yet),
          style = MaterialTheme.typography.titleMedium,
          color = CameraWhite,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = stringResource(R.string.no_media_hint),
          style = MaterialTheme.typography.bodySmall,
          color = CameraMuted,
        )
      }
    } else {
      if (current.isVideo) {
        VideoViewerContent(media = current)
      } else {
        PhotoViewerContent(media = current)
      }

      // Prev / Next quick buttons when multiple captures exist
      if (mediaList.size > 1) {
        if (selectedIndex > 0) {
          ViewerNavButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = stringResource(R.string.cd_prev_media),
            testTag = "viewer_prev_button",
            onClick = { onSelectIndex(selectedIndex - 1) },
            modifier = Modifier
              .align(Alignment.CenterStart)
              .padding(start = 10.dp),
          )
        }
        if (selectedIndex < mediaList.lastIndex) {
          ViewerNavButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = stringResource(R.string.cd_next_media),
            testTag = "viewer_next_button",
            onClick = { onSelectIndex(selectedIndex + 1) },
            modifier = Modifier
              .align(Alignment.CenterEnd)
              .padding(end = 10.dp),
          )
        }
      }
    }

    // Top bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .align(Alignment.TopCenter)
        .background(
          Brush.verticalGradient(
            listOf(CameraBlack.copy(alpha = 0.85f), Color.Transparent)
          )
        )
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(horizontal = 8.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.testTag("viewer_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = stringResource(R.string.cd_back),
          tint = CameraWhite,
        )
      }
      Spacer(modifier = Modifier.width(6.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = current?.displayName ?: stringResource(R.string.setting_save_location_value),
          style = MaterialTheme.typography.titleSmall,
          color = CameraWhite,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (mediaList.isNotEmpty()) {
          Text(
            text = "${selectedIndex + 1} / ${mediaList.size}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
            color = CameraMuted,
          )
        }
      }
    }

    // Bottom action bar
    if (current != null) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .align(Alignment.BottomCenter)
          .background(
            Brush.verticalGradient(
              listOf(Color.Transparent, CameraBlack.copy(alpha = 0.90f), CameraBlack)
            )
          )
          .windowInsetsPadding(WindowInsets.navigationBars)
          .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ViewerActionButton(
          icon = Icons.Rounded.Share,
          label = stringResource(R.string.cd_share),
          tint = CameraWhite,
          testTag = "viewer_share_button",
          onClick = {
            val intent = Intent(Intent.ACTION_SEND).apply {
              type = current.mimeType
              putExtra(Intent.EXTRA_STREAM, current.uri)
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching {
              context.startActivity(
                Intent.createChooser(intent, context.getString(R.string.share_chooser_title))
              )
            }.onFailure {
              onShowMessage(context.getString(R.string.no_app_to_open))
            }
          },
        )
        ViewerActionButton(
          icon = Icons.AutoMirrored.Rounded.OpenInNew,
          label = "Gallery",
          tint = CameraWhite,
          testTag = "viewer_open_gallery_button",
          onClick = {
            val intent = Intent(Intent.ACTION_VIEW).apply {
              setDataAndType(current.uri, current.mimeType)
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching {
              context.startActivity(intent)
            }.onFailure {
              onShowMessage(context.getString(R.string.no_app_to_open))
            }
          },
        )
        ViewerActionButton(
          icon = Icons.Rounded.Delete,
          label = stringResource(R.string.dialog_delete),
          tint = RecordRed,
          testTag = "viewer_delete_button",
          onClick = { showDeleteConfirm = true },
        )
      }
    }

    if (showDeleteConfirm && current != null) {
      AlertDialog(
        onDismissRequest = { showDeleteConfirm = false },
        containerColor = CameraObsidian,
        titleContentColor = CameraWhite,
        textContentColor = CameraMuted,
        title = { Text(stringResource(R.string.delete_confirm_title)) },
        text = { Text(stringResource(R.string.delete_confirm_desc)) },
        confirmButton = {
          Button(
            onClick = {
              showDeleteConfirm = false
              onDelete(current)
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = RecordRed,
              contentColor = CameraWhite,
            ),
            modifier = Modifier.testTag("viewer_confirm_delete_button"),
          ) {
            Text(stringResource(R.string.dialog_delete))
          }
        },
        dismissButton = {
          TextButton(
            onClick = { showDeleteConfirm = false },
            colors = ButtonDefaults.textButtonColors(contentColor = CameraMuted),
          ) {
            Text(stringResource(R.string.dialog_cancel))
          }
        },
      )
    }
  }
}

@Composable
private fun PhotoViewerContent(media: CapturedMedia) {
  val context = LocalContext.current
  var bitmap by remember(media.uri) { mutableStateOf<Bitmap?>(null) }
  var isLoading by remember(media.uri) { mutableStateOf(true) }
  var scale by remember(media.uri) { mutableFloatStateOf(1f) }
  var offset by remember(media.uri) { mutableStateOf(Offset.Zero) }

  LaunchedEffect(media.uri) {
    isLoading = true
    bitmap = withContext(Dispatchers.IO) {
      MediaStorageHelper.loadFullImage(context, media.uri)
    }
    isLoading = false
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .pointerInput(media.uri) {
        detectTapGestures(
          onDoubleTap = {
            if (scale > 1.05f) {
              scale = 1f
              offset = Offset.Zero
            } else {
              scale = 2.4f
            }
          }
        )
      }
      .pointerInput(media.uri) {
        detectTransformGestures { _, pan, zoom, _ ->
          val newScale = (scale * zoom).coerceIn(1f, 4f)
          scale = newScale
          offset = if (newScale > 1.02f) {
            offset + pan
          } else {
            Offset.Zero
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    val bmp = bitmap
    when {
      isLoading -> CircularProgressIndicator(color = ShutterAmber)
      bmp != null -> Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = media.displayName,
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer(
            scaleX = scale,
            scaleY = scale,
            translationX = offset.x,
            translationY = offset.y,
          ),
      )
    }
  }
}

@Composable
private fun VideoViewerContent(media: CapturedMedia) {
  var isPlaying by remember(media.uri) { mutableStateOf(false) }
  var videoViewRef by remember(media.uri) { mutableStateOf<VideoView?>(null) }

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.Center,
  ) {
    AndroidView(
      factory = { ctx ->
        VideoView(ctx).apply {
          val controller = MediaController(ctx)
          controller.setAnchorView(this)
          setMediaController(controller)
          setVideoURI(media.uri)
          setOnPreparedListener { mp ->
            mp.isLooping = false
            seekTo(100)
          }
          setOnCompletionListener {
            isPlaying = false
          }
          videoViewRef = this
        }
      },
      update = { view ->
        if (view.tag != media.uri) {
          view.tag = media.uri
          view.setVideoURI(media.uri)
          isPlaying = false
        }
      },
      modifier = Modifier
        .fillMaxSize()
        .padding(vertical = 84.dp),
    )

    if (!isPlaying) {
      Box(
        modifier = Modifier
          .size(72.dp)
          .clip(CircleShape)
          .background(CameraBlack.copy(alpha = 0.65f))
          .border(1.5.dp, CameraWhite.copy(alpha = 0.7f), CircleShape)
          .clickable {
            videoViewRef?.start()
            isPlaying = true
          }
          .testTag("viewer_play_video_button"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = stringResource(R.string.cd_play_video),
          tint = CameraWhite,
          modifier = Modifier.size(36.dp),
        )
      }
    }
  }
}

@Composable
private fun ViewerNavButton(
  icon: ImageVector,
  contentDescription: String,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .size(48.dp)
      .clip(CircleShape)
      .background(CameraSurfaceGlass)
      .border(1.dp, CameraHairline, CircleShape)
      .clickable(onClick = onClick)
      .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = CameraWhite,
      modifier = Modifier.size(26.dp),
    )
  }
}

@Composable
private fun ViewerActionButton(
  icon: ImageVector,
  label: String,
  tint: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  Column(
    modifier = Modifier
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 8.dp)
      .testTag(testTag),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = tint,
      modifier = Modifier.size(24.dp),
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = tint,
    )
  }
}
