package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingFlat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.quant.DirectionCall
import com.example.quant.ExecutionMode
import com.example.quant.InRoundAction
import com.example.quant.InRoundStatus
import com.example.quant.PillarScore
import com.example.quant.QuantConfluenceEngine
import com.example.quant.SignalState
import com.example.quant.Timeframe
import com.example.ui.QuantUiState
import com.example.ui.components.ConfluenceArcGauge
import com.example.ui.components.CvdComparisonBar
import com.example.ui.components.PriceStructureLadderCard
import com.example.ui.theme.LocalQuantPalette
import com.example.ui.theme.QuantTextStyles

@Composable
fun TerminalScreen(
  state: QuantUiState,
  onSelectMode: (ExecutionMode) -> Unit,
  onSelectTimeframe: (Timeframe) -> Unit,
  onLockBaseline: () -> Unit,
  onSaveSnapshot: () -> Unit,
  onReportCopied: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalQuantPalette.current
  val clipboardManager = LocalClipboardManager.current
  val analysis = state.analysis
  val telemetry = state.telemetry

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isWide = maxWidth >= 720.dp

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Mode & Timeframe Control Strip
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            ExecutionMode.entries.forEach { mode ->
              val selected = telemetry.mode == mode
              val chipColor =
                if (selected) {
                  if (mode == ExecutionMode.PRE_ROUND) palette.bullishContainer else palette.warningContainer
                } else {
                  Color.Transparent
                }
              val textColor =
                if (selected) {
                  if (mode == ExecutionMode.PRE_ROUND) palette.bullish else palette.warning
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                }
              Box(
                modifier =
                  Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(chipColor)
                    .clickable { onSelectMode(mode) }
                    .testTag("mode_${mode.name.lowercase()}")
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = if (mode == ExecutionMode.PRE_ROUND) "MODE 1 · PRE-ROUND" else "MODE 2 · IN-ROUND",
                  style = MaterialTheme.typography.labelLarge,
                  color = textColor,
                )
              }
            }
          }

          // Timeframe Selector Pills
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Timeframe.entries.forEach { tf ->
              val selected = telemetry.roundTimeframe == tf
              Box(
                modifier =
                  Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                      if (selected) palette.surfaceElevated else MaterialTheme.colorScheme.surface,
                    )
                    .border(
                      1.dp,
                      if (selected) palette.vwap else palette.border,
                      RoundedCornerShape(10.dp),
                    )
                    .clickable { onSelectTimeframe(tf) }
                    .testTag("timeframe_${tf.label.lowercase()}")
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = tf.label,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) palette.vwap else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // Hero Directional Prediction Card
      item {
        HeroPredictionCard(state = state)
      }

      // Mode-Specific Execution Card (Pre-Round Plan OR In-Round Live Tracking)
      item {
        AnimatedVisibility(visible = analysis.preRoundPlan != null) {
          analysis.preRoundPlan?.let { plan ->
            PreRoundExecutionCard(
              plan = plan,
              onLockBaseline = onLockBaseline,
            )
          }
        }
        AnimatedVisibility(visible = analysis.inRoundAssessment != null) {
          analysis.inRoundAssessment?.let { assess ->
            InRoundAssessmentCard(
              assessment = assess,
              baseline = state.baseline,
            )
          }
        }
      }

      // Adaptive 2-column or stacked charts
      if (isWide) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            PriceStructureLadderCard(
              telemetry = telemetry,
              analysis = analysis,
              modifier = Modifier.weight(1f),
            )
            CvdComparisonBar(
              futuresCvdM = telemetry.futuresCvdM,
              spotCvdM = telemetry.spotCvdM,
              oiChangePct = telemetry.oiChangePct,
              fundingPct = telemetry.fundingRatePct,
              squeezeLabel = analysis.squeezeMechanicLabel,
              modifier = Modifier.weight(1f),
            )
          }
        }
      } else {
        item {
          PriceStructureLadderCard(telemetry = telemetry, analysis = analysis)
        }
        item {
          CvdComparisonBar(
            futuresCvdM = telemetry.futuresCvdM,
            spotCvdM = telemetry.spotCvdM,
            oiChangePct = telemetry.oiChangePct,
            fundingPct = telemetry.fundingRatePct,
            squeezeLabel = analysis.squeezeMechanicLabel,
          )
        }
      }

      // 4-Pillar Confluence Matrix
      item {
        PillarBreakdownCard(pillars = analysis.pillarScores)
      }

      // Strict Analyst Report Output + Copy / Save Actions
      item {
        StrictReportCard(
          report = analysis.strictMarkdownReport,
          onCopyReport = {
            clipboardManager.setText(AnnotatedString(analysis.strictMarkdownReport))
            onReportCopied()
          },
          onSaveSnapshot = onSaveSnapshot,
        )
      }
    }
  }
}

