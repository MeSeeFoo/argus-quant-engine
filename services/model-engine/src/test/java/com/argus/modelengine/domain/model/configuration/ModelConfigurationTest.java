package com.argus.modelengine.domain.model.configuration;

import static com.argus.modelengine.domain.marketdata.MarketEventType.BEST_BID_ASK;
import static com.argus.modelengine.domain.marketdata.MarketEventType.TRADE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.argus.modelengine.domain.model.configuration.ModelConfiguration.OutputPublishFailPolicy;
import com.argus.modelengine.domain.window.WindowDefinition;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ModelConfigurationTest {

  private static final WindowDefinition EVERY_EVENT = WindowDefinition.sliding(1);

  @Test
  void anIndicatorOnTheTopOfBookInSlicesOf100() {
    IndicatorConfiguration z =
        IndicatorConfiguration.builder()
            .input("quotes", BEST_BID_ASK, WindowDefinition.tumbling(100))
            .output("mid", "Mid price of the last update of each slice")
            .build();

    assertThat(z.inputs())
        .containsExactly(
            new InputDefinition("quotes", BEST_BID_ASK, WindowDefinition.tumbling(100)));
    assertThat(z.outputs())
        .containsExactly(new OutputDefinition("mid", "Mid price of the last update of each slice"));
  }

  @Test
  void keepsTheInputsAndOutputsInDeclarationOrder() {
    IndicatorConfiguration spread =
        IndicatorConfiguration.builder()
            .input("leg2_quotes", BEST_BID_ASK, EVERY_EVENT)
            .input("leg1_quotes", BEST_BID_ASK, EVERY_EVENT)
            .input("leg2_trades", TRADE, WindowDefinition.sliding(10))
            .output("spread", "Leg 2 minus leg 1")
            .output("ratio", "Leg 2 over leg 1")
            .build();

    assertThat(spread.inputs())
        .extracting(InputDefinition::name)
        .containsExactly("leg2_quotes", "leg1_quotes", "leg2_trades");
    assertThat(spread.outputs())
        .extracting(OutputDefinition::name)
        .containsExactly("spread", "ratio");
  }

  @Test
  void anIndicatorNeedsAtLeastOneOutput() {
    IndicatorConfiguration.Builder builder =
        IndicatorConfiguration.builder().input("trades", TRADE, EVERY_EVENT);

    assertThatThrownBy(builder::build)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("at least one output");
  }

  @Test
  void anAlertRuleRaisesExactlyOneAlert() {
    AlertRuleConfiguration rule =
        AlertRuleConfiguration.builder()
            .input("trades", TRADE, EVERY_EVENT)
            .alert("big_trade", "A trade above the limit", AlertMode.HYSTERESIS)
            .build();

    assertThat(rule.alert())
        .isEqualTo(new OutputDefinition("big_trade", "A trade above the limit"));
    assertThat(rule.outputs()).containsExactly(rule.alert());
    assertThat(rule.mode()).isEqualTo(AlertMode.HYSTERESIS);
  }

  @Test
  void anAlertRuleCannotDeclareASecondAlert() {
    AlertRuleConfiguration.Builder builder =
        AlertRuleConfiguration.builder()
            .input("trades", TRADE, EVERY_EVENT)
            .alert("big_trade", "A trade above the limit", AlertMode.EDGE);

    assertThatThrownBy(() -> builder.alert("small_trade", "A trade below", AlertMode.EDGE))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("'big_trade'");
  }

  @Test
  void anAlertRuleNeedsItsAlert() {
    AlertRuleConfiguration.Builder builder =
        AlertRuleConfiguration.builder().input("trades", TRADE, EVERY_EVENT);

    assertThatThrownBy(builder::build)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("needs its alert");
  }

  @Test
  void isImmutable() {
    IndicatorConfiguration.Builder builder =
        IndicatorConfiguration.builder()
            .input("trades", TRADE, EVERY_EVENT)
            .output("last", "Last price");
    IndicatorConfiguration configuration = builder.build();

    builder.input("quotes", BEST_BID_ASK, EVERY_EVENT).output("mid", "Mid price");

    assertThat(configuration.inputs()).hasSize(1);
    assertThat(configuration.outputs()).hasSize(1);
    assertThatThrownBy(() -> configuration.inputs().clear())
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> configuration.outputs().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void dropsWhatFailsToPublishUnlessTheModelChoosesToRetry() {
    IndicatorConfiguration.Builder builder =
        IndicatorConfiguration.builder()
            .input("trades", TRADE, EVERY_EVENT)
            .output("last", "Last price");

    assertThat(builder.build().outputPublishFailPolicy()).isEqualTo(OutputPublishFailPolicy.DROP);
    assertThat(
            builder
                .outputPublishFailPolicy(OutputPublishFailPolicy.RETRY_WITH_NEXT_PUBLISHING)
                .build()
                .outputPublishFailPolicy())
        .isEqualTo(OutputPublishFailPolicy.RETRY_WITH_NEXT_PUBLISHING);
  }

  @Test
  void copiesTheListsItIsGiven() {
    List<InputDefinition> inputs = new ArrayList<>();
    inputs.add(new InputDefinition("trades", TRADE, EVERY_EVENT));
    List<OutputDefinition> outputs = new ArrayList<>();
    outputs.add(new OutputDefinition("last", "Last price"));
    List<ParameterDefinition> parameters = new ArrayList<>();
    parameters.add(ParameterDefinition.integer("period", 1, 100, 10));
    IndicatorConfiguration configuration =
        new IndicatorConfiguration(inputs, outputs, parameters, OutputPublishFailPolicy.DROP);

    inputs.clear();
    outputs.clear();
    parameters.clear();

    assertThat(configuration.inputs()).hasSize(1);
    assertThat(configuration.outputs()).hasSize(1);
    assertThat(configuration.parameters()).hasSize(1);
  }

  @Test
  void declaresParametersInOrderWithTheirRanges() {
    AlertRuleConfiguration rule =
        AlertRuleConfiguration.builder()
            .input("trades", TRADE, EVERY_EVENT)
            .integerParameter("period", 1, 1_000, 20)
            .decimalParameter(
                "limit", new BigDecimal("0.5"), new BigDecimal("1000"), new BigDecimal("100.25"))
            .alert("big_trade", "A trade above the limit", AlertMode.EDGE)
            .build();

    assertThat(rule.parameters())
        .containsExactly(
            new ParameterDefinition("period", ParameterDefinition.Type.INTEGER, 1, 1_000, 20),
            new ParameterDefinition(
                "limit",
                ParameterDefinition.Type.DECIMAL,
                50_000_000L,
                100_000_000_000L,
                10_025_000_000L));
  }

  @Test
  void aModelMayHaveNoParameters() {
    IndicatorConfiguration indicator =
        IndicatorConfiguration.builder()
            .input("trades", TRADE, EVERY_EVENT)
            .output("last", "Last price")
            .build();

    assertThat(indicator.parameters()).isEmpty();
  }

  @Test
  void rejectsTwoParametersWithTheSameName() {
    IndicatorConfiguration.Builder builder =
        IndicatorConfiguration.builder()
            .input("trades", TRADE, EVERY_EVENT)
            .output("last", "Last price")
            .integerParameter("period", 1, 10, 5)
            .integerParameter("period", 1, 20, 5);

    assertThatThrownBy(builder::build)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("two parameters are named 'period'");
  }

  @Test
  void rejectsAParameterWithAnEmptyRangeOrADefaultOutsideIt() {
    assertThatThrownBy(() -> ParameterDefinition.integer("period", 10, 1, 5))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("parameter 'period' has an empty range: 10..1");
    assertThatThrownBy(() -> ParameterDefinition.integer("period", 1, 10, 50))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("parameter 'period' has a default of 50, outside 1..10");
    assertThatThrownBy(
            () ->
                ParameterDefinition.decimal(
                    "limit", BigDecimal.ONE, BigDecimal.TEN, new BigDecimal("0.001")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("parameter 'limit' has a default of 0.001, outside 1..10");
  }

  @Test
  void rejectsADecimalParameterThatDoesNotFitADecimal64() {
    assertThatThrownBy(
            () ->
                ParameterDefinition.decimal(
                    "limit", BigDecimal.ZERO, new BigDecimal("1e20"), BigDecimal.ONE))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("parameter 'limit' cannot be 100000000000000000000");
    assertThatThrownBy(() -> ParameterDefinition.integer("Period", 1, 10, 5))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("parameter name");
  }

  @Test
  void needsAtLeastOneInput() {
    assertThatThrownBy(() -> IndicatorConfiguration.builder().output("last", "Last price").build())
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("at least one input");
  }

  @Test
  void rejectsTwoInputsWithTheSameName() {
    IndicatorConfiguration.Builder builder =
        IndicatorConfiguration.builder()
            .input("quotes", BEST_BID_ASK, EVERY_EVENT)
            .input("quotes", TRADE, EVERY_EVENT)
            .output("last", "Last price");

    assertThatThrownBy(builder::build)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("two inputs are named 'quotes'");
  }

  @Test
  void rejectsTwoOutputsWithTheSameName() {
    IndicatorConfiguration.Builder builder =
        IndicatorConfiguration.builder()
            .input("trades", TRADE, EVERY_EVENT)
            .output("last", "Last price")
            .output("last", "Last quantity");

    assertThatThrownBy(builder::build)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("two outputs are named 'last'");
  }

  @Test
  void rejectsNamesThatAreNotLowercaseIdentifiers() {
    assertThatThrownBy(() -> new InputDefinition("", TRADE, EVERY_EVENT))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new InputDefinition("Trades", TRADE, EVERY_EVENT))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new InputDefinition("1trades", TRADE, EVERY_EVENT))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new InputDefinition("my-trades", TRADE, EVERY_EVENT))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("input name");
    assertThatThrownBy(() -> new OutputDefinition("Mid", "Mid price"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("output name");
    assertThat(new InputDefinition("leg_2", TRADE, EVERY_EVENT).name()).isEqualTo("leg_2");
  }

  @Test
  void anOutputNeedsADescription() {
    assertThatThrownBy(() -> new OutputDefinition("mid", " "))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("'mid' needs a description");
  }
}
