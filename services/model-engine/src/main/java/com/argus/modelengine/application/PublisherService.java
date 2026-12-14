package com.argus.modelengine.application;

import com.argus.log.RateLimitedLog;
import com.argus.modelengine.application.port.out.AlertPublisher;
import com.argus.modelengine.application.port.out.IndicatorPublisher;
import com.argus.modelengine.application.port.out.ModelOutputPublisher;
import com.argus.modelengine.domain.model.Alert;
import com.argus.modelengine.domain.model.DeployedModel;
import com.argus.modelengine.domain.model.DeploymentId;
import com.argus.modelengine.domain.model.IndicatorOutput;
import com.argus.modelengine.domain.model.ModelOutput;
import com.argus.modelengine.domain.model.OutputCopies;
import com.argus.modelengine.domain.model.OutputSource;
import com.argus.modelengine.domain.model.configuration.ModelConfiguration.OutputPublishFailPolicy;
import com.argus.modelengine.utils.CircularBuffer;
import java.time.Duration;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.stream.IntStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Where the evaluator hands what every deployment produces: the owner of the outbound publishers
 * (the Aeron and Kafka adapters, #113 and #114), which sends each output to every publisher of its
 * kind and follows the model's {@link OutputPublishFailPolicy} when one fails:
 *
 * <ul>
 *   <li>{@code DROP}: what a publisher refuses is lost. Its adapter has counted and logged it.
 *   <li>{@code RETRY_WITH_NEXT_PUBLISHING}: what a publisher refuses waits for it, as a copy, in
 *       its own {@link CircularBuffer}, and is published again before the next output, oldest
 *       first. Each publisher fails on its own: an output one published is never published to it
 *       again.
 * </ul>
 *
 * <p>The adapters count and log their own failures; this counts, in {@link PublisherCounters}, the
 * outputs it is handed, and counts and logs what it drops to make room and an adapter that throws
 * instead of returning {@code false}. Deployments are registered at startup; publishing runs on the
 * evaluator thread only, never blocks and allocates nothing while nothing is logged.
 */
public final class PublisherService {

  private static final Logger LOG = LoggerFactory.getLogger(PublisherService.class);
  // A transport that is down fails on every output: the adapters count them, the log samples them
  private static final Duration LOG_INTERVAL = Duration.ofSeconds(10);

  private final List<AlertPublisher> alertPublishers;
  private final List<IndicatorPublisher> indicatorPublishers;
  private final int retryBufferSize;
  private final PublisherCounters counters;
  // Every deployment, found by its output: one object per deployment, compared by identity, so
  // finding it allocates nothing
  private final IdentityHashMap<ModelOutput, Deployment> deployments = new IdentityHashMap<>();

  /**
   * Creates the service with its publishers. Startup only.
   *
   * @param alertPublishers where alerts go, in the order they are published to
   * @param indicatorPublishers where indicator values go, in the order they are published to
   * @param retryBufferSize how many outputs each deployment keeps per publisher under {@link
   *     OutputPublishFailPolicy#RETRY_WITH_NEXT_PUBLISHING}, at least 1
   * @param counters where outputs, the ones dropped, and publishers that throw are counted
   * @throws IllegalArgumentException if {@code retryBufferSize} is below 1
   */
  public PublisherService(
      List<AlertPublisher> alertPublishers,
      List<IndicatorPublisher> indicatorPublishers,
      int retryBufferSize,
      PublisherCounters counters) {
    if (retryBufferSize < 1) {
      throw new IllegalArgumentException(
          "retryBufferSize must be at least 1, was " + retryBufferSize);
    }
    this.alertPublishers = List.copyOf(alertPublishers);
    this.indicatorPublishers = List.copyOf(indicatorPublishers);
    this.retryBufferSize = retryBufferSize;
    this.counters = counters;
  }

  /**
   * Registers a deployment with its model's {@link OutputPublishFailPolicy}, and, if it retries,
   * allocates a buffer of copies per publisher of its kind, for the outputs waiting for each.
   * Startup only, once per deployment.
   *
   * @param deployed the deployment
   * @throws IllegalArgumentException if it is already registered
   */
  public void register(DeployedModel deployed) {
    ModelOutput output = deployed.output();
    OutputPublishFailPolicy policy =
        deployed.model().modelConfiguration().outputPublishFailPolicy();
    List<CircularBuffer<?>> waiting =
        switch (policy) {
          case DROP -> List.of();
          case RETRY_WITH_NEXT_PUBLISHING -> buffersPerPublisher(output);
        };
    Deployment deployment =
        new Deployment(
            OutputSource.of(deployed), policy, waiting, new DeploymentLog(deployed.id()));
    if (deployments.put(output, deployment) != null) {
      throw new IllegalArgumentException(deployed.id() + " is already registered");
    }
  }

  /**
   * Publishes what a deployment produced to every publisher of its kind, following its model's
   * {@link OutputPublishFailPolicy}. Evaluator thread. Allocation-free while nothing is logged.
   *
   * @param output the deployment's output, which has something to publish, valid only during this
   *     call: a copy is kept if a publisher fails and the model retries
   * @throws IllegalArgumentException if its deployment was not registered
   */
  public void publish(ModelOutput output) {
    Deployment deployment = deployments.get(output);
    if (deployment == null) {
      throw new IllegalArgumentException("the output of a deployment that is not registered");
    }
    switch (output) {
      case IndicatorOutput values -> {
        counters.countProducedIndicator();
        publishToAll(values, indicatorPublishers, deployment);
      }
      case Alert alert -> {
        counters.countProducedAlert();
        publishToAll(alert, alertPublishers, deployment);
      }
    }
  }

  /**
   * One empty buffer of copies per publisher of an output's kind. Startup only.
   *
   * @param output a deployment's output
   * @return the buffers, in the order of the publishers
   */
  private List<CircularBuffer<?>> buffersPerPublisher(ModelOutput output) {
    int publishers =
        switch (output) {
          case IndicatorOutput _ -> indicatorPublishers.size();
          case Alert _ -> alertPublishers.size();
        };
    return IntStream.range(0, publishers)
        .<CircularBuffer<?>>mapToObj(i -> OutputCopies.circularBufferFor(output, retryBufferSize))
        .toList();
  }

  /**
   * Publishes an output to every publisher of its kind, the way its deployment's policy says.
   *
   * @param output the output
   * @param publishers the publishers of its kind
   * @param deployment its deployment
   * @param <O> the kind of output
   */
  private <O extends ModelOutput> void publishToAll(
      O output, List<? extends ModelOutputPublisher<O>> publishers, Deployment deployment) {
    // By index: a for-each would allocate an iterator
    for (int i = 0; i < publishers.size(); i++) {
      ModelOutputPublisher<O> publisher = publishers.get(i);
      switch (deployment.policy()) {
        // What the publisher refuses is lost: its adapter has counted and logged it
        case DROP -> publishedTo(publisher, deployment, output);
        case RETRY_WITH_NEXT_PUBLISHING ->
            publishInOrder(publisher, deployment, output, deployment.<O>waitingFor(i));
      }
    }
  }

  /**
   * Publishes to one publisher the outputs waiting for it, then the new one, oldest to newest.
   * While an older one still waits, the new one is not even tried: it waits behind them, so the
   * publisher never receives them out of order. What is not published waits for the next time, as a
   * copy that keeps its trigger; when the buffer is full, the oldest is dropped and logged.
   *
   * @param publisher the publisher
   * @param deployment the deployment the outputs come from
   * @param output the new output
   * @param waiting copies of the outputs waiting for that publisher, oldest first
   * @param <O> the kind of output
   */
  private <O extends ModelOutput> void publishInOrder(
      ModelOutputPublisher<O> publisher,
      Deployment deployment,
      O output,
      CircularBuffer<O> waiting) {
    publishWaiting(publisher, deployment, waiting);
    boolean published = waiting.isEmpty() && publishedTo(publisher, deployment, output);
    if (!published && waiting.add(output)) {
      counters.countDroppedOutput();
      deployment.log().droppedOutput();
    }
  }

  /**
   * Publishes the outputs waiting for one publisher, oldest first, until one is refused: that one
   * and the rest go on waiting.
   *
   * @param publisher the publisher
   * @param deployment the deployment the outputs come from
   * @param waiting copies of the outputs waiting for it, oldest first
   * @param <O> the kind of output
   */
  private <O extends ModelOutput> void publishWaiting(
      ModelOutputPublisher<O> publisher, Deployment deployment, CircularBuffer<O> waiting) {
    boolean accepted = true;
    while (accepted && !waiting.isEmpty()) {
      accepted = publishedTo(publisher, deployment, waiting.oldest());
      if (accepted) {
        waiting.removeOldest();
      }
    }
  }

  /**
   * Publishes one output to one publisher. One that throws, which it must not, counts as one that
   * could not publish.
   *
   * @param publisher the publisher
   * @param deployment the deployment the output comes from
   * @param output the output
   * @param <O> the kind of output
   * @return {@code true} if it was published
   */
  private <O extends ModelOutput> boolean publishedTo(
      ModelOutputPublisher<O> publisher, Deployment deployment, O output) {
    try {
      return publisher.publish(deployment.source(), output);
    } catch (RuntimeException failure) {
      // An adapter's bug: it should report a failure by returning false
      counters.countPublisherFailure();
      deployment.log().publisherFailure(failure);
      return false;
    }
  }

  /**
   * A registered deployment: where its outputs come from, its model's policy and, under {@code
   * RETRY_WITH_NEXT_PUBLISHING}, the outputs waiting for each publisher of its kind.
   *
   * @param source the deployment and its instruments, handed to the publishers with every output
   * @param policy what to do with an output a publisher refuses
   * @param waiting one buffer of copies per publisher, in the same order; empty under {@code DROP}
   * @param log what goes wrong with its outputs
   */
  private record Deployment(
      OutputSource source,
      OutputPublishFailPolicy policy,
      List<CircularBuffer<?>> waiting,
      DeploymentLog log) {

    /**
     * The outputs waiting for one publisher. Allocation-free.
     *
     * @param publisher the publisher's position among those of the deployment's kind
     * @param <O> the deployment's kind of output
     * @return its buffer of copies, oldest first
     */
    @SuppressWarnings("unchecked") // register created the buffers of the deployment's own kind
    <O extends ModelOutput> CircularBuffer<O> waitingFor(int publisher) {
      return (CircularBuffer<O>) waiting.get(publisher);
    }
  }

  /**
   * What goes wrong with the outputs of one deployment, in the log, with the deployment's own
   * counts. One per deployment, so one never hides another's problems. Evaluator thread.
   */
  private static final class DeploymentLog {

    private final RateLimitedLog dropLog = new RateLimitedLog(LOG, LOG_INTERVAL);
    // Its own log, so a broken adapter never hides that outputs are lost
    private final RateLimitedLog failureLog = new RateLimitedLog(LOG, LOG_INTERVAL);
    // Built once: building them for each call would allocate, even when nothing is logged
    private final String dropMessage;
    private final String failureMessage;
    private long dropped = 0;
    private long failures = 0;

    /**
     * Creates the log of a deployment. Startup only.
     *
     * @param id the deployment, named in every line
     */
    DeploymentLog(DeploymentId id) {
      this.dropMessage =
          "Dropped the oldest output of " + id + " waiting for a publisher, to make room";
      this.failureMessage =
          "A publisher threw on an output of " + id + " instead of returning false";
    }

    /** Logs that an output was dropped to make room, at most once per interval. */
    void droppedOutput() {
      dropped++;
      dropLog.warn(dropMessage, dropped);
    }

    /**
     * Logs that a publisher threw, at most once per interval.
     *
     * @param failure what it threw
     */
    void publisherFailure(RuntimeException failure) {
      failures++;
      failureLog.error(failureMessage, failures, failure);
    }
  }
}
