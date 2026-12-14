package com.argus.modelengine.config;

import com.argus.agent.AgentLifecycle;
import com.argus.modelengine.application.Deployer;
import com.argus.modelengine.application.Evaluator;
import com.argus.modelengine.application.MarketDataCounters;
import com.argus.modelengine.application.MarketDataEventChecker;
import com.argus.modelengine.application.MarketDataService;
import com.argus.modelengine.application.PublisherCounters;
import com.argus.modelengine.application.PublisherService;
import com.argus.modelengine.application.runner.RunnerCounters;
import com.argus.modelengine.domain.feed.Deduplicator;
import com.argus.modelengine.domain.feed.SequenceGapDetector;
import com.argus.modelengine.domain.instrument.Instrument;
import com.argus.modelengine.domain.instrument.Instruments;
import com.argus.modelengine.domain.model.Model;
import com.argus.modelengine.domain.model.ModelCatalog;
import io.micrometer.core.instrument.FunctionCounter;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.util.List;
import java.util.function.Supplier;
import org.agrona.concurrent.BackoffIdleStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The engine itself, whatever its adapters: the instruments, the reader's use case, the ring and
 * the evaluator agent. Spring builds the objects and starts the agent, and is never on the path of
 * a message (ADR 0010).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ModelEngineProperties.class)
class ModelEngineConfiguration {

  private static final Logger LOG = LoggerFactory.getLogger(ModelEngineConfiguration.class);

  /**
   * The engine's instruments, in configuration order.
   *
   * @param properties the engine's properties
   * @return the numbered instruments
   */
  @Bean
  Instruments instruments(ModelEngineProperties properties) {
    LOG.info(
        "Handling {} instruments: {}", properties.instruments().size(), properties.instruments());
    return new Instruments(properties.instruments().stream().map(Instrument::parse).toList());
  }

  /**
   * The reader's checks: duplicate and old events, and gaps in {@code sequence}.
   *
   * @param instruments the engine's instruments
   * @param counters where what the checks find is counted
   * @return the checks
   */
  @Bean
  MarketDataEventChecker marketDataEventChecker(
      Instruments instruments, MarketDataCounters counters) {
    return new MarketDataEventChecker(
        new Deduplicator(instruments.size()),
        new Deduplicator(instruments.size()),
        new SequenceGapDetector(),
        counters);
  }

  /**
   * Everything the engine counts about the market data it reads, written by the reader and the
   * evaluator, and read by the metrics.
   *
   * @return the counters
   */
  @Bean
  MarketDataCounters marketDataCounters() {
    return new MarketDataCounters();
  }

  /**
   * The reader's use case and the Disruptor ring it publishes to.
   *
   * @param properties the engine's properties
   * @param checker the reader's checks
   * @param counters where what the ring loses is counted
   * @return the service
   */
  @Bean
  MarketDataService marketDataService(
      ModelEngineProperties properties,
      MarketDataEventChecker checker,
      MarketDataCounters counters) {
    return new MarketDataService(
        checker, properties.ringSize(), properties.backpressure(), counters);
  }

  /**
   * Everything the runners count about evaluating the models, read by the metrics.
   *
   * @return the counters
   */
  @Bean
  RunnerCounters runnerCounters() {
    return new RunnerCounters();
  }

  /**
   * Everything the publisher service counts about the outputs, read by the metrics.
   *
   * @return the counters
   */
  @Bean
  PublisherCounters publisherCounters() {
    return new PublisherCounters();
  }

  /**
   * Where the evaluator publishes what the deployments produce. No publisher yet: the Aeron and
   * Kafka ones arrive with #113 and #114.
   *
   * @param properties the engine's properties
   * @param counters where the outputs are counted
   * @return the service
   */
  @Bean
  PublisherService publisherService(ModelEngineProperties properties, PublisherCounters counters) {
    return new PublisherService(List.of(), List.of(), properties.outputRetryBufferSize(), counters);
  }

  /**
   * The models a deployment can name: one per {@code Supplier<Model>} bean, which creates a new
   * model object each time. None so far: the built-in models arrive with story 2.4.
   *
   * @param factories every such bean
   * @return the catalogue
   */
  @Bean
  ModelCatalog modelCatalog(ObjectProvider<Supplier<Model>> factories) {
    return new ModelCatalog(factories.orderedStream().toList());
  }

