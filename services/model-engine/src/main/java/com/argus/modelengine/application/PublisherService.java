package com.argus.modelengine.application;

import com.argus.log.RateLimitedLog;
import com.argus.modelengine.application.port.out.AlertPublisher;
import com.argus.modelengine.application.port.out.IndicatorPublisher;
import com.argus.modelengine.application.port.out.ModelOutputPublisher;
import com.argus.modelengine.domain.model.Alert;
import com.argus.modelengine.domain.model.IndicatorOutput;
import com.argus.modelengine.domain.model.ModelOutput;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Where the evaluator hands what every deployment produces: the owner of the outbound publishers
 * (the Aeron and Kafka adapters, #113 and #114), which sends each output to every publisher of its
 * kind. Evaluator thread only: it must not block, and should allocate nothing.
 */
public class PublisherService {

  private static final Logger LOG = LoggerFactory.getLogger(PublisherService.class);
  // A broken model may throw on every event: the counters count them, the log samples them
  private static final Duration FAILURE_LOG_INTERVAL = Duration.ofSeconds(10);
  private static final int RETRY_BUFFER_SIZE = 64;
  private static final int RETRY_BUFFER_DROP_NUMBER = 8;

  private final RateLimitedLog failureLog = new RateLimitedLog(LOG, FAILURE_LOG_INTERVAL);

  private final List<AlertPublisher> alertPublishers;
  private final List<IndicatorPublisher> indicatorPublishers;

  private IndicatorOutput[] indicatorPendingRetries;
  private int indicatorPendingRetriesIndex = 0;
  private Alert[] alertPendingRetries;
  private int alertPendingRetriesIndex = 0;

  public PublisherService(
      List<AlertPublisher> alertPublishers, List<IndicatorPublisher> indicatorPublishers) {
    this.alertPublishers = alertPublishers;
    this.indicatorPublishers = indicatorPublishers;
  }

  /**
   * Publishes what a deployment produced to every publisher of its kind. Evaluator thread.
   *
   * @param modelOutput the output, which has something to publish, valid only during this call
   */
  public void publish(ModelOutput modelOutput) {
    switch (modelOutput) {
      case IndicatorOutput indicatorOutput ->
          publishToAll(indicatorOutput, this.indicatorPublishers, RetryPolicy.NO_RETRY);
      case Alert alert ->
          publishToAll(alert, this.alertPublishers, RetryPolicy.RETRY_WITH_NEXT_EVENT);
    }
  }

  private <O extends ModelOutput> void publishToAll(
      O output, List<? extends ModelOutputPublisher<O>> publishers, RetryPolicy retryPolicy) {
    // By index: a for-each would allocate an iterator
    for (int i = 0; i < publishers.size(); i++) {
      ModelOutputPublisher<O> modelOutputPublisher = publishers.get(i);
      retryPendingEvents(modelOutputPublisher);
      if (!publishedTo(modelOutputPublisher, output)) {
        // Here goes OutputPublishFailPolicy: drop it, or keep it for this publisher's next attempt
        switch (retryPolicy) {
          case RETRY_WITH_NEXT_EVENT -> storeToRetry(output);
          case NO_RETRY -> {}
        }
      }
    }
  }

  private <O extends ModelOutput> boolean publishedTo(ModelOutputPublisher<O> publisher, O output) {
    try {
      return publisher.publish(output);
    } catch (RuntimeException failure) {
      // An adapter's bug: it should report a failure by returning false
      failureLog.error("A publisher threw publishing an output", failure);
      return false;
    }
  }

  private <O extends ModelOutput> void storeToRetry(O output) {
    switch (output) {
      case Alert alert -> {
        if (alertPendingRetriesIndex >= RETRY_BUFFER_SIZE) {
          alertPendingRetriesIndex = removeOldestPendingRetry(alertPendingRetries);
        }
        alertPendingRetries[alertPendingRetriesIndex++].copyFrom(alert);
      }
      case IndicatorOutput indicatorOutput -> {
        if (indicatorPendingRetriesIndex >= RETRY_BUFFER_SIZE) {
          indicatorPendingRetriesIndex = removeOldestPendingRetry(indicatorPendingRetries);
        }
        indicatorPendingRetries[indicatorPendingRetriesIndex++].copyFrom(indicatorOutput);
      }
    }
  }

  private int removeOldestPendingRetry(ModelOutput[] modelOutputs, int slotsToMove) {
    for (int i = 0; i + slotsToMove < modelOutputs.length; i++) {
      modelOutputs[i] = modelOutputs[i + slotsToMove];
    }
    return modelOutputs.length - slotsToMove;
  }

  private <O extends ModelOutput> int retryPendingEvents(
      ModelOutputPublisher<O> publisher, O[] retriesBuffer, int retriesIndex) {
    int i;
    for (i = 0; i < retriesIndex; i++) {
      try {
        if (!publisher.publish(retriesBuffer[retriesIndex])) {
          break;
        }
      } catch (RuntimeException failure) {
        failureLog.error("A publisher retry threw publishing an output", failure);
        break;
      }
    }
    return removeOldestPendingRetry(retriesBuffer, retriesIndex - i);
  }

  private enum RetryPolicy {
    NO_RETRY,
    RETRY_WITH_NEXT_EVENT;
  }
}
