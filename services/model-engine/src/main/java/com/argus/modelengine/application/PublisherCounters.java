package com.argus.modelengine.application;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Everything the {@link PublisherService} counts about the outputs, of every deployment, what the
 * metrics read. Written on the evaluator thread; read from any thread. What each transport
 * publishes or refuses, and why, is counted by its adapter.
 *
 * <p>The {@code count} methods allocate nothing and return the new total, which a rate-limited log
 * can report.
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

  /**
   * Counts an indicator output handed over. Evaluator thread.
   *
   * @return the count, this one included
   */
  long countProducedIndicator() {
    return producedIndicators.incrementAndGet();
  }

  /**
   * Counts an alert handed over. Evaluator thread.
   *
   * @return the count, this one included
   */
  long countProducedAlert() {
    return producedAlerts.incrementAndGet();
  }

  /**
   * Counts an output dropped to make room. Evaluator thread.
   *
   * @return the count, this one included
   */
  long countDroppedOutput() {
    return droppedOutputs.incrementAndGet();
  }

  /**
   * Counts a publisher that threw. Evaluator thread.
   *
   * @return the count, this one included
   */
  long countPublisherFailure() {
    return publisherFailures.incrementAndGet();
  }
}
