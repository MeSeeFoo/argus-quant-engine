package com.argus.modelengine.domain.model;

import com.argus.modelengine.domain.model.configuration.IndicatorConfiguration;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * A model that computes values, such as a moving average (ADR 0014): what becomes an {@code
 * IndicatorValue}. A model extends it and implements {@link #evaluate}:
 *
 * <pre>{@code
 * protected IndicatorOutput evaluate(ModelInputs inputs) {
 *   return output().set("sma", mantissa);   // or null: nothing to publish for this event
 * }
 * }</pre>
 *
 * <p>The values a model returns are the ones the engine allocated for its deployment, which it can
 * only reach through {@link #output()}: their constructor and {@link #bind} are package-private, so
 * a model can neither create its own nor replace them. One model object serves one deployment,
 * since it holds that deployment's values, and its own state.
 */
public abstract non-sealed class Indicator implements Model {

  // The deployment's values, set once when the model is deployed
  private @Nullable IndicatorOutput output = null;

  /** For the indicators that extend it. */
  protected Indicator() {}

  @Override
  public abstract IndicatorConfiguration modelConfiguration();

  /**
   * Runs one evaluation: resets the values, so the indicator only sets what it has, stamps them
   * with the event that triggered the evaluation, and evaluates the indicator. Called by the
   * engine, on the evaluator thread, each time one of its windows fires. Allocation-free if the
   * indicator is.
   *
   * @param inputs the windows of all its inputs, which one fired and the event that made it fire;
   *     valid only during this call
   * @return the deployment's values, or {@code null} when the indicator has nothing to publish
   * @throws IllegalStateException if the indicator is not deployed, or returned other values than
   *     its own
   */
  public final @Nullable IndicatorOutput resetOutputAndEvaluate(ModelInputs inputs) {
    IndicatorOutput values = output();
    values.reset();
    values.triggeredBy(inputs);
    IndicatorOutput returned = evaluate(inputs);
    if (returned != null && returned != values) {
      throw new IllegalStateException("an indicator returns its own output(), or null");
    }
    return returned;
  }

  /**
   * Evaluates the indicator, each time one of its windows fires. It must not block or allocate in
   * steady state, and should not throw: a failure is counted and the engine carries on with the
   * next event. The engine adds the deployment, its instruments and the event that triggered the
   * evaluation.
   *
   * @param inputs the windows of all its inputs, and which one fired; valid only during this call
   * @return {@link #output()}, with the values it has set; or {@code null} when it has nothing to
   *     publish for this event
   */
  protected abstract @Nullable IndicatorOutput evaluate(ModelInputs inputs);

  /**
   * Reads the deployment's parameters, once, when the indicator is deployed and before any
   * evaluation. An indicator with parameters overrides it and keeps their values in its own fields,
   * so evaluating never looks them up by name. Does nothing by default.
   *
   * @param parameters the deployment's values, within the ranges the indicator declares
   */
  protected void configure(ModelParameters parameters) {}

  /**
   * The deployment's values, all {@link IndicatorOutput#NO_VALUE} at the start of each evaluation.
   *
   * @return them
   * @throws IllegalStateException if the indicator is not deployed
   */
  protected final IndicatorOutput output() {
    if (output == null) {
      throw new IllegalStateException("the indicator is not deployed");
    }
    return output;
  }

  /**
   * Gives the indicator the values of its deployment. Startup only; only {@link DeployedModel}
   * calls it.
   *
   * @param output the values the engine allocated
   * @throws IllegalStateException if the indicator is already deployed: one object per deployment
   */
  final void bind(IndicatorOutput output) {
    if (this.output != null) {
      throw new IllegalStateException(
          "an indicator object serves one deployment: create one per deployment");
    }
    this.output = Objects.requireNonNull(output);
  }
}
