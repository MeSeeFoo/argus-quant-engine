package com.argus.modelengine.domain.model.configuration;

/**
 * One output a model declares: a value of an {@link com.argus.modelengine.domain.model.Indicator},
 * or the alert of an {@link com.argus.modelengine.domain.model.AlertRule}. Whether it is one or the
 * other is said by the configuration that holds it. Immutable, so safe from any thread.
 *
 * @param name how consumers and the UI refer to it, unique within the model: a lowercase letter,
 *     then lowercase letters, digits or underscores, as for inputs
 * @param description what it means, for the people who read the outputs; not blank
 */
public record OutputDefinition(String name, String description) {

  /**
   * Checks the name and the description once, when the model is registered.
   *
   * @throws IllegalArgumentException if the name does not follow the style above, or the
   *     description is blank
   */
  public OutputDefinition {
    NamingConvention.check("output", name);
    if (description.isBlank()) {
      throw new IllegalArgumentException("output '" + name + "' needs a description");
    }
  }
}
