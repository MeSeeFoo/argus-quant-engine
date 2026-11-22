package com.argus.modelengine.domain.model;

/**
 * What one evaluation of a deployment produces, for the engine to publish: the values of an {@link
 * Indicator} or the alert of an {@link AlertRule}. Sealed, so whoever publishes it handles every
 * kind with a {@code switch}, and a new kind of output does not compile until it is handled.
 *
 * <p>Each deployment's output is one reused object, so it is valid only until the deployment is
 * evaluated again. Evaluator thread only.
 */
public sealed interface ModelOutput permits IndicatorOutput, Alert {

  /**
   * Whether there is something to publish. Allocation-free.
   *
   * @return {@code true} if the output carries something to publish
   */
  boolean hasValue();
}
