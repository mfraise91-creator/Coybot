package com.example.quant

enum class ExecutionMode(val label: String) {
  PRE_ROUND("PRE-ROUND"),
  IN_ROUND("IN-ROUND"),
}

enum class Timeframe(val label: String, val binanceInterval: String) {
  M1("1m", "1m"),
  M5("5m", "5m"),
  M15("15m", "15m"),
  H1("1H", "1h"),
  H4("4H", "4h"),
}

enum class HigherTfBias(val label: String) {
  BULLISH_EXPANSION("Bullish Higher Highs"),
  BULLISH_NEUTRAL("Constructive Uptrend"),
  NEUTRAL_RANGE("Range / Equilibrium"),
  BEARISH_NEUTRAL("Weakening Structure"),
  BEARISH_EXPANSION("Bearish Lower Lows"),
}

enum class MacdSlope(val label: String) {
  EXPANDING_POSITIVE("MACD Expanding +"),
  DECELERATING_POSITIVE("MACD Fading +"),
  FLAT_CROSSOVER("MACD Flat / Cross"),
  DECELERATING_NEGATIVE("MACD Fading -"),
  EXPANDING_NEGATIVE("MACD Expanding -"),
}

enum class WickRejection(val label: String) {
  NONE("No Extremes Rejection"),
  UPPER_BB_VWAP_REJECTION("Upper BB / Resistance Wick Rejection"),
  LOWER_BB_VWAP_REJECTION("Lower BB / VWAP Wick Bounce"),
}

enum class SignalState {
  BULLISH,
  BEARISH,
  NEUTRAL,
}

enum class DirectionCall(val label: String) {
  UP("UP"),
  DOWN("DOWN"),
  CHOP("CHOP"),
}

enum class DirectionalBiasLabel(val label: String) {
  BULLISH("BULLISH"),
  BEARISH("BEARISH"),
  NEUTRAL_RANGE("NEUTRAL-RANGE"),
}

enum class InRoundStatus(val label: String) {
  ON_TRACK("ON TRACK"),
  MOMENTUM_FADING("MOMENTUM FADING"),
  TRAP_REVERSAL_DETECTED("TRAP REVERSAL DETECTED"),
}

enum class InRoundAction(val label: String) {
  HOLD("HOLD"),
  HEDGE("HEDGE"),
  FLIP_BIAS("FLIP BIAS"),
  EXIT_IMMEDIATELY("EXIT IMMEDIATELY"),
}

data class MarketTelemetry(
  val mode: ExecutionMode = ExecutionMode.PRE_ROUND,
  val roundTimeframe: Timeframe = Timeframe.M15,
  val currentPrice: Double = 94250.0,
  val vwap: Double = 94110.0,
  val ema9: Double = 94180.0,
  val ema21: Double = 94020.0,
  val rsi14: Double = 61.5,
  val bbUpper: Double = 94400.0,
  val bbLower: Double = 93850.0,
  val higherTfBias: HigherTfBias = HigherTfBias.BULLISH_EXPANSION,
  val macdSlope: MacdSlope = MacdSlope.EXPANDING_POSITIVE,
  val higherTfSummary: String = "Higher highs, MACD histogram expanding positive",
  val oiChangePct: Double = 1.8,
  val futuresCvdM: Double = 14.0,
  val spotCvdM: Double = 4.2,
  val fundingRatePct: Double = 0.01,
  val resistanceLevel: Double = 94500.0,
  val primarySupportLevel: Double = 94000.0,
  val secondarySupportLevel: Double = 93800.0,
  val keyTriggerNote: String = "Breakout above $94,500 with high volume",
  val macroContextNote: String =
    "Short-term volatility fueled by upcoming macro news cycles.",
  val wickRejection: WickRejection = WickRejection.NONE,
  val roundProgressPct: Int = 50,
  val sourceLabel: String = "Baseline Snapshot",
)

data class PreRoundBaseline(
  val capturedAtLabel: String,
  val timeframe: Timeframe,
  val referencePrice: Double,
  val direction: DirectionCall,
  val probabilityPct: Int,
  val confluenceScore: Int,
  val targetMagnet: Double,
  val invalidationLevel: Double,
  val futuresCvdM: Double,
  val spotCvdM: Double,
  val oiChangePct: Double,
)

data class PillarScore(
  val title: String,
  val score: Int,
  val maxAbsScore: Int,
  val detail: String,
  val signalState: SignalState,
)

data class PreRoundPlan(
  val baseCaseProb: Int,
  val baseCasePath: String,
  val altCaseProb: Int,
  val altInvalidation: String,
  val optimalLimitZone: String,
  val stopLoss: Double,
  val takeProfit: Double,
)

data class InRoundAssessment(
  val statusCheck: InRoundStatus,
  val orderFlowShift: String,
  val adjustedAction: InRoundAction,
  val updatedRoundCloseTarget: Double,
)

data class QuantAnalysisResult(
  val mode: ExecutionMode,
  val structureSummary: String,
  val momentumSummary: String,
  val orderFlowSummary: String,
  val netConfluenceScore: Int,
  val biasLabel: DirectionalBiasLabel,
  val predictedDirection: DirectionCall,
  val probabilityPct: Int,
  val targetMagnet: Double,
  val invalidationLevel: Double,
  val keyTrigger: String,
  val riskWarning: String,
  val tradeRationale: String,
  val pillarScores: List<PillarScore>,
  val squeezeMechanicLabel: String,
  val bbWidthPct: Double,
  val bbPercentB: Double,
  val vwapDeltaPct: Double,
  val preRoundPlan: PreRoundPlan?,
  val inRoundAssessment: InRoundAssessment?,
  val strictMarkdownReport: String,
)

data class AnalysisSnapshotRecord(
  val id: String,
  val timestampLabel: String,
  val telemetry: MarketTelemetry,
  val result: QuantAnalysisResult,
)
