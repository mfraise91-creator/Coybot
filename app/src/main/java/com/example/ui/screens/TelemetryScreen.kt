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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.quant.HigherTfBias
import com.example.quant.MacdSlope
import com.example.quant.MarketTelemetry
import com.example.quant.QuantConfluenceEngine
import com.example.quant.QuantPresets
import com.example.quant.QuantScenarioPreset
import com.example.quant.WickRejection
import com.example.ui.QuantUiState
import com.example.ui.theme.LocalQuantPalette
import com.example.ui.theme.QuantTextStyles
import kotlin.math.roundToInt

@Composable
fun TelemetryScreen(
  state: QuantUiState,
  onApplyPreset: (QuantScenarioPreset) -> Unit,
  onFetchLive: () -> Unit,
  onRawTextChange: (String) -> Unit,
  onParseRawText: () -> Unit,
  onUpdateTelemetry: ((MarketTelemetry) -> MarketTelemetry) -> Unit,
  onUpdateHigherTfBias: (HigherTfBias) -> Unit,
  onUpdateMacdSlope: (MacdSlope) -> Unit,
  onUpdateWickRejection: (WickRejection) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalQuantPalette.current
  val t = state.telemetry

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Live Feed Action + Quick Scenarios
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = onFetchLive,
          enabled = !state.isFetchingLive,
          modifier = Modifier.fillMaxWidth().testTag("fetch_live_telemetry_button"),
          colors = ButtonDefaults.buttonColors(containerColor = palette.vwap),
        ) {
          if (state.isFetchingLive) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onSecondary,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.CloudDownload,
              contentDescription = "Fetch Live Market Data",
              modifier = Modifier.size(18.dp),
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = if (state.isFetchingLive) "Syncing Binance / Coinbase Feed..." else "Fetch Live BTC/USDT Market Data",
            style = MaterialTheme.typography.labelLarge,
          )
        }

        Text(
          text = "SCENARIO PRESETS",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          items(QuantPresets.presets, key = { it.id }) { preset ->
            Column(
              modifier =
                Modifier
                  .width(220.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(MaterialTheme.colorScheme.surface)
                  .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                  .clickable { onApplyPreset(preset) }
                  .testTag("preset_${preset.id}")
                  .padding(12.dp),
            ) {
              Text(
                text = preset.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    // Raw Telemetry Paste & Parse Block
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
          text = "RAW TELEMETRY PARSER",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = state.rawTelemetryInput,
          onValueChange = onRawTextChange,
          modifier = Modifier.fillMaxWidth().testTag("raw_telemetry_input"),
          textStyle = QuantTextStyles.MonoCompact,
          minLines = 5,
          maxLines = 8,
          label = { Text("Paste BTC/USDT indicator & derivatives block") },
        )
        OutlinedButton(
          onClick = onParseRawText,
          modifier = Modifier.fillMaxWidth().testTag("parse_raw_telemetry_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.AutoFixHigh,
            contentDescription = "Parse Raw Telemetry",
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Parse & Compute Confluence", style = MaterialTheme.typography.labelLarge)
        }
      }
    }

    // Price, VWAP & EMA Controls
    item {
      SectionCard(title = "PRICE, VWAP & EMAS") {
        PriceStepperRow(
          label = "BTC Price",
          value = t.currentPrice,
          step = 50.0,
          onChange = { v -> onUpdateTelemetry { it.copy(currentPrice = v) } },
          tag = "stepper_btc_price",
        )
        PriceStepperRow(
          label = "Session VWAP",
          value = t.vwap,
          step = 25.0,
          onChange = { v -> onUpdateTelemetry { it.copy(vwap = v) } },
          tag = "stepper_vwap",
        )
        PriceStepperRow(
          label = "EMA 9",
          value = t.ema9,
          step = 25.0,
          onChange = { v -> onUpdateTelemetry { it.copy(ema9 = v) } },
          tag = "stepper_ema9",
        )
        PriceStepperRow(
          label = "EMA 21",
          value = t.ema21,
          step = 25.0,
          onChange = { v -> onUpdateTelemetry { it.copy(ema21 = v) } },
          tag = "stepper_ema21",
        )
      }
    }

    // Momentum & Volatility Controls
    item {
      SectionCard(title = "MOMENTUM, RSI & BOLLINGER BANDS") {
        Column {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("RSI (14)", style = MaterialTheme.typography.bodyMedium)
            Text(
              text = QuantConfluenceEngine.fmtDecimal(t.rsi14),
              style = QuantTextStyles.MonoCompact.copy(fontWeight = FontWeight.Bold),
              color =
                when {
                  t.rsi14 >= 70.0 -> palette.bearish
                  t.rsi14 <= 30.0 -> palette.bullish
                  else -> palette.vwap
                },
            )
          }
          Slider(
            value = t.rsi14.toFloat(),
            onValueChange = { v -> onUpdateTelemetry { it.copy(rsi14 = v.toDouble()) } },
            valueRange = 15f..85f,
            colors = SliderDefaults.colors(thumbColor = palette.vwap, activeTrackColor = palette.vwap),
            modifier = Modifier.testTag("slider_rsi14"),
          )
        }

        PriceStepperRow(
          label = "BB Upper",
          value = t.bbUpper,
          step = 50.0,
          onChange = { v -> onUpdateTelemetry { it.copy(bbUpper = v) } },
          tag = "stepper_bb_upper",
        )
        PriceStepperRow(
          label = "BB Lower",
          value = t.bbLower,
          step = 50.0,
          onChange = { v -> onUpdateTelemetry { it.copy(bbLower = v) } },
          tag = "stepper_bb_lower",
        )

        Text(
          text = "1H Anchor Bias",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ChipWrapRow(
          items = HigherTfBias.entries,
          selected = t.higherTfBias,
          labelOf = { it.label },
          onSelect = onUpdateHigherTfBias,
        )

        Text(
          text = "1H MACD Histogram Slope",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ChipWrapRow(
          items = MacdSlope.entries,
          selected = t.macdSlope,
          labelOf = { it.label },
          onSelect = onUpdateMacdSlope,
        )
      }
    }

    // Derivatives & Squeeze Filter Controls
    item {
      SectionCard(title = "DERIVATIVES & ORDER-FLOW MECHANICS") {
        DecimalSliderRow(
          label = "OI Change (%)",
          valueText = QuantConfluenceEngine.fmtSignedPct(t.oiChangePct),
          value = t.oiChangePct.toFloat(),
          range = -6f..6f,
          onChange = { v -> onUpdateTelemetry { it.copy(oiChangePct = (v * 10).roundToInt() / 10.0) } },
          tag = "slider_oi",
        )
        DecimalSliderRow(
          label = "Futures CVD (\$M)",
          valueText = QuantConfluenceEngine.fmtCvd(t.futuresCvdM),
          value = t.futuresCvdM.toFloat(),
          range = -40f..40f,
          onChange = { v -> onUpdateTelemetry { it.copy(futuresCvdM = (v * 10).roundToInt() / 10.0) } },
          tag = "slider_futures_cvd",
        )
        DecimalSliderRow(
          label = "Spot CVD (\$M)",
          valueText = QuantConfluenceEngine.fmtCvd(t.spotCvdM),
          value = t.spotCvdM.toFloat(),
          range = -25f..25f,
          onChange = { v -> onUpdateTelemetry { it.copy(spotCvdM = (v * 10).roundToInt() / 10.0) } },
          tag = "slider_spot_cvd",
        )
        DecimalSliderRow(
          label = "Funding Rate (%)",
          valueText = QuantConfluenceEngine.fmtSignedPct(t.fundingRatePct, 3),
          value = t.fundingRatePct.toFloat(),
          range = -0.08f..0.08f,
          onChange = { v -> onUpdateTelemetry { it.copy(fundingRatePct = (v * 1000).roundToInt() / 1000.0) } },
          tag = "slider_funding",
        )

        Text(
          text = "Intra-Round Wick Rejection",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ChipWrapRow(
          items = WickRejection.entries,
          selected = t.wickRejection,
          labelOf = { it.label },
          onSelect = onUpdateWickRejection,
        )
      }
    }

    // Key Levels Controls
    item {
      SectionCard(title = "KEY STRUCTURAL LEVELS") {
        PriceStepperRow(
          label = "Resistance (1H Swing High)",
          value = t.resistanceLevel,
          step = 50.0,
          onChange = { v -> onUpdateTelemetry { it.copy(resistanceLevel = v) } },
          tag = "stepper_resistance",
        )
        PriceStepperRow(
          label = "Primary Support",
          value = t.primarySupportLevel,
          step = 50.0,
          onChange = { v -> onUpdateTelemetry { it.copy(primarySupportLevel = v) } },
          tag = "stepper_support_1",
        )
        PriceStepperRow(
          label = "Secondary Support",
          value = t.secondarySupportLevel,
          step = 50.0,
          onChange = { v -> onUpdateTelemetry { it.copy(secondarySupportLevel = v) } },
          tag = "stepper_support_2",
        )
      }
    }
  }
}

@Composable
private fun SectionCard(
  title: String,
  content: @Composable () -> Unit,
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
    Text(
      text = title,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    content()
  }
}

@Composable
private fun PriceStepperRow(
  label: String,
  value: Double,
  step: Double,
  onChange: (Double) -> Unit,
  tag: String,
) {
  val palette = LocalQuantPalette.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      IconButton(
        onClick = { onChange((value - step).coerceAtLeast(1000.0)) },
        modifier =
          Modifier
            .minimumInteractiveComponentSize()
            .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
            .testTag("${tag}_dec"),
      ) {
        Icon(Icons.Filled.Remove, contentDescription = "Decrease $label")
      }
      Text(
        text = QuantConfluenceEngine.fmtUsd(value),
        style = QuantTextStyles.MonoCompact.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = 6.dp),
      )
      IconButton(
        onClick = { onChange(value + step) },
        modifier =
          Modifier
            .minimumInteractiveComponentSize()
            .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
            .testTag("${tag}_inc"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = "Increase $label")
      }
    }
  }
}

@Composable
private fun DecimalSliderRow(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onChange: (Float) -> Unit,
  tag: String,
) {
  val palette = LocalQuantPalette.current
  Column {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(label, style = MaterialTheme.typography.bodyMedium)
      Text(
        text = valueText,
        style = QuantTextStyles.MonoCompact.copy(fontWeight = FontWeight.Bold),
        color = palette.vwap,
      )
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onChange,
      valueRange = range,
      colors = SliderDefaults.colors(thumbColor = palette.vwap, activeTrackColor = palette.vwap),
      modifier = Modifier.testTag(tag),
    )
  }
}

@Composable
private fun <T> ChipWrapRow(
  items: List<T>,
  selected: T,
  labelOf: (T) -> String,
  onSelect: (T) -> Unit,
) {
  val palette = LocalQuantPalette.current
  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    items(items) { item ->
      val isSelected = item == selected
      Box(
        modifier =
          Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) palette.bullishContainer else palette.surfaceElevated)
            .border(
              1.dp,
              if (isSelected) palette.bullish else palette.border,
              RoundedCornerShape(10.dp),
            )
            .clickable { onSelect(item) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = labelOf(item),
          style = MaterialTheme.typography.labelMedium,
          color = if (isSelected) palette.bullish else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
