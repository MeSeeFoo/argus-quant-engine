package com.argus.modelengine.domain.model;

import com.argus.modelengine.domain.marketdata.Decimal64;
import com.argus.modelengine.domain.model.configuration.IndicatorConfiguration;
import com.argus.modelengine.domain.model.configuration.OutputDefinition;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

/**
 * The values of one deployment of an {@link Indicator}, one per output it declared, in the same
 * order (ADR 0030). The engine allocates it once per deployment and resets it before each
 * evaluation; the indicator reaches it through {@link Indicator#output()}, sets the values it has
 * and returns it:
 *
 * <pre>{@code
 * protected IndicatorOutput evaluate(ModelInputs inputs) {
 *   return output().set("mid", (bid + ask) / 2);
 * }
 * }</pre>
 *
 * <p>Each value is an exact {@code Decimal64} mantissa: a {@code long} at a scale of 10⁻⁸, as on
 * the wire.
 *
 * <p>Only the engine creates it, when it deploys the indicator ({@link DeployedModel#deploy}): an
 * indicator never does. Used only on the evaluator thread; the engine reads it after each
 * evaluation.
 */
public final class IndicatorOutput implements ModelOutput {

  /** A value the indicator did not set: it does not have enough data for it yet. */
  public static final long NO_VALUE = Long.MIN_VALUE;

  private final List<OutputDefinition> outputs;
  private final long[] values;
  // Stamped by Indicator before each evaluation: 0 before the first one
  private long triggerSequence = 0;
  private long triggerExchangeTimestamp = 0;

  /**
   * Creates the values of one deployment, all {@link #NO_VALUE}. Startup only; only {@link
   * DeployedModel} calls it, so models cannot create their own.
   *
   * @param configuration the indicator's configuration, which names its outputs
   */
  IndicatorOutput(IndicatorConfiguration configuration) {
    this(configuration.outputs());
  }

  /**
   * Creates the values of an indicator with these outputs, all {@link #NO_VALUE}.
   *
   * @param outputs the outputs the indicator declared, an immutable list
   */
  private IndicatorOutput(List<OutputDefinition> outputs) {
    this.outputs = outputs;
    this.values = new long[outputs.size()];
    Arrays.fill(values, NO_VALUE);
  }

  /**
   * Sets a value by its output's name. Allocation-free; it compares the names one by one, so an
   * indicator with many outputs may prefer {@link #set(int, long)}.
   *
   * @param name the output's name, as declared
   * @param mantissa its exact {@code Decimal64} mantissa
   * @return this output
   * @throws IllegalArgumentException if the indicator declared no output with that name
   */
  public IndicatorOutput set(String name, long mantissa) {
    return set(indexOf(name), mantissa);
  }

  /**
   * Sets a value by its output's position. Allocation-free.
   *
   * @param index the output's position in the configuration
   * @param mantissa its exact {@code Decimal64} mantissa
   * @return this output
   * @throws IndexOutOfBoundsException if there is no such output
   */
  public IndicatorOutput set(int index, long mantissa) {
    values[index] = mantissa;
    return this;
  }

  /**
   * Sets a value from a {@code BigDecimal}, for models that compute with them. It is rounded half
   * even to 8 decimals, the scale of the wire ({@link Decimal64#mantissaOf}).
   *
   * <p>Computing with {@code BigDecimal} allocates on every operation, so a model that does it on
   * every event breaks the zero-allocation rule of the hot path. Built-in models use {@link
   * #set(String, long)} instead (ADR 0015).
   *
   * @param name the output's name, as declared
   * @param value the value
   * @return this output
   * @throws IllegalArgumentException if the indicator declared no output with that name
   * @throws ArithmeticException if the value does not fit a {@code Decimal64}
   */
  public IndicatorOutput set(String name, BigDecimal value) {
    return set(indexOf(name), Decimal64.mantissaOf(value));
  }

  /**
   * One value.
   *
   * @param index the output's position in the configuration
   * @return its mantissa, or {@link #NO_VALUE}
   * @throws IndexOutOfBoundsException if there is no such output
   */
  public long valueMantissa(int index) {
    return values[index];
  }

  /**
   * How many values there are: one per output the indicator declared.
   *
   * @return the count
   */
  public int size() {
    return values.length;
  }

  /**
   * Whether the indicator set at least one value in this evaluation; if not, nothing is published.
   *
   * @return {@code true} if a value is set
   */
  @Override
  public boolean hasValue() {
    for (long value : values) {
      if (value != NO_VALUE) {
        return true;
      }
    }
    return false;
  }

  @Override
  public long triggerSequence() {
    return triggerSequence;
  }

  @Override
  public long triggerExchangeTimestamp() {
    return triggerExchangeTimestamp;
  }

  /**
   * Sets every value back to {@link #NO_VALUE}. The engine calls it before each evaluation, so the
   * indicator only sets what it has. Allocation-free.
   *
   * @return this output
   */
  public IndicatorOutput reset() {
    Arrays.fill(values, NO_VALUE);
    return this;
  }

  /**
   * Records the event that triggers the coming evaluation. Engine only: {@link Indicator} calls it
   * before evaluating, so an indicator cannot change it. Allocation-free.
   *
   * @param inputs the indicator's inputs, with the triggering event recorded
   */
  void triggeredBy(ModelInputs inputs) {
    triggerSequence = inputs.triggerSequence();
    triggerExchangeTimestamp = inputs.triggerExchangeTimestamp();
  }

  /**
   * Creates empty values of the same indicator, to hold a copy of these ({@link OutputCopies}).
   * Engine only, at startup.
   *
   * @return new values with the same outputs, all {@link #NO_VALUE}
   */
  IndicatorOutput emptyCopy() {
    return new IndicatorOutput(outputs);
  }

  /**
   * Overwrites these values with those of the same indicator, their trigger included, to keep a
   * copy that is published again ({@link OutputCopies}). Engine only: package-private, so an
   * indicator cannot. The outputs are the same immutable list, so they are not copied.
   * Allocation-free.
   *
   * @param source values of the same indicator
   */
  void copyFrom(IndicatorOutput source) {
    System.arraycopy(source.values, 0, values, 0, values.length);
    triggerSequence = source.triggerSequence;
    triggerExchangeTimestamp = source.triggerExchangeTimestamp;
  }

  /**
   * The position of an output.
   *
   * @param name its name
   * @return its position
   * @throws IllegalArgumentException if there is no output with that name
   */
  private int indexOf(String name) {
    for (int i = 0; i < values.length; i++) {
      if (outputs.get(i).name().equals(name)) {
        return i;
      }
    }
    throw new IllegalArgumentException("the indicator declares no output '" + name + "'");
  }
}
