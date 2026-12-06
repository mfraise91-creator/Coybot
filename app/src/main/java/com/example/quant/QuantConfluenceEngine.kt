package com.example.quant

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object QuantConfluenceEngine {

  fun analyze(
    telemetry: MarketTelemetry,
    baseline: PreRoundBaseline? = null,
  ): QuantAnalysisResult {
    val price = telemetry.currentPrice.coerceAtLeast(1.0)
    val vwap = telemetry.vwap.coerceAtLeast(1.0)
    val ema9 = telemetry.ema9.coerceAtLeast(1.0)
    val ema21 = telemetry.ema21.coerceAtLeast(1.0)
    val bbUpper = max(telemetry.bbUpper, telemetry.bbLower + 10.0)
    val bbLower = min(telemetry.bbLower, bbUpper - 10.0)
    val bbMid = (bbUpper + bbLower) / 2.0
    val bbWidthPct = ((bbUpper - bbLower) / bbMid) * 100.0
    val bbPercentB = ((price - bbLower) / (bbUpper - bbLower)).coerceIn(-0.5, 1.5)
    val vwapDeltaPct = ((price - vwap) / vwap) * 100.0
    val emaSpreadPct = ((ema9 - ema21) / ema21) * 100.0

    // Pillar 1: Multi-Timeframe Trend Alignment (-3..+3)
    var trendScore = 0
    if (ema9 > ema21 && price > ema9) {
      trendScore += 1
    } else if (ema9 < ema21 && price < ema9) {
      trendScore -= 1
    }
    if (price > vwap) {
      trendScore += 1
    } else if (price < vwap) {
      trendScore -= 1
    }
    trendScore +=
      when (telemetry.higherTfBias) {
        HigherTfBias.BULLISH_EXPANSION -> 1
        HigherTfBias.BULLISH_NEUTRAL -> if (ema9 >= ema21) 1 else 0
        HigherTfBias.NEUTRAL_RANGE -> 0
        HigherTfBias.BEARISH_NEUTRAL -> if (ema9 <= ema21) -1 else 0
        HigherTfBias.BEARISH_EXPANSION -> -1
      }
    trendScore = trendScore.coerceIn(-3, 3)

    // Pillar 2: Momentum & Volatility (-3..+3)
    var momentumScore = 0
    val rsi = telemetry.rsi14.coerceIn(0.0, 100.0)
    momentumScore +=
      when {
        rsi in 55.0..69.9 -> 1
        rsi >= 70.0 && telemetry.macdSlope == MacdSlope.EXPANDING_POSITIVE -> 0 // Overbought caution
        rsi >= 70.0 -> -1 // Exhaustion fade risk
        rsi in 30.1..45.0 -> -1
        rsi <= 30.0 && telemetry.macdSlope == MacdSlope.EXPANDING_NEGATIVE -> 0 // Oversold bounce risk
        rsi <= 30.0 -> 1
        else -> 0
      }

    momentumScore +=
      when (telemetry.macdSlope) {
        MacdSlope.EXPANDING_POSITIVE -> 1
        MacdSlope.DECELERATING_POSITIVE -> 0
        MacdSlope.FLAT_CROSSOVER -> 0
        MacdSlope.DECELERATING_NEGATIVE -> 0
        MacdSlope.EXPANDING_NEGATIVE -> -1
      }

    // BB volatility & band location
    momentumScore +=
      when {
        bbPercentB in 0.55..0.92 && ema9 > ema21 -> 1
        bbPercentB in 0.08..0.45 && ema9 < ema21 -> -1
        bbPercentB > 1.0 && rsi >= 72.0 -> -1
        bbPercentB < 0.0 && rsi <= 28.0 -> 1
        else -> 0
      }

    if (telemetry.wickRejection == WickRejection.UPPER_BB_VWAP_REJECTION) {
      momentumScore -= 1
    } else if (telemetry.wickRejection == WickRejection.LOWER_BB_VWAP_REJECTION) {
      momentumScore += 1
    }
    momentumScore = momentumScore.coerceIn(-3, 3)

    // Pillar 3: Derivatives & Order-Flow Squeeze Filter (-3..+3)
    var orderFlowScore = 0
    val priceUpBias = price >= vwap || ema9 >= ema21
    val oiUp = telemetry.oiChangePct >= 0.5
    val oiDown = telemetry.oiChangePct <= -0.5

    val squeezeMechanicLabel =
      when {
        priceUpBias && oiUp -> "Fresh Long Buildup"
        priceUpBias && oiDown -> "Short Squeeze (Fade Risk)"
        !priceUpBias && oiUp -> "Fresh Short Buildup"
        !priceUpBias && oiDown -> "Long Liquidation Flush"
        else -> "Balanced Open Interest"
      }

    orderFlowScore +=
      when {
        priceUpBias && oiUp -> 1
        priceUpBias && oiDown -> 0 // Short squeeze prone to sharp fade
        !priceUpBias && oiUp -> -1
        !priceUpBias && oiDown -> 0 // Flush nearing exhaustion
        else -> 0
      }

    // Spot vs Futures CVD Confirmation
    val futCvd = telemetry.futuresCvdM
    val spotCvd = telemetry.spotCvdM
    val hasSpotBullConfirm = futCvd > 1.0 && spotCvd > 1.0
    val hasSpotBearConfirm = futCvd < -1.0 && spotCvd < -1.0
    val bullCvdDivergence = futCvd > 3.0 && spotCvd <= -0.5
    val bearCvdDivergence = futCvd < -3.0 && spotCvd >= 0.5

    orderFlowScore +=
      when {
        hasSpotBullConfirm -> 2
        hasSpotBearConfirm -> -2
        bullCvdDivergence -> -1 // Perp trap above spot selling
        bearCvdDivergence -> 1 // Perp shorting absorbed by spot bid
        futCvd > 2.0 && spotCvd >= 0.0 -> 1
        futCvd < -2.0 && spotCvd <= 0.0 -> -1
        else -> 0
      }

    // Funding crowding adjustment
    if (telemetry.fundingRatePct >= 0.035 && priceUpBias) {
      orderFlowScore -= 1 // Over-leveraged long crowding
    } else if (telemetry.fundingRatePct <= -0.025 && !priceUpBias) {
      orderFlowScore += 1 // Over-crowded shorts squeeze fuel
    }
    orderFlowScore = orderFlowScore.coerceIn(-3, 3)

    // Pillar 4: Market Structure & Key Levels (-1..+1)
    val resistance = max(telemetry.resistanceLevel, price + 25.0)
    val primarySupport = min(telemetry.primarySupportLevel, price - 25.0)
    val secondarySupport = min(telemetry.secondarySupportLevel, primarySupport - 50.0)
    val distToRes = resistance - price
    val distToSup = price - primarySupport

    val structureScore =
      when {
        price > vwap && distToSup <= distToRes * 1.4 && ema9 >= ema21 -> 1
        price < vwap && distToRes <= distToSup * 1.4 && ema9 <= ema21 -> -1
        distToRes < (resistance - primarySupport) * 0.12 && !hasSpotBullConfirm -> -1
        distToSup < (resistance - primarySupport) * 0.12 && !hasSpotBearConfirm -> 1
        else -> if (trendScore > 0) 1 else if (trendScore < 0) -1 else 0
      }.coerceIn(-1, 1)

    val netScore = (trendScore + momentumScore + orderFlowScore + structureScore).coerceIn(-10, 10)

    val biasLabel =
      when {
        netScore >= 3 -> DirectionalBiasLabel.BULLISH
        netScore <= -3 -> DirectionalBiasLabel.BEARISH
        else -> DirectionalBiasLabel.NEUTRAL_RANGE
      }

    val predictedDirection =
      when {
        netScore >= 3 -> DirectionCall.UP
        netScore <= -3 -> DirectionCall.DOWN
        else -> DirectionCall.CHOP
      }

    // Calibrated probability (50% base + 3.25% per score point, bounded 51..88%)
    val rawProb = (50.0 + abs(netScore) * 3.25).roundToInt().coerceIn(51, 88)
    val probabilityPct =
      if (predictedDirection == DirectionCall.CHOP) {
        (54 + (2 - abs(netScore)) * 4).coerceIn(50, 64)
      } else {
        rawProb
      }

    // Target Magnet & Invalidation Level
    val targetMagnet =
      when (predictedDirection) {
        DirectionCall.UP -> resistance
        DirectionCall.DOWN -> primarySupport
        DirectionCall.CHOP -> vwap
      }

    val invalidationLevel =
      when (predictedDirection) {
        DirectionCall.UP -> primarySupport
        DirectionCall.DOWN -> resistance
        DirectionCall.CHOP -> secondarySupport
      }

    // Mathematical 1-line Pillar Summaries
    val structureSummary = buildString {
      append("Price ${fmtUsd(price)} ")
      append(if (price >= vwap) ">" else "<")
      append(" VWAP ${fmtUsd(vwap)} (${fmtSignedPct(vwapDeltaPct)}); ")
      append("EMA9 ${fmtUsd(ema9)} ")
      append(if (ema9 >= ema21) ">" else "<")
      append(" EMA21 ${fmtUsd(ema21)} (${fmtSignedPct(emaSpreadPct)})")
    }

    val bbRegime = if (bbWidthPct < 0.70) "tight squeeze" else "band expansion"
    val momentumSummary =
      "RSI(14) ${fmtDecimal(rsi)} | ${telemetry.macdSlope.label} | BB ${fmtDecimal(bbWidthPct)}% width ($bbRegime, %B ${fmtDecimal(bbPercentB)})"

    val orderFlowSummary =
      "$squeezeMechanicLabel: OI ${fmtSignedPct(telemetry.oiChangePct)} | Fut CVD ${fmtCvd(futCvd)} | Spot CVD ${fmtCvd(spotCvd)} | Fund ${fmtSignedPct(telemetry.fundingRatePct, 3)}"

    // Risk Warning Selection
    val riskWarning =
      when {
        bullCvdDivergence ->
          "Negative Spot CVD (${fmtCvd(spotCvd)}) divergence vs. positive Futures CVD (${fmtCvd(futCvd)})—watch for bull trap above VWAP ${fmtUsd(vwap)}."
        bearCvdDivergence ->
          "Positive Spot CVD (${fmtCvd(spotCvd)}) absorption against perp shorts—high short-squeeze snapback risk."
        priceUpBias && oiDown ->
          "Rising price on falling OI (${fmtSignedPct(telemetry.oiChangePct)}) signals short-covering squeeze prone to sharp fade."
        telemetry.fundingRatePct >= 0.035 ->
          "Elevated positive funding (${fmtSignedPct(telemetry.fundingRatePct, 3)}) creates long-liquidation cascade risk on VWAP loss."
        telemetry.fundingRatePct <= -0.025 ->
          "Crowded negative funding (${fmtSignedPct(telemetry.fundingRatePct, 3)}) risks violent short squeeze through ${fmtUsd(resistance)}."
        rsi >= 70.0 ->
          "RSI(14) at ${fmtDecimal(rsi)} approaches short-term exhaustion near upper BB ${fmtUsd(bbUpper)}."
        rsi <= 30.0 ->
          "RSI(14) at ${fmtDecimal(rsi)} is deeply oversold near lower BB ${fmtUsd(bbLower)}; avoid chasing breakdown."
        predictedDirection == DirectionCall.UP && futCvd > spotCvd * 2.5 && spotCvd > 0 ->
          "Futures CVD (${fmtCvd(futCvd)}) outpacing Spot (${fmtCvd(spotCvd)})—watch for perp flush if ${fmtUsd(resistance)} rejects."
        else ->
          "Liquidity sweep risk around ${fmtUsd(if (predictedDirection == DirectionCall.UP) primarySupport else resistance)} prior to directional continuation."
      }

    val keyTrigger =
      telemetry.keyTriggerNote.ifBlank {
        when (predictedDirection) {
          DirectionCall.UP ->
            "15m close & volume expansion above ${fmtUsd(resistance)} while holding VWAP ${fmtUsd(vwap)}."
          DirectionCall.DOWN ->
            "Clean breakdown below ${fmtUsd(primarySupport)} with rising OI and negative Spot CVD."
          DirectionCall.CHOP ->
            "Mean-reversion between ${fmtUsd(primarySupport)} and ${fmtUsd(resistance)} until BB breakout."
        }
      }

    // Mode-specific assessments
    val preRoundPlan =
      if (telemetry.mode == ExecutionMode.PRE_ROUND) {
        val altProb = 100 - probabilityPct
        val limitLow =
          when (predictedDirection) {
            DirectionCall.UP -> min(ema9, vwap)
            DirectionCall.DOWN -> max(ema9, vwap)
            DirectionCall.CHOP -> primarySupport
          }
        val limitHigh =
          when (predictedDirection) {
            DirectionCall.UP -> max(ema9, price - 30.0)
            DirectionCall.DOWN -> min(ema9, price + 30.0)
            DirectionCall.CHOP -> resistance
          }
        val basePath =
          when (predictedDirection) {
            DirectionCall.UP ->
              "Hold above VWAP ${fmtUsd(vwap)} & EMA9 ${fmtUsd(ema9)}, press liquidity magnet ${fmtUsd(targetMagnet)} on ${telemetry.higherTfBias.label.lowercase()}."
            DirectionCall.DOWN ->
              "Reject VWAP ${fmtUsd(vwap)}, accelerate below ${fmtUsd(primarySupport)} toward ${fmtUsd(secondarySupport)} liquidity pool."
            DirectionCall.CHOP ->
              "Oscillate around VWAP ${fmtUsd(vwap)} inside ${fmtUsd(bbLower)}–${fmtUsd(bbUpper)} BB envelope."
          }
        val altInvalidation =
          when (predictedDirection) {
            DirectionCall.UP ->
              "Loss of ${fmtUsd(invalidationLevel)} alongside Spot CVD flipping negative invalidates bullish continuation."
            DirectionCall.DOWN ->
              "Reclaim of ${fmtUsd(invalidationLevel)} with rising OI squeezes shorts back to upper BB ${fmtUsd(bbUpper)}."
            DirectionCall.CHOP ->
              "High-volume break outside ${fmtUsd(bbLower)}–${fmtUsd(bbUpper)} with OI expansion > +1.5%."
          }
        PreRoundPlan(
          baseCaseProb = probabilityPct,
          baseCasePath = basePath,
          altCaseProb = altProb,
          altInvalidation = altInvalidation,
          optimalLimitZone = "${fmtUsd(limitLow)} – ${fmtUsd(limitHigh)}",
          stopLoss = invalidationLevel,
          takeProfit = targetMagnet,
        )
      } else {
        null
      }

    val inRoundAssessment =
      if (telemetry.mode == ExecutionMode.IN_ROUND) {
        computeInRoundAssessment(
          telemetry = telemetry,
          baseline = baseline,
          netScore = netScore,
          predictedDirection = predictedDirection,
          targetMagnet = targetMagnet,
          bullCvdDivergence = bullCvdDivergence,
          bearCvdDivergence = bearCvdDivergence,
          oiDown = oiDown,
        )
      } else {
        null
      }

    val pillarScores =
      listOf(
        PillarScore(
          title = "Trend & Structure",
          score = trendScore,
          maxAbsScore = 3,
          detail = "EMA9 vs 21 (${fmtSignedPct(emaSpreadPct)}), VWAP (${fmtSignedPct(vwapDeltaPct)}), ${telemetry.higherTfBias.label}",
          signalState = stateFromScore(trendScore),
        ),
        PillarScore(
          title = "Momentum & Volatility",
          score = momentumScore,
          maxAbsScore = 3,
          detail = "RSI ${fmtDecimal(rsi)} · ${telemetry.macdSlope.label} · BB %B ${fmtDecimal(bbPercentB)}",
          signalState = stateFromScore(momentumScore),
        ),
        PillarScore(
          title = "Derivatives Squeeze Filter",
          score = orderFlowScore,
          maxAbsScore = 3,
          detail = "$squeezeMechanicLabel · Fut ${fmtCvd(futCvd)} / Spot ${fmtCvd(spotCvd)}",
          signalState = stateFromScore(orderFlowScore),
        ),
        PillarScore(
          title = "Key Level Proximity",
          score = structureScore,
          maxAbsScore = 1,
          detail = "Res ${fmtUsd(resistance)} · Sup ${fmtUsd(primarySupport)} / ${fmtUsd(secondarySupport)}",
          signalState = stateFromScore(structureScore),
        ),
      )

    val tradeRationale =
      telemetry.macroContextNote.ifBlank {
        "Multi-factor confluence anchored at ${fmtScore(netScore)} (${biasLabel.label}) across ${telemetry.roundTimeframe.label} execution."
      }

    val strictReport =
      buildStrictReport(
        mode = telemetry.mode,
        structureSummary = structureSummary,
        momentumSummary = momentumSummary,
        orderFlowSummary = orderFlowSummary,
        netScore = netScore,
        biasLabel = biasLabel,
        predictedDirection = predictedDirection,
        probabilityPct = probabilityPct,
        targetMagnet = inRoundAssessment?.updatedRoundCloseTarget ?: targetMagnet,
        invalidationLevel = invalidationLevel,
        keyTrigger = keyTrigger,
        riskWarning = riskWarning,
        tradeRationale = tradeRationale,
        preRoundPlan = preRoundPlan,
        inRoundAssessment = inRoundAssessment,
      )

    return QuantAnalysisResult(
      mode = telemetry.mode,
      structureSummary = structureSummary,
      momentumSummary = momentumSummary,
      orderFlowSummary = orderFlowSummary,
      netConfluenceScore = netScore,
      biasLabel = biasLabel,
      predictedDirection = predictedDirection,
      probabilityPct = probabilityPct,
      targetMagnet = targetMagnet,
      invalidationLevel = invalidationLevel,
      keyTrigger = keyTrigger,
      riskWarning = riskWarning,
      tradeRationale = tradeRationale,
      pillarScores = pillarScores,
      squeezeMechanicLabel = squeezeMechanicLabel,
      bbWidthPct = bbWidthPct,
      bbPercentB = bbPercentB,
      vwapDeltaPct = vwapDeltaPct,
      preRoundPlan = preRoundPlan,
      inRoundAssessment = inRoundAssessment,
      strictMarkdownReport = strictReport,
    )
  }

  private fun computeInRoundAssessment(
    telemetry: MarketTelemetry,
    baseline: PreRoundBaseline?,
    netScore: Int,
    predictedDirection: DirectionCall,
    targetMagnet: Double,
    bullCvdDivergence: Boolean,
    bearCvdDivergence: Boolean,
    oiDown: Boolean,
  ): InRoundAssessment {
    val baseDir = baseline?.direction ?: predictedDirection
    val price = telemetry.currentPrice

    val isTrapReversal =
      when {
        baseDir == DirectionCall.UP &&
          (netScore <= -2 ||
            telemetry.wickRejection == WickRejection.UPPER_BB_VWAP_REJECTION && bullCvdDivergence ||
            price < telemetry.primarySupportLevel) -> true
        baseDir == DirectionCall.DOWN &&
          (netScore >= 2 ||
            telemetry.wickRejection == WickRejection.LOWER_BB_VWAP_REJECTION && bearCvdDivergence ||
            price > telemetry.resistanceLevel) -> true
        else -> false
      }

    val isFading =
      !isTrapReversal &&
        ((baseDir == DirectionCall.UP &&
          (netScore in 0..3 ||
            telemetry.macdSlope == MacdSlope.DECELERATING_POSITIVE ||
            oiDown ||
            bullCvdDivergence ||
            telemetry.wickRejection == WickRejection.UPPER_BB_VWAP_REJECTION)) ||
          (baseDir == DirectionCall.DOWN &&
            (netScore in -3..0 ||
              telemetry.macdSlope == MacdSlope.DECELERATING_NEGATIVE ||
              oiDown ||
              bearCvdDivergence ||
              telemetry.wickRejection == WickRejection.LOWER_BB_VWAP_REJECTION)))

    val statusCheck =
      when {
        isTrapReversal -> InRoundStatus.TRAP_REVERSAL_DETECTED
        isFading -> InRoundStatus.MOMENTUM_FADING
        else -> InRoundStatus.ON_TRACK
      }

    val adjustedAction =
      when (statusCheck) {
        InRoundStatus.ON_TRACK -> InRoundAction.HOLD
        InRoundStatus.MOMENTUM_FADING ->
          if (abs(netScore) <= 1) InRoundAction.EXIT_IMMEDIATELY else InRoundAction.HEDGE
        InRoundStatus.TRAP_REVERSAL_DETECTED ->
          if (abs(netScore) >= 3) InRoundAction.FLIP_BIAS else InRoundAction.EXIT_IMMEDIATELY
      }

    val orderFlowShift = buildString {
      if (baseline != null) {
        val oiDelta = telemetry.oiChangePct - baseline.oiChangePct
        val futDelta = telemetry.futuresCvdM - baseline.futuresCvdM
        val spotDelta = telemetry.spotCvdM - baseline.spotCvdM
        append("vs Pre-Round: OI ${fmtSignedPct(oiDelta)}, Fut CVD ${fmtCvd(futDelta)}, Spot CVD ${fmtCvd(spotDelta)}")
      } else {
        append("Live flow: OI ${fmtSignedPct(telemetry.oiChangePct)}, Fut CVD ${fmtCvd(telemetry.futuresCvdM)}, Spot CVD ${fmtCvd(telemetry.spotCvdM)}")
      }
      if (telemetry.wickRejection != WickRejection.NONE) {
        append(" · ${telemetry.wickRejection.label}")
      }
    }

    val updatedTarget =
      when (adjustedAction) {
        InRoundAction.HOLD -> targetMagnet
        InRoundAction.HEDGE -> telemetry.vwap
        InRoundAction.FLIP_BIAS ->
          if (baseDir == DirectionCall.UP) telemetry.primarySupportLevel else telemetry.resistanceLevel
        InRoundAction.EXIT_IMMEDIATELY -> telemetry.currentPrice
      }

    return InRoundAssessment(
      statusCheck = statusCheck,
      orderFlowShift = orderFlowShift,
      adjustedAction = adjustedAction,
      updatedRoundCloseTarget = updatedTarget,
    )
  }

  private fun buildStrictReport(
    mode: ExecutionMode,
    structureSummary: String,
    momentumSummary: String,
    orderFlowSummary: String,
    netScore: Int,
    biasLabel: DirectionalBiasLabel,
    predictedDirection: DirectionCall,
    probabilityPct: Int,
    targetMagnet: Double,
    invalidationLevel: Double,
    keyTrigger: String,
    riskWarning: String,
    tradeRationale: String,
    preRoundPlan: PreRoundPlan?,
    inRoundAssessment: InRoundAssessment?,
  ): String {
    val sb = StringBuilder()
    sb.appendLine("### 📊 MARKET SNAPSHOT & CONFLUENCE SCORE")
    sb.appendLine("* **Structure & Trend (EMA 9/21 & VWAP):** $structureSummary")
    sb.appendLine("* **Momentum & Volatility (RSI / MACD / BB):** $momentumSummary")
    sb.appendLine("* **Order Flow (OI / CVD / Funding):** $orderFlowSummary")
    val sign = if (netScore >= 0) "+" else ""
    val biasText =
      when (biasLabel) {
        DirectionalBiasLabel.BULLISH -> "Bullish"
        DirectionalBiasLabel.BEARISH -> "Bearish"
        DirectionalBiasLabel.NEUTRAL_RANGE -> "Neutral"
      }
    sb.appendLine("* **Net Confluence Score:** $sign$netScore/10 $biasText")
    sb.appendLine()
    sb.appendLine("### 🎯 ${mode.label} PREDICTION")
    sb.appendLine("* **Predicted Direction:** **${predictedDirection.label}** (Probability: **${probabilityPct}%**)")
    sb.appendLine("* **Target Magnet:** ${fmtUsd(targetMagnet)} | **Invalidation Level:** ${fmtUsd(invalidationLevel)}")
    sb.appendLine("* **Key Trigger to Watch:** $keyTrigger")
    sb.appendLine("* **Risk Warning:** $riskWarning")
    if (preRoundPlan != null) {
      sb.appendLine("* **Pre-Round Entry Plan:** Limit ${preRoundPlan.optimalLimitZone} | SL ${fmtUsd(preRoundPlan.stopLoss)} | TP ${fmtUsd(preRoundPlan.takeProfit)}")
    }
    if (inRoundAssessment != null) {
      sb.appendLine("* **In-Round Status & Action:** ${inRoundAssessment.statusCheck.label} → **${inRoundAssessment.adjustedAction.label}** (${inRoundAssessment.orderFlowShift})")
    }
    sb.append("* Trade Rationale: $tradeRationale")
    return sb.toString()
  }

  private fun stateFromScore(score: Int): SignalState =
    when {
      score > 0 -> SignalState.BULLISH
      score < 0 -> SignalState.BEARISH
      else -> SignalState.NEUTRAL
    }

  fun fmtUsd(value: Double): String {
    val nf = NumberFormat.getNumberInstance(Locale.US)
    nf.maximumFractionDigits = 0
    nf.minimumFractionDigits = 0
    return "$${nf.format(value.roundToInt())}"
  }

  fun fmtDecimal(value: Double, digits: Int = 1): String =
    String.format(Locale.US, "%.${digits}f", value)

  fun fmtSignedPct(value: Double, digits: Int = 2): String {
    val prefix = if (value >= 0) "+" else ""
    return "$prefix${String.format(Locale.US, "%.${digits}f", value)}%"
  }

  fun fmtCvd(valueM: Double): String {
    val prefix = if (valueM >= 0) "+" else ""
    return "${prefix}${String.format(Locale.US, "%.1f", valueM)}M"
  }

  fun fmtScore(score: Int): String = if (score >= 0) "+$score/10" else "$score/10"
}
