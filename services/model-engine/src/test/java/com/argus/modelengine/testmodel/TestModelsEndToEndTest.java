package com.argus.modelengine.testmodel;

import static org.assertj.core.api.Assertions.assertThat;

import com.argus.modelengine.application.BackpressureStrategy;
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
import com.argus.modelengine.domain.marketdata.AggressorSide;
import com.argus.modelengine.domain.marketdata.BestBidAsk;
import com.argus.modelengine.domain.marketdata.Decimal64;
import com.argus.modelengine.domain.marketdata.Trade;
import com.argus.modelengine.domain.model.DeploymentDefinition;
import com.argus.modelengine.domain.model.DeploymentId;
import com.argus.modelengine.domain.model.IndicatorOutput;
import com.argus.modelengine.domain.model.ModelCatalog;
import com.argus.modelengine.domain.model.OutputSource;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * From a deployment's definition and the market data the reader takes in, to the outputs the
 * publishers receive, with nothing replaced but the transports at both ends.
 */
class TestModelsEndToEndTest {

  private static final Instrument BTC = Instrument.parse("BINANCE:BTCUSDT");
  private static final Instrument ETH = Instrument.parse("BINANCE:ETHUSDT");
  // 2001: no system clock could be taken for event time
  private static final long START = 1_000_000_000_000_000_000L;
  private static final long SECOND = 1_000_000_000L;

  private final Instruments instruments = new Instruments(List.of(BTC, ETH));
  private final MarketDataCounters counters = new MarketDataCounters();
  private final RunnerCounters runnerCounters = new RunnerCounters();
  private final MarketDataService marketData =
      new MarketDataService(
          new MarketDataEventChecker(
              new Deduplicator(instruments.size()),
              new Deduplicator(instruments.size()),
              new SequenceGapDetector(),
              counters),
          64,
          BackpressureStrategy.DROP_OLDEST,
          counters);
  private final List<Published> published = new ArrayList<>();
  private long nextSequence = 1;

  @AfterEach
  void noModelFailed() {
    assertThat(runnerCounters.failedEvaluations()).isZero();
  }

  @Test
  void aSlidingWindowOfOnePublishesOnEveryEvent() throws Exception {
    Evaluator evaluator = deploy(midPrice(1, BTC, Map.of()));

    quote(BTC, START, "100.00", "100.01");
    quote(BTC, START + SECOND, "100.01", "100.05");
    evaluator.doWork();

    assertThat(published)
        .containsExactly(
            new Published(source(1, BTC), 1, START, "100.005", "0.01"),
            new Published(source(1, BTC), 2, START + SECOND, "100.03", "0.04"));
  }

  @Test
  void aTumblingWindowPublishesOncePerSliceWithEventTime() throws Exception {
    Evaluator evaluator =
        deploy(
            new DeploymentDefinition(
                2, "slice-volume", "1.0.0", Map.of("trades", BTC.toString()), Map.of()));

    // Two slices of 5 trades and 2 trades of a third, one every half second
    for (int i = 0; i < 12; i++) {
      trade(BTC, START + i * SECOND / 2, "0.1");
    }
    evaluator.doWork();

    assertThat(published)
        .containsExactly(
            new Published(source(2, BTC), 5, START + 2 * SECOND, "0.5", "2"),
            new Published(source(2, BTC), 10, START + 9 * SECOND / 2, "0.5", "2"));
  }

  @Test
  void publishesNothingWhenTheModelSetsNoValue() throws Exception {
    Evaluator evaluator = deploy(midPrice(1, BTC, Map.of("max_spread", new BigDecimal("0.05"))));

    quote(BTC, START, "100.00", "100.06");
    quote(BTC, START + SECOND, "100.00", "100.05");
    evaluator.doWork();

    assertThat(published)
        .as("only the second spread is within the parameter")
        .extracting(Published::triggerSequence)
        .containsExactly(2L);
  }

  @Test
  void eachDeploymentOfAModelHasItsOwnInstrumentAndParameters() throws Exception {
    Evaluator evaluator =
        deploy(
            midPrice(1, BTC, Map.of()),
            midPrice(2, ETH, Map.of()),
            midPrice(3, BTC, Map.of("max_spread", new BigDecimal("0.01"))));

    quote(BTC, START, "100.00", "100.02");
    quote(ETH, START, "10.00", "10.02");
    evaluator.doWork();

    assertThat(published)
        .as("deployment 3 does not accept that spread")
        .containsExactly(
            new Published(source(1, BTC), 1, START, "100.01", "0.02"),
            new Published(source(2, ETH), 2, START, "10.01", "0.02"));
  }

  private static DeploymentDefinition midPrice(
      long id, Instrument instrument, Map<String, BigDecimal> parameters) {
    return new DeploymentDefinition(
        id, "mid-price", "1.0.0", Map.of("quotes", instrument.toString()), parameters);
  }

  private static OutputSource source(long id, Instrument instrument) {
    return new OutputSource(new DeploymentId(id), List.of(instrument));
  }

  private Evaluator deploy(DeploymentDefinition... definitions) {
    ModelCatalog catalog = new ModelCatalog(List.of(MidPrice::new, SliceVolume::new));
    return new Evaluator(
        marketData.newPoller(),
        marketData.ringOverflowMechanism(),
        instruments.size(),
        new Deployer(catalog, instruments).deploy(List.of(definitions)),
        new PublisherService(List.of(), List.of(this::publish), 4, new PublisherCounters()),
        runnerCounters);
  }

  private boolean publish(OutputSource source, IndicatorOutput values) {
    return published.add(
        new Published(
            source,
            values.triggerSequence(),
            values.triggerExchangeTimestamp(),
            text(values.valueMantissa(0)),
            text(values.valueMantissa(1))));
  }

  private static String text(long mantissa) {
    return Decimal64.toBigDecimal(mantissa).stripTrailingZeros().toPlainString();
  }

  private void quote(Instrument instrument, long exchangeTimestamp, String bid, String ask) {
    long sequence = nextSequence++;
    marketData.onBestBidAsk(
        1,
        new Quote(
            instruments.indexOf(instrument),
            sequence,
            exchangeTimestamp,
            exchangeTimestamp,
            sequence,
            Decimal64.mantissaOf(new BigDecimal(bid)),
            1,
            Decimal64.mantissaOf(new BigDecimal(ask)),
            1));
  }

  private void trade(Instrument instrument, long exchangeTimestamp, String quantity) {
    long sequence = nextSequence++;
    marketData.onTrade(
        1,
        new Execution(
            instruments.indexOf(instrument),
            sequence,
            exchangeTimestamp,
            exchangeTimestamp,
            sequence,
            1,
            Decimal64.mantissaOf(new BigDecimal(quantity)),
            AggressorSide.BUY));
  }

  /** What a publisher received: where it comes from, its trigger and its two values. */
  private record Published(
      OutputSource source,
      long triggerSequence,
      long triggerExchangeTimestamp,
      String first,
      String second) {}

  /** A top-of-book update; a record, so its getters implement the interface. */
  private record Quote(
      int instrumentId,
      long sequence,
      long exchangeTimestamp,
      long receiveTimestamp,
      long bookUpdateId,
      long bidPriceMantissa,
      long bidQuantityMantissa,
      long askPriceMantissa,
      long askQuantityMantissa)
      implements BestBidAsk {}

  /** A trade; a record, so its getters implement the interface. */
  private record Execution(
      int instrumentId,
      long sequence,
      long exchangeTimestamp,
      long receiveTimestamp,
      long tradeId,
      long priceMantissa,
      long quantityMantissa,
      AggressorSide aggressorSide)
      implements Trade {}
}
