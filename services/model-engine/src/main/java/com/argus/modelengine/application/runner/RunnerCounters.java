package com.argus.modelengine.application.runner;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Everything the runners count, of every deployment, what the metrics read. Written by the runners
 * on the evaluator thread; read from any thread. Publishing the outputs is counted where they are
 * published, not here.
 *
 * <p>The {@code count} methods allocate nothing. Each runner keeps its own deployment's count, for
 * its log.
 */
public final class RunnerCounters {

  private final AtomicLong failedEvaluations = new AtomicLong();

  /**
   * Evaluations that threw, of every model.
   *
   * @return the count since the engine started
   */
  public long failedEvaluations() {
    return failedEvaluations.get();
  }

  /** Counts an evaluation that threw. Evaluator thread. */
  void countFailedEvaluation() {
    failedEvaluations.incrementAndGet();
  }
}
