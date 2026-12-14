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

  /**
   * The version of the model's code, as {@code MAJOR.MINOR.PATCH}. Every change to the model raises
   * it, never lowers it, and starts the numbers after the raised one again at 0:
   *
   * <ul>
   *   <li>MAJOR: a change that breaks its deployments or the consumers of its outputs, such as
   *       renaming an input, removing an output or narrowing a parameter's range.
   *   <li>MINOR: an addition they can ignore, such as a new parameter with a default.
   *   <li>PATCH: a fix that changes nothing the model declares.
   * </ul>
   *
   * <p>Read once, at startup, by the {@link ModelCatalog}, which rejects any other format. A
   * deployment names the exact version it runs.
   *
   * @return the version, such as {@code "1.4.2"}: three numbers without leading zeros
   */
  String version();
}
