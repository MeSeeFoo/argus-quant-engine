package com.argus.modelengine.application;

import com.argus.modelengine.domain.marketdata.AggressorSide;
import com.argus.modelengine.domain.marketdata.BestBidAsk;
import com.argus.modelengine.domain.marketdata.Trade;

/** Events with the values a test needs. Records, so their getters implement the interfaces. */
public final class TestMarketData {

  private TestMarketData() {}

  public static SampleTrade trade(int instrumentId, long sequence, long tradeId) {
    return new SampleTrade(instrumentId, sequence, 11, 12, tradeId, 100, 200, AggressorSide.BUY);
  }

  public static SampleBestBidAsk bestBidAsk(int instrumentId, long sequence) {
    return new SampleBestBidAsk(instrumentId, sequence, 21, 22, 77, 100, 1, 101, 2);
  }

  public record SampleTrade(
      int instrumentId,
      long sequence,
      long exchangeTimestamp,
      long receiveTimestamp,
      long tradeId,
      long priceMantissa,
      long quantityMantissa,
      AggressorSide aggressorSide)
      implements Trade {}

  public record SampleBestBidAsk(
      int instrumentId,
      long sequence,
      long exchangeTimestamp,
      long receiveTimestamp,
      long bookUpdateId,
      long bidPriceMantissa,
      long bidQuantityMantissa,
      long askPriceMantissa,
      long askQuantityMantissa)
      implements BestBidAsk {}
}
