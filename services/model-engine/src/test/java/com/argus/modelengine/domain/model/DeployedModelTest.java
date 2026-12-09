package com.argus.modelengine.domain.model;

import static com.argus.modelengine.domain.marketdata.MarketEventType.BEST_BID_ASK;
import static com.argus.modelengine.domain.marketdata.MarketEventType.TRADE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.argus.modelengine.domain.instrument.Instrument;
import com.argus.modelengine.domain.instrument.Instruments;
import com.argus.modelengine.domain.model.configuration.AlertMode;
import com.argus.modelengine.domain.model.configuration.AlertRuleConfiguration;
import com.argus.modelengine.domain.model.configuration.IndicatorConfiguration;
import com.argus.modelengine.domain.model.configuration.InputDefinition;
import com.argus.modelengine.domain.window.WindowDefinition;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class DeployedModelTest {

  private static final Instrument SAN = Instrument.parse("EUREX:SAN");
  private static final Instrument BBV = Instrument.parse("EUREX:BBV");
  private static final Instruments ENGINE_INSTRUMENTS = new Instruments(List.of(SAN, BBV));
  private static final DeploymentId ID = new DeploymentId(1, 1);
  private static final Map<String, BigDecimal> NO_PARAMETERS = Map.of();
  // What deploy resolves for a model without parameters
  private static final ModelParameters NONE = ModelParameters.resolve(List.of(), NO_PARAMETERS);

  @Test
  void givesAnIndicatorItsValuesAllUnset() {
    ModelY y = new ModelY();

    DeployedModel.deploy(
        ID, y, Map.of("trades", SAN, "quotes", SAN), NO_PARAMETERS, ENGINE_INSTRUMENTS);

    assertThat(y.output().size()).isEqualTo(2);
    assertThat(y.output().valueMantissa(0)).isEqualTo(IndicatorOutput.NO_VALUE);
    assertThat(y.output().valueMantissa(1)).isEqualTo(IndicatorOutput.NO_VALUE);
  }

  @Test
  void givesARuleItsAlert() {
    Rule rule = new Rule();

    DeployedModel.deploy(ID, rule, Map.of("trades", SAN), NO_PARAMETERS, ENGINE_INSTRUMENTS);

    assertThat(rule.alert().raised()).isFalse();
  }

  @Test
  void aModelThatIsNotDeployedHasNoOutput() {
    assertThatThrownBy(() -> new ModelY().output())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("not deployed");
    assertThatThrownBy(() -> new Rule().alert())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("not deployed");
  }

  @Test
  void aModelObjectServesOneDeployment() {
    ModelY y = new ModelY();
    DeployedModel.deploy(
        ID, y, Map.of("trades", SAN, "quotes", SAN), NO_PARAMETERS, ENGINE_INSTRUMENTS);

    assertThatThrownBy(
            () ->
                DeployedModel.deploy(
                    ID, y, Map.of("trades", BBV, "quotes", BBV), NO_PARAMETERS, ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("one per deployment");
  }

  @Test
  void twoObjectsOfTheSameModelAreTwoDeployments() {
    ModelY onSan = new ModelY();
    ModelY onBbv = new ModelY();

    DeployedModel san =
        DeployedModel.deploy(
            ID, onSan, Map.of("trades", SAN, "quotes", SAN), NO_PARAMETERS, ENGINE_INSTRUMENTS);
    DeployedModel bbv =
        DeployedModel.deploy(
            ID, onBbv, Map.of("trades", BBV, "quotes", BBV), NO_PARAMETERS, ENGINE_INSTRUMENTS);

    assertThat(san.inputs().get(0).instrumentId()).isZero();
    assertThat(bbv.inputs().get(0).instrumentId()).isEqualTo(1);
    assertThat(onSan.output()).as("values of their own").isNotSameAs(onBbv.output());
  }

  @Test
  void aDeploymentThatFailsLeavesTheModelObjectUnused() {
    ModelY y = new ModelY();
    Map<String, Instrument> onlyTrades = Map.of("trades", SAN);

    assertThatThrownBy(
            () -> DeployedModel.deploy(ID, y, onlyTrades, NO_PARAMETERS, ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalArgumentException.class);

    DeployedModel.deploy(
        ID, y, Map.of("trades", SAN, "quotes", SAN), NO_PARAMETERS, ENGINE_INSTRUMENTS);
    assertThat(y.output()).isNotNull();
  }

  @Test
  void joinsEachInputWithTheInstrumentTheDeploymentChose() {
    ModelY y = new ModelY();

    DeployedModel deployed =
        DeployedModel.deploy(
            ID, y, Map.of("trades", BBV, "quotes", BBV), NO_PARAMETERS, ENGINE_INSTRUMENTS);

    assertThat(deployed.id()).isEqualTo(ID);
    assertThat(deployed.model()).isSameAs(y);
    assertThat(deployed.inputs()).hasSize(2);
    assertThat(deployed.inputs().get(0).name()).isEqualTo("trades");
    assertThat(deployed.inputs().get(0).eventType()).isEqualTo(TRADE);
    assertThat(deployed.inputs().get(0).instrument()).isEqualTo(BBV);
    assertThat(deployed.inputs().get(0).instrumentId()).isEqualTo(1);
    assertThat(deployed.inputs().get(1).name()).isEqualTo("quotes");
    assertThat(deployed.inputs().get(1).eventType()).isEqualTo(BEST_BID_ASK);
  }

  @Test
  void itsInputsCannotChange() {
    InputDefinition definition = new InputDefinition("trades", TRADE, WindowDefinition.sliding(1));
    List<DeployedInput> inputs = new ArrayList<>(List.of(new DeployedInput(definition, SAN, 0)));
    DeployedModel deployed = new DeployedModel(ID, new ModelY(), inputs, NONE);

    inputs.clear();

    assertThat(deployed.inputs()).hasSize(1);
    assertThatThrownBy(() -> deployed.inputs().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void aDeployedModelNeedsAnInput() {
    assertThatThrownBy(() -> new DeployedModel(ID, new ModelY(), List.of(), NONE))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void aDeploymentMustGiveEveryInputAnInstrument() {
    assertThatThrownBy(
            () ->
                DeployedModel.deploy(
                    ID, new ModelY(), Map.of("trades", SAN), NO_PARAMETERS, ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("no instrument for input 'quotes'");
  }

  @Test
  void aDeploymentCannotNameInputsTheModelDoesNotDeclare() {
    Map<String, Instrument> instruments = Map.of("trades", SAN, "quotes", SAN, "volume", SAN);

    assertThatThrownBy(
            () ->
                DeployedModel.deploy(
                    ID, new ModelY(), instruments, NO_PARAMETERS, ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("volume");
  }

  @Test
  void aDeploymentCanOnlyUseInstrumentsTheEngineHandles() {
    Map<String, Instrument> instruments =
        Map.of("trades", SAN, "quotes", Instrument.parse("BLOOM:TEF"));

    assertThatThrownBy(
            () ->
                DeployedModel.deploy(
                    ID, new ModelY(), instruments, NO_PARAMETERS, ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("BLOOM:TEF");
  }

  @Test
  void twoInputsCannotReadTheSameWindow() {
    InputDefinition last = new InputDefinition("last", TRADE, WindowDefinition.sliding(5));
    InputDefinition recent = new InputDefinition("recent", TRADE, WindowDefinition.sliding(5));
    List<DeployedInput> sameWindow =
        List.of(new DeployedInput(last, SAN, 0), new DeployedInput(recent, SAN, 0));

    assertThatThrownBy(() -> new DeployedModel(ID, new ModelY(), sameWindow, NONE))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("'last' and 'recent' read the same window of EUREX:SAN");
  }

  @Test
  void twoInputsMayReadTheSameEventsInOtherWindowsOrOfOtherInstruments() {
    InputDefinition last = new InputDefinition("last", TRADE, WindowDefinition.sliding(5));
    InputDefinition slices = new InputDefinition("slices", TRADE, WindowDefinition.tumbling(5));

    DeployedModel deployed =
        new DeployedModel(
            ID,
            new ModelY(),
            List.of(
                new DeployedInput(last, SAN, 0),
                new DeployedInput(slices, SAN, 0),
                new DeployedInput(last, BBV, 1)),
            NONE);

    assertThat(deployed.inputs()).hasSize(3);
  }

  @Test
  void theModelReadsItsParametersWhenDeployed() {
    Limits limits = new Limits();

    DeployedModel deployed =
        DeployedModel.deploy(
            ID,
            limits,
            Map.of("trades", SAN),
            Map.of("period", new BigDecimal("50"), "limit", new BigDecimal("101.25")),
            ENGINE_INSTRUMENTS);

    assertThat(limits.period).isEqualTo(50);
    assertThat(limits.limitMantissa).as("an exact Decimal64 mantissa").isEqualTo(10_125_000_000L);
    assertThat(deployed.parameters().decimal("limit")).isEqualByComparingTo("101.25");
    assertThat(deployed.parameters()).hasToString("period=50, limit=101.25");
  }

  @Test
  void aParameterLeftOutTakesItsDefault() {
    Limits limits = new Limits();

    DeployedModel.deploy(ID, limits, Map.of("trades", SAN), NO_PARAMETERS, ENGINE_INSTRUMENTS);

    assertThat(limits.period).isEqualTo(20);
    assertThat(limits.limitMantissa).isEqualTo(10_000_000_000L);
  }

  @Test
  void rejectsAParameterOutsideItsRange() {
    Map<String, BigDecimal> tooLong = Map.of("period", new BigDecimal("5000"));

    assertThatThrownBy(
            () ->
                DeployedModel.deploy(
                    ID, new Limits(), Map.of("trades", SAN), tooLong, ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalArgumentException.class)
        .as("the message says which deployment is wrong")
        .hasMessage("deployment 1 (revision 1): parameter 'period' is 5000, outside 1..1000");
  }

  @Test
  void rejectsAValueOfTheWrongType() {
    Map<String, BigDecimal> withDecimals = Map.of("period", new BigDecimal("20.5"));
    Map<String, BigDecimal> tooPrecise = Map.of("limit", new BigDecimal("100.123456789"));

    assertThatThrownBy(
            () ->
                DeployedModel.deploy(
                    ID, new Limits(), Map.of("trades", SAN), withDecimals, ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("parameter 'period' cannot be 20.5: it takes whole numbers");
    assertThatThrownBy(
            () ->
                DeployedModel.deploy(
                    ID, new Limits(), Map.of("trades", SAN), tooPrecise, ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("cannot be 100.123456789: it takes up to 8 decimals");
  }

  @Test
  void rejectsAParameterTheModelDoesNotDeclare() {
    Map<String, BigDecimal> unknown = Map.of("periods", new BigDecimal("20"));

    assertThatThrownBy(
            () ->
                DeployedModel.deploy(
                    ID, new Limits(), Map.of("trades", SAN), unknown, ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("parameters the model does not declare: [periods]");
  }

  @Test
  void aModelReadsAParameterOnlyAsItsType() {
    DeployedModel deployed =
        DeployedModel.deploy(
            ID, new Limits(), Map.of("trades", SAN), NO_PARAMETERS, ENGINE_INSTRUMENTS);

    assertThatThrownBy(() -> deployed.parameters().decimalMantissa("period"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("parameter 'period' is INTEGER, not DECIMAL");
    assertThatThrownBy(() -> deployed.parameters().integer("volume"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("no parameter 'volume'");
  }

  @Test
  void aDeploymentFailingOnItsInstrumentsSaysWhichOneItIs() {
    assertThatThrownBy(
            () ->
                DeployedModel.deploy(
                    new DeploymentId(42, 3),
                    new ModelY(),
                    Map.of("trades", SAN),
                    NO_PARAMETERS,
                    ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("deployment 42 (revision 3): no instrument for input 'quotes'");
  }

  @Test
  void itsOutputsReferToTheDistinctInstrumentsOfItsInputsInOrder() {
    DeployedModel onBoth =
        DeployedModel.deploy(
            ID,
            new ModelY(),
            Map.of("trades", BBV, "quotes", SAN),
            NO_PARAMETERS,
            ENGINE_INSTRUMENTS);
    DeployedModel onOne =
        DeployedModel.deploy(
            ID,
            new ModelY(),
            Map.of("trades", SAN, "quotes", SAN),
            NO_PARAMETERS,
            ENGINE_INSTRUMENTS);

    assertThat(OutputSource.of(onBoth))
        .as("in the order of the first input that reads each")
        .isEqualTo(new OutputSource(ID, List.of(BBV, SAN)));
    assertThat(OutputSource.of(onOne).instruments()).as("listed once").containsExactly(SAN);
    assertThatThrownBy(() -> new OutputSource(ID, List.of(SAN, SAN)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("lists an instrument twice");
  }

  @Test
  void aDeploymentIdAndRevisionStartAtOne() {
    assertThat(new DeploymentId(42, 3)).hasToString("deployment 42 (revision 3)");
    assertThatThrownBy(() -> new DeploymentId(0, 1))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("a deployment id must be at least 1, was 0");
    assertThatThrownBy(() -> new DeploymentId(42, 0))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("the revision of deployment 42 must be at least 1, was 0");
  }

  @Test
  void aDeployedInputNeedsAValidInstrumentId() {
    InputDefinition definition = new InputDefinition("trades", TRADE, WindowDefinition.sliding(1));

    assertThatThrownBy(() -> new DeployedInput(definition, SAN, -1))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** Model Y: every trade and every top-of-book update of one instrument. */
  private static final class ModelY extends Indicator {

    @Override
    public IndicatorConfiguration modelConfiguration() {
      return IndicatorConfiguration.builder()
          .input("trades", TRADE, WindowDefinition.sliding(1))
          .input("quotes", BEST_BID_ASK, WindowDefinition.sliding(1))
          .output("spread", "Ask minus bid")
          .output("last_price", "Price of the last trade")
          .build();
    }

    @Override
    public String name() {
      return "model-y";
    }

    @Override
    protected @Nullable IndicatorOutput evaluate(ModelInputs inputs) {
      // Never evaluated here: these tests only deploy it
      return null;
    }
  }

  /** A rule with a whole-number and a decimal parameter, which it keeps in its own fields. */
  private static final class Limits extends AlertRule {

    long period = 0;
    long limitMantissa = 0;

    @Override
    public AlertRuleConfiguration modelConfiguration() {
      return AlertRuleConfiguration.builder()
          .input("trades", TRADE, WindowDefinition.sliding(1))
          .integerParameter("period", 1, 1_000, 20)
          .decimalParameter(
              "limit", BigDecimal.ZERO, new BigDecimal("1000000"), new BigDecimal("100"))
          .alert("above_limit", "A trade above the limit", AlertMode.EDGE)
          .build();
    }

    @Override
    public String name() {
      return "limits";
    }

    @Override
    protected void configure(ModelParameters parameters) {
      period = parameters.integer("period");
      limitMantissa = parameters.decimalMantissa("limit");
    }

    @Override
    protected @Nullable Alert evaluate(ModelInputs inputs) {
      // Never evaluated here: these tests only deploy it
      return null;
    }
  }

  /** A rule on the trades of one instrument. */
  private static final class Rule extends AlertRule {

    @Override
    public AlertRuleConfiguration modelConfiguration() {
      return AlertRuleConfiguration.builder()
          .input("trades", TRADE, WindowDefinition.sliding(1))
          .alert("big_trade", "A trade above the limit", AlertMode.EDGE)
          .build();
    }

    @Override
    public String name() {
      return "rule";
    }

    @Override
    protected @Nullable Alert evaluate(ModelInputs inputs) {
      // Never evaluated here: these tests only deploy it
      return null;
    }
  }
}
