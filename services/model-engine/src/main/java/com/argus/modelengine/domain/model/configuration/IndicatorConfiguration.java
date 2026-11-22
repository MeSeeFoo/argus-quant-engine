package com.argus.modelengine.domain.model.configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * What an {@link com.argus.modelengine.domain.model.Indicator} declares: its inputs, and one or
 * more named values it computes, in the order of {@code IndicatorValue.valueMantissas} (ADR 0014,
 * ADR 0030). Immutable.
 */
public final class IndicatorConfiguration extends ModelConfiguration {

  /**
   * Copies the inputs and the values and checks them.
   *
   * @param inputs the indicator's inputs, at least one, with unique names
   * @param outputs its values, at least one, with unique names, in publishing order
   * @throws IllegalArgumentException if there is no input or no value, or two share a name
   */
  public IndicatorConfiguration(List<InputDefinition> inputs, List<OutputDefinition> outputs) {
    super(inputs, outputs);
    if (outputs().isEmpty()) {
      throw new IllegalArgumentException("an indicator needs at least one output");
    }
  }

  /**
   * Starts a configuration.
   *
   * @return an empty builder
   */
  public static Builder builder() {
    return new Builder();
  }

  /** Builds an {@link IndicatorConfiguration}. Not thread-safe; used once, at registration. */
  public static final class Builder extends ModelConfiguration.Builder<Builder> {

    private final List<OutputDefinition> outputs = new ArrayList<>();

    /** Created by {@link IndicatorConfiguration#builder}. */
    private Builder() {}

    /**
     * Adds a value the indicator computes, after the ones added before.
     *
     * @param name how consumers refer to it, unique within the indicator
     * @param description what it means
     * @return this builder
     * @throws IllegalArgumentException if the name does not follow the naming convention, or the
     *     description is blank
     */
    public Builder output(String name, String description) {
      outputs.add(new OutputDefinition(name, description));
      return this;
    }

    /**
     * Builds the configuration with what was added so far.
     *
     * @return the configuration
     * @throws IllegalArgumentException if there is no input or no value, or two share a name
     */
    public IndicatorConfiguration build() {
      return new IndicatorConfiguration(inputs, outputs);
    }

    @Override
    Builder self() {
      return this;
    }
  }
}
