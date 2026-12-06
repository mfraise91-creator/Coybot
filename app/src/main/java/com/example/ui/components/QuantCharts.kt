package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.quant.DirectionCall
import com.example.quant.MarketTelemetry
import com.example.quant.QuantAnalysisResult
import com.example.quant.QuantConfluenceEngine
import com.example.ui.theme.LocalQuantPalette
import com.example.ui.theme.QuantTextStyles
import kotlin.math.abs

@Composable
fun ConfluenceArcGauge(
  score: Int,
  probabilityPct: Int,
  direction: DirectionCall,
  modifier: Modifier = Modifier,
) {
  val palette = LocalQuantPalette.current
  val accentColor =
    when (direction) {
      DirectionCall.UP -> palette.bullish
      DirectionCall.DOWN -> palette.bearish
      DirectionCall.CHOP -> palette.warning
    }
  val trackColor = palette.border

  // Map -10..+10 to 0f..1f
  val targetProgress = ((score + 10f) / 20f).coerceIn(0f, 1f)
  val animatedProgress by animateFloatAsState(
    targetValue = targetProgress,
    animationSpec = spring(dampingRatio = 0.75f, stiffness = 300f),
    label = "confluenceGauge",
  )

  Box(
    modifier = modifier.size(116.dp),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(110.dp)) {
      val strokeWidth = 10.dp.toPx()
      val inset = strokeWidth / 2f
      val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
      val topLeft = Offset(inset, inset)

      // Background 220-degree arc
      drawArc(
        color = trackColor,
        startAngle = 160f,
        sweepAngle = 220f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
      )

      // Active arc
      drawArc(
        color = accentColor,
        startAngle = 160f,
        sweepAngle = 220f * animatedProgress,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
      )
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = "${probabilityPct}%",
        style = QuantTextStyles.MonoMetric.copy(fontWeight = FontWeight.Bold),
        color = accentColor,
      )
      Text(
        text = direction.label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = QuantConfluenceEngine.fmtScore(score),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

private data class LadderMarker(
  val label: String,
  val price: Double,
  val color: Color,
  val isPrimary: Boolean = false,
  val isDashed: Boolean = false,
)

@Composable
fun PriceStructureLadderCard(
  telemetry: MarketTelemetry,
  analysis: QuantAnalysisResult,
  modifier: Modifier = Modifier,
) {
  val palette = LocalQuantPalette.current
  val surfaceBg = MaterialTheme.colorScheme.surface
  val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant
  val textPrimary = MaterialTheme.colorScheme.onSurface

  val markers =
    listOf(
      LadderMarker("RES", telemetry.resistanceLevel, palette.bearish, isDashed = true),
      LadderMarker("BB+", telemetry.bbUpper, palette.warning.copy(alpha = 0.85f), isDashed = true),
      LadderMarker("SPOT", telemetry.currentPrice, textPrimary, isPrimary = true),
      LadderMarker("EMA9", telemetry.ema9, palette.bullish),
      LadderMarker("VWAP", telemetry.vwap, palette.vwap),
      LadderMarker("EMA21", telemetry.ema21, palette.ema21),
      LadderMarker("BB-", telemetry.bbLower, palette.warning.copy(alpha = 0.85f), isDashed = true),
      LadderMarker("SUP1", telemetry.primarySupportLevel, palette.bullish.copy(alpha = 0.9f), isDashed = true),
      LadderMarker("SUP2", telemetry.secondarySupportLevel, palette.textMuted, isDashed = true),
    ).sortedByDescending { it.price }

  val minPrice = markers.minOf { it.price }
  val maxPrice = markers.maxOf { it.price }
  val range = (maxPrice - minPrice).coerceAtLeast(100.0)

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .background(surfaceBg, RoundedCornerShape(16.dp))
        .border(1.dp, palette.border, RoundedCornerShape(16.dp))
        .padding(16.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "STRUCTURE & LIQUIDITY LADDER",
        style = MaterialTheme.typography.labelMedium,
        color = textSecondary,
      )
      Text(
        text = "BB Width ${QuantConfluenceEngine.fmtDecimal(analysis.bbWidthPct)}%",
        style = MaterialTheme.typography.labelMedium,
        color = palette.vwap,
      )
    }

    Spacer(modifier = Modifier.height(12.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Left proportional Canvas band visualization
      Canvas(
        modifier =
          Modifier
            .width(120.dp)
            .height(210.dp),
      ) {
        val w = size.width
        val h = size.height
        val padV = 12.dp.toPx()
        val usableH = (h - padV * 2f).coerceAtLeast(20f)

        fun yFor(price: Double): Float {
          val norm = ((maxPrice - price) / range).toFloat().coerceIn(0f, 1f)
          return padV + norm * usableH
        }

        // Draw Bollinger Band shaded zone
        val yBbUp = yFor(telemetry.bbUpper)
        val yBbLow = yFor(telemetry.bbLower)
        drawRoundRect(
          color = palette.vwap.copy(alpha = 0.10f),
          topLeft = Offset(8.dp.toPx(), yBbUp),
          size = Size(w - 16.dp.toPx(), (yBbLow - yBbUp).coerceAtLeast(4f)),
          cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        )

        // Vertical price spine
        val spineX = w * 0.35f
        drawLine(
          color = palette.border,
          start = Offset(spineX, padV),
          end = Offset(spineX, h - padV),
          strokeWidth = 2.dp.toPx(),
        )

        // Horizontal markers
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        markers.forEach { marker ->
          val y = yFor(marker.price)
          drawLine(
            color = marker.color,
            start = Offset(spineX - 8.dp.toPx(), y),
            end = Offset(w - 4.dp.toPx(), y),
            strokeWidth = if (marker.isPrimary) 2.5.dp.toPx() else 1.4.dp.toPx(),
            pathEffect = if (marker.isDashed) dashEffect else null,
          )
          if (marker.isPrimary) {
            drawCircle(
              color = palette.bullish.copy(alpha = 0.25f),
              radius = 9.dp.toPx(),
              center = Offset(spineX, y),
            )
            drawCircle(
              color = palette.bullish,
              radius = 4.5.dp.toPx(),
              center = Offset(spineX, y),
            )
          } else {
            drawCircle(
              color = marker.color,
              radius = 3.dp.toPx(),
              center = Offset(spineX, y),
            )
          }
        }
      }

      Spacer(modifier = Modifier.width(12.dp))

      // Right ordered price ladder rows
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        markers.forEach { marker ->
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .then(
                  if (marker.isPrimary) {
                    Modifier
                      .background(palette.surfaceElevated, RoundedCornerShape(6.dp))
                      .padding(horizontal = 8.dp, vertical = 3.dp)
                  } else {
                    Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                  },
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier =
                  Modifier
                    .size(7.dp)
                    .background(marker.color, RoundedCornerShape(50)),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = marker.label,
                style =
                  if (marker.isPrimary) {
                    MaterialTheme.typography.labelLarge
                  } else {
                    MaterialTheme.typography.labelSmall
                  },
                color = if (marker.isPrimary) textPrimary else textSecondary,
              )
            }
            Text(
              text = QuantConfluenceEngine.fmtUsd(marker.price),
              style =
                if (marker.isPrimary) {
                  QuantTextStyles.MonoCompact.copy(fontWeight = FontWeight.Bold)
                } else {
                  QuantTextStyles.MonoCompact
                },
              color = marker.color,
            )
          }
        }
      }
    }
  }
}

