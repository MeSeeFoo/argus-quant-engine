package com.argus.modelengine.domain.marketdata;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Converts between {@code Decimal64} mantissas, the exact {@code long}s at a scale of 10⁻⁸ that
 * travel on the wire (ADR 0029, ADR 0030), and {@code BigDecimal}, which model authors usually
 * compute with.
 *
 * <p>Every conversion to or from a {@code BigDecimal} allocates, so a model that converts on every
 * event breaks the zero-allocation rule of the hot path. They are a convenience for models that
 * accept that cost; built-in models work on the mantissas directly (ADR 0015).
 */
public final class Decimal64 {

  /** Decimal places of a mantissa: values are at a scale of 10⁻⁸. */
  public static final int SCALE = 8;

  /** Not instantiable: it only holds the conversions. */
  private Decimal64() {}

  /**
   * The exact value of a mantissa. Allocates.
   *
   * @param mantissa a {@code Decimal64} mantissa
   * @return its value, at a scale of {@value #SCALE}
   */
  public static BigDecimal toBigDecimal(long mantissa) {
    return BigDecimal.valueOf(mantissa, SCALE);
  }

  /**
   * The mantissa of a value, rounded half even to {@value #SCALE} decimals, the scale of the wire.
   * Allocates.
   *
   * @param value the value
   * @return its mantissa
   * @throws ArithmeticException if the value does not fit a {@code long} at that scale
   */
  public static long mantissaOf(BigDecimal value) {
    return value.setScale(SCALE, RoundingMode.HALF_EVEN).unscaledValue().longValueExact();
  }
}
