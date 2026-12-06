package com.example.network

import com.example.quant.MarketTelemetry
import com.example.quant.Timeframe
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

data class PremiumIndexResponse(
  @Json(name = "symbol") val symbol: String = "BTCUSDT",
  @Json(name = "markPrice") val markPrice: String? = null,
  @Json(name = "lastFundingRate") val lastFundingRate: String? = null,
)

data class OpenInterestHistItem(
  @Json(name = "sumOpenInterest") val sumOpenInterest: String? = null,
  @Json(name = "sumOpenInterestValue") val sumOpenInterestValue: String? = null,
  @Json(name = "timestamp") val timestamp: Long = 0L,
)

interface BinanceSpotApi {
  @GET("api/v3/klines")
  suspend fun getKlines(
    @Query("symbol") symbol: String = "BTCUSDT",
    @Query("interval") interval: String = "15m",
    @Query("limit") limit: Int = 100,
  ): List<List<Any>>
}

interface BinanceFuturesApi {
  @GET("fapi/v1/klines")
  suspend fun getKlines(
    @Query("symbol") symbol: String = "BTCUSDT",
    @Query("interval") interval: String = "15m",
    @Query("limit") limit: Int = 60,
  ): List<List<Any>>

  @GET("fapi/v1/premiumIndex")
  suspend fun getPremiumIndex(
    @Query("symbol") symbol: String = "BTCUSDT",
  ): PremiumIndexResponse

  @GET("futures/data/openInterestHist")
  suspend fun getOpenInterestHist(
    @Query("symbol") symbol: String = "BTCUSDT",
    @Query("period") period: String = "15m",
    @Query("limit") limit: Int = 5,
  ): List<OpenInterestHistItem>
}

interface CoinbasePublicApi {
  // Returns [[time, low, high, open, close, volume], ...] newest-first
  @GET("products/BTC-USD/candles")
  suspend fun getCandles(
    @Query("granularity") granularity: Int = 900,
  ): List<List<Double>>
}

sealed interface LiveFetchOutcome {
  data class Success(val telemetry: MarketTelemetry, val providerNote: String) : LiveFetchOutcome
  data class Failure(val message: String) : LiveFetchOutcome
}

class LiveMarketRepository {

  private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .build()

