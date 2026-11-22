package com.argus.modelengine.domain.marketdata;

import java.math.BigDecimal;

/**
 * A top-of-book update, read-only. Prices and quantities are {@code Decimal64} mantissas (scale
 * 10⁻⁸), and also available as {@code BigDecimal}, which allocates on every call (see {@link
 * Decimal64}). See {@link MarketEvent} for how long a reference stays valid.
 */
public interface BestBidAsk extends MarketEvent {

  /**
   * The venue's version of the book.
   *
   * @return the book update id
   */
  long bookUpdateId();

  /**
   * The best bid.
   *
   * @return a {@code Decimal64} mantissa (scale 10⁻⁸)
   */
  long bidPriceMantissa();

  /**
   * The quantity at the best bid.
   *
   * @return a {@code Decimal64} mantissa (scale 10⁻⁸)
   */
  long bidQuantityMantissa();

  /**
   * The best ask.
   *
   * @return a {@code Decimal64} mantissa (scale 10⁻⁸)
   */
  long askPriceMantissa();

  /**
   * The quantity at the best ask.
   *
   * @return a {@code Decimal64} mantissa (scale 10⁻⁸)
   */
  long askQuantityMantissa();

  /**
   * The best bid, as a {@code BigDecimal}. Allocates on every call, so a model that calls it on
   * every event breaks the zero-allocation rule; {@link #bidPriceMantissa} does not.
   *
   * @return the exact price, at a scale of 8
   */
  default BigDecimal bidPrice() {
    return Decimal64.toBigDecimal(bidPriceMantissa());
  }

  /**
   * The quantity at the best bid, as a {@code BigDecimal}. Allocates on every call; {@link
   * #bidQuantityMantissa} does not.
   *
   * @return the exact quantity, at a scale of 8
   */
  default BigDecimal bidQuantity() {
    return Decimal64.toBigDecimal(bidQuantityMantissa());
  }

  /**
   * The best ask, as a {@code BigDecimal}. Allocates on every call; {@link #askPriceMantissa} does
   * not.
   *
   * @return the exact price, at a scale of 8
   */
  default BigDecimal askPrice() {
    return Decimal64.toBigDecimal(askPriceMantissa());
  }

  /**
   * The quantity at the best ask, as a {@code BigDecimal}. Allocates on every call; {@link
   * #askQuantityMantissa} does not.
   *
   * @return the exact quantity, at a scale of 8
   */
  default BigDecimal askQuantity() {
    return Decimal64.toBigDecimal(askQuantityMantissa());
  }
}
