package com.example.quant

data class QuantScenarioPreset(
  val id: String,
  val title: String,
  val subtitle: String,
  val telemetry: MarketTelemetry,
)

object QuantPresets {
  val defaultPreRoundText = """
MODE: PRE-ROUND (15m Round)
Current BTC Price: $94,250 | VWAP: $94,110
15m Indicators: EMA 9 ($94,180) > EMA 21 ($94,020) | RSI(14): 61.5 | BB Upper: $94,400, Lower: $93,850
1H Trend: Higher highs, MACD histogram expanding positive
Derivatives (15m): OI +1.8% | Futures CVD: +14M | Spot CVD: +4.2M | Funding: +0.01%
Key Levels: Resistance at $94,500 (1H swing high), Support at $94,000 and $93,800. Watch for a breakout above $94,500 with high volume.
  """.trimIndent()

  val presets =
    listOf(
      QuantScenarioPreset(
        id = "pre_bull_breakout",
        title = "15m Pre-Round Breakout",
        subtitle = "$94,250 · Fresh Long Buildup + Spot Confirm",
        telemetry =
          MarketTelemetry(
            mode = ExecutionMode.PRE_ROUND,
            roundTimeframe = Timeframe.M15,
            currentPrice = 94250.0,
            vwap = 94110.0,
            ema9 = 94180.0,
            ema21 = 94020.0,
            rsi14 = 61.5,
            bbUpper = 94400.0,
            bbLower = 93850.0,
            higherTfBias = HigherTfBias.BULLISH_EXPANSION,
            macdSlope = MacdSlope.EXPANDING_POSITIVE,
            oiChangePct = 1.8,
            futuresCvdM = 14.0,
            spotCvdM = 4.2,
            fundingRatePct = 0.01,
            resistanceLevel = 94500.0,
            primarySupportLevel = 94000.0,
            secondarySupportLevel = 93800.0,
            keyTriggerNote = "Breakout above $94,500 with high volume",
            macroContextNote = "Short-term volatility fueled by upcoming macro news cycles.",
            sourceLabel = "Baseline Snapshot",
          ),
      ),
      QuantScenarioPreset(
        id = "in_round_trap",
        title = "In-Round Perp Bull Trap",
        subtitle = "$94,410 · Spot CVD Diverges Negative + Upper Wick",
        telemetry =
          MarketTelemetry(
            mode = ExecutionMode.IN_ROUND,
            roundTimeframe = Timeframe.M15,
            currentPrice = 94410.0,
            vwap = 94160.0,
            ema9 = 94240.0,
            ema21 = 94080.0,
            rsi14 = 71.8,
            bbUpper = 94420.0,
            bbLower = 93860.0,
            higherTfBias = HigherTfBias.BULLISH_NEUTRAL,
            macdSlope = MacdSlope.DECELERATING_POSITIVE,
            oiChangePct = -0.9,
            futuresCvdM = 19.5,
            spotCvdM = -5.8,
            fundingRatePct = 0.042,
            resistanceLevel = 94500.0,
            primarySupportLevel = 94150.0,
            secondarySupportLevel = 93900.0,
            keyTriggerNote = "Failure to hold $94,400 upper BB triggers VWAP mean-reversion flush",
            macroContextNote = "Spot selling into perp long chase signals liquidity trap near resistance.",
            wickRejection = WickRejection.UPPER_BB_VWAP_REJECTION,
            roundProgressPct = 65,
            sourceLabel = "Trap Reversal Scenario",
          ),
      ),
      QuantScenarioPreset(
        id = "bear_breakdown",
        title = "15m Bearish Breakdown",
        subtitle = "$93,680 · Fresh Short Buildup + Negative Spot",
        telemetry =
          MarketTelemetry(
            mode = ExecutionMode.PRE_ROUND,
            roundTimeframe = Timeframe.M15,
            currentPrice = 93680.0,
            vwap = 93920.0,
            ema9 = 93760.0,
            ema21 = 93980.0,
            rsi14 = 36.2,
            bbUpper = 94210.0,
            bbLower = 93580.0,
            higherTfBias = HigherTfBias.BEARISH_EXPANSION,
            macdSlope = MacdSlope.EXPANDING_NEGATIVE,
            oiChangePct = 2.4,
            futuresCvdM = -16.5,
            spotCvdM = -6.1,
            fundingRatePct = -0.008,
            resistanceLevel = 93950.0,
            primarySupportLevel = 93400.0,
            secondarySupportLevel = 93100.0,
            keyTriggerNote = "Breakdown below $93,580 lower BB targets $93,400 sweep",
            macroContextNote = "1H lower lows aligned with fresh short open interest expansion.",
            sourceLabel = "Bear Breakdown Scenario",
          ),
      ),
      QuantScenarioPreset(
        id = "bb_squeeze_chop",
        title = "BB Compression Chop",
        subtitle = "$94,080 · 0.34% Squeeze + Balanced Flow",
        telemetry =
          MarketTelemetry(
            mode = ExecutionMode.PRE_ROUND,
            roundTimeframe = Timeframe.M15,
            currentPrice = 94080.0,
            vwap = 94070.0,
            ema9 = 94090.0,
            ema21 = 94065.0,
            rsi14 = 50.4,
            bbUpper = 94240.0,
            bbLower = 93920.0,
            higherTfBias = HigherTfBias.NEUTRAL_RANGE,
            macdSlope = MacdSlope.FLAT_CROSSOVER,
            oiChangePct = 0.2,
            futuresCvdM = 1.1,
            spotCvdM = -0.3,
            fundingRatePct = 0.01,
            resistanceLevel = 94280.0,
            primarySupportLevel = 93900.0,
            secondarySupportLevel = 93720.0,
            keyTriggerNote = "Wait for 15m candle close outside $93,920–$94,240 squeeze",
            macroContextNote = "Volatility compression ahead of session open; avoid mid-range chop.",
            sourceLabel = "Volatility Squeeze Scenario",
          ),
      ),
    )
}
