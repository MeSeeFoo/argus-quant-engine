package com.argus.modelengine.application.runner;

import com.argus.modelengine.domain.model.Alert;
import com.argus.modelengine.domain.model.AlertArming;
import com.argus.modelengine.domain.model.AlertRule;
import com.argus.modelengine.domain.model.DeploymentId;
import com.argus.modelengine.domain.model.MutableModelInputs;
import org.jspecify.annotations.Nullable;

/**
 * Runs a deployed {@link AlertRule}, with whether its alert is armed: the engine, not the rule,
 * keeps that state. Created by {@link ModelRunner#of}.
 */
final class AlertRuleRunner extends ModelRunner<Alert> {

  private final AlertRule rule;
  private final AlertArming arming;

  /**
   * Creates the runner, armed. Startup only.
   *
   * @param id the deployment
   * @param rule the rule, which holds the alert the engine allocated for it
   * @param inputs its inputs
   * @param counters where its failed evaluations are counted
   */
  AlertRuleRunner(
      DeploymentId id, AlertRule rule, MutableModelInputs inputs, RunnerCounters counters) {
    super(id, rule, inputs, counters);
    this.rule = rule;
    this.arming = new AlertArming(rule.modelConfiguration().mode());
  }

  @Override
  @Nullable Alert evaluateModel() {
    // The arming evaluates the rule, and returns the alert only when its mode says to publish it
    return arming.evaluate(rule, inputs);
  }
}
