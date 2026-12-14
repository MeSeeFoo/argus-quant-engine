package com.argus.modelengine.application;

import static com.argus.modelengine.application.TestMarketData.trade;
import static com.argus.modelengine.domain.marketdata.MarketEventType.BEST_BID_ASK;
import static com.argus.modelengine.domain.marketdata.MarketEventType.TRADE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.argus.modelengine.application.TestMarketData.SampleBestBidAsk;
import com.argus.modelengine.application.runner.RunnerCounters;
import com.argus.modelengine.domain.feed.Deduplicator;
import com.argus.modelengine.domain.feed.SequenceGapDetector;
import com.argus.modelengine.domain.instrument.Instrument;
import com.argus.modelengine.domain.instrument.Instruments;
import com.argus.modelengine.domain.marketdata.Trade;
import com.argus.modelengine.domain.model.Alert;
import com.argus.modelengine.domain.model.AlertRule;
import com.argus.modelengine.domain.model.DeployedModel;
import com.argus.modelengine.domain.model.DeploymentId;
import com.argus.modelengine.domain.model.Indicator;
import com.argus.modelengine.domain.model.IndicatorOutput;
import com.argus.modelengine.domain.model.Model;
import com.argus.modelengine.domain.model.ModelInputs;
import com.argus.modelengine.domain.model.OutputSource;
import com.argus.modelengine.domain.model.configuration.AlertMode;
import com.argus.modelengine.domain.model.configuration.AlertRuleConfiguration;
import com.argus.modelengine.domain.model.configuration.IndicatorConfiguration;
import com.argus.modelengine.domain.model.configuration.ModelConfiguration.OutputPublishFailPolicy;
import com.argus.modelengine.domain.window.WindowDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class EvaluatorTest {

  private static final int SESSION = 1;
  private static final Instrument SAN = Instrument.parse("EUREX:SAN");
  private static final Instrument BBV = Instrument.parse("EUREX:BBV");

  private final Instruments instruments = new Instruments(List.of(SAN, BBV));
  private final MarketDataCounters counters = new MarketDataCounters();
  private final MarketDataService reader =
      new MarketDataService(
          new MarketDataEventChecker(
              new Deduplicator(2), new Deduplicator(2), new SequenceGapDetector(), counters),
          512,
          BackpressureStrategy.DROP_OLDEST,
          counters);
  private final List<Long> publishedValues = new ArrayList<>();
  private final List<Long> publishedTriggers = new ArrayList<>();
  private final List<Long> publishedTriggerTimestamps = new ArrayList<>();
  private final List<OutputSource> publishedSources = new ArrayList<>();
  private final List<String> publishedAlerts = new ArrayList<>();
  private final RunnerCounters runnerCounters = new RunnerCounters();
  private final PublisherService publisherService =
      new PublisherService(
          List.of((source, alert) -> publishedAlerts.add(alert.message())),
          List.of(this::recordValues),
          4,
          new PublisherCounters());
  private long nextSequence = 1;
  private long nextId = 1;
  private long nextDeploymentId = 1;

  /** Model Y: every trade and every top-of-book update of one instrument. */
  private final IndicatorConfiguration modelY =
      IndicatorConfiguration.builder()
          .input("trades", TRADE, WindowDefinition.sliding(1))
          .input("quotes", BEST_BID_ASK, WindowDefinition.sliding(1))
          .output("last_trade_id", "Id of the last trade")
          .build();

  /** Model Z: the top of book in slices of 3 updates. */
  private final IndicatorConfiguration modelZ =
      IndicatorConfiguration.builder()
          .input("quotes", BEST_BID_ASK, WindowDefinition.tumbling(3))
          .output("slices", "Slices closed so far")
          .build();

  @Test
  void runsAnAlertRuleThroughItsArming() throws Exception {
    RecordingRule rule = new RecordingRule();
    Evaluator evaluator = evaluator(deploy(rule, Map.of("trades", SAN)));

    publishTrade(0);
    publishTrade(0);
    evaluator.doWork();

    assertThat(rule.evaluations).as("EDGE evaluates the condition every time").isEqualTo(2);
  }

  @Test
  void publishesARaisedAlertOncePerEdge() throws Exception {
    Evaluator evaluator = evaluator(deploy(new RecordingRule(), Map.of("trades", SAN)));

    publishTrade(0);
    publishTrade(0);
    evaluator.doWork();

    assertThat(publishedAlerts)
        .as("EDGE publishes only when it becomes true")
        .containsExactly("a trade");
  }

  @Test
  void publishesTheValuesAnIndicatorSetsAfterEachEvaluation() throws Exception {
    RecordingModel y = new RecordingModel(modelY);
    y.publish = true;
    Evaluator evaluator = evaluator(deploy(y, Map.of("trades", SAN, "quotes", SAN)));

    publishTrade(0);
    publishTrade(0);
    evaluator.doWork();

    assertThat(publishedValues)
        .as("each output is published before it is reused")
        .containsExactly(1L, 2L);
    assertThat(runnerCounters.failedEvaluations()).isZero();
  }

  @Test
  void publishesEachOutputWithItsTriggerAndItsDeployment() throws Exception {
    RecordingModel y = new RecordingModel(modelY);
    y.publish = true;
    Evaluator evaluator = evaluator(deploy(y, Map.of("trades", SAN, "quotes", SAN)));

    publishTrade(0);
    publishBestBidAsk(0);
    evaluator.doWork();

    assertThat(publishedTriggers)
        .as("the sequence of the event that fired")
        .containsExactly(1L, 2L);
    assertThat(publishedTriggerTimestamps).containsExactly(11L, 21L);
    assertThat(publishedSources)
        .as("trades and quotes of one instrument: it is listed once")
        .containsOnly(new OutputSource(new DeploymentId(1), List.of(SAN)));
  }

  @Test
  void aRetriedOutputKeepsTheTriggerOfItsOwnEvaluation() throws Exception {
    boolean[] up = {false};
    PublisherService flaky =
        new PublisherService(
            List.of(),
            List.of((source, values) -> up[0] && recordValues(source, values)),
            4,
            new PublisherCounters());
    RecordingModel y =
        new RecordingModel(
            IndicatorConfiguration.builder()
                .input("trades", TRADE, WindowDefinition.sliding(1))
                .input("quotes", BEST_BID_ASK, WindowDefinition.sliding(1))
                .output("last_trade_id", "Id of the last trade")
                .outputPublishFailPolicy(OutputPublishFailPolicy.RETRY_WITH_NEXT_PUBLISHING)
                .build());
    y.publish = true;
    Evaluator evaluator =
        new Evaluator(
            reader.newPoller(),
            reader.ringOverflowMechanism(),
            instruments.size(),
            List.of(deploy(y, Map.of("trades", SAN, "quotes", SAN))),
            flaky,
            runnerCounters);

    publishTrade(0);
    evaluator.doWork();
    up[0] = true;
    publishTrade(0);
    evaluator.doWork();

    assertThat(publishedValues).containsExactly(1L, 2L);
    assertThat(publishedTriggers)
        .as("the copy kept the trigger of the evaluation that produced it")
        .containsExactly(1L, 2L);
  }

  @Test
  void publishesNothingWhenTheIndicatorHasNothing() throws Exception {
    RecordingModel y = new RecordingModel(modelY);
    Evaluator evaluator = evaluator(deploy(y, Map.of("trades", SAN, "quotes", SAN)));

    publishTrade(0);
    evaluator.doWork();

    assertThat(publishedValues).isEmpty();
  }

  @Test
  void aFailingModelPublishesNothing() throws Exception {
    RecordingModel failing = new RecordingModel(modelY);
    failing.publish = true;
    failing.fail = true;
    Evaluator evaluator = evaluator(deploy(failing, Map.of("trades", SAN, "quotes", SAN)));

    publishTrade(0);
    evaluator.doWork();

    assertThat(publishedValues).isEmpty();
    assertThat(runnerCounters.failedEvaluations()).isEqualTo(1);
  }

  @Test
  void runsTheModelOfAWindowThatFiresWithAllItsInputs() throws Exception {
    RecordingModel y = new RecordingModel(modelY);
    Evaluator evaluator = evaluator(deploy(y, Map.of("trades", SAN, "quotes", SAN)));

    publishTrade(0);
    evaluator.doWork();

    assertThat(y.fired).containsExactly("trades");
    assertThat(y.lastTradeIds).containsExactly(1L);
    assertThat(y.quotesSeen).containsExactly(0);
  }

  @Test
  void theOtherInputsAreReadAsTheyAreAtThatMoment() throws Exception {
    RecordingModel y = new RecordingModel(modelY);
    Evaluator evaluator = evaluator(deploy(y, Map.of("trades", SAN, "quotes", SAN)));

    publishBestBidAsk(0);
    publishTrade(0);
    evaluator.doWork();

    assertThat(y.fired).containsExactly("quotes", "trades");
    assertThat(y.quotesSeen).containsExactly(1, 1);
  }

  @Test
  void deploymentsThatDeclareTheSameWindowShareIt(CapturedOutput output) throws Exception {
    RecordingModel first = new RecordingModel(modelY);
    RecordingModel second = new RecordingModel(modelY);
    RecordingModel onBbv = new RecordingModel(modelY);
    Evaluator evaluator =
        evaluator(
            deploy(first, Map.of("trades", SAN, "quotes", SAN)),
            deploy(second, Map.of("trades", SAN, "quotes", SAN)),
            deploy(onBbv, Map.of("trades", BBV, "quotes", BBV)));

    publishTrade(0);
    evaluator.doWork();

    assertThat(output)
        .as("one window per instrument, kind and definition")
        .contains("Evaluating 3 deployed models, with 4 windows");
    assertThat(first.fired).containsExactly("trades");
    assertThat(second.fired).as("every model that declared it runs").containsExactly("trades");
    assertThat(second.lastTradeIds).isEqualTo(first.lastTradeIds).containsExactly(1L);
    assertThat(onBbv.fired).isEmpty();
  }

  @Test
  void everyWindowHoldsTheEventBeforeAnyModelRuns() throws Exception {
    TwoWindowsModel model = new TwoWindowsModel("last", "recent");
    Evaluator evaluator = evaluator(deploy(model, Map.of("last", SAN, "recent", SAN)));

    publishTrade(0);
    publishTrade(0);
    publishTrade(0);
    evaluator.doWork();

    assertThat(model.seen)
        .as("input that fired: newest trade of 'last', newest trade of 'recent'")
        .containsExactly("last: 1, 0", "last: 2, 2", "recent: 2, 2", "last: 3, 3", "recent: 3, 3");
  }

  @Test
  void aDeploymentGivesTheSameResultsWhateverTheOthersDeclare() throws Exception {
    // The same two windows in the opposite order, and first: it creates the windows both share
    TwoWindowsModel neighbour = new TwoWindowsModel("recent", "last");
    TwoWindowsModel model = new TwoWindowsModel("last", "recent");
    Map<String, Instrument> bindings = Map.of("last", SAN, "recent", SAN);
    Evaluator evaluator = evaluator(deploy(neighbour, bindings), deploy(model, bindings));

    publishTrade(0);
    publishTrade(0);
    evaluator.doWork();

    assertThat(model.seen)
        .as("as when it runs alone: its inputs fire in the order it declared them")
        .containsExactly("last: 1, 0", "last: 2, 2", "recent: 2, 2");
    assertThat(neighbour.seen).containsExactly("last: 1, 0", "recent: 2, 2", "last: 2, 2");
  }

  @Test
  void eachFailingDeploymentIsLoggedWithItsOwnCount(CapturedOutput output) throws Exception {
    RecordingModel first = new RecordingModel(modelY);
    first.fail = true;
    RecordingModel second = new RecordingModel(modelY);
    second.fail = true;
    Evaluator evaluator =
        evaluator(
            deploy(first, Map.of("trades", SAN, "quotes", SAN)),
            deploy(second, Map.of("trades", SAN, "quotes", SAN)));

    publishTrade(0);
    evaluator.doWork();

    assertThat(output)
        .contains("deployment 1 threw while evaluating (1 so far")
        .contains("deployment 2 threw while evaluating (1 so far");
    assertThat(runnerCounters.failedEvaluations()).as("the metric adds them up").isEqualTo(2);
  }

  @Test
  void eventsOfOtherInstrumentsDoNotReachTheWindows() throws Exception {
    RecordingModel y = new RecordingModel(modelY);
    Evaluator evaluator = evaluator(deploy(y, Map.of("trades", BBV, "quotes", BBV)));

    publishTrade(0);
    publishBestBidAsk(0);
    evaluator.doWork();

    assertThat(y.fired).isEmpty();
  }

  @Test
  void aTumblingWindowRunsItsModelOncePerSlice() throws Exception {
    RecordingModel z = new RecordingModel(modelZ);
    Evaluator evaluator = evaluator(deploy(z, Map.of("quotes", SAN)));

    for (int i = 0; i < 7; i++) {
      publishBestBidAsk(0);
    }
    evaluator.doWork();

    assertThat(z.fired).containsExactly("quotes", "quotes");
  }

  @Test
  void handlesNoMoreThanTheBatchLimitPerDutyCycle() throws Exception {
    Evaluator evaluator = evaluator();
    for (int i = 0; i < Evaluator.BATCH_LIMIT + 44; i++) {
      publishTrade(0);
    }

    assertThat(evaluator.doWork()).isEqualTo(Evaluator.BATCH_LIMIT);
    assertThat(evaluator.doWork()).isEqualTo(44);
    assertThat(evaluator.doWork()).isZero();
  }

  @Test
  void aFailingModelIsLoggedWithWhatItThrew(CapturedOutput output) throws Exception {
    RecordingModel failing = new RecordingModel(modelY);
    failing.fail = true;
    Evaluator evaluator = evaluator(deploy(failing, Map.of("trades", SAN, "quotes", SAN)));

    publishTrade(0);
    publishTrade(0);
    evaluator.doWork();

    assertThat(output)
        .contains("Model recording of deployment 1 threw while evaluating")
        .contains("(1 so far")
        .contains("deliberate failure")
        .doesNotContain("(2 so far");
  }

  @Test
  void aFailingModelIsCountedAndTheOthersGoOn() throws Exception {
    RecordingModel failing = new RecordingModel(modelY);
    failing.fail = true;
    RecordingModel y = new RecordingModel(modelY);
    Evaluator evaluator =
        evaluator(
            deploy(failing, Map.of("trades", SAN, "quotes", SAN)),
            deploy(y, Map.of("trades", SAN, "quotes", SAN)));

    publishTrade(0);
    publishTrade(0);

    assertThat(evaluator.doWork()).isEqualTo(2);
    assertThat(runnerCounters.failedEvaluations()).isEqualTo(2);
    assertThat(y.fired).hasSize(2);
  }

  @Test
  void aFailingAlertRuleIsCountedAndPublishesNothing() throws Exception {
    RecordingRule failing = new RecordingRule();
    failing.fail = true;
    Evaluator evaluator = evaluator(deploy(failing, Map.of("trades", SAN)));

    publishTrade(0);
    publishTrade(0);

    assertThat(evaluator.doWork()).isEqualTo(2);
    assertThat(runnerCounters.failedEvaluations()).isEqualTo(2);
    assertThat(publishedAlerts).isEmpty();
  }

  @Test
  void rejectsADeploymentOnAnInstrumentItDoesNotHandle() {
    DeployedModel onBbv = deploy(new RecordingModel(modelZ), Map.of("quotes", BBV));

    assertThatThrownBy(
            () ->
                new Evaluator(
                    reader.newPoller(),
                    reader.ringOverflowMechanism(),
                    1,
                    List.of(onBbv),
                    publisherService,
                    runnerCounters))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("'quotes'");
  }

  @Test
  void rejectsTwoDeploymentsWithTheSameId() {
    DeployedModel first =
        DeployedModel.deploy(
            new DeploymentId(7),
            new RecordingModel(modelZ),
            Map.of("quotes", SAN),
            Map.of(),
            instruments);
    DeployedModel second =
        DeployedModel.deploy(
            new DeploymentId(7),
            new RecordingModel(modelZ),
            Map.of("quotes", BBV),
            Map.of(),
            instruments);

    assertThatThrownBy(() -> evaluator(first, second))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("deployment 7 is configured twice");
  }

  private Evaluator evaluator(DeployedModel... models) {
    return new Evaluator(
        reader.newPoller(),
        reader.ringOverflowMechanism(),
        instruments.size(),
        List.of(models),
        publisherService,
        runnerCounters);
  }

  private DeployedModel deploy(Model model, Map<String, Instrument> bindings) {
    // Each deployment with an id of its own, as the engine requires
    DeploymentId id = new DeploymentId(nextDeploymentId++);
    return DeployedModel.deploy(id, model, bindings, Map.of(), instruments);
  }

  /**
   * The indicator publisher of the tests: writes down each output's first value, its trigger and
   * its source.
   *
   * @param source the deployment and instruments the values come from
   * @param values the values
   * @return always {@code true}
   */
  private boolean recordValues(OutputSource source, IndicatorOutput values) {
    publishedValues.add(values.valueMantissa(0));
    publishedTriggers.add(values.triggerSequence());
    publishedTriggerTimestamps.add(values.triggerExchangeTimestamp());
    publishedSources.add(source);
    return true;
  }

  private void publishTrade(int instrumentId) {
    reader.onTrade(SESSION, trade(instrumentId, nextSequence++, nextId++));
  }

  private void publishBestBidAsk(int instrumentId) {
    reader.onBestBidAsk(
        SESSION,
        new SampleBestBidAsk(instrumentId, nextSequence++, 21, 22, nextId++, 100, 1, 101, 2));
  }

  /** Writes down what it saw at each evaluation. */
  private static final class RecordingModel extends Indicator {

    final List<String> fired = new ArrayList<>();
    final List<Long> lastTradeIds = new ArrayList<>();
    final List<Integer> quotesSeen = new ArrayList<>();
    boolean fail = false;
    // Whether it publishes the last trade id as its first value
    boolean publish = false;
    private final IndicatorConfiguration configuration;

    RecordingModel(IndicatorConfiguration configuration) {
      this.configuration = configuration;
    }

    @Override
    public IndicatorConfiguration modelConfiguration() {
      return configuration;
    }

    @Override
    public String name() {
      return "recording";
    }

    @Override
    public String version() {
      return "1.0.0";
    }

    @Override
    protected @Nullable IndicatorOutput evaluate(ModelInputs inputs) {
      if (fail) {
        throw new IllegalStateException("deliberate failure");
      }
      fired.add(inputs.fired());
      long lastTradeId = 0;
      if (inputs.fired().equals("trades")) {
        Trade[] trades = inputs.trades("trades").events();
        lastTradeId = trades[trades.length - 1].tradeId();
        lastTradeIds.add(lastTradeId);
      }
      // Every model of these tests has a "quotes" input
      quotesSeen.add(inputs.bestBidAsks("quotes").events().length);
      return publish ? output().set(0, lastTradeId) : null;
    }
  }

  /**
   * Reads the trades of one instrument through two windows, the last one and the last two, and
   * writes down the newest trade of each at each evaluation.
   */
  private static final class TwoWindowsModel extends Indicator {

    final List<String> seen = new ArrayList<>();
    private final IndicatorConfiguration configuration;

    TwoWindowsModel(String firstInput, String secondInput) {
      this.configuration =
          IndicatorConfiguration.builder()
              .input(firstInput, TRADE, windowOf(firstInput))
              .input(secondInput, TRADE, windowOf(secondInput))
              .output("unused", "It only writes down what it sees")
              .build();
    }

    @Override
    public IndicatorConfiguration modelConfiguration() {
      return configuration;
    }

    @Override
    public String name() {
      return "two-windows";
    }

    @Override
    public String version() {
      return "1.0.0";
    }

    @Override
    protected @Nullable IndicatorOutput evaluate(ModelInputs inputs) {
      seen.add(inputs.fired() + ": " + newest(inputs, "last") + ", " + newest(inputs, "recent"));
      return null;
    }

    private static WindowDefinition windowOf(String input) {
      return WindowDefinition.sliding(input.equals("last") ? 1 : 2);
    }

    private static long newest(ModelInputs inputs, String input) {
      Trade[] trades = inputs.trades(input).events();
      return trades.length == 0 ? 0 : trades[trades.length - 1].tradeId();
    }
  }

  /** A rule whose condition always holds, which counts how often it is evaluated. */
  private static final class RecordingRule extends AlertRule {

    int evaluations = 0;
    boolean fail = false;
    private final AlertRuleConfiguration configuration =
        AlertRuleConfiguration.builder()
            .input("trades", TRADE, WindowDefinition.sliding(1))
            .alert("always", "Raised on every trade", AlertMode.EDGE)
            .build();

    @Override
    public AlertRuleConfiguration modelConfiguration() {
      return configuration;
    }

    @Override
    public String name() {
      return "recording-rule";
    }

    @Override
    public String version() {
      return "1.0.0";
    }

    @Override
    protected Alert evaluate(ModelInputs inputs) {
      if (fail) {
        throw new IllegalStateException("deliberate failure");
      }
      evaluations++;
      return alert().raise(Alert.Severity.INFO, "a trade");
    }
  }
}
