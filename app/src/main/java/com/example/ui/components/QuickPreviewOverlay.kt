package com.example.ui.components

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.camera.MediaStorageHelper
import com.example.model.CapturedMedia
import com.example.ui.theme.CameraBlack
import com.example.ui.theme.CameraHairline
import com.example.ui.theme.CameraMuted
import com.example.ui.theme.CameraObsidian
import com.example.ui.theme.CameraSurface
import com.example.ui.theme.CameraSurfaceVariant
import com.example.ui.theme.CameraWhite
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RecordRed
import com.example.ui.theme.ShutterAmber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun QuickPreviewOverlay(
  visible: Boolean,
  media: CapturedMedia?,
  fallbackThumbnail: Bitmap?,
  onDismiss: () -> Unit,
  onOpenFullViewer: () -> Unit,
  onDelete: (CapturedMedia) -> Unit,
  onShowMessage: (String) -> Unit,
) {
  BackHandler(enabled = visible, onBack = onDismiss)

  val context = LocalContext.current
  var showDeleteConfirm by remember(media?.uri) { mutableStateOf(false) }

  AnimatedVisibility(
    visible = visible && media != null,
    enter = fadeIn(tween(180)),
    exit = fadeOut(tween(150)),
  ) {
    if (media != null) {
      var previewBitmap by remember(media.uri) { mutableStateOf<Bitmap?>(fallbackThumbnail) }
      var isLoading by remember(media.uri) { mutableStateOf(true) }

      LaunchedEffect(media.uri) {
        isLoading = true
        val loaded = withContext(Dispatchers.IO) {
          if (media.isVideo) {
            MediaStorageHelper.loadThumbnail(context, media, sizePx = 720)
          } else {
            MediaStorageHelper.loadFullImage(context, media.uri, maxDimen = 960)
          }
        }
        if (loaded != null) {
          previewBitmap = loaded
        }
        isLoading = false
      }

      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(CameraBlack.copy(alpha = 0.78f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          )
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(horizontal = 20.dp, vertical = 24.dp)
          .testTag("quick_preview_overlay"),
        contentAlignment = Alignment.Center,
      ) {
        AnimatedVisibility(
          visible = visible,
          enter = scaleIn(
            animationSpec = spring(
              dampingRatio = Spring.DampingRatioLowBouncy,
              stiffness = Spring.StiffnessMediumLow,
            ),
            initialScale = 0.86f,
          ) + fadeIn(tween(160)),
          exit = scaleOut(tween(120), targetScale = 0.9f) + fadeOut(tween(120)),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 380.dp)
              .clip(RoundedCornerShape(26.dp))
              .background(CameraObsidian)
              .border(1.dp, CameraHairline, RoundedCornerShape(26.dp))
              // Consume clicks inside the card so they don't dismiss the overlay
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
              )
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            // Card Header
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.quick_preview_title),
                  style = MaterialTheme.typography.titleSmall,
                  color = CameraWhite,
                )
                Text(
                  text = media.displayName,
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                  color = CameraMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("quick_preview_close_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = stringResource(R.string.cd_quick_preview_close),
                  tint = CameraWhite,
                )
              }
            }

            // Preview image area (tap to open full viewer)
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(RoundedCornerShape(18.dp))
                .background(CameraBlack)
                .border(1.dp, CameraHairline, RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenFullViewer)
                .testTag("quick_preview_image_area"),
              contentAlignment = Alignment.Center,
            ) {
              val bmp = previewBitmap
              if (bmp != null) {
                Image(
                  bitmap = bmp.asImageBitmap(),
                  contentDescription = media.displayName,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              } else if (isLoading) {
                CircularProgressIndicator(color = ShutterAmber, strokeWidth = 2.5.dp)
              }

              // Type / duration badge
              if (media.isVideo) {
                Box(
                  modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(CameraBlack.copy(alpha = 0.65f))
                    .border(1.5.dp, CameraWhite.copy(alpha = 0.8f), CircleShape),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_video),
                    tint = CameraWhite,
                    modifier = Modifier.size(30.dp),
                  )
                }

                if (media.durationMillis > 0L) {
                  val totalSec = media.durationMillis / 1000L
                  val formatted = "%02d:%02d".format(totalSec / 60L, totalSec % 60L)
                  Box(
                    modifier = Modifier
                      .align(Alignment.BottomEnd)
                      .padding(10.dp)
                      .clip(RoundedCornerShape(8.dp))
                      .background(CameraBlack.copy(alpha = 0.72f))
                      .padding(horizontal = 8.dp, vertical = 4.dp),
                  ) {
                    Text(
                      text = formatted,
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                      color = CameraWhite,
                    )
                  }
                }
              }

              // Subtle "Tap to inspect" hint pill at bottom-left
              Box(
                modifier = Modifier
                  .align(Alignment.BottomStart)
                  .padding(10.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .background(CameraBlack.copy(alpha = 0.68f))
                  .padding(horizontal = 8.dp, vertical = 4.dp),
              ) {
                Text(
                  text = if (media.isVideo) {
                    stringResource(R.string.quick_preview_tap_play)
                  } else {
                    stringResource(R.string.quick_preview_tap_open)
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = CameraWhite,
                )
              }
            }

            // Instant action buttons row: Share | Open | Delete
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              QuickPreviewActionButton(
                icon = Icons.Rounded.Share,
                label = stringResource(R.string.quick_preview_share),
                containerColor = ShutterAmber,
                contentColor = CameraBlack,
                testTag = "quick_preview_share_button",
                modifier = Modifier.weight(1f),
                onClick = {
                  val intent = Intent(Intent.ACTION_SEND).apply {
                    type = media.mimeType
                    putExtra(Intent.EXTRA_STREAM, media.uri)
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

              QuickPreviewActionButton(
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                label = stringResource(R.string.quick_preview_open),
                containerColor = CameraSurfaceVariant,
                contentColor = CameraWhite,
                testTag = "quick_preview_open_button",
                modifier = Modifier.weight(1f),
                onClick = onOpenFullViewer,
              )

              QuickPreviewActionButton(
                icon = Icons.Rounded.Delete,
                label = stringResource(R.string.dialog_delete),
                containerColor = RecordRed.copy(alpha = 0.18f),
                contentColor = RecordRed,
                testTag = "quick_preview_delete_button",
                modifier = Modifier.weight(1f),
                onClick = { showDeleteConfirm = true },
              )
            }
          }
        }
      }

      if (showDeleteConfirm) {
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
                onDelete(media)
              },
              colors = ButtonDefaults.buttonColors(
                containerColor = RecordRed,
                contentColor = CameraWhite,
              ),
              modifier = Modifier.testTag("quick_preview_confirm_delete_button"),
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
}

@Composable
private fun QuickPreviewActionButton(
  icon: ImageVector,
  label: String,
  containerColor: Color,
  contentColor: Color,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Row(
    modifier = modifier
      .height(50.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(containerColor)
      .border(
        width = 1.dp,
        color = if (containerColor == CameraSurfaceVariant) CameraHairline else Color.Transparent,
        shape = RoundedCornerShape(14.dp),
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp)
      .testTag(testTag),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = contentColor,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = contentColor,
      maxLines = 1,
    )
  }
}
