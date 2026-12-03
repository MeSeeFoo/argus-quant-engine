package com.argus.modelengine.domain.model;

import com.argus.modelengine.domain.model.configuration.ModelConfiguration;

/**
 * A model the engine runs: it declares its inputs and outputs once, and is evaluated each time one
 * of its windows fires (ADR 0014, ADR 0029). There are two kinds, each with its own configuration
 * and its own evaluation: an {@link Indicator} computes values, an {@link AlertRule} decides
 * whether to raise an alert.
 */
public sealed interface Model permits Indicator, AlertRule {

  /**
   * What the model declares about itself. Read once, when the model is registered.
   *
   * @return its configuration
   */
  ModelConfiguration modelConfiguration();

  /**
   * The model's name, which the engine uses in its logs to say which model failed or could not
   * publish. Read once, when the model is deployed.
   *
   * @return the name, such as {@code "mid-price"}
   */
  String name();
}
