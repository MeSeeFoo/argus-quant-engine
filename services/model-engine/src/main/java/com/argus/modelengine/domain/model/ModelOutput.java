package com.argus.modelengine.domain.model;

/**
 * What one evaluation of a deployment produces, for the engine to publish: the values of an {@link
 * Indicator} or the alert of an {@link AlertRule}. Sealed, so whoever publishes it handles every
 * kind with a {@code switch}, and a new kind of output does not compile until it is handled.
 *
 * <p>It carries the event that triggered the evaluation, which the engine stamps before the model
 * runs, so a copy kept to be published again keeps its own trigger. Each deployment's output is one
 * reused object, so it is valid only until the deployment is evaluated again. Evaluator thread
 * only.
 */
public sealed interface ModelOutput permits IndicatorOutput, Alert {

  /**
   * Whether there is something to publish. Allocation-free.
   *
   * @return {@code true} if the output carries something to publish
   */
  boolean hasValue();

  /**
   * The event that triggered the evaluation that produced this output: what its message carries as
   * {@code triggerSequence}.
   *
   * @return the gateway's {@code sequence} of that event
   */
  long triggerSequence();

  /**
   * When the event that triggered the evaluation happened at the venue: what its message carries as
   * {@code triggerExchangeTimestamp}.
   *
   * @return that event's {@code exchangeTimestamp}, in epoch nanoseconds
   */
  long triggerExchangeTimestamp();
}
