package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.quant.AnalysisSnapshotRecord
import com.example.quant.DirectionCall
import com.example.quant.QuantConfluenceEngine
import com.example.ui.QuantUiState
import com.example.ui.theme.LocalQuantPalette
import com.example.ui.theme.QuantTextStyles

@Composable
fun PlaybookScreen(
  state: QuantUiState,
  onLoadSnapshot: (AnalysisSnapshotRecord) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalQuantPalette.current

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Active Pre-Round Baseline Card
    item {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = "Active Pre-Round Baseline",
            tint = palette.vwap,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "ACTIVE PRE-ROUND BASELINE",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        val b = state.baseline
        if (b != null) {
          Text(
            text = "${b.direction.label} (${b.probabilityPct}%) · ${QuantConfluenceEngine.fmtScore(b.confluenceScore)} @ ${QuantConfluenceEngine.fmtUsd(b.referencePrice)}",
            style = QuantTextStyles.MonoMetric,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Captured ${b.capturedAtLabel} (${b.timeframe.label}) · Target ${QuantConfluenceEngine.fmtUsd(b.targetMagnet)} | Invalidation ${QuantConfluenceEngine.fmtUsd(b.invalidationLevel)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "Baseline Flow: OI ${QuantConfluenceEngine.fmtSignedPct(b.oiChangePct)} · Fut CVD ${QuantConfluenceEngine.fmtCvd(b.futuresCvdM)} · Spot CVD ${QuantConfluenceEngine.fmtCvd(b.spotCvdM)}",
            style = QuantTextStyles.MonoCompact,
            color = palette.vwap,
          )
        } else {
          Text(
            text = "No Pre-Round baseline locked yet. Lock one from Terminal to benchmark Mode 2 In-Round order-flow shifts.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // Session Snapshot Log Header
    item {
      Text(
        text = "SESSION SNAPSHOT LOG (TAP TO RESTORE)",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    if (state.savedRecords.isEmpty()) {
      item {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
              .border(1.dp, palette.border, RoundedCornerShape(16.dp))
              .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            imageVector = Icons.Filled.History,
            contentDescription = "No saved snapshots",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(32.dp),
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "Save round snapshots from the Terminal tab to compare Pre-Round vs In-Round shifts.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      items(state.savedRecords, key = { it.id }) { record ->
        val dirColor =
          when (record.result.predictedDirection) {
            DirectionCall.UP -> palette.bullish
            DirectionCall.DOWN -> palette.bearish
            DirectionCall.CHOP -> palette.warning
          }
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(MaterialTheme.colorScheme.surface)
              .border(1.dp, palette.border, RoundedCornerShape(14.dp))
              .clickable { onLoadSnapshot(record) }
              .testTag("snapshot_item_${record.id}")
              .padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${record.result.mode.label} · ${record.telemetry.roundTimeframe.label} · ${record.timestampLabel}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "${QuantConfluenceEngine.fmtUsd(record.telemetry.currentPrice)} · ${record.result.squeezeMechanicLabel}",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Box(
            modifier =
              Modifier
                .background(dirColor.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Text(
              text = "${record.result.predictedDirection.label} ${record.result.probabilityPct}%",
              style = QuantTextStyles.MonoCompact.copy(fontWeight = FontWeight.Bold),
              color = dirColor,
            )
          }
        }
      }
    }

    // 4-Pillar Analytical Framework Reference
    item {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "CONFLUENCE ENGINE RUBRIC",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RubricRow(
          title = "1. Trend Alignment (±3)",
          body = "EMA 9 vs EMA 21 on execution timeframe, Price vs Session VWAP, and 1H/4H swing structure.",
        )
        RubricRow(
          title = "2. Momentum & Volatility (±3)",
          body = "RSI(14) regime (>70 exhaustion / <30 oversold), MACD histogram slope, and Bollinger Band width/%B.",
        )
        RubricRow(
          title = "3. Squeeze Filter (±3)",
          body = "Rising Price + Rising OI = Fresh Longs; Rising Price + Falling OI = Short Squeeze fade risk; Spot vs Futures CVD confirmation; extreme Funding crowding.",
        )
        RubricRow(
          title = "4. Key Structure (±1)",
          body = "Proximity to 1H swing highs/lows, VWAP/FVG magnets, and round-number liquidity zones.",
        )
      }
    }
  }
}

@Composable
private fun RubricRow(title: String, body: String) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
      text = body,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
