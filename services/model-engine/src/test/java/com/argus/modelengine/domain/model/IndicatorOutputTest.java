package com.argus.modelengine.domain.model;

import static com.argus.modelengine.domain.marketdata.MarketEventType.TRADE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.argus.modelengine.domain.model.configuration.IndicatorConfiguration;
import com.argus.modelengine.domain.window.WindowDefinition;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class IndicatorOutputTest {

  private final IndicatorOutput outputs =
      new IndicatorOutput(
          IndicatorConfiguration.builder()
              .input("trades", TRADE, WindowDefinition.sliding(1))
              .output("last", "Last price")
              .output("volume", "Total quantity")
              .build());

  @Test
  void startsWithNoValue() {
    assertThat(outputs.size()).isEqualTo(2);
    assertThat(outputs.valueMantissa(0)).isEqualTo(IndicatorOutput.NO_VALUE);
    assertThat(outputs.valueMantissa(1)).isEqualTo(IndicatorOutput.NO_VALUE);
    assertThat(outputs.hasValue()).isFalse();
  }

  @Test
  void setsValuesByNameOrPosition() {
    outputs.set("volume", 7).set(0, 100);

    assertThat(outputs.valueMantissa(0)).isEqualTo(100);
    assertThat(outputs.valueMantissa(1)).isEqualTo(7);
    assertThat(outputs.hasValue()).isTrue();
  }

  @Test
  void setsAValueFromABigDecimalAtTheScaleOfTheWire() {
    outputs.set("last", new BigDecimal("65000.12345678"));

    assertThat(outputs.valueMantissa(0)).isEqualTo(6_500_012_345_678L);
  }

  @Test
  void roundsABigDecimalHalfEvenToEightDecimals() {
    outputs.set("last", new BigDecimal("0.000000005")).set("volume", new BigDecimal("0.000000015"));

    assertThat(outputs.valueMantissa(0)).as("half to the even 0").isZero();
    assertThat(outputs.valueMantissa(1)).as("half to the even 2").isEqualTo(2);
  }

  @Test
  void rejectsABigDecimalThatDoesNotFit() {
    assertThatThrownBy(() -> outputs.set("last", new BigDecimal("1e12")))
        .isInstanceOf(ArithmeticException.class);
  }

  @Test
  void resetUnsetsEveryValue() {
    outputs.set("last", 100).set("volume", 7);

    assertThat(outputs.reset()).isSameAs(outputs);
    assertThat(outputs.valueMantissa(0)).isEqualTo(IndicatorOutput.NO_VALUE);
    assertThat(outputs.valueMantissa(1)).isEqualTo(IndicatorOutput.NO_VALUE);
    assertThat(outputs.hasValue()).isFalse();
  }

  @Test
  void rejectsAnOutputTheIndicatorDidNotDeclare() {
    assertThatThrownBy(() -> outputs.set("mid", 1))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("'mid'");
  }
}
