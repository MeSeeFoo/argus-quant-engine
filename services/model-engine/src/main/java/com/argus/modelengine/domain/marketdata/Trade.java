package com.argus.modelengine.domain.marketdata;

import java.math.BigDecimal;

/**
 * An execution on the venue, read-only. Prices and quantities are {@code Decimal64} mantissas
 * (scale 10⁻⁸), and also available as {@code BigDecimal}, which allocates on every call (see {@link
 * Decimal64}). See {@link MarketEvent} for how long a reference stays valid.
 */
public interface Trade extends MarketEvent {

  /**
   * The venue's id of this trade.
   *
   * @return the trade id
   */
  long tradeId();

  /**
   * The price of the trade.
   *
   * @return a {@code Decimal64} mantissa (scale 10⁻⁸)
   */
  long priceMantissa();

  /**
   * The traded quantity.
   *
   * @return a {@code Decimal64} mantissa (scale 10⁻⁸)
   */
  long quantityMantissa();

  /**
   * The side that took liquidity.
   *
   * @return the aggressor's side
   */
  AggressorSide aggressorSide();

  /**
   * The price of the trade, as a {@code BigDecimal}. Allocates on every call, so a model that calls
   * it on every event breaks the zero-allocation rule; {@link #priceMantissa} does not.
   *
   * @return the exact price, at a scale of 8
   */
  default BigDecimal price() {
    return Decimal64.toBigDecimal(priceMantissa());
  }

  /**
   * The traded quantity, as a {@code BigDecimal}. Allocates on every call, so a model that calls it
   * on every event breaks the zero-allocation rule; {@link #quantityMantissa} does not.
   *
   * @return the exact quantity, at a scale of 8
   */
  default BigDecimal quantity() {
    return Decimal64.toBigDecimal(quantityMantissa());
  }
}
