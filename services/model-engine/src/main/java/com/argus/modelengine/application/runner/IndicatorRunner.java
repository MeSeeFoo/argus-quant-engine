package com.argus.modelengine.application.runner;

import com.argus.modelengine.domain.model.DeploymentId;
import com.argus.modelengine.domain.model.Indicator;
import com.argus.modelengine.domain.model.IndicatorOutput;
import com.argus.modelengine.domain.model.MutableModelInputs;
import org.jspecify.annotations.Nullable;

/** Runs a deployed {@link Indicator}. Created by {@link ModelRunner#of}. */
final class IndicatorRunner extends ModelRunner<IndicatorOutput> {

  private final Indicator indicator;

  /**
   * Creates the runner. Startup only.
   *
   * @param id the deployment
   * @param indicator the indicator, which holds the values the engine allocated for it
   * @param inputs its inputs
   * @param counters where its failed evaluations are counted
   */
  IndicatorRunner(
      DeploymentId id, Indicator indicator, MutableModelInputs inputs, RunnerCounters counters) {
    super(id, indicator, inputs, counters);
    this.indicator = indicator;
  }

  @Override
  @Nullable IndicatorOutput evaluateModel() {
    // Resets the values first, so the indicator only sets what it has this time
    return indicator.resetOutputAndEvaluate(inputs);
  }
}
