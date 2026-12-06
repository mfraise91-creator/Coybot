package com.example.network

import com.example.quant.HigherTfBias
import com.example.quant.MacdSlope
import kotlin.math.sqrt

data class OhlcvCandle(
  val openTimeMs: Long,
  val open: Double,
  val high: Double,
  val low: Double,
  val close: Double,
  val volume: Double,
  val quoteVolume: Double,
  val takerBuyQuoteVolume: Double,
)

object IndicatorMath {

  fun ema(values: List<Double>, period: Int): List<Double> {
    if (values.isEmpty()) return emptyList()
    val k = 2.0 / (period + 1)
    val result = MutableList(values.size) { values.first() }
    for (i in 1 until values.size) {
      result[i] = values[i] * k + result[i - 1] * (1.0 - k)
    }
    return result
  }

  fun rsi14(closes: List<Double>): Double {
    val period = 14
    if (closes.size <= period) return 50.0
    var gainSum = 0.0
    var lossSum = 0.0
    for (i in 1..period) {
      val diff = closes[i] - closes[i - 1]
      if (diff >= 0) gainSum += diff else lossSum += -diff
    }
    var avgGain = gainSum / period
    var avgLoss = lossSum / period
    for (i in (period + 1) until closes.size) {
      val diff = closes[i] - closes[i - 1]
      val gain = if (diff > 0) diff else 0.0
      val loss = if (diff < 0) -diff else 0.0
      avgGain = (avgGain * (period - 1) + gain) / period
      avgLoss = (avgLoss * (period - 1) + loss) / period
    }
    if (avgLoss == 0.0) return 100.0
    val rs = avgGain / avgLoss
    return 100.0 - (100.0 / (1.0 + rs))
  }

  fun bollingerBands(closes: List<Double>, period: Int = 20, stdMult: Double = 2.0): Pair<Double, Double> {
    if (closes.isEmpty()) return 0.0 to 0.0
    val window = closes.takeLast(period)
    val mean = window.average()
    val variance = window.sumOf { (it - mean) * (it - mean) } / window.size.coerceAtLeast(1)
    val std = sqrt(variance)
    return (mean + stdMult * std) to (mean - stdMult * std)
  }

  fun vwap(candles: List<OhlcvCandle>, lookback: Int = 24): Double {
    val slice = candles.takeLast(lookback)
    var pvSum = 0.0
    var vSum = 0.0
    for (c in slice) {
      val typical = (c.high + c.low + c.close) / 3.0
      pvSum += typical * c.volume
      vSum += c.volume
    }
    return if (vSum > 0.0) pvSum / vSum else (slice.lastOrNull()?.close ?: 0.0)
  }

  fun cvdMillions(candles: List<OhlcvCandle>, lookback: Int = 16): Double {
    val slice = candles.takeLast(lookback)
    val netQuoteDelta =
      slice.sumOf { candle ->
        // takerBuyQuoteVolume - takerSellQuoteVolume = 2 * takerBuy - totalQuote
        2.0 * candle.takerBuyQuoteVolume - candle.quoteVolume
      }
    return netQuoteDelta / 1_000_000.0
  }

  fun macdSlope(closes: List<Double>): MacdSlope {
    if (closes.size < 35) return MacdSlope.FLAT_CROSSOVER
    val ema12 = ema(closes, 12)
    val ema26 = ema(closes, 26)
    val macdLine = ema12.zip(ema26) { a, b -> a - b }
    val signalLine = ema(macdLine, 9)
    val hist = macdLine.zip(signalLine) { m, s -> m - s }
    if (hist.size < 3) return MacdSlope.FLAT_CROSSOVER
    val curr = hist.last()
    val prev = hist[hist.size - 2]
    return when {
      curr > 0 && curr > prev -> MacdSlope.EXPANDING_POSITIVE
      curr > 0 && curr <= prev -> MacdSlope.DECELERATING_POSITIVE
      curr < 0 && curr < prev -> MacdSlope.EXPANDING_NEGATIVE
      curr < 0 && curr >= prev -> MacdSlope.DECELERATING_NEGATIVE
      else -> MacdSlope.FLAT_CROSSOVER
    }
  }

  fun higherTfBias(candles1h: List<OhlcvCandle>): HigherTfBias {
    if (candles1h.size < 12) return HigherTfBias.NEUTRAL_RANGE
    val recent = candles1h.takeLast(6)
    val prior = candles1h.dropLast(6).takeLast(6)
    val recentHigh = recent.maxOf { it.high }
    val priorHigh = prior.maxOf { it.high }
    val recentLow = recent.minOf { it.low }
    val priorLow = prior.minOf { it.low }
    return when {
      recentHigh > priorHigh && recentLow > priorLow -> HigherTfBias.BULLISH_EXPANSION
      recentHigh > priorHigh || recentLow > priorLow -> HigherTfBias.BULLISH_NEUTRAL
      recentHigh < priorHigh && recentLow < priorLow -> HigherTfBias.BEARISH_EXPANSION
      recentHigh < priorHigh || recentLow < priorLow -> HigherTfBias.BEARISH_NEUTRAL
      else -> HigherTfBias.NEUTRAL_RANGE
    }
  }
}
