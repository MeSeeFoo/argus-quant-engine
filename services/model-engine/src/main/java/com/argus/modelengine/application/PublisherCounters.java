package com.argus.modelengine.application;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Everything the {@link PublisherService} counts about the outputs, of every deployment, what the
 * metrics read. Written on the evaluator thread; read from any thread. What each transport
 * publishes or refuses, and why, is counted by its adapter.
 *
 * <p>The {@code count} methods allocate nothing. The service keeps each deployment's own counts,
 * for its logs.
 */
public final class PublisherCounters {

  private final AtomicLong producedIndicators = new AtomicLong();
  private final AtomicLong producedAlerts = new AtomicLong();
  private final AtomicLong droppedOutputs = new AtomicLong();
  private final AtomicLong publisherFailures = new AtomicLong();

  /**
   * Indicator outputs handed over to publish, each counted once whatever the number of publishers.
   *
   * @return the count since the engine started
   */
  public long producedIndicators() {
    return producedIndicators.get();
  }

  /**
   * Alerts handed over to publish, each counted once whatever the number of publishers.
   *
   * @return the count since the engine started
   */
  public long producedAlerts() {
    return producedAlerts.get();
  }

  /**
   * Outputs dropped while they waited to be retried, to make room for newer ones. Counted once for
   * each publisher that loses them.
   *
   * @return the count since the engine started
   */
  public long droppedOutputs() {
    return droppedOutputs.get();
  }

  /**
   * Times a publisher threw instead of returning {@code false}: a bug in its adapter.
   *
   * @return the count since the engine started
   */
  public long publisherFailures() {
    return publisherFailures.get();
  }

  /** Counts an indicator output handed over. Evaluator thread. */
  void countProducedIndicator() {
    producedIndicators.incrementAndGet();
  }

  /** Counts an alert handed over. Evaluator thread. */
  void countProducedAlert() {
    producedAlerts.incrementAndGet();
  }

  /** Counts an output dropped to make room. Evaluator thread. */
  void countDroppedOutput() {
    droppedOutputs.incrementAndGet();
  }

  /** Counts a publisher that threw. Evaluator thread. */
  void countPublisherFailure() {
    publisherFailures.incrementAndGet();
  }
}