  /**
   * What turns the configured deployments into deployed models.
   *
   * @param catalog the models a deployment can name
   * @param instruments the engine's instruments
   * @return the deployer
   */
  @Bean
  Deployer deployer(ModelCatalog catalog, Instruments instruments) {
    return new Deployer(catalog, instruments);
  }

  /**
   * The evaluator agent, on its own thread from start to shut down, with every configured
   * deployment. An invalid one fails the startup.
   *
   * @param properties the engine's properties, with the deployments
   * @param deployer what deploys them
   * @param instruments the engine's instruments
   * @param marketDataService the ring to drain
   * @param publisherService where what the deployments produce is published
   * @param runnerCounters where failed evaluations are counted
   * @return the agent's lifecycle, started by Spring
   */
  @Bean
  AgentLifecycle evaluatorAgent(
      ModelEngineProperties properties,
      Deployer deployer,
      Instruments instruments,
      MarketDataService marketDataService,
      PublisherService publisherService,
      RunnerCounters runnerCounters) {
    return new AgentLifecycle(
        new Evaluator(
            marketDataService.newPoller(),
            marketDataService.ringOverflowMechanism(),
            instruments.size(),
            deployer.deploy(properties.deploymentDefinitions()),
            publisherService,
            runnerCounters),
        new BackoffIdleStrategy());
  }

  /**
   * Publishes what the engine counts about the market data it reads as metrics.
   *
   * @param counters the market data counters
   * @return the binder that registers them
   */
  @Bean
  MeterBinder marketDataMetrics(MarketDataCounters counters) {
    return registry -> {
      FunctionCounter.builder(
              "argus.engine.publisher.sessions", counters, MarketDataCounters::publisherSessions)
          .description("Gateway sessions that started sending, or took over")
          .register(registry);
      FunctionCounter.builder(
              "argus.engine.messages.missed", counters, MarketDataCounters::missedMessages)
          .description("Messages lost before the engine read them, found from jumps in sequence")
          .register(registry);
      FunctionCounter.builder(
              "argus.engine.events.duplicated", counters, MarketDataCounters::duplicateTrades)
          .description("Events ignored because they were not newer than the last one")
          .tag("type", "trade")
          .register(registry);
      FunctionCounter.builder(
              "argus.engine.events.duplicated", counters, MarketDataCounters::duplicateBestBidAsks)
          .description("Events ignored because they were not newer than the last one")
          .tag("type", "best_bid_ask")
          .register(registry);
      FunctionCounter.builder(
              "argus.engine.events.dropped", counters, MarketDataCounters::droppedEvents)
          .description("Events no model saw because the evaluator was behind")
          .tag("reason", "ring_full")
          .register(registry);
      FunctionCounter.builder(
              "argus.engine.events.dropped", counters, MarketDataCounters::skippedEvents)
          .description("Events no model saw because the evaluator was behind")
          .tag("reason", "backlog_skipped")
          .register(registry);
    };
  }

  /**
   * Publishes what the runners count as metrics.
   *
   * @param counters the runners' counters
   * @return the binder that registers them
   */
  @Bean
  MeterBinder runnerMetrics(RunnerCounters counters) {
    return registry ->
        FunctionCounter.builder(
                "argus.engine.evaluations.failed", counters, RunnerCounters::failedEvaluations)
            .description("Evaluations that threw, of every deployment")
            .register(registry);
  }

  /**
   * Publishes what the publisher service counts as metrics. What each transport publishes or
   * refuses belongs to its adapter.
   *
   * @param counters the publisher service's counters
   * @return the binder that registers them
   */
  @Bean
  MeterBinder outputMetrics(PublisherCounters counters) {
    return registry -> {
      FunctionCounter.builder(
              "argus.engine.outputs.produced", counters, PublisherCounters::producedIndicators)
          .description("Outputs the models handed over to publish")
          .tag("type", "indicator")
          .register(registry);
      FunctionCounter.builder(
              "argus.engine.outputs.produced", counters, PublisherCounters::producedAlerts)
          .description("Outputs the models handed over to publish")
          .tag("type", "alert")
          .register(registry);
      FunctionCounter.builder(
              "argus.engine.outputs.dropped", counters, PublisherCounters::droppedOutputs)
          .description("Outputs a publisher lost because too many were waiting for it")
          .tag("reason", "retry_buffer_full")
          .register(registry);
      FunctionCounter.builder(
              "argus.engine.publishers.failed", counters, PublisherCounters::publisherFailures)
          .description("Times a publisher threw instead of reporting a failure")
          .register(registry);
    };
  }
}
