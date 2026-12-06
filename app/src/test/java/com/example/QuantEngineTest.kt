package com.example

import com.example.network.IndicatorMath
import com.example.quant.DirectionCall
import com.example.quant.ExecutionMode
import com.example.quant.InRoundAction
import com.example.quant.InRoundStatus
import com.example.quant.PreRoundBaseline
import com.example.quant.QuantConfluenceEngine
import com.example.quant.QuantPresets
import com.example.quant.TelemetryTextParser
import com.example.quant.Timeframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuantEngineTest {

  @Test
  fun defaultPreRoundScenario_producesHighConfluenceUpPrediction() {
    val parsed = TelemetryTextParser.parse(QuantPresets.defaultPreRoundText)
    assertEquals(ExecutionMode.PRE_ROUND, parsed.mode)
    assertEquals(Timeframe.M15, parsed.roundTimeframe)
    assertEquals(94250.0, parsed.currentPrice, 0.01)
    assertEquals(94110.0, parsed.vwap, 0.01)
    assertEquals(94180.0, parsed.ema9, 0.01)
    assertEquals(94020.0, parsed.ema21, 0.01)
    assertEquals(61.5, parsed.rsi14, 0.01)
    assertEquals(1.8, parsed.oiChangePct, 0.01)
    assertEquals(14.0, parsed.futuresCvdM, 0.01)
    assertEquals(4.2, parsed.spotCvdM, 0.01)
    assertEquals(0.01, parsed.fundingRatePct, 0.001)
    assertEquals(94500.0, parsed.resistanceLevel, 0.01)
    assertEquals(94000.0, parsed.primarySupportLevel, 0.01)
    assertEquals(93800.0, parsed.secondarySupportLevel, 0.01)

    val result = QuantConfluenceEngine.analyze(parsed)
    assertEquals(DirectionCall.UP, result.predictedDirection)
    assertTrue("Expected confluence >= 7, got ${result.netConfluenceScore}", result.netConfluenceScore >= 7)
    assertEquals(94500.0, result.targetMagnet, 0.01)
    assertEquals(94000.0, result.invalidationLevel, 0.01)
    assertTrue(result.strictMarkdownReport.contains("MARKET SNAPSHOT & CONFLUENCE SCORE"))
    assertTrue(result.strictMarkdownReport.contains("PRE-ROUND PREDICTION"))
  }

  @Test
  fun inRoundPerpTrapScenario_detectsTrapOrFadeAgainstBullBaseline() {
    val bullBaseline =
      PreRoundBaseline(
        capturedAtLabel = "16:00:00",
        timeframe = Timeframe.M15,
        referencePrice = 94250.0,
        direction = DirectionCall.UP,
        probabilityPct = 76,
        confluenceScore = 8,
        targetMagnet = 94500.0,
        invalidationLevel = 94000.0,
        futuresCvdM = 14.0,
        spotCvdM = 4.2,
        oiChangePct = 1.8,
      )
    val trapTelemetry = QuantPresets.presets[1].telemetry
    val result = QuantConfluenceEngine.analyze(trapTelemetry, bullBaseline)
    val assess = result.inRoundAssessment!!
    assertTrue(
      assess.statusCheck == InRoundStatus.MOMENTUM_FADING ||
        assess.statusCheck == InRoundStatus.TRAP_REVERSAL_DETECTED,
    )
    assertTrue(
      assess.adjustedAction == InRoundAction.HEDGE ||
        assess.adjustedAction == InRoundAction.EXIT_IMMEDIATELY ||
        assess.adjustedAction == InRoundAction.FLIP_BIAS,
    )
  }

  @Test
  fun indicatorMath_computesRsiAndBollingerWithinBounds() {
    val closes = List(30) { i -> 94000.0 + i * 25.0 }
    val rsi = IndicatorMath.rsi14(closes)
    assertTrue(rsi > 85.0 && rsi <= 100.0)
    val (upper, lower) = IndicatorMath.bollingerBands(closes)
    assertTrue(upper > lower)
  }
}
