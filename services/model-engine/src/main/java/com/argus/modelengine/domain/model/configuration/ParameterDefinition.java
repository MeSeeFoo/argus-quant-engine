package com.argus.modelengine.domain.model.configuration;

import com.argus.modelengine.domain.marketdata.Decimal64;
import java.math.BigDecimal;

/**
 * One parameter of a model: a number each deployment may set, within the range the model allows
 * (ADR 0014, ADR 0025). Parameters are data, not code: a deployment chooses them, and only within
 * this range, so a value that would break the model never reaches it. Immutable, so safe from any
 * thread.
 *
 * <p>Values are {@code long}s: an {@link Type#INTEGER} as it is, a {@link Type#DECIMAL} as an exact
 * {@code Decimal64} mantissa at a scale of 10⁻⁸, like the outputs (ADR 0030). Range and default are
 * stored the same way.
 *
 * @param name how the model and its deployments refer to it, unique within the model: a lowercase
 *     letter, then lowercase letters, digits or underscores
 * @param type whether it is a whole number or a decimal one
 * @param min the smallest value allowed
 * @param max the largest value allowed
 * @param defaultValue the value of a deployment that does not set it, within the range
 */
public record ParameterDefinition(String name, Type type, long min, long max, long defaultValue) {

  /**
   * Checks the name and the range once, when the model is registered.
   *
   * @throws IllegalArgumentException if the name does not follow the style above, the range is
   *     empty, or the default is outside it
   */
  public ParameterDefinition {
    NamingConvention.check("parameter", name);
    if (min > max) {
      throw new IllegalArgumentException(
          "parameter '" + name + "' has an empty range: " + rangeOf(type, min, max));
    }
    if (defaultValue < min || defaultValue > max) {
      throw new IllegalArgumentException(
          "parameter '"
              + name
              + "' has a default of "
              + type.format(defaultValue)
              + ", outside "
              + rangeOf(type, min, max));
    }
  }

  /**
   * A whole-number parameter, such as a period in events.
   *
   * @param name its name
   * @param min the smallest value allowed
   * @param max the largest value allowed
   * @param defaultValue the value of a deployment that does not set it
   * @return the definition
   * @throws IllegalArgumentException if the name is not valid, the range is empty, or the default
   *     is outside it
   */
  public static ParameterDefinition integer(String name, long min, long max, long defaultValue) {
    return new ParameterDefinition(name, Type.INTEGER, min, max, defaultValue);
  }

  /**
   * A decimal parameter, such as a price limit, kept as exact {@code Decimal64} mantissas.
   *
   * @param name its name
   * @param min the smallest value allowed
   * @param max the largest value allowed
   * @param defaultValue the value of a deployment that does not set it
   * @return the definition
   * @throws IllegalArgumentException if the name is not valid, a value has more than 8 decimals or
   *     does not fit a {@code Decimal64}, the range is empty, or the default is outside it
   */
  public static ParameterDefinition decimal(
      String name, BigDecimal min, BigDecimal max, BigDecimal defaultValue) {
    return new ParameterDefinition(
        name,
        Type.DECIMAL,
        Type.DECIMAL.stored(name, min),
        Type.DECIMAL.stored(name, max),
        Type.DECIMAL.stored(name, defaultValue));
  }

  /**
   * The value a deployment gives this parameter, checked. Startup only.
   *
   * @param value the value, as the deployment wrote it
   * @return it as this parameter stores it: the number itself, or its {@code Decimal64} mantissa
   * @throws IllegalArgumentException if it is not of this parameter's type or is outside its range
   */
  public long valueOf(BigDecimal value) {
    long checked = type.stored(name, value);
    if (checked < min || checked > max) {
      throw new IllegalArgumentException(
          "parameter '"
              + name
              + "' is "
              + type.format(checked)
              + ", outside "
              + rangeOf(type, min, max));
    }
    return checked;
  }

  /**
   * The range, as people write it, for the messages.
   *
   * @param type the parameter's type
   * @param min the smallest value allowed
   * @param max the largest value allowed
   * @return it, such as {@code 1..1000}
   */
  private static String rangeOf(Type type, long min, long max) {
    return type.format(min) + ".." + type.format(max);
  }

  /** The kind of number a parameter holds. */
  public enum Type {
    /** A whole number, kept as it is. */
    INTEGER,
    /** A decimal number, kept as an exact {@code Decimal64} mantissa, at a scale of 10⁻⁸. */
    DECIMAL;

    /**
     * A value of this type, as it is stored. Startup only.
     *
     * @param name the parameter's name, for the message
     * @param value the value
     * @return the number itself, or its {@code Decimal64} mantissa
     * @throws IllegalArgumentException if an integer has decimals, a decimal has more than {@value
     *     Decimal64#SCALE}, or the value does not fit a {@code long}
     */
    long stored(String name, BigDecimal value) {
      try {
        return switch (this) {
          case INTEGER -> value.longValueExact();
          // Exact: a decimal a mantissa cannot hold is refused, never rounded
          case DECIMAL -> value.setScale(Decimal64.SCALE).unscaledValue().longValueExact();
        };
      } catch (ArithmeticException e) {
        throw new IllegalArgumentException(
            "parameter '" + name + "' cannot be " + value.toPlainString() + ": " + describe(), e);
      }
    }

    /**
     * A stored value as people write it, for the messages.
     *
     * @param stored the number, or the {@code Decimal64} mantissa
     * @return it, such as {@code 20} or {@code 0.5}
     */
    public String format(long stored) {
      return switch (this) {
        case INTEGER -> Long.toString(stored);
        case DECIMAL -> Decimal64.toBigDecimal(stored).stripTrailingZeros().toPlainString();
      };
    }

    /**
     * What a value of this type must be, for the messages.
     *
     * @return the rule
     */
    private String describe() {
      return switch (this) {
        case INTEGER -> "it takes whole numbers";
        case DECIMAL -> "it takes up to " + Decimal64.SCALE + " decimals, within a Decimal64";
      };
    }
  }
}