@Composable
private fun HeroPredictionCard(state: QuantUiState) {
  val palette = LocalQuantPalette.current
  val analysis = state.analysis
  val telemetry = state.telemetry

  val accent =
    when (analysis.predictedDirection) {
      DirectionCall.UP -> palette.bullish
      DirectionCall.DOWN -> palette.bearish
      DirectionCall.CHOP -> palette.warning
    }

  val heroBrush =
    Brush.linearGradient(
      colors = listOf(
        MaterialTheme.colorScheme.surface,
        accent.copy(alpha = if (palette.isDark) 0.14f else 0.08f),
      ),
    )

  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(heroBrush, RoundedCornerShape(18.dp))
        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector =
              when (analysis.predictedDirection) {
                DirectionCall.UP -> Icons.Filled.TrendingUp
                DirectionCall.DOWN -> Icons.Filled.TrendingDown
                DirectionCall.CHOP -> Icons.Filled.TrendingFlat
              },
            contentDescription = "Predicted Direction",
            tint = accent,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "${analysis.mode.label} · ${telemetry.roundTimeframe.label}",
            style = MaterialTheme.typography.labelLarge,
            color = accent,
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = QuantConfluenceEngine.fmtUsd(telemetry.currentPrice),
          style = QuantTextStyles.MonoHero,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "${analysis.biasLabel.label} · ${telemetry.sourceLabel}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      ConfluenceArcGauge(
        score = analysis.netConfluenceScore,
        probabilityPct = analysis.probabilityPct,
        direction = analysis.predictedDirection,
      )
    }

    // Target Magnet vs Invalidation Level
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier
            .weight(1f)
            .background(palette.bullishContainer, RoundedCornerShape(12.dp))
            .padding(10.dp),
      ) {
        Column {
          Text(
            text = "TARGET MAGNET",
            style = MaterialTheme.typography.labelSmall,
            color = palette.bullish,
          )
          Text(
            text = QuantConfluenceEngine.fmtUsd(analysis.targetMagnet),
            style = QuantTextStyles.MonoMetric,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
      Box(
        modifier =
          Modifier
            .weight(1f)
            .background(palette.bearishContainer, RoundedCornerShape(12.dp))
            .padding(10.dp),
      ) {
        Column {
          Text(
            text = "INVALIDATION LEVEL",
            style = MaterialTheme.typography.labelSmall,
            color = palette.bearish,
          )
          Text(
            text = QuantConfluenceEngine.fmtUsd(analysis.invalidationLevel),
            style = QuantTextStyles.MonoMetric,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }

    // Key Trigger & Risk Warning
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(palette.surfaceElevated, RoundedCornerShape(12.dp))
          .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = "KEY TRIGGER: ${analysis.keyTrigger}",
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Row(verticalAlignment = Alignment.Top) {
        Icon(
          imageVector = Icons.Filled.Warning,
          contentDescription = "Trap Risk Warning",
          tint = palette.warning,
          modifier = Modifier.size(16.dp).padding(top = 2.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = analysis.riskWarning,
          style = MaterialTheme.typography.bodySmall,
          color = palette.warning,
        )
      }
    }
  }
}

@Composable
private fun PreRoundExecutionCard(
  plan: com.example.quant.PreRoundPlan,
  onLockBaseline: () -> Unit,
) {
  val palette = LocalQuantPalette.current
  Column(
    modifier =
      Modifier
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
        text = "PRE-ROUND EXECUTION PLAN",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      OutlinedButton(
        onClick = onLockBaseline,
        modifier = Modifier.testTag("lock_baseline_button"),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Lock,
          contentDescription = "Lock Baseline",
          modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text("Lock Baseline", style = MaterialTheme.typography.labelSmall)
      }
    }

    Text(
      text = "Base Case (${plan.baseCaseProb}%): ${plan.baseCasePath}",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
      text = "Invalidation (${plan.altCaseProb}%): ${plan.altInvalidation}",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      PlanMetricChip("LIMIT ZONE", plan.optimalLimitZone, palette.vwap, Modifier.weight(1.4f))
      PlanMetricChip("STOP", QuantConfluenceEngine.fmtUsd(plan.stopLoss), palette.bearish, Modifier.weight(0.8f))
      PlanMetricChip("TP", QuantConfluenceEngine.fmtUsd(plan.takeProfit), palette.bullish, Modifier.weight(0.8f))
    }
  }
}

@Composable
private fun InRoundAssessmentCard(
  assessment: com.example.quant.InRoundAssessment,
  baseline: com.example.quant.PreRoundBaseline?,
) {
  val palette = LocalQuantPalette.current
  val statusColor =
    when (assessment.statusCheck) {
      InRoundStatus.ON_TRACK -> palette.bullish
      InRoundStatus.MOMENTUM_FADING -> palette.warning
      InRoundStatus.TRAP_REVERSAL_DETECTED -> palette.bearish
    }
  val actionColor =
    when (assessment.adjustedAction) {
      InRoundAction.HOLD -> palette.bullish
      InRoundAction.HEDGE -> palette.warning
      InRoundAction.FLIP_BIAS, InRoundAction.EXIT_IMMEDIATELY -> palette.bearish
    }

  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
        .border(1.dp, statusColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "IN-ROUND LIVE CHECK",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Box(
        modifier =
          Modifier
            .background(statusColor.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
      ) {
        Text(
          text = assessment.statusCheck.label,
          style = MaterialTheme.typography.labelMedium,
          color = statusColor,
        )
      }
    }

    Text(
      text = assessment.orderFlowShift,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      PlanMetricChip(
        label = "ADJUSTED ACTION",
        value = assessment.adjustedAction.label,
        accent = actionColor,
        modifier = Modifier.weight(1f),
      )
      PlanMetricChip(
        label = "ROUND CLOSE TARGET",
        value = QuantConfluenceEngine.fmtUsd(assessment.updatedRoundCloseTarget),
        accent = palette.vwap,
        modifier = Modifier.weight(1f),
      )
    }

    if (baseline != null) {
      Text(
        text = "Baseline (${baseline.capturedAtLabel}): ${baseline.direction.label} ${baseline.probabilityPct}% from ${QuantConfluenceEngine.fmtUsd(baseline.referencePrice)}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun PlanMetricChip(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val palette = LocalQuantPalette.current
  Column(
    modifier =
      modifier
        .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
        .padding(horizontal = 10.dp, vertical = 8.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = value,
      style = QuantTextStyles.MonoCompact.copy(fontWeight = FontWeight.Bold),
      color = accent,
    )
  }
}

@Composable
private fun PillarBreakdownCard(pillars: List<PillarScore>) {
  val palette = LocalQuantPalette.current
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
        .border(1.dp, palette.border, RoundedCornerShape(16.dp))
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = "4-PILLAR CONFLUENCE BREAKDOWN",
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    pillars.forEach { pillar ->
      val color =
        when (pillar.signalState) {
          SignalState.BULLISH -> palette.bullish
          SignalState.BEARISH -> palette.bearish
          SignalState.NEUTRAL -> palette.warning
        }
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = pillar.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "${if (pillar.score >= 0) "+" else ""}${pillar.score}/${pillar.maxAbsScore}",
            style = QuantTextStyles.MonoCompact.copy(fontWeight = FontWeight.Bold),
            color = color,
          )
        }
        Text(
          text = pillar.detail,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun StrictReportCard(
  report: String,
  onCopyReport: () -> Unit,
  onSaveSnapshot: () -> Unit,
) {
  val palette = LocalQuantPalette.current
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
        .border(1.dp, palette.border, RoundedCornerShape(16.dp))
        .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "STRICT ANALYST OUTPUT",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "MARKDOWN",
        style = MaterialTheme.typography.labelSmall,
        color = palette.vwap,
      )
    }

    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(palette.surfaceElevated, RoundedCornerShape(12.dp))
          .padding(12.dp),
    ) {
      Text(
        text = report,
        style = QuantTextStyles.MonoCompact,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Button(
        onClick = onCopyReport,
        modifier = Modifier.weight(1f).testTag("copy_report_button"),
        colors = ButtonDefaults.buttonColors(containerColor = palette.bullish),
      ) {
        Icon(
          imageVector = Icons.Filled.ContentCopy,
          contentDescription = "Copy Report",
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Copy Report", style = MaterialTheme.typography.labelLarge)
      }

      OutlinedButton(
        onClick = onSaveSnapshot,
        modifier = Modifier.weight(1f).testTag("save_snapshot_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.BookmarkAdd,
          contentDescription = "Save Snapshot",
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Save Log", style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}
