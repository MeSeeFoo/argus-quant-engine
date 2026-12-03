package com.argus.modelengine.domain.model;

import static com.argus.modelengine.domain.marketdata.MarketEventType.TRADE;
import static org.assertj.core.api.Assertions.assertThat;

import com.argus.modelengine.domain.model.configuration.IndicatorConfiguration;
import com.argus.modelengine.domain.window.WindowDefinition;
import com.argus.modelengine.utils.CircularBuffer;
import org.junit.jupiter.api.Test;

class OutputCopiesTest {

  @Test
  void copiesEveryValueOfAnIndicator() {
    IndicatorOutput output =
        new IndicatorOutput(
            IndicatorConfiguration.builder()
                .input("trades", TRADE, WindowDefinition.sliding(1))
                .output("first", "First value")
                .output("second", "Second value")
                .build());
    CircularBuffer<IndicatorOutput> copies = OutputCopies.circularBufferFor(output, 2);

    copies.add(output.set(0, 1).set(1, 10));
    output.reset();

    assertThat(copies.oldest()).isNotSameAs(output);
    assertThat(copies.oldest().size()).isEqualTo(2);
    assertThat(copies.oldest().valueMantissa(0)).isEqualTo(1);
    assertThat(copies.oldest().valueMantissa(1)).isEqualTo(10);
  }

  @Test
  void copiesAnAlert() {
    Alert alert = new Alert();
    CircularBuffer<Alert> copies = OutputCopies.circularBufferFor(alert, 2);

    copies.add(alert.raise(Alert.Severity.CRITICAL, "a trade above the limit"));
    alert.reset();

    assertThat(copies.oldest()).isNotSameAs(alert);
    assertThat(copies.oldest().raised()).isTrue();
    assertThat(copies.oldest().severity()).isEqualTo(Alert.Severity.CRITICAL);
    assertThat(copies.oldest().message()).isEqualTo("a trade above the limit");
  }
}