@Composable
fun CvdComparisonBar(
  futuresCvdM: Double,
  spotCvdM: Double,
  oiChangePct: Double,
  fundingPct: Double,
  squeezeLabel: String,
  modifier: Modifier = Modifier,
) {
  val palette = LocalQuantPalette.current
  val maxAbs = maxOf(abs(futuresCvdM), abs(spotCvdM), 10.0).toFloat()

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
        .border(1.dp, palette.border, RoundedCornerShape(16.dp))
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "ORDER-FLOW & SQUEEZE FILTER",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Box(
        modifier =
          Modifier
            .background(palette.surfaceElevated, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
      ) {
        Text(
          text = squeezeLabel,
          style = MaterialTheme.typography.labelSmall,
          color = palette.warning,
        )
      }
    }

    FlowBarRow(
      label = "Futures CVD",
      valueText = QuantConfluenceEngine.fmtCvd(futuresCvdM),
      ratio = (abs(futuresCvdM).toFloat() / maxAbs).coerceIn(0.05f, 1f),
      barColor = if (futuresCvdM >= 0) palette.bullish else palette.bearish,
    )

    FlowBarRow(
      label = "Spot CVD",
      valueText = QuantConfluenceEngine.fmtCvd(spotCvdM),
      ratio = (abs(spotCvdM).toFloat() / maxAbs).coerceIn(0.05f, 1f),
      barColor = if (spotCvdM >= 0) palette.bullish else palette.bearish,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      MiniStatPill(
        label = "OI Delta",
        value = QuantConfluenceEngine.fmtSignedPct(oiChangePct),
        accent = if (oiChangePct >= 0) palette.bullish else palette.warning,
        modifier = Modifier.weight(1f),
      )
      MiniStatPill(
        label = "Funding",
        value = QuantConfluenceEngine.fmtSignedPct(fundingPct, 3),
        accent =
          when {
            fundingPct >= 0.03 -> palette.bearish
            fundingPct <= -0.02 -> palette.bullish
            else -> palette.vwap
          },
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun FlowBarRow(
  label: String,
  valueText: String,
  ratio: Float,
  barColor: Color,
) {
  val palette = LocalQuantPalette.current
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = valueText,
        style = QuantTextStyles.MonoCompact.copy(fontWeight = FontWeight.Bold),
        color = barColor,
      )
    }
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(7.dp)
          .background(palette.surfaceElevated, RoundedCornerShape(4.dp)),
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth(ratio)
            .height(7.dp)
            .background(barColor, RoundedCornerShape(4.dp)),
      )
    }
  }
}

@Composable
private fun MiniStatPill(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val palette = LocalQuantPalette.current
  Row(
    modifier =
      modifier
        .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
        .padding(horizontal = 10.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = QuantTextStyles.MonoCompact.copy(fontWeight = FontWeight.Bold),
      color = accent,
    )
  }
}
