package com.argus.modelengine.config;

import static com.argus.modelengine.application.TestMarketData.bestBidAsk;
import static com.argus.modelengine.application.TestMarketData.trade;
import static com.argus.modelengine.domain.marketdata.MarketEventType.TRADE;
import static org.assertj.core.api.Assertions.assertThat;

import com.argus.modelengine.application.BackpressureStrategy;
import com.argus.modelengine.application.Evaluator;
import com.argus.modelengine.application.MarketDataCounters;
import com.argus.modelengine.application.MarketDataService;
import com.argus.modelengine.application.PublisherCounters;
import com.argus.modelengine.application.PublisherService;
import com.argus.modelengine.application.port.out.IndicatorPublisher;
import com.argus.modelengine.application.runner.RunnerCounters;
import com.argus.modelengine.domain.instrument.Instrument;
import com.argus.modelengine.domain.instrument.Instruments;
import com.argus.modelengine.domain.model.DeployedModel;
import com.argus.modelengine.domain.model.DeploymentId;
import com.argus.modelengine.domain.model.Indicator;
import com.argus.modelengine.domain.model.IndicatorOutput;
import com.argus.modelengine.domain.model.ModelInputs;
import com.argus.modelengine.domain.model.configuration.IndicatorConfiguration;
import com.argus.modelengine.domain.model.configuration.ModelConfiguration.OutputPublishFailPolicy;
import com.argus.modelengine.domain.window.WindowDefinition;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Each metric reads its own counter: metrics that share a name or a class have other counts. */
class EngineMetricsTest {

  private static final Instrument BTC = Instrument.parse("BINANCE:BTCUSDT");

  private final ModelEngineConfiguration configuration = new ModelEngineConfiguration();
  private final Instruments instruments = new Instruments(List.of(BTC));
  private final MarketDataCounters counters = new MarketDataCounters();
  private final RunnerCounters runnerCounters = new RunnerCounters();
  private final PublisherCounters publisherCounters = new PublisherCounters();
  private final MarketDataService marketData =
      new MarketDataService(
          configuration.marketDataEventChecker(instruments, counters),
          4,
          BackpressureStrategy.DROP_OLDEST,
          counters);
  private final DeployedModel failing =
      DeployedModel.deploy(
          new DeploymentId(1), new Failing(), Map.of("trades", BTC), Map.of(), instruments);
  private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

  @Test
  void exposesWhatHappensToTheMarketDataAndTheEvaluations() throws Exception {
    configuration.marketDataMetrics(counters).bindTo(registry);
    configuration.runnerMetrics(runnerCounters).bindTo(registry);
    Evaluator evaluator =
        new Evaluator(
            marketData.newPoller(),
            marketData.ringOverflowMechanism(),
            instruments.size(),
            List.of(failing),
            new PublisherService(List.of(), List.of(), 1, publisherCounters),
            runnerCounters);

    marketData.onTrade(1, trade(0, 1, 1));
    marketData.onTrade(1, trade(0, 2, 1)); // the same trade again
    marketData.onBestBidAsk(1, bestBidAsk(0, 6)); // 3, 4 and 5 are missing
    marketData.onBestBidAsk(1, bestBidAsk(0, 7)); // the same update again, twice
    marketData.onBestBidAsk(1, bestBidAsk(0, 8));
    evaluator.doWork();
    // Another gateway takes over with 9 trades at once: 4 fit in the ring, and are then skipped
    for (int i = 1; i <= 9; i++) {
      marketData.onTrade(2, trade(0, i, 1 + i));
    }
    evaluator.doWork();

    assertThat(count("argus.engine.publisher.sessions")).isEqualTo(2);
    assertThat(count("argus.engine.messages.missed")).isEqualTo(3);
    assertThat(count("argus.engine.events.duplicated", "type", "trade")).isEqualTo(1);
    assertThat(count("argus.engine.events.duplicated", "type", "best_bid_ask")).isEqualTo(2);
    assertThat(count("argus.engine.events.dropped", "reason", "ring_full")).isEqualTo(5);
    assertThat(count("argus.engine.events.dropped", "reason", "backlog_skipped")).isEqualTo(4);
    assertThat(count("argus.engine.evaluations.failed")).isEqualTo(1);
  }

  @Test
  void exposesWhatHappensToTheOutputs() {
    configuration.outputMetrics(publisherCounters).bindTo(registry);
    IndicatorPublisher broken =
        (source, values) -> {
          throw new IllegalStateException("adapter bug");
        };
    PublisherService service =
        new PublisherService(List.of(), List.of(broken, broken), 1, publisherCounters);
    service.register(failing);
    IndicatorOutput output = (IndicatorOutput) failing.output();

    // Both publishers throw every time, and each has room for only one output to wait
    for (int i = 0; i < 4; i++) {
      service.publish(output.set("value", i));
    }

    assertThat(count("argus.engine.outputs.produced", "type", "indicator")).isEqualTo(4);
    assertThat(count("argus.engine.outputs.produced", "type", "alert")).isZero();
    assertThat(count("argus.engine.outputs.dropped", "reason", "retry_buffer_full")).isEqualTo(6);
    assertThat(count("argus.engine.publishers.failed")).isEqualTo(8);
  }

  private double count(String name, String... tags) {
    return registry.get(name).tags(tags).functionCounter().count();
  }

  /** An indicator that fails on every trade, and whose outputs wait to be retried. */
  private static final class Failing extends Indicator {

    @Override
    public String name() {
      return "failing";
    }

    @Override
    public String version() {
      return "1.0.0";
    }

    @Override
    public IndicatorConfiguration modelConfiguration() {
      return IndicatorConfiguration.builder()
          .input("trades", TRADE, WindowDefinition.sliding(1))
          .output("value", "Set only by the tests")
          .outputPublishFailPolicy(OutputPublishFailPolicy.RETRY_WITH_NEXT_PUBLISHING)
          .build();
    }

    @Override
    protected IndicatorOutput evaluate(ModelInputs inputs) {
      throw new IllegalStateException("always fails");
    }
  }
}