  private val spotApi: BinanceSpotApi =
    Retrofit.Builder()
      .baseUrl("https://api.binance.com/")
      .client(httpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(BinanceSpotApi::class.java)

  private val futuresApi: BinanceFuturesApi =
    Retrofit.Builder()
      .baseUrl("https://fapi.binance.com/")
      .client(httpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(BinanceFuturesApi::class.java)

  private val coinbaseApi: CoinbasePublicApi =
    Retrofit.Builder()
      .baseUrl("https://api.exchange.coinbase.com/")
      .client(httpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(CoinbasePublicApi::class.java)

  suspend fun fetchLiveTelemetry(currentTelemetry: MarketTelemetry): LiveFetchOutcome =
    withContext(Dispatchers.IO) {
      val tf = currentTelemetry.roundTimeframe
      val binanceSuccess = runCatching { fetchFromBinance(currentTelemetry, tf) }.getOrNull()
      if (binanceSuccess != null) {
        return@withContext LiveFetchOutcome.Success(
          telemetry = binanceSuccess,
          providerNote = "Binance Spot + USDT-M Perpetuals (${tf.label})",
        )
      }

      val coinbaseSuccess = runCatching { fetchFromCoinbase(currentTelemetry, tf) }.getOrNull()
      if (coinbaseSuccess != null) {
        return@withContext LiveFetchOutcome.Success(
          telemetry = coinbaseSuccess,
          providerNote = "Coinbase BTC-USD Spot (${tf.label}) · Derivatives retained from inputs",
        )
      }

      LiveFetchOutcome.Failure(
        "Unable to reach live public exchange feeds. Check connectivity or use Raw Telemetry / Manual Sliders.",
      )
    }

  private suspend fun fetchFromBinance(
    base: MarketTelemetry,
    tf: Timeframe,
  ): MarketTelemetry = withContext(Dispatchers.IO) {
    val spotExecDeferred = async { spotApi.getKlines("BTCUSDT", tf.binanceInterval, 100) }
    val spot1hDeferred = async { spotApi.getKlines("BTCUSDT", "1h", 60) }
    val futExecDeferred = async { futuresApi.getKlines("BTCUSDT", tf.binanceInterval, 30) }
    val premiumDeferred = async { futuresApi.getPremiumIndex("BTCUSDT") }
    val oiDeferred = async {
      runCatching { futuresApi.getOpenInterestHist("BTCUSDT", oiPeriod(tf), 5) }.getOrNull()
    }

    val execCandles = parseBinanceKlines(spotExecDeferred.await())
    val candles1h = parseBinanceKlines(spot1hDeferred.await())
    val futCandles = parseBinanceKlines(futExecDeferred.await())
    val premium = premiumDeferred.await()
    val oiHist = oiDeferred.await()

    require(execCandles.size >= 25 && candles1h.size >= 30) { "Insufficient kline history" }

    val closes = execCandles.map { it.close }
    val price = closes.last()
    val vwap = IndicatorMath.vwap(execCandles, lookback = 24)
    val ema9 = IndicatorMath.ema(closes, 9).last()
    val ema21 = IndicatorMath.ema(closes, 21).last()
    val rsi = IndicatorMath.rsi14(closes)
    val (bbUpper, bbLower) = IndicatorMath.bollingerBands(closes, 20, 2.0)

    val closes1h = candles1h.map { it.close }
    val higherBias = IndicatorMath.higherTfBias(candles1h)
    val macdSlope = IndicatorMath.macdSlope(closes1h)

    val spotCvd = IndicatorMath.cvdMillions(execCandles, lookback = 12)
    val futCvd = IndicatorMath.cvdMillions(futCandles, lookback = 12)
    val fundingPct = (premium.lastFundingRate?.toDoubleOrNull() ?: 0.0001) * 100.0

    val oiDeltaPct =
      if (oiHist != null && oiHist.size >= 2) {
        val prevOi = oiHist[oiHist.size - 2].sumOpenInterest?.toDoubleOrNull() ?: 0.0
        val currOi = oiHist.last().sumOpenInterest?.toDoubleOrNull() ?: 0.0
        if (prevOi > 0.0) ((currOi - prevOi) / prevOi) * 100.0 else base.oiChangePct
      } else {
        base.oiChangePct
      }

    val recent1hHigh = candles1h.takeLast(12).maxOf { it.high }
    val recent1hLows = candles1h.takeLast(12).map { it.low }.sorted()
    val primarySup = recent1hLows.getOrElse(recent1hLows.size / 3) { price - 250.0 }
    val secondarySup = recent1hLows.firstOrNull() ?: (price - 450.0)

    base.copy(
      currentPrice = price,
      vwap = vwap,
      ema9 = ema9,
      ema21 = ema21,
      rsi14 = rsi,
      bbUpper = bbUpper,
      bbLower = bbLower,
      higherTfBias = higherBias,
      macdSlope = macdSlope,
      oiChangePct = oiDeltaPct,
      futuresCvdM = futCvd,
      spotCvdM = spotCvd,
      fundingRatePct = fundingPct,
      resistanceLevel = maxOf(recent1hHigh, price + 80.0),
      primarySupportLevel = minOf(primarySup, price - 80.0),
      secondarySupportLevel = minOf(secondarySup, primarySup - 120.0),
      keyTriggerNote = "",
      sourceLabel = "Live Binance (${tf.label})",
    )
  }

  private suspend fun fetchFromCoinbase(
    base: MarketTelemetry,
    tf: Timeframe,
  ): MarketTelemetry = withContext(Dispatchers.IO) {
    val gran =
      when (tf) {
        Timeframe.M1 -> 60
        Timeframe.M5 -> 300
        Timeframe.M15 -> 900
        Timeframe.H1, Timeframe.H4 -> 3600
      }
    val rawExec = coinbaseApi.getCandles(gran)
    val raw1h = coinbaseApi.getCandles(3600)

    val execCandles =
      rawExec
        .sortedBy { it[0] }
        .takeLast(100)
        .map { row ->
          OhlcvCandle(
            openTimeMs = (row[0] * 1000).toLong(),
            low = row[1],
            high = row[2],
            open = row[3],
            close = row[4],
            volume = row[5],
            quoteVolume = row[4] * row[5],
            takerBuyQuoteVolume = row[4] * row[5] * 0.5,
          )
        }

    val candles1h =
      raw1h
        .sortedBy { it[0] }
        .takeLast(60)
        .map { row ->
          OhlcvCandle(
            openTimeMs = (row[0] * 1000).toLong(),
            low = row[1],
            high = row[2],
            open = row[3],
            close = row[4],
            volume = row[5],
            quoteVolume = row[4] * row[5],
            takerBuyQuoteVolume = row[4] * row[5] * 0.5,
          )
        }

    require(execCandles.size >= 25 && candles1h.size >= 30) { "Insufficient Coinbase candles" }

    val closes = execCandles.map { it.close }
    val price = closes.last()
    val vwap = IndicatorMath.vwap(execCandles, 24)
    val ema9 = IndicatorMath.ema(closes, 9).last()
    val ema21 = IndicatorMath.ema(closes, 21).last()
    val rsi = IndicatorMath.rsi14(closes)
    val (bbUpper, bbLower) = IndicatorMath.bollingerBands(closes, 20, 2.0)

    val closes1h = candles1h.map { it.close }
    val higherBias = IndicatorMath.higherTfBias(candles1h)
    val macdSlope = IndicatorMath.macdSlope(closes1h)

    val recent1hHigh = candles1h.takeLast(12).maxOf { it.high }
    val recent1hLows = candles1h.takeLast(12).map { it.low }.sorted()
    val primarySup = recent1hLows.getOrElse(recent1hLows.size / 3) { price - 250.0 }
    val secondarySup = recent1hLows.firstOrNull() ?: (price - 450.0)

    base.copy(
      currentPrice = price,
      vwap = vwap,
      ema9 = ema9,
      ema21 = ema21,
      rsi14 = rsi,
      bbUpper = bbUpper,
      bbLower = bbLower,
      higherTfBias = higherBias,
      macdSlope = macdSlope,
      resistanceLevel = maxOf(recent1hHigh, price + 80.0),
      primarySupportLevel = minOf(primarySup, price - 80.0),
      secondarySupportLevel = minOf(secondarySup, primarySup - 120.0),
      keyTriggerNote = "",
      sourceLabel = "Live Coinbase Spot (${tf.label})",
    )
  }

  private fun parseBinanceKlines(rows: List<List<Any>>): List<OhlcvCandle> =
    rows.mapNotNull { r ->
      if (r.size < 11) return@mapNotNull null
      OhlcvCandle(
        openTimeMs = (r[0] as? Number)?.toLong() ?: 0L,
        open = r[1].toString().toDoubleOrNull() ?: return@mapNotNull null,
        high = r[2].toString().toDoubleOrNull() ?: return@mapNotNull null,
        low = r[3].toString().toDoubleOrNull() ?: return@mapNotNull null,
        close = r[4].toString().toDoubleOrNull() ?: return@mapNotNull null,
        volume = r[5].toString().toDoubleOrNull() ?: 0.0,
        quoteVolume = r[7].toString().toDoubleOrNull() ?: 0.0,
        takerBuyQuoteVolume = r[10].toString().toDoubleOrNull() ?: 0.0,
      )
    }

  private fun oiPeriod(tf: Timeframe): String =
    when (tf) {
      Timeframe.M1, Timeframe.M5 -> "5m"
      Timeframe.M15 -> "15m"
      Timeframe.H1 -> "1h"
      Timeframe.H4 -> "4h"
    }
}
