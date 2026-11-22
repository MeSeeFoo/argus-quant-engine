package com.argus.modelengine.domain.marketdata;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class Decimal64Test {

  @Test
  void aMantissaIsItsValueAtAScaleOfEight() {
    assertThat(Decimal64.toBigDecimal(6_500_012_345_678L))
        .isEqualTo(new BigDecimal("65000.12345678"));
    assertThat(Decimal64.mantissaOf(new BigDecimal("65000.12345678")))
        .isEqualTo(6_500_012_345_678L);
  }

  @Test
  void aTradeGivesItsPriceAndQuantityAsBigDecimals() {
    Trade trade = new SampleTrade(6_500_012_345_678L, 150_000_000L);

    assertThat(trade.price()).isEqualTo(new BigDecimal("65000.12345678"));
    assertThat(trade.quantity()).isEqualTo(new BigDecimal("1.50000000"));
  }

  @Test
  void aTopOfBookUpdateGivesItsPricesAndQuantitiesAsBigDecimals() {
    BestBidAsk quote = new SampleBestBidAsk(100_000_000L, 200_000_000L, 101_000_000L, 300_000_000L);

    assertThat(quote.bidPrice()).isEqualTo(new BigDecimal("1.00000000"));
    assertThat(quote.bidQuantity()).isEqualTo(new BigDecimal("2.00000000"));
    assertThat(quote.askPrice()).isEqualTo(new BigDecimal("1.01000000"));
    assertThat(quote.askQuantity()).isEqualTo(new BigDecimal("3.00000000"));
  }

  /** A trade with only a price and a quantity. */
  private record SampleTrade(long priceMantissa, long quantityMantissa) implements Trade {

    @Override
    public int instrumentId() {
      return 0;
    }

    @Override
    public long sequence() {
      return 1;
    }

    @Override
    public long exchangeTimestamp() {
      return 1;
    }

    @Override
    public long receiveTimestamp() {
      return 1;
    }

    @Override
    public long tradeId() {
      return 1;
    }

    @Override
    public AggressorSide aggressorSide() {
      return AggressorSide.BUY;
    }
  }

  /** A top-of-book update with only its prices and quantities. */
  private record SampleBestBidAsk(
      long bidPriceMantissa,
      long bidQuantityMantissa,
      long askPriceMantissa,
      long askQuantityMantissa)
      implements BestBidAsk {

    @Override
    public int instrumentId() {
      return 0;
    }

    @Override
    public long sequence() {
      return 1;
    }

    @Override
    public long exchangeTimestamp() {
      return 1;
    }

    @Override
    public long receiveTimestamp() {
      return 1;
    }

    @Override
    public long bookUpdateId() {
      return 1;
    }
  }
}
