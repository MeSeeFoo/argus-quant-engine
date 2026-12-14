package com.argus.modelengine.application.runner;

import com.argus.log.RateLimitedLog;
import com.argus.modelengine.domain.marketdata.MarketEvent;
import com.argus.modelengine.domain.model.AlertRule;
import com.argus.modelengine.domain.model.DeployedModel;
import com.argus.modelengine.domain.model.DeploymentId;
import com.argus.modelengine.domain.model.Indicator;
import com.argus.modelengine.domain.model.Model;
import com.argus.modelengine.domain.model.ModelOutput;
import com.argus.modelengine.domain.model.MutableModelInputs;
import com.argus.modelengine.domain.window.Window;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs one deployed model on the evaluator thread: holds the inputs it reads, evaluates the model
 * and returns what it produces, for the evaluator to publish. Each kind of model has its own
 * runner, holding only what that kind needs, so the evaluator runs them all the same way. Not to be
 * confused with {@link DeployedModel}, the domain's immutable record of a deployment, from which a
 * runner is created.
 *
 * <p>Nothing a model throws leaves the runner, so one failing deployment never stops the others.
 * Each runner logs its own failures, so one model that keeps throwing never hides another's.
 * Evaluator thread only.
 *
 * @param <O> what the model produces: {@code IndicatorOutput} or {@code Alert}
 */
public abstract sealed class ModelRunner<O extends ModelOutput>
    permits IndicatorRunner, AlertRuleRunner {

  private static final Logger LOG = LoggerFactory.getLogger(ModelRunner.class);
  // A broken model may throw on every event: the counters count them, the log samples them
  private static final Duration FAILURE_LOG_INTERVAL = Duration.ofSeconds(10);

  private final RateLimitedLog failureLog = new RateLimitedLog(LOG, FAILURE_LOG_INTERVAL);
  private final String failureMessage;
  private final RunnerCounters counters;

  final MutableModelInputs inputs;

  // Of this deployment only, for its log: the counters add up every deployment's
  private long failures = 0;

  /**
   * Creates the runner of a model with its inputs. Startup only.
   *
   * @param id the deployment, named in the failure log
   * @param model its model, named in the failure log too
   * @param inputs its inputs, one per window
   * @param counters where its failed evaluations are counted
   */
  ModelRunner(DeploymentId id, Model model, MutableModelInputs inputs, RunnerCounters counters) {
    this.inputs = inputs;
    this.counters = counters;
    this.failureMessage = "Model " + model.name() + " of " + id + " threw while evaluating";
  }

  /**
   * Creates the runner of either kind of model. Startup only.
   *
   * @param deployed the deployed model, which already holds its output
   * @param inputs its inputs, one per window
   * @param counters where failed evaluations are counted
   * @return the runner
   */
  public static ModelRunner<?> of(
      DeployedModel deployed, MutableModelInputs inputs, RunnerCounters counters) {
    return switch (deployed.model()) {
      case Indicator indicator -> new IndicatorRunner(deployed.id(), indicator, inputs, counters);
      case AlertRule rule -> new AlertRuleRunner(deployed.id(), rule, inputs, counters);
    };
  }

  /**
   * Updates the model's inputs with a window that fired, just before {@link #evaluate}: its inputs
   * find which of them it is, so the model reads it as the one that fired, and record the event
   * that made it fire, which the output will carry as its trigger. Evaluator thread.
   * Allocation-free.
   *
   * @param fired the view of the window that fired, as appending to it returned it
   * @param trigger the event appended, valid only during this call: only its {@code sequence} and
   *     {@code exchangeTimestamp} are kept
   * @throws IllegalArgumentException if the model has no input on that window
   */
  public void update(Window<?> fired, MarketEvent trigger) {
    inputs.fired(fired, trigger.sequence(), trigger.exchangeTimestamp());
  }

  /**
   * Runs the model with its inputs. A model that throws is counted and logged, at most once per
   * interval, and produces nothing: the event is not handled again. Never throws. Evaluator thread.
   * Allocation-free if the model is and nothing is logged.
   *
   * @return what the model produced, valid until it is evaluated again; {@code null} if nothing, or
   *     if it threw
   */
  public final @Nullable O evaluate() {
    try {
      return evaluateModel();
    } catch (RuntimeException failure) {
      counters.countFailedEvaluation();
      failures++;
      failureLog.error(failureMessage, failures, failure);
      return null;
    }
  }

  /**
   * Runs the model, the way its kind needs. Evaluator thread.
   *
   * @return what the model produced, or {@code null} if nothing
   * @throws RuntimeException whatever the model throws, which {@link #evaluate} counts and logs
   */
  abstract @Nullable O evaluateModel();
}
