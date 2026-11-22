package com.argus.modelengine.domain.model;

import com.argus.modelengine.domain.model.configuration.AlertMode;
import org.jspecify.annotations.Nullable;

/**
 * Whether one deployment of an {@link AlertRule} may raise its alert now, following the rule's
 * {@link AlertMode}. The rule only says whether its condition holds; this keeps the state, so every
 * rule behaves the same way and a replay raises the same alerts as the original run.
 *
 * <p>One per deployment, created at startup. Used only on the evaluator thread. Allocation-free.
 */
public final class AlertArming {

  private final AlertMode mode;
  private boolean armed = true;

  /**
   * Creates the arming of one deployment, armed.
   *
   * @param mode how the rule's alert is raised
   */
  public AlertArming(AlertMode mode) {
    this.mode = mode;
  }

  /**
   * Evaluates the rule and decides whether its alert is published.
   *
   * <ul>
   *   <li>{@link AlertMode#LEVEL}: whenever the rule returns it.
   *   <li>{@link AlertMode#EDGE}: when armed; it re-arms on an evaluation where the rule returns
   *       none.
   *   <li>{@link AlertMode#HYSTERESIS}: when armed; while raised, only {@link AlertRule#cleared} is
   *       asked, and it re-arms when that returns {@code true}. The rule is evaluated again from
   *       the next event.
   * </ul>
   *
   * @param rule the deployment's rule
   * @param inputs its inputs, with the one that fired recorded
   * @return the rule's alert to publish, or {@code null} when none is
   */
  public @Nullable Alert evaluate(AlertRule rule, ModelInputs inputs) {
    @Nullable Alert publish = null;
    switch (mode) {
      case LEVEL -> publish = rule.resetAndEvaluate(inputs);
      case EDGE -> {
        Alert holds = rule.resetAndEvaluate(inputs);
        if (holds == null) {
          armed = true;
        } else if (armed) {
          armed = false;
          publish = holds;
        }
      }
      case HYSTERESIS -> {
        if (armed) {
          publish = rule.resetAndEvaluate(inputs);
          armed = publish == null;
        } else {
          armed = rule.cleared(inputs);
        }
      }
    }
    return publish;
  }

  /**
   * Whether the alert may be raised on the next evaluation. Always {@code true} in {@link
   * AlertMode#LEVEL}.
   *
   * @return {@code true} if armed
   */
  public boolean armed() {
    return armed;
  }
}
