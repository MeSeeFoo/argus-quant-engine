package com.argus.modelengine.domain.model.configuration;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What an {@link com.argus.modelengine.domain.model.AlertRule} declares: its inputs, the single
 * alert it raises, and the {@link AlertMode} that says how often the engine raises it (ADR 0014).
 * Immutable.
 */
public final class AlertRuleConfiguration extends ModelConfiguration {

  private final AlertMode mode;

  /**
   * Copies the inputs and checks them.
   *
   * @param inputs the rule's inputs, at least one, with unique names
   * @param alert the one alert it raises
   * @param mode how the engine raises it
   * @param outputPublishFailPolicy what the engine does with an output it fails to publish
   * @throws IllegalArgumentException if there is no input, or two share a name
   */
  public AlertRuleConfiguration(
      List<InputDefinition> inputs,
      OutputDefinition alert,
      AlertMode mode,
      OutputPublishFailPolicy outputPublishFailPolicy) {
    super(inputs, List.of(alert), outputPublishFailPolicy);
    this.mode = mode;
  }

  /**
   * Starts a configuration.
   *
   * @return an empty builder
   */
  public static Builder builder() {
    return new Builder();
  }

  /**
   * The one alert the rule raises.
   *
   * @return its definition
   */
  public OutputDefinition alert() {
    return outputs().get(0);
  }

  /**
   * How the engine raises the alert.
   *
   * @return the mode
   */
  public AlertMode mode() {
    return mode;
  }

  /** Builds an {@link AlertRuleConfiguration}. Not thread-safe; used once, at registration. */
  public static final class Builder
      extends ModelConfiguration.Builder<Builder, AlertRuleConfiguration> {

    private @Nullable OutputDefinition alert = null;
    private AlertMode mode = AlertMode.EDGE;

    /** Created by {@link AlertRuleConfiguration#builder}. */
    private Builder() {}

    /**
     * Declares the alert the rule raises. A rule raises exactly one, so this is called once.
     *
     * @param name how consumers refer to it
     * @param description what it means
     * @param mode how the engine raises it
     * @return this builder
     * @throws IllegalArgumentException if the name does not follow the naming convention, or the
     *     description is blank
     * @throws IllegalStateException if the alert was already declared
     */
    public Builder alert(String name, String description, AlertMode mode) {
      if (alert != null) {
        throw new IllegalStateException(
            "an alert rule raises one alert, already declared: '" + alert.name() + "'");
      }
      this.alert = new OutputDefinition(name, description);
      this.mode = mode;
      return this;
    }

    @Override
    public AlertRuleConfiguration build() {
      if (alert == null) {
        throw new IllegalArgumentException("an alert rule needs its alert");
      }
      return new AlertRuleConfiguration(inputs, alert, mode, outputPublishFailPolicy);
    }

    @Override
    Builder self() {
      return this;
    }
  }
}
