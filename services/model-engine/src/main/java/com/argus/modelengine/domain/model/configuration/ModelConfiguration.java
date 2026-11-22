package com.argus.modelengine.domain.model.configuration;

import com.argus.modelengine.domain.marketdata.MarketEventType;
import com.argus.modelengine.domain.window.WindowDefinition;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What a model declares about itself, read once when the model is registered (ADR 0014): its
 * inputs, from which the engine works out what to keep and when to run the model (ADR 0029), and
 * its outputs. Each kind of model has its own: an {@link IndicatorConfiguration} declares one or
 * more values, an {@link AlertRuleConfiguration} exactly one alert and how it is raised. For
 * example, an indicator on the top of book of one instrument in slices of 100 updates:
 *
 * <pre>{@code
 * IndicatorConfiguration.builder()
 *     .input("quotes", MarketEventType.BEST_BID_ASK, WindowDefinition.tumbling(100))
 *     .output("mid", "Mid price of the last update of each slice")
 *     .build();
 * }</pre>
 *
 * <p>Each input's name is also what a deployment fills with an instrument, so two inputs on the
 * same instrument, such as its trades and its top of book, are bound to it one by one.
 *
 * <p>Immutable, so safe from any thread. It is plain data, so it can be stored and read without
 * running the model's code.
 */
public abstract sealed class ModelConfiguration
    permits IndicatorConfiguration, AlertRuleConfiguration {

  private final List<InputDefinition> inputs;
  private final List<OutputDefinition> outputs;

  /**
   * Copies the inputs and outputs and checks them. Each kind of configuration checks how many
   * outputs it may have.
   *
   * @param inputs the model's inputs, at least one, with unique names, in declaration order
   * @param outputs the model's outputs, with unique names, in declaration order
   * @throws IllegalArgumentException if there are no inputs, or two inputs or two outputs share a
   *     name
   * @throws NullPointerException if an input or an output is {@code null}
   */
  ModelConfiguration(List<InputDefinition> inputs, List<OutputDefinition> outputs) {
    this.inputs = List.copyOf(inputs);
    this.outputs = List.copyOf(outputs);
    if (this.inputs.isEmpty()) {
      throw new IllegalArgumentException("a model needs at least one input");
    }
    Set<String> inputNames = new HashSet<>();
    for (InputDefinition input : this.inputs) {
      if (!inputNames.add(input.name())) {
        throw new IllegalArgumentException("two inputs are named '" + input.name() + "'");
      }
    }
    Set<String> outputNames = new HashSet<>();
    for (OutputDefinition output : this.outputs) {
      if (!outputNames.add(output.name())) {
        throw new IllegalArgumentException("two outputs are named '" + output.name() + "'");
      }
    }
  }

  /**
   * The model's inputs.
   *
   * @return them, in declaration order; immutable
   */
  public List<InputDefinition> inputs() {
    return inputs;
  }

  /**
   * The model's outputs: an indicator's values, in the order of {@code
   * IndicatorValue.valueMantissas}, or a rule's single alert.
   *
   * @return them, in declaration order; immutable
   */
  public List<OutputDefinition> outputs() {
    return outputs;
  }

  /**
   * What both kinds of configuration build the same way: the inputs. Not thread-safe; a model uses
   * it once, when it is registered. Each {@code build} returns its own copy, so the builder may go
   * on afterwards.
   *
   * @param <B> the concrete builder, so {@link #input} chains with its own methods
   */
  public abstract static class Builder<B extends Builder<B>> {

    final List<InputDefinition> inputs = new ArrayList<>();

    /** Only the builders of the two kinds of configuration extend it. */
    Builder() {}

    /**
     * Adds an input.
     *
     * @param name how the model and its deployments refer to it, unique within the model
     * @param eventType trades or top-of-book updates
     * @param window how the model sees them
     * @return this builder
     * @throws IllegalArgumentException if the name does not follow the naming convention of {@link
     *     InputDefinition}
     */
    public B input(String name, MarketEventType eventType, WindowDefinition window) {
      inputs.add(new InputDefinition(name, eventType, window));
      return self();
    }

    /**
     * This builder, as its own type.
     *
     * @return this
     */
    abstract B self();
  }
}
