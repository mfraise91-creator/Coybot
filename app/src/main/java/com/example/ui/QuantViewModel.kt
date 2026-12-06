package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.network.LiveFetchOutcome
import com.example.network.LiveMarketRepository
import com.example.quant.AnalysisSnapshotRecord
import com.example.quant.ExecutionMode
import com.example.quant.HigherTfBias
import com.example.quant.MacdSlope
import com.example.quant.MarketTelemetry
import com.example.quant.PreRoundBaseline
import com.example.quant.QuantAnalysisResult
import com.example.quant.QuantConfluenceEngine
import com.example.quant.QuantPresets
import com.example.quant.QuantScenarioPreset
import com.example.quant.TelemetryTextParser
import com.example.quant.Timeframe
import com.example.quant.WickRejection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab {
  TERMINAL,
  TELEMETRY,
  PLAYBOOK,
}

data class QuantUiState(
  val activeTab: AppTab = AppTab.TERMINAL,
  val isDarkTheme: Boolean = true,
  val telemetry: MarketTelemetry = QuantPresets.presets.first().telemetry,
  val analysis: QuantAnalysisResult = QuantConfluenceEngine.analyze(QuantPresets.presets.first().telemetry),
  val baseline: PreRoundBaseline? = null,
  val rawTelemetryInput: String = QuantPresets.defaultPreRoundText,
  val isFetchingLive: Boolean = false,
  val statusBanner: String? = null,
  val isBannerError: Boolean = false,
  val savedRecords: List<AnalysisSnapshotRecord> = emptyList(),
)

