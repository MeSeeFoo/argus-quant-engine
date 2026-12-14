package com.argus.modelengine.domain.model;

import com.argus.modelengine.domain.model.configuration.AlertMode;
import com.argus.modelengine.domain.model.configuration.AlertRuleConfiguration;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * A model that decides whether to raise an alert (ADR 0014). A rule extends it and implements
 * {@link #evaluate}:
 *
 * <pre>{@code
 * protected Alert evaluate(ModelInputs inputs) {
 *   return price > limit ? alert().raise(Severity.WARNING, MESSAGE) : null;
 * }
 * }</pre>
 *
 * <p>The rule only says whether its condition holds now; the engine decides, with the rule's {@link
 * AlertMode}, whether that raises an alert, so a rule keeps no state of its own about what it
 * already raised.
 *
 * <p>The alert a rule returns is the one the engine allocated for its deployment, which it can only
 * reach through {@link #alert()}: its constructor and {@link #bind} are package-private, so a rule
 * can neither create its own nor replace it. One rule object serves one deployment.
 */
public abstract non-sealed class AlertRule implements Model {

  // The deployment's alert, set once when the rule is deployed
  private @Nullable Alert alert = null;

  /** For the rules that extend it. */
  protected AlertRule() {}

  @Override
  public abstract AlertRuleConfiguration modelConfiguration();

  /**
   * Runs one evaluation of the condition: lowers the alert, stamps it with the event that triggered
   * the evaluation, and evaluates the rule. Called through the {@link AlertArming} of the
   * deployment, on the evaluator thread. Allocation-free if the rule is.
   *
   * @param inputs the windows of all its inputs, which one fired and the event that made it fire;
   *     valid only during this call
   * @return the raised alert when the condition holds now, or {@code null}: also when the rule
   *     returned its alert without raising it, so an alert never counts as raised without having
   *     something to publish
   * @throws IllegalStateException if the rule is not deployed, or returned another alert than its
   *     own
   */
  public final @Nullable Alert resetAndEvaluate(ModelInputs inputs) {
    Alert own = alert();
    own.reset();
    own.triggeredBy(inputs);
    Alert returned = evaluate(inputs);
    if (returned != null && returned != own) {
      throw new IllegalStateException("an alert rule returns its own alert(), or null");
    }
    return returned != null && returned.raised() ? returned : null;
  }

  /**
   * Evaluates the rule's condition, each time one of its windows fires. It must not block or
   * allocate in steady state, and should not throw: a failure is counted and the engine carries on
   * with the next event. Whether a raised alert is published depends on the {@link AlertMode}.
   *
   * @param inputs the windows of all its inputs, and which one fired; valid only during this call
   * @return {@link #alert()}, {@linkplain Alert#raise raised}, when the condition holds now; {@code
   *     null}, or the alert without raising it, when it does not
   */
  protected abstract @Nullable Alert evaluate(ModelInputs inputs);

  /**
   * Whether a raised alert is cleared, so it can be raised again. Only asked in {@link
   * AlertMode#HYSTERESIS}, while the alert is raised; a rule in that mode overrides it with its
   * clearing condition, such as a price back below a lower threshold.
   *
   * @param inputs the windows of all its inputs, as in {@link #evaluate}
   * @return {@code true} when the alert is cleared; by default, as soon as the condition no longer
   *     holds, which makes hysteresis behave like {@link AlertMode#EDGE}
   */
  protected boolean cleared(ModelInputs inputs) {
    return resetAndEvaluate(inputs) == null;
  }

  /**
   * Reads the deployment's parameters, once, when the rule is deployed and before any evaluation. A
   * rule with parameters overrides it and keeps their values in its own fields, so evaluating never
   * looks them up by name. Does nothing by default.
   *
   * @param parameters the deployment's values, within the ranges the rule declares
   */
  protected void configure(ModelParameters parameters) {}

  /**
   * The deployment's alert, lowered at the start of each evaluation.
   *
   * @return it
   * @throws IllegalStateException if the rule is not deployed
   */
  protected final Alert alert() {
    if (alert == null) {
      throw new IllegalStateException("the alert rule is not deployed");
    }
    return alert;
  }

  /**
   * Gives the rule the alert of its deployment. Startup only; only {@link DeployedModel} calls it.
   *
   * @param alert the alert the engine allocated
   * @throws IllegalStateException if the rule is already deployed: one object per deployment
   */
  final void bind(Alert alert) {
    if (this.alert != null) {
      throw new IllegalStateException(
          "an alert rule object serves one deployment: create one per deployment");
    }
    this.alert = Objects.requireNonNull(alert);
  }
}
