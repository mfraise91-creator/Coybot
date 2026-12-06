package com.example.quant

object TelemetryTextParser {

  fun parse(rawText: String, fallback: MarketTelemetry = MarketTelemetry()): MarketTelemetry {
    if (rawText.isBlank()) return fallback
    val normalized = rawText.replace(",", "")

    val mode =
      when {
        normalized.contains("IN-ROUND", ignoreCase = true) ||
          normalized.contains("IN ROUND", ignoreCase = true) -> ExecutionMode.IN_ROUND
        normalized.contains("PRE-ROUND", ignoreCase = true) ||
          normalized.contains("PRE ROUND", ignoreCase = true) -> ExecutionMode.PRE_ROUND
        else -> fallback.mode
      }

    val timeframe =
      when {
        Regex("""\b1m\b""", RegexOption.IGNORE_CASE).containsMatchIn(normalized) -> Timeframe.M1
        Regex("""\b5m\b""", RegexOption.IGNORE_CASE).containsMatchIn(normalized) -> Timeframe.M5
        Regex("""\b15m\b""", RegexOption.IGNORE_CASE).containsMatchIn(normalized) -> Timeframe.M15
        Regex("""\b4H\b""", RegexOption.IGNORE_CASE).containsMatchIn(normalized) -> Timeframe.H4
        else -> fallback.roundTimeframe
      }

    val price =
      extractNumber(normalized, """(?:Current\s+)?BTC\s+Price\s*:\s*\$?([\d.]+)""")
        ?: extractNumber(normalized, """Price\s*:\s*\$?([\d.]+)""")
        ?: fallback.currentPrice

    val vwap = extractNumber(normalized, """VWAP\s*:\s*\$?([\d.]+)""") ?: fallback.vwap

    val ema9 =
      extractNumber(normalized, """EMA\s*9\s*\(?\s*\$?([\d.]+)\s*\)?""") ?: fallback.ema9

    val ema21 =
      extractNumber(normalized, """EMA\s*21\s*\(?\s*\$?([\d.]+)\s*\)?""") ?: fallback.ema21

    val rsi =
      extractNumber(normalized, """RSI\s*\(?\s*14\s*\)?\s*:\s*([\d.]+)""") ?: fallback.rsi14

    val bbUpper =
      extractNumber(normalized, """BB\s*Upper\s*:\s*\$?([\d.]+)""") ?: fallback.bbUpper

    val bbLower =
      extractNumber(normalized, """(?:BB\s*)?Lower\s*:\s*\$?([\d.]+)""") ?: fallback.bbLower

    val oi =
      extractSignedNumber(normalized, """OI\s*:?\s*([+-]?[\d.]+)\s*%""") ?: fallback.oiChangePct

    val futuresCvd =
      extractSignedNumber(normalized, """Futures\s+CVD\s*:\s*([+-]?[\d.]+)\s*M?""")
        ?: fallback.futuresCvdM

    val spotCvd =
      extractSignedNumber(normalized, """Spot\s+CVD\s*:\s*([+-]?[\d.]+)\s*M?""")
        ?: fallback.spotCvdM

    val funding =
      extractSignedNumber(normalized, """Funding\s*:\s*([+-]?[\d.]+)\s*%""")
        ?: fallback.fundingRatePct

    val resistance =
      extractNumber(normalized, """Resistance\s+(?:at\s+)?\$?([\d.]+)""")
        ?: fallback.resistanceLevel

    val supportMatches =
      Regex("""Support\s+(?:at\s+)?\$?([\d.]+)(?:\s+and\s+\$?([\d.]+))?""", RegexOption.IGNORE_CASE)
        .find(normalized)
    val sup1 = supportMatches?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: fallback.primarySupportLevel
    val sup2 = supportMatches?.groupValues?.getOrNull(2)?.toDoubleOrNull() ?: fallback.secondarySupportLevel

    val higherTfBias =
      when {
        normalized.contains("higher highs", ignoreCase = true) ||
          normalized.contains("bullish", ignoreCase = true) -> HigherTfBias.BULLISH_EXPANSION
        normalized.contains("lower lows", ignoreCase = true) ||
          normalized.contains("bearish", ignoreCase = true) -> HigherTfBias.BEARISH_EXPANSION
        normalized.contains("range", ignoreCase = true) ||
          normalized.contains("chop", ignoreCase = true) -> HigherTfBias.NEUTRAL_RANGE
        else -> fallback.higherTfBias
      }

    val macdSlope =
      when {
        normalized.contains("expanding positive", ignoreCase = true) -> MacdSlope.EXPANDING_POSITIVE
        normalized.contains("expanding negative", ignoreCase = true) -> MacdSlope.EXPANDING_NEGATIVE
        normalized.contains("fading", ignoreCase = true) &&
          normalized.contains("positive", ignoreCase = true) -> MacdSlope.DECELERATING_POSITIVE
        normalized.contains("fading", ignoreCase = true) &&
          normalized.contains("negative", ignoreCase = true) -> MacdSlope.DECELERATING_NEGATIVE
        else -> fallback.macdSlope
      }

    val trigger =
      Regex("""Watch\s+for\s+([^.\n]+)""", RegexOption.IGNORE_CASE)
        .find(rawText)
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()
        ?.replaceFirstChar { it.uppercase() }
        ?: fallback.keyTriggerNote

    return fallback.copy(
      mode = mode,
      roundTimeframe = timeframe,
      currentPrice = price,
      vwap = vwap,
      ema9 = ema9,
      ema21 = ema21,
      rsi14 = rsi,
      bbUpper = bbUpper,
      bbLower = bbLower,
      higherTfBias = higherTfBias,
      macdSlope = macdSlope,
      oiChangePct = oi,
      futuresCvdM = futuresCvd,
      spotCvdM = spotCvd,
      fundingRatePct = funding,
      resistanceLevel = resistance,
      primarySupportLevel = sup1,
      secondarySupportLevel = sup2,
      keyTriggerNote = trigger,
      sourceLabel = "Parsed Raw Telemetry",
    )
  }

  private fun extractNumber(text: String, pattern: String): Double? =
    Regex(pattern, RegexOption.IGNORE_CASE).find(text)?.groupValues?.getOrNull(1)?.toDoubleOrNull()

  private fun extractSignedNumber(text: String, pattern: String): Double? =
    Regex(pattern, RegexOption.IGNORE_CASE).find(text)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
}
