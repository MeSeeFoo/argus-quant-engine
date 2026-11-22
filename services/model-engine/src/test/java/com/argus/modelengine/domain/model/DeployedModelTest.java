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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class DeployedModelTest {

  private static final Instrument SAN = Instrument.parse("EUREX:SAN");
  private static final Instrument BBV = Instrument.parse("EUREX:BBV");
  private static final Instruments ENGINE_INSTRUMENTS = new Instruments(List.of(SAN, BBV));

  @Test
  void givesAnIndicatorItsValuesAllUnset() {
    ModelY y = new ModelY();

    DeployedModel.deploy(y, Map.of("trades", SAN, "quotes", SAN), ENGINE_INSTRUMENTS);

    assertThat(y.output().size()).isEqualTo(2);
    assertThat(y.output().valueMantissa(0)).isEqualTo(IndicatorOutput.NO_VALUE);
    assertThat(y.output().valueMantissa(1)).isEqualTo(IndicatorOutput.NO_VALUE);
  }

  @Test
  void givesARuleItsAlert() {
    Rule rule = new Rule();

    DeployedModel.deploy(rule, Map.of("trades", SAN), ENGINE_INSTRUMENTS);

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
    DeployedModel.deploy(y, Map.of("trades", SAN, "quotes", SAN), ENGINE_INSTRUMENTS);

    assertThatThrownBy(
            () -> DeployedModel.deploy(y, Map.of("trades", BBV, "quotes", BBV), ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("one per deployment");
  }

  @Test
  void twoObjectsOfTheSameModelAreTwoDeployments() {
    ModelY onSan = new ModelY();
    ModelY onBbv = new ModelY();

    DeployedModel san =
        DeployedModel.deploy(onSan, Map.of("trades", SAN, "quotes", SAN), ENGINE_INSTRUMENTS);
    DeployedModel bbv =
        DeployedModel.deploy(onBbv, Map.of("trades", BBV, "quotes", BBV), ENGINE_INSTRUMENTS);

    assertThat(san.inputs().get(0).instrumentId()).isZero();
    assertThat(bbv.inputs().get(0).instrumentId()).isEqualTo(1);
    assertThat(onSan.output()).as("values of their own").isNotSameAs(onBbv.output());
  }

  @Test
  void aDeploymentThatFailsLeavesTheModelObjectUnused() {
    ModelY y = new ModelY();
    Map<String, Instrument> onlyTrades = Map.of("trades", SAN);

    assertThatThrownBy(() -> DeployedModel.deploy(y, onlyTrades, ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalArgumentException.class);

    DeployedModel.deploy(y, Map.of("trades", SAN, "quotes", SAN), ENGINE_INSTRUMENTS);
    assertThat(y.output()).isNotNull();
  }

  @Test
  void joinsEachInputWithTheInstrumentTheDeploymentChose() {
    ModelY y = new ModelY();

    DeployedModel deployed =
        DeployedModel.deploy(y, Map.of("trades", BBV, "quotes", BBV), ENGINE_INSTRUMENTS);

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
    DeployedModel deployed = new DeployedModel(new ModelY(), inputs);

    inputs.clear();

    assertThat(deployed.inputs()).hasSize(1);
    assertThatThrownBy(() -> deployed.inputs().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void aDeployedModelNeedsAnInput() {
    assertThatThrownBy(() -> new DeployedModel(new ModelY(), List.of()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void aDeploymentMustGiveEveryInputAnInstrument() {
    assertThatThrownBy(
            () -> DeployedModel.deploy(new ModelY(), Map.of("trades", SAN), ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("no instrument for input 'quotes'");
  }

  @Test
  void aDeploymentCannotNameInputsTheModelDoesNotDeclare() {
    Map<String, Instrument> instruments = Map.of("trades", SAN, "quotes", SAN, "volume", SAN);

    assertThatThrownBy(() -> DeployedModel.deploy(new ModelY(), instruments, ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("volume");
  }

  @Test
  void aDeploymentCanOnlyUseInstrumentsTheEngineHandles() {
    Map<String, Instrument> instruments =
        Map.of("trades", SAN, "quotes", Instrument.parse("BLOOM:TEF"));

    assertThatThrownBy(() -> DeployedModel.deploy(new ModelY(), instruments, ENGINE_INSTRUMENTS))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("BLOOM:TEF");
  }

  @Test
  void twoInputsCannotReadTheSameWindow() {
    InputDefinition last = new InputDefinition("last", TRADE, WindowDefinition.sliding(5));
    InputDefinition recent = new InputDefinition("recent", TRADE, WindowDefinition.sliding(5));
    List<DeployedInput> sameWindow =
        List.of(new DeployedInput(last, SAN, 0), new DeployedInput(recent, SAN, 0));

    assertThatThrownBy(() -> new DeployedModel(new ModelY(), sameWindow))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("'last' and 'recent' read the same window of EUREX:SAN");
  }

  @Test
  void twoInputsMayReadTheSameEventsInOtherWindowsOrOfOtherInstruments() {
    InputDefinition last = new InputDefinition("last", TRADE, WindowDefinition.sliding(5));
    InputDefinition slices = new InputDefinition("slices", TRADE, WindowDefinition.tumbling(5));

    DeployedModel deployed =
        new DeployedModel(
            new ModelY(),
            List.of(
                new DeployedInput(last, SAN, 0),
                new DeployedInput(slices, SAN, 0),
                new DeployedInput(last, BBV, 1)));

    assertThat(deployed.inputs()).hasSize(3);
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