class QuantViewModel(
  private val liveRepository: LiveMarketRepository = LiveMarketRepository(),
) : ViewModel() {

  private val _uiState = MutableStateFlow(QuantUiState())
  val uiState: StateFlow<QuantUiState> = _uiState.asStateFlow()

  private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.US)

  init {
    // Capture initial Pre-Round baseline from the default $94,250 scenario
    val initialState = _uiState.value
    val initialBaseline = createBaseline(initialState.telemetry, initialState.analysis)
    _uiState.update {
      it.copy(
        baseline = initialBaseline,
        savedRecords =
          listOf(
            AnalysisSnapshotRecord(
              id = "init_snapshot",
              timestampLabel = "Session Open",
              telemetry = initialState.telemetry,
              result = initialState.analysis,
            ),
          ),
      )
    }
  }

  fun selectTab(tab: AppTab) {
    _uiState.update { it.copy(activeTab = tab) }
  }

  fun toggleTheme() {
    _uiState.update { it.copy(isDarkTheme = !it.isDarkTheme) }
  }

  fun dismissBanner() {
    _uiState.update { it.copy(statusBanner = null, isBannerError = false) }
  }

  fun setMode(mode: ExecutionMode) {
    updateTelemetry { it.copy(mode = mode) }
  }

  fun setTimeframe(timeframe: Timeframe) {
    updateTelemetry { it.copy(roundTimeframe = timeframe) }
  }

  fun applyPreset(preset: QuantScenarioPreset) {
    _uiState.update { state ->
      val result = QuantConfluenceEngine.analyze(preset.telemetry, state.baseline)
      state.copy(
        telemetry = preset.telemetry,
        analysis = result,
        statusBanner = "Loaded ${preset.title}",
        isBannerError = false,
        activeTab = AppTab.TERMINAL,
      )
    }
  }

  fun updateRawTelemetryInput(text: String) {
    _uiState.update { it.copy(rawTelemetryInput = text) }
  }

  fun parseAndApplyRawTelemetry() {
    _uiState.update { state ->
      val parsed = TelemetryTextParser.parse(state.rawTelemetryInput, state.telemetry)
      val result = QuantConfluenceEngine.analyze(parsed, state.baseline)
      state.copy(
        telemetry = parsed,
        analysis = result,
        statusBanner = "Parsed raw telemetry (${parsed.roundTimeframe.label} ${parsed.mode.label})",
        isBannerError = false,
        activeTab = AppTab.TERMINAL,
      )
    }
  }

  fun lockCurrentAsBaseline() {
    _uiState.update { state ->
      val baseline = createBaseline(state.telemetry, state.analysis)
      val updatedAnalysis = QuantConfluenceEngine.analyze(state.telemetry, baseline)
      state.copy(
        baseline = baseline,
        analysis = updatedAnalysis,
        statusBanner = "Pre-Round baseline locked at ${QuantConfluenceEngine.fmtUsd(baseline.referencePrice)}",
        isBannerError = false,
      )
    }
  }

  fun saveCurrentSnapshot() {
    _uiState.update { state ->
      val stamp = timeFormatter.format(Date())
      val record =
        AnalysisSnapshotRecord(
          id = "${System.currentTimeMillis()}",
          timestampLabel = stamp,
          telemetry = state.telemetry,
          result = state.analysis,
        )
      state.copy(
        savedRecords = (listOf(record) + state.savedRecords).take(20),
        statusBanner = "Snapshot saved ($stamp)",
        isBannerError = false,
      )
    }
  }

  fun loadSnapshot(record: AnalysisSnapshotRecord) {
    _uiState.update { state ->
      val result = QuantConfluenceEngine.analyze(record.telemetry, state.baseline)
      state.copy(
        telemetry = record.telemetry,
        analysis = result,
        activeTab = AppTab.TERMINAL,
        statusBanner = "Restored snapshot from ${record.timestampLabel}",
        isBannerError = false,
      )
    }
  }

  fun fetchLiveMarketData() {
    if (_uiState.value.isFetchingLive) return
    _uiState.update { it.copy(isFetchingLive = true, statusBanner = null, isBannerError = false) }
    viewModelScope.launch {
      val current = _uiState.value.telemetry
      when (val outcome = liveRepository.fetchLiveTelemetry(current)) {
        is LiveFetchOutcome.Success -> {
          _uiState.update { state ->
            val result = QuantConfluenceEngine.analyze(outcome.telemetry, state.baseline)
            state.copy(
              isFetchingLive = false,
              telemetry = outcome.telemetry,
              analysis = result,
              statusBanner = "Live synced: ${outcome.providerNote}",
              isBannerError = false,
            )
          }
        }
        is LiveFetchOutcome.Failure -> {
          _uiState.update {
            it.copy(
              isFetchingLive = false,
              statusBanner = outcome.message,
              isBannerError = true,
            )
          }
        }
      }
    }
  }

  fun updateTelemetry(transform: (MarketTelemetry) -> MarketTelemetry) {
    _uiState.update { state ->
      val next = transform(state.telemetry).copy(sourceLabel = "Custom Quant Inputs")
      val result = QuantConfluenceEngine.analyze(next, state.baseline)
      state.copy(telemetry = next, analysis = result)
    }
  }

  fun updateHigherTfBias(bias: HigherTfBias) = updateTelemetry { it.copy(higherTfBias = bias) }

  fun updateMacdSlope(slope: MacdSlope) = updateTelemetry { it.copy(macdSlope = slope) }

  fun updateWickRejection(wick: WickRejection) = updateTelemetry { it.copy(wickRejection = wick) }

  private fun createBaseline(
    telemetry: MarketTelemetry,
    analysis: QuantAnalysisResult,
  ): PreRoundBaseline =
    PreRoundBaseline(
      capturedAtLabel = timeFormatter.format(Date()),
      timeframe = telemetry.roundTimeframe,
      referencePrice = telemetry.currentPrice,
      direction = analysis.predictedDirection,
      probabilityPct = analysis.probabilityPct,
      confluenceScore = analysis.netConfluenceScore,
      targetMagnet = analysis.targetMagnet,
      invalidationLevel = analysis.invalidationLevel,
      futuresCvdM = telemetry.futuresCvdM,
      spotCvdM = telemetry.spotCvdM,
      oiChangePct = telemetry.oiChangePct,
    )
}
