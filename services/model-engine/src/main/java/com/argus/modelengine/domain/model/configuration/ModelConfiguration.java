package com.argus.modelengine.domain.model.configuration;

import com.argus.modelengine.domain.marketdata.MarketEventType;
import com.argus.modelengine.domain.window.WindowDefinition;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What a model declares about itself, read once when the model is registered (ADR 0014): its
 * inputs, from which the engine works out what to keep and when to run the model (ADR 0029), its
 * outputs, its parameters, and what the engine does with an output it fails to publish. Each kind
 * of model has its own: an {@link IndicatorConfiguration} declares one or more values, an {@link
 * AlertRuleConfiguration} exactly one alert and how it is raised. For example, an indicator on the
 * top of book of one instrument in slices of 100 updates, with a parameter each deployment may set:
 *
 * <pre>{@code
 * IndicatorConfiguration.builder()
 *     .input("quotes", MarketEventType.BEST_BID_ASK, WindowDefinition.tumbling(100))
 *     .integerParameter("levels", 1, 10, 1)
 *     .output("mid", "Mid price of the last update of each slice")
 *     .build();
 * }</pre>
 *
 * <p>Each input's name is also what a deployment fills with an instrument, so two inputs on the
 * same instrument, such as its trades and its top of book, are bound to it one by one. Each
 * parameter's name is what a deployment sets a value for, within the range the model declares.
 *
 * <p>Immutable, so safe from any thread. It is plain data, so it can be stored and read without
 * running the model's code.
 */
public abstract sealed class ModelConfiguration
    permits IndicatorConfiguration, AlertRuleConfiguration {

  private final List<InputDefinition> inputs;
  private final List<OutputDefinition> outputs;
  private final List<ParameterDefinition> parameters;
  private final OutputPublishFailPolicy outputPublishFailPolicy;

  /**
   * Copies the inputs, outputs and parameters and checks them. Each kind of configuration checks
   * how many outputs it may have.
   *
   * @param inputs the model's inputs, at least one, with unique names, in declaration order
   * @param outputs the model's outputs, with unique names, in declaration order
   * @param parameters the model's parameters, with unique names, in declaration order; may be empty
   * @param outputPublishFailPolicy what the engine does with an output it fails to publish
   * @throws IllegalArgumentException if there are no inputs, or two inputs, two outputs or two
   *     parameters share a name
   * @throws NullPointerException if an input, an output or a parameter is {@code null}
   */
  ModelConfiguration(
      List<InputDefinition> inputs,
      List<OutputDefinition> outputs,
      List<ParameterDefinition> parameters,
      OutputPublishFailPolicy outputPublishFailPolicy) {
    this.inputs = List.copyOf(inputs);
    this.outputs = List.copyOf(outputs);
    this.parameters = List.copyOf(parameters);
    if (this.inputs.isEmpty()) {
      throw new IllegalArgumentException("a model needs at least one input");
    }
    checkUniqueNames("inputs", this.inputs.stream().map(InputDefinition::name).toList());
    checkUniqueNames("outputs", this.outputs.stream().map(OutputDefinition::name).toList());
    checkUniqueNames(
        "parameters", this.parameters.stream().map(ParameterDefinition::name).toList());
    this.outputPublishFailPolicy = outputPublishFailPolicy;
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
   * The model's parameters: what each deployment may set, within their ranges.
   *
   * @return them, in declaration order; immutable, and empty if the model has none
   */
  public List<ParameterDefinition> parameters() {
    return parameters;
  }

  /**
   * What the engine does with an output it fails to publish.
   *
   * @return the policy; {@link OutputPublishFailPolicy#DROP} unless the model chose another
   */
  public OutputPublishFailPolicy outputPublishFailPolicy() {
    return outputPublishFailPolicy;
  }

  /**
   * Checks that no two declarations share a name. Startup only.
   *
   * @param kind what they are, such as {@code "inputs"}, for the message
   * @param names their names, in declaration order
   * @throws IllegalArgumentException if two share a name
   */
  private static void checkUniqueNames(String kind, List<String> names) {
    Set<String> seen = new HashSet<>();
    for (String name : names) {
      if (!seen.add(name)) {
        throw new IllegalArgumentException("two " + kind + " are named '" + name + "'");
      }
    }
  }

  /**
   * What the engine does with an output a publisher fails to publish, such as an Aeron publication
   * with no room or no subscriber. The model chooses it, since only its developer knows whether a
   * late output is still worth anything. Each publisher fails on its own: an output that another
   * publisher published is never published to it again.
   */
  public enum OutputPublishFailPolicy {
    /** The output is dropped and counted: a value that arrives late is worth nothing. */
    DROP,
    /**
     * The output is kept and published again, before the new one, the next time the model produces
     * an output. The engine keeps a bounded number of them per publisher, set in its properties;
     * when they are full, the oldest is dropped and counted.
     */
    RETRY_WITH_NEXT_PUBLISHING
  }

  /**
   * What both kinds of configuration build the same way: the inputs, the parameters and the publish
   * fail policy. Not thread-safe; a model uses it once, when it is registered. Each {@code build}
   * returns its own copy, so the builder may go on afterwards.
   *
   * @param <B> the concrete builder, so {@link #input} chains with its own methods
   * @param <R> the configuration it builds
   */
  public abstract static class Builder<B extends Builder<B, R>, R extends ModelConfiguration> {

    final List<InputDefinition> inputs = new ArrayList<>();
    final List<ParameterDefinition> parameters = new ArrayList<>();
    OutputPublishFailPolicy outputPublishFailPolicy = OutputPublishFailPolicy.DROP;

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
     * Adds a whole-number parameter, such as a period in events.
     *
     * @param name how the model and its deployments refer to it, unique within the model
     * @param min the smallest value a deployment may set
     * @param max the largest value a deployment may set
     * @param defaultValue the value of a deployment that does not set it
     * @return this builder
     * @throws IllegalArgumentException if the name does not follow the naming convention, the range
     *     is empty, or the default is outside it
     */
    public B integerParameter(String name, long min, long max, long defaultValue) {
      parameters.add(ParameterDefinition.integer(name, min, max, defaultValue));
      return self();
    }

    /**
     * Adds a decimal parameter, such as a price limit, kept as an exact {@code Decimal64} mantissa.
     *
     * @param name how the model and its deployments refer to it, unique within the model
     * @param min the smallest value a deployment may set
     * @param max the largest value a deployment may set
     * @param defaultValue the value of a deployment that does not set it
     * @return this builder
     * @throws IllegalArgumentException if the name does not follow the naming convention, a value
     *     has more than 8 decimals or does not fit a {@code Decimal64}, the range is empty, or the
     *     default is outside it
     */
    public B decimalParameter(
        String name, BigDecimal min, BigDecimal max, BigDecimal defaultValue) {
      parameters.add(ParameterDefinition.decimal(name, min, max, defaultValue));
      return self();
    }

    /**
     * Chooses what the engine does with an output it fails to publish; {@link
     * OutputPublishFailPolicy#DROP} if not chosen.
     *
     * @param outputPublishFailPolicy the policy
     * @return this builder
     */
    public B outputPublishFailPolicy(OutputPublishFailPolicy outputPublishFailPolicy) {
      this.outputPublishFailPolicy = outputPublishFailPolicy;
      return self();
    }

    /**
     * Builds the configuration with what was declared so far.
     *
     * @return the configuration
     * @throws IllegalArgumentException if what was declared is not a valid configuration
     */
    public abstract R build();

    /**
     * This builder, as its own type.
     *
     * @return this
     */
    abstract B self();
  }
}
