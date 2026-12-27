package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.HistogramData
import com.example.ui.theme.CameraHairline
import com.example.ui.theme.CameraMuted
import com.example.ui.theme.CameraSurfaceGlass
import com.example.ui.theme.CameraWhite
import com.example.ui.theme.FilterCoolSwatch
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RecordRed
import com.example.ui.theme.ShutterAmber

@Composable
fun LuminanceHistogramOverlay(
  visible: Boolean,
  data: HistogramData,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val cd = stringResource(R.string.cd_histogram)

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.92f),
    exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.92f),
    modifier = modifier,
  ) {
    val borderColor = when {
      data.highlightClipped -> ShutterAmber.copy(alpha = 0.72f)
      data.shadowClipped -> FilterCoolSwatch.copy(alpha = 0.65f)
      else -> CameraHairline
    }

    Column(
      modifier = Modifier
        .width(136.dp)
        .height(66.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(CameraSurfaceGlass)
        .border(1.dp, borderColor, RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 6.dp)
        .semantics { contentDescription = cd }
        .testTag("luminance_histogram_overlay"),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.histogram_label),
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMono,
            fontSize = 9.sp,
            letterSpacing = 0.8.sp,
          ),
          color = CameraMuted,
        )
        when {
          data.highlightClipped -> Text(
            text = stringResource(R.string.histogram_clip),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMono,
              fontSize = 9.sp,
              letterSpacing = 0.5.sp,
            ),
            color = ShutterAmber,
          )
          data.shadowClipped -> Text(
            text = stringResource(R.string.histogram_low),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMono,
              fontSize = 9.sp,
              letterSpacing = 0.5.sp,
            ),
            color = FilterCoolSwatch,
          )
        }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .padding(top = 2.dp),
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height
          val bins = data.bins
          if (bins.size < 2 || w <= 0f || h <= 0f) return@Canvas

          val bottomY = h - 2.dp.toPx()
          val usableH = (bottomY - 2.dp.toPx()).coerceAtLeast(1f)

          // Exposure zone divider guides (Shadows | Midtones | Highlights)
          val guideColor = CameraWhite.copy(alpha = 0.14f)
          drawLine(guideColor, Offset(w * 0.25f, 0f), Offset(w * 0.25f, bottomY), strokeWidth = 1f)
          drawLine(guideColor, Offset(w * 0.50f, 0f), Offset(w * 0.50f, bottomY), strokeWidth = 1f)
          drawLine(guideColor, Offset(w * 0.75f, 0f), Offset(w * 0.75f, bottomY), strokeWidth = 1f)

          // Build smooth curve path using quadratic midpoint interpolation
          val stepX = w / (bins.size - 1).toFloat()
          val strokePath = Path()
          val fillPath = Path()

          val firstY = bottomY - bins[0].coerceIn(0f, 1f) * usableH
          strokePath.moveTo(0f, firstY)
          fillPath.moveTo(0f, bottomY)
          fillPath.lineTo(0f, firstY)

          for (i in 1 until bins.size) {
            val prevX = (i - 1) * stepX
            val prevY = bottomY - bins[i - 1].coerceIn(0f, 1f) * usableH
            val currX = i * stepX
            val currY = bottomY - bins[i].coerceIn(0f, 1f) * usableH
            val midX = (prevX + currX) * 0.5f
            val midY = (prevY + currY) * 0.5f
            strokePath.quadraticTo(prevX, prevY, midX, midY)
            fillPath.quadraticTo(prevX, prevY, midX, midY)
          }

          val lastY = bottomY - bins[bins.lastIndex].coerceIn(0f, 1f) * usableH
          strokePath.lineTo(w, lastY)
          fillPath.lineTo(w, lastY)
          fillPath.lineTo(w, bottomY)
          fillPath.close()

          // Gradient fill under the luminance curve
          drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
              colors = listOf(
                CameraWhite.copy(alpha = 0.42f),
                CameraWhite.copy(alpha = 0.14f),
                Color.Transparent,
              ),
              startY = 0f,
              endY = bottomY,
            ),
          )

          // Crisp curve stroke
          drawPath(
            path = strokePath,
            color = CameraWhite.copy(alpha = 0.90f),
            style = Stroke(
              width = 1.4.dp.toPx(),
              cap = StrokeCap.Round,
              join = StrokeJoin.Round,
            ),
          )

          // Clip warning edge bars
          if (data.shadowClipped) {
            drawLine(
              color = FilterCoolSwatch,
              start = Offset(1.dp.toPx(), 0f),
              end = Offset(1.dp.toPx(), bottomY),
              strokeWidth = 2.2.dp.toPx(),
              cap = StrokeCap.Round,
            )
          }
          if (data.highlightClipped) {
            drawLine(
              color = RecordRed.copy(alpha = 0.85f),
              start = Offset(w - 1.dp.toPx(), 0f),
              end = Offset(w - 1.dp.toPx(), bottomY),
              strokeWidth = 2.2.dp.toPx(),
              cap = StrokeCap.Round,
            )
          }

          // Baseline & mean luminance indicator dot
          drawLine(
            color = CameraWhite.copy(alpha = 0.22f),
            start = Offset(0f, bottomY),
            end = Offset(w, bottomY),
            strokeWidth = 1f,
          )
          val meanX = (data.meanLuminance.coerceIn(0f, 1f)) * w
          drawCircle(
            color = ShutterAmber,
            radius = 2.2.dp.toPx(),
            center = Offset(meanX, bottomY),
          )
        }
      }
    }
  }
}
