package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CameraBlack
import com.example.ui.theme.CameraDim
import com.example.ui.theme.CameraHairline
import com.example.ui.theme.CameraMuted
import com.example.ui.theme.CameraObsidian
import com.example.ui.theme.CameraSurface
import com.example.ui.theme.CameraWhite
import com.example.ui.theme.ShutterAmber

@Composable
fun PermissionScreen(
  permanentlyDenied: Boolean,
  onRequestPermissions: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(CameraObsidian, CameraBlack, CameraBlack)
        )
      )
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(horizontal = 24.dp, vertical = 28.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 420.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Glowing camera emblem
      Box(
        modifier = Modifier
          .size(88.dp)
          .clip(CircleShape)
          .background(ShutterAmber.copy(alpha = 0.14f))
          .border(1.5.dp, ShutterAmber.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (permanentlyDenied) Icons.Rounded.CameraAlt else Icons.Rounded.PhotoCamera,
          contentDescription = null,
          tint = ShutterAmber,
          modifier = Modifier.size(40.dp),
        )
      }

      Spacer(modifier = Modifier.height(24.dp))

      Text(
        text = stringResource(
          if (permanentlyDenied) R.string.permission_denied_title else R.string.permission_title
        ),
        style = MaterialTheme.typography.headlineMedium,
        color = CameraWhite,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(10.dp))

      Text(
        text = stringResource(
          if (permanentlyDenied) R.string.permission_denied_desc else R.string.permission_subtitle
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = CameraMuted,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(28.dp))

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(22.dp))
          .background(CameraSurface)
          .border(1.dp, CameraHairline, RoundedCornerShape(22.dp))
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        PermissionItemRow(
          icon = Icons.Rounded.PhotoCamera,
          title = stringResource(R.string.permission_camera_title),
          description = stringResource(R.string.permission_camera_desc),
        )
        PermissionItemRow(
          icon = Icons.Rounded.Mic,
          title = stringResource(R.string.permission_mic_title),
          description = stringResource(R.string.permission_mic_desc),
        )
      }

      Spacer(modifier = Modifier.height(32.dp))

      if (permanentlyDenied) {
        Button(
          onClick = onOpenSettings,
          colors = ButtonDefaults.buttonColors(
            containerColor = ShutterAmber,
            contentColor = CameraBlack,
          ),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("open_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.permission_open_settings),
            style = MaterialTheme.typography.titleSmall,
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
          onClick = onRequestPermissions,
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = CameraWhite),
          border = androidx.compose.foundation.BorderStroke(1.dp, CameraHairline),
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("retry_permissions_button"),
        ) {
          Text(
            text = stringResource(R.string.permission_retry_button),
            style = MaterialTheme.typography.titleSmall,
          )
        }
      } else {
        Button(
          onClick = onRequestPermissions,
          colors = ButtonDefaults.buttonColors(
            containerColor = ShutterAmber,
            contentColor = CameraBlack,
          ),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("allow_permissions_button"),
        ) {
          Text(
            text = stringResource(R.string.permission_allow_button),
            style = MaterialTheme.typography.titleSmall,
          )
        }
      }
    }
  }
}

@Composable
private fun PermissionItemRow(
  icon: ImageVector,
  title: String,
  description: String,
) {
  Row(verticalAlignment = Alignment.Top) {
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(CircleShape)
        .background(ShutterAmber.copy(alpha = 0.14f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = ShutterAmber,
        modifier = Modifier.size(20.dp),
      )
    }
    Spacer(modifier = Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = CameraWhite,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = CameraDim,
      )
    }
  }
}
